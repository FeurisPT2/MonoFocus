package com.monofocus.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.monofocus.MonoFocusApplication
import com.monofocus.R
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.TargetPackages
import com.monofocus.service.accessibility.BlockAction
import com.monofocus.service.accessibility.DetectionResult
import com.monofocus.service.accessibility.NodeDumpSanitizer
import com.monofocus.service.accessibility.UiNodeSnapshot
import com.monofocus.service.accessibility.WindowSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class MonoFocusAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val currentConfig = AtomicReference(FocusConfig())
    private val lastContentCheckMsByPackage = ConcurrentHashMap<String, Long>()
    private val lastActionMsByTarget = ConcurrentHashMap<BlockTarget, Long>()
    private val lastToastMs = AtomicLong(0L)

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as? MonoFocusApplication ?: return
        serviceScope.launch {
            app.container.focusConfigRepository.configFlow.collect { config ->
                currentConfig.set(config)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in MONITORED_PACKAGES) return

        val config = currentConfig.get()
        if (!config.masterEnabled) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val lastCheck = lastContentCheckMsByPackage[pkg] ?: 0L
            if (nowElapsed - lastCheck < CONTENT_THROTTLE_MS) return
            lastContentCheckMsByPackage[pkg] = nowElapsed
        }

        val app = applicationContext as? MonoFocusApplication ?: return
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        try {
            val rootPackage = root.packageName?.toString() ?: pkg
            val snapshot = buildWindowSnapshot(
                root = root,
                packageName = rootPackage,
                className = event.className?.toString(),
            )
            val sanitizedDump = NodeDumpSanitizer.formatSanitizedDump(
                window = snapshot,
                timestampIso = Instant.now().toString(),
            )
            app.container.diagnosticSnapshotStore.update(sanitizedDump)

            val lsposedActive = app.container.xposedConfigMirror.isLsposedModuleActive()
            val detection = app.container.accessibilityBlockDetector.detect(
                window = snapshot,
                config = config,
                now = LocalDateTime.now(),
                lsposedActive = lsposedActive,
            ) ?: return

            val lastAction = lastActionMsByTarget[detection.target] ?: 0L
            if (nowElapsed - lastAction < ACTION_COOLDOWN_MS) return
            lastActionMsByTarget[detection.target] = nowElapsed

            executeAction(root, detection)

            serviceScope.launch {
                app.container.statsRepository.recordBlockEvent(
                    target = detection.target,
                    mechanism = detection.mechanism,
                    packageName = rootPackage,
                )
            }

            if (config.blockToastEnabled) {
                maybeShowBlockToast(detection.target, nowElapsed)
            }
        } finally {
            recycleIfLegacy(root)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun executeAction(root: AccessibilityNodeInfo, detection: DetectionResult) {
        when (detection.action) {
            BlockAction.GO_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            BlockAction.NAVIGATE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            BlockAction.CLICK_HOME_TAB_OR_BACK -> {
                if (!tryClickHomeTab(root)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
            }
        }
    }

    private fun tryClickHomeTab(root: AccessibilityNodeInfo): Boolean {
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0

        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = stack.removeLast()
            visited++
            val textLower = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val descLower = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            val isHomeLabel = textLower in HOME_TAB_LABELS || descLower in HOME_TAB_LABELS
            if (isHomeLabel && node.isVisibleToUser && !node.isSelected) {
                val clicked = if (node.isClickable) {
                    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } else {
                    var parent = runCatching { node.parent }.getOrNull()
                    var clickedParent = false
                    var hops = 0
                    while (parent != null && hops < 3) {
                        if (parent.isClickable) {
                            clickedParent = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            recycleIfLegacy(parent)
                            break
                        }
                        val nextParent = runCatching { parent.parent }.getOrNull()
                        recycleIfLegacy(parent)
                        parent = nextParent
                        hops++
                    }
                    clickedParent
                }
                if (clicked) {
                    if (node !== root) recycleIfLegacy(node)
                    return true
                }
            }

            if (depth < MAX_DEPTH) {
                val count = node.childCount
                for (i in count - 1 downTo 0) {
                    val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                    stack.addLast(child to (depth + 1))
                }
            }
            if (node !== root) recycleIfLegacy(node)
        }

        while (stack.isNotEmpty()) {
            val (node, _) = stack.removeLast()
            if (node !== root) recycleIfLegacy(node)
        }
        return false
    }

    private fun buildWindowSnapshot(
        root: AccessibilityNodeInfo,
        packageName: String,
        className: String?,
    ): WindowSnapshot {
        val dm = resources.displayMetrics
        val nodes = ArrayList<UiNodeSnapshot>(64)
        val rect = Rect()
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)

        while (stack.isNotEmpty() && nodes.size < MAX_NODES) {
            val (node, depth) = stack.removeLast()
            try {
                node.getBoundsInScreen(rect)
                nodes.add(
                    UiNodeSnapshot(
                        viewIdResourceName = node.viewIdResourceName,
                        className = node.className?.toString(),
                        text = node.text?.toString(),
                        contentDescription = node.contentDescription?.toString(),
                        isSelected = node.isSelected,
                        isClickable = node.isClickable,
                        isVisibleToUser = node.isVisibleToUser,
                        depth = depth,
                        boundsWidth = rect.width().coerceAtLeast(0),
                        boundsHeight = rect.height().coerceAtLeast(0),
                    ),
                )

                if (depth < MAX_DEPTH) {
                    val count = node.childCount
                    for (i in count - 1 downTo 0) {
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        stack.addLast(child to (depth + 1))
                    }
                }
            } finally {
                if (node !== root) recycleIfLegacy(node)
            }
        }

        while (stack.isNotEmpty()) {
            val (node, _) = stack.removeLast()
            if (node !== root) recycleIfLegacy(node)
        }

        return WindowSnapshot(
            packageName = packageName,
            className = className,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
            nodes = nodes,
        )
    }

    private fun maybeShowBlockToast(target: BlockTarget, nowElapsed: Long) {
        val prev = lastToastMs.get()
        if (nowElapsed - prev < TOAST_COOLDOWN_MS) return
        if (!lastToastMs.compareAndSet(prev, nowElapsed)) return

        val messageRes = when (target) {
            BlockTarget.YOUTUBE_SHORTS -> R.string.toast_blocked_youtube_shorts
            BlockTarget.TIKTOK -> R.string.toast_blocked_tiktok
            BlockTarget.FACEBOOK_REELS -> R.string.toast_blocked_facebook_reels
        }
        serviceScope.launch(Dispatchers.Main) {
            Toast.makeText(applicationContext, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    private fun recycleIfLegacy(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                @Suppress("DEPRECATION")
                node.recycle()
            }
        }
    }

    private companion object {
        val MONITORED_PACKAGES: Set<String> = TargetPackages.allMonitoredPackages()
        val HOME_TAB_LABELS: Set<String> = setOf("home", "trang chủ")

        const val CONTENT_THROTTLE_MS = 300L
        const val ACTION_COOLDOWN_MS = 1_200L
        const val TOAST_COOLDOWN_MS = 2_500L
        const val MAX_DEPTH = 18
        const val MAX_NODES = 250
    }
}
