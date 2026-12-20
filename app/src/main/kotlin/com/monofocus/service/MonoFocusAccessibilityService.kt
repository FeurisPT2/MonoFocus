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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZonedDateTime

class MonoFocusAccessibilityService : AccessibilityService() {
    // Android delivers accessibility callbacks on the main thread. Keep pending work there too.
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var configJob: Job? = null
    private var delayedCheck: Job? = null
    private var currentConfig: FocusConfig? = null
    private var pendingWindow: Pair<String, String?>? = null
    private val lastContentCheckMsByPackage = mutableMapOf<String, Long>()
    private val lastActionMsByTarget = mutableMapOf<BlockTarget, Long>()
    private var lastToastMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = applicationContext as? MonoFocusApplication ?: return
        configJob?.cancel()
        configJob = serviceScope.launch {
            val container = app.container
            combine(
                container.focusConfigRepository.configFlow,
                container.scheduleResync.onStart { emit(Unit) },
            ) { config, _ -> config }.collectLatest { config ->
                currentConfig = config
                delayedCheck?.cancel()
                val pending = pendingWindow
                pendingWindow = null
                if (!config.masterEnabled) {
                    container.diagnosticSnapshotStore.clear()
                    return@collectLatest
                }
                checkWindow(pending?.first, pending?.second)

                // A playing video may emit no new window event when a break ends. Wait for
                // the next boundary without polling. A resync restarts this after sleep or clock edits.
                while (true) {
                    val next = withContext(Dispatchers.Default) {
                        container.blockPolicyEvaluator.nextAlarm(config, ZonedDateTime.now())
                    } ?: break
                    delay((next.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1L))
                    checkWindow()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in MONITORED_PACKAGES) return

        val className = event.className?.toString()
        // Never act on the default "all enabled" settings while DataStore and Room load.
        if (currentConfig == null) {
            pendingWindow = pkg to className
            return
        }
        if (currentConfig?.masterEnabled != true) return

        delayedCheck?.cancel()
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            val last = lastContentCheckMsByPackage[pkg]
            val waitMs = (last ?: -CONTENT_THROTTLE_MS) + CONTENT_THROTTLE_MS - SystemClock.elapsedRealtime()
            if (waitMs > 0) {
                // A URL or selected tab can appear on the final event of a burst.
                delayedCheck = serviceScope.launch {
                    delay(waitMs)
                    checkWindow(pkg, className)
                }
                return
            }
        }
        checkWindow(pkg, className)
    }

    private fun checkWindow(pkg: String? = null, className: String? = null) {
        val config = currentConfig?.takeIf { it.masterEnabled } ?: return
        val app = applicationContext as? MonoFocusApplication ?: return
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        try {
            // A delayed event can arrive after switching to a different, unmonitored app.
            val rootPackage = root.packageName?.toString() ?: return
            if (rootPackage !in MONITORED_PACKAGES || (pkg != null && rootPackage != pkg)) return
            val nowElapsed = SystemClock.elapsedRealtime()
            lastContentCheckMsByPackage[rootPackage] = nowElapsed
            val snapshot = buildWindowSnapshot(
                root = root,
                packageName = rootPackage,
                className = className,
            )
            val timestampIso = Instant.now().toString()
            serviceScope.launch(Dispatchers.Default) {
                val sanitizedDump = NodeDumpSanitizer.formatSanitizedDump(
                    window = snapshot,
                    timestampIso = timestampIso,
                )
                app.container.diagnosticSnapshotStore.update(sanitizedDump)
            }

            // Keep Accessibility available for packages outside LSPosed scope or with failed IPC.
            val lsposedActive = app.container.hookActivity.handledRecently(rootPackage, nowElapsed)
            val detection = app.container.accessibilityBlockDetector.detect(
                window = snapshot,
                config = config,
                now = LocalDateTime.now(),
                lsposedActive = lsposedActive,
            ) ?: return

            val lastAction = lastActionMsByTarget[detection.target]
            if (lastAction != null && nowElapsed - lastAction < ACTION_COOLDOWN_MS) return
            if (!executeAction(root, detection)) return
            lastActionMsByTarget[detection.target] = nowElapsed

            serviceScope.launch(Dispatchers.IO) {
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

    override fun onInterrupt() {
        delayedCheck?.cancel()
        pendingWindow = null
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun executeAction(root: AccessibilityNodeInfo, detection: DetectionResult): Boolean =
        when (detection.action) {
            BlockAction.GO_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            BlockAction.NAVIGATE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            BlockAction.CLICK_HOME_TAB_OR_BACK -> tryClickHomeTab(root) || performGlobalAction(GLOBAL_ACTION_BACK)
        }

    private fun tryClickHomeTab(root: AccessibilityNodeInfo): Boolean {
        val bounds = Rect()
        root.getBoundsInScreen(bounds)
        val rect = Rect()
        return visitWindow(root) { node, _ ->
            if (!node.isVisibleToUser || node.isSelected || node.isPassword || node.isEditable) {
                return@visitWindow false
            }
            val label = node.contentDescription?.toString()?.substringBefore(',') ?: node.text?.toString()
            if (label?.trim()?.lowercase() !in HOME_TAB_LABELS) return@visitWindow false

            // Do not tap a video title or comment named Home, or any arbitrary ancestor.
            node.getBoundsInScreen(rect)
            if (rect.centerY() < bounds.top + bounds.height() * 0.75f || rect.isEmpty) {
                return@visitWindow false
            }
            val tab = if (node.isClickable) node else runCatching { node.parent }.getOrNull()
                ?: return@visitWindow false
            try {
                tab.getBoundsInScreen(rect)
                tab.isClickable && tab.isVisibleToUser && !tab.isSelected &&
                    rect.height() <= bounds.height() * 0.2f && rect.width() <= bounds.width() * 0.4f &&
                    runCatching { tab.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)
            } finally {
                if (tab !== node) recycleIfLegacy(tab)
            }
        }
    }

    private fun buildWindowSnapshot(
        root: AccessibilityNodeInfo,
        packageName: String,
        className: String?,
    ): WindowSnapshot {
        val dm = resources.displayMetrics
        val nodes = ArrayList<UiNodeSnapshot>(64)
        val rect = Rect()
        val browser = packageName in TargetPackages.BROWSER_PACKAGES
        // TikTok is detected by package alone. Its screen contents are unnecessary.
        if (packageName !in TargetPackages.TIKTOK_PACKAGES) {
            visitWindow(root) { node, depth ->
                node.getBoundsInScreen(rect)
                val readLabel = !node.isPassword && (!node.isEditable || (browser && !node.isFocused))
                nodes.add(
                    UiNodeSnapshot(
                        viewIdResourceName = node.viewIdResourceName,
                        className = node.className?.toString(),
                        text = if (readLabel) node.text?.take(MAX_LABEL_CHARS)?.toString() else null,
                        contentDescription = if (readLabel) node.contentDescription?.take(MAX_LABEL_CHARS)?.toString() else null,
                        isSelected = node.isSelected,
                        isClickable = node.isClickable,
                        isVisibleToUser = node.isVisibleToUser,
                        depth = depth,
                        boundsWidth = rect.width().coerceAtLeast(0),
                        boundsHeight = rect.height().coerceAtLeast(0),
                        isFocused = node.isFocused,
                    ),
                )
                false
            }
        }

        return WindowSnapshot(
            packageName = packageName,
            className = className,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
            nodes = nodes,
        )
    }

    /** Bound child lookups as well as visited nodes, and recycle even after an early match. */
    private fun visitWindow(
        root: AccessibilityNodeInfo,
        visit: (AccessibilityNodeInfo, Int) -> Boolean,
    ): Boolean {
        var remaining = MAX_NODES - 1
        fun walk(node: AccessibilityNodeInfo, depth: Int): Boolean {
            if (visit(node, depth)) return true
            if (depth >= MAX_DEPTH) return false
            for (index in 0 until node.childCount) {
                if (remaining == 0) break
                remaining--
                val child = runCatching { node.getChild(index) }.getOrNull() ?: continue
                try {
                    if (walk(child, depth + 1)) return true
                } finally {
                    recycleIfLegacy(child)
                }
            }
            return false
        }
        return walk(root, 0)
    }

    private fun maybeShowBlockToast(target: BlockTarget, nowElapsed: Long) {
        if (nowElapsed - lastToastMs < TOAST_COOLDOWN_MS) return
        lastToastMs = nowElapsed

        val messageRes = when (target) {
            BlockTarget.YOUTUBE_SHORTS -> R.string.toast_blocked_youtube_shorts
            BlockTarget.TIKTOK -> R.string.toast_blocked_tiktok
            BlockTarget.FACEBOOK_REELS -> R.string.toast_blocked_facebook_reels
        }
        Toast.makeText(applicationContext, messageRes, Toast.LENGTH_SHORT).show()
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
        const val MAX_LABEL_CHARS = 2_048
    }
}
