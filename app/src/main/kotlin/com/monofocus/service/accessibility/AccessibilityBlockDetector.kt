package com.monofocus.service.accessibility

import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.TargetPackages
import com.monofocus.core.policy.BlockPolicyEvaluator
import com.monofocus.core.policy.UrlMatcher
import java.time.LocalDateTime

enum class BlockAction {
    GO_HOME,
    NAVIGATE_BACK,
    CLICK_HOME_TAB_OR_BACK,
}

data class DetectionResult(
    val target: BlockTarget,
    val mechanism: BlockMechanism,
    val action: BlockAction,
    val reason: String,
)

class AccessibilityBlockDetector(
    private val policyEvaluator: BlockPolicyEvaluator = BlockPolicyEvaluator(),
    private val urlMatcher: UrlMatcher = UrlMatcher(),
) {
    fun detect(
        window: WindowSnapshot,
        config: FocusConfig,
        now: LocalDateTime,
        lsposedActive: Boolean,
    ): DetectionResult? {
        if (!config.masterEnabled) return null

        val nativeTarget = TargetPackages.targetForNativePackage(window.packageName)
        if (nativeTarget != null) {
            // Smart Engine Coordination: defer native apps to LSPosed only in ROOT (or pre-choice) mode.
            val deferNativeToLsposed = lsposedActive &&
                (config.operationMode == OperationMode.ROOT || !config.operationModeSelected)
            if (deferNativeToLsposed) return null
            if (!policyEvaluator.isTargetBlocked(nativeTarget, config, now)) return null
            return when (nativeTarget) {
                BlockTarget.TIKTOK -> DetectionResult(
                    target = BlockTarget.TIKTOK,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    action = BlockAction.GO_HOME,
                    reason = "tiktok_app_window",
                )

                BlockTarget.YOUTUBE_SHORTS -> detectYouTubeShorts(window)
                BlockTarget.FACEBOOK_REELS -> detectFacebookReels(window)
            }
        }

        if (window.packageName in TargetPackages.BROWSER_PACKAGES) {
            return detectBrowserUrl(window, config, now)
        }

        return null
    }

    private fun detectYouTubeShorts(window: WindowSnapshot): DetectionResult? {
        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue

            val id = node.idName
            if (id != null && id in YOUTUBE_FULLSCREEN_PLAYER_IDS) {
                return DetectionResult(
                    target = BlockTarget.YOUTUBE_SHORTS,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    action = BlockAction.CLICK_HOME_TAB_OR_BACK,
                    reason = "yt_player_id:$id",
                )
            }

            if (node.isSelected && node.hasTabLabel("shorts")) {
                return DetectionResult(
                    target = BlockTarget.YOUTUBE_SHORTS,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    action = BlockAction.CLICK_HOME_TAB_OR_BACK,
                    reason = "yt_shorts_tab_selected",
                )
            }
        }
        return null
    }

    private fun detectFacebookReels(window: WindowSnapshot): DetectionResult? {
        val windowClassLower = window.className?.lowercase().orEmpty()
        if (FACEBOOK_REELS_ACTIVITY_HINTS.any { it in windowClassLower }) {
            return DetectionResult(
                target = BlockTarget.FACEBOOK_REELS,
                mechanism = BlockMechanism.ACCESSIBILITY_APP,
                action = BlockAction.NAVIGATE_BACK,
                reason = "fb_reels_activity",
            )
        }

        var hasPager = false
        var hasRecycler = false
        var hasReelsLabel = false
        var hasActiveTab = false
        var hasCreationControl = false
        var hasPlayerControl = false

        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue

            val id = node.idName
            if (id != null && (id == "fb_shorts" || FACEBOOK_LEGACY_REELS_IDS.any { id.startsWith(it) })) {
                return DetectionResult(
                    target = BlockTarget.FACEBOOK_REELS,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    action = BlockAction.NAVIGATE_BACK,
                    reason = "fb_legacy_id:$id",
                )
            }

            val cls = node.className?.lowercase().orEmpty()
            if (window.screenHeight > 0 && node.boundsHeight >= window.screenHeight * 0.65f) {
                if ("viewpager" in cls) hasPager = true
                if ("recyclerview" in cls) hasRecycler = true
            }

            if (node.hasTabLabel("reels") || node.hasTabLabel("thước phim")) {
                hasReelsLabel = true
                if (node.isSelected) hasActiveTab = true
            }
            if (node.hasLabel(CREATION_LABELS)) hasCreationControl = true
            if (node.hasLabel(PLAYER_LABELS)) hasPlayerControl = true
        }

        // A feed RecyclerView can show a Reels shelf, duplicate labels and a Create button.
        // Demand an active tab or player control there. A normal comment prompt is never enough.
        val hasViewer = (hasPager && hasCreationControl) ||
            ((hasPager || hasRecycler) && (hasPlayerControl || hasActiveTab)) ||
            (hasActiveTab && hasPlayerControl)
        if (hasReelsLabel && hasViewer) {
            return DetectionResult(
                target = BlockTarget.FACEBOOK_REELS,
                mechanism = BlockMechanism.ACCESSIBILITY_APP,
                action = BlockAction.NAVIGATE_BACK,
                reason = "fb_litho_reels",
            )
        }

        return null
    }

    private fun detectBrowserUrl(
        window: WindowSnapshot,
        config: FocusConfig,
        now: LocalDateTime,
    ): DetectionResult? {
        val candidateUrls = extractBrowserUrlCandidates(window)
        if (candidateUrls.isEmpty()) return null

        for (url in candidateUrls) {
            val matchedTarget = urlMatcher.matchUrl(url, blockFbWatch = config.blockFbWatchUrls)
            if (matchedTarget != null && policyEvaluator.isTargetBlocked(matchedTarget, config, now)) {
                return DetectionResult(
                    target = matchedTarget,
                    mechanism = BlockMechanism.ACCESSIBILITY_BROWSER,
                    action = BlockAction.NAVIGATE_BACK,
                    reason = "browser_url:$matchedTarget",
                )
            }
        }

        // Fallback when browser url_bar strips path and displays only domain (e.g. youtube.com).
        for (url in candidateUrls) {
            val hostTarget = urlMatcher.fallbackContentTargetForHost(url) ?: continue
            if (!policyEvaluator.isTargetBlocked(hostTarget, config, now)) continue

            if (hasViewerPage(window, hostTarget)) {
                return DetectionResult(
                    target = hostTarget,
                    mechanism = BlockMechanism.ACCESSIBILITY_BROWSER,
                    action = BlockAction.NAVIGATE_BACK,
                    reason = "browser_fallback:$hostTarget",
                )
            }
        }

        return null
    }

    private fun extractBrowserUrlCandidates(window: WindowSnapshot): List<String> {
        val urls = LinkedHashSet<String>()
        for (node in window.nodes) {
            if (!node.isVisibleToUser || node.isFocused) continue
            // Arbitrary EditTexts include comments, messages and page search boxes.
            val knownBar = node.idName in BROWSER_URL_BAR_IDS
            val labelledBar = node.className?.endsWith("EditText") == true &&
                node.contentDescription?.trim()?.lowercase() in BROWSER_URL_BAR_LABELS
            if (!knownBar && !labelledBar) continue
            val rawUrl = node.text?.takeIf { it.isNotBlank() } ?: node.contentDescription ?: continue
            urls.add(rawUrl.trim())
        }
        return urls.toList()
    }

    private fun hasViewerPage(window: WindowSnapshot, target: BlockTarget): Boolean {
        val titles = when (target) {
            BlockTarget.YOUTUBE_SHORTS -> YOUTUBE_VIEWER_TITLES
            BlockTarget.FACEBOOK_REELS -> FACEBOOK_VIEWER_TITLES
            BlockTarget.TIKTOK -> return false // matched directly by domain
        }
        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue
            if (node.isSelected && node.hasLabel(titles)) return true
            // A link inside the feed or comments must not be mistaken for the page itself.
            if (node.className?.endsWith("WebView") == true || node.idName in PAGE_TITLE_IDS) {
                if (node.hasLabel(titles)) return true
                if (node.text?.let { urlMatcher.matchUrl(it) } == target ||
                    node.contentDescription?.let { urlMatcher.matchUrl(it) } == target
                ) return true
            }
        }
        return false
    }

    private fun UiNodeSnapshot.hasLabel(labels: Set<String>): Boolean =
        text?.trim()?.lowercase() in labels || contentDescription?.trim()?.lowercase() in labels

    private fun UiNodeSnapshot.hasTabLabel(label: String): Boolean =
        text?.trim()?.equals(label, ignoreCase = true) == true ||
            contentDescription?.substringBefore(',')?.trim()?.equals(label, ignoreCase = true) == true


    private companion object {
        val YOUTUBE_FULLSCREEN_PLAYER_IDS: Set<String> = setOf(
            "reel_watch_player",
            "reel_player_page_container",
            "reel_video_player",
            "shorts_player_view",
            "reel_player_overlay_container",
        )

        val FACEBOOK_REELS_ACTIVITY_HINTS: Set<String> = setOf(
            "fbshorts",
            "reelsviewer",
            "reelsactivity",
            "reels_viewer",
            "shortsviewer",
        )

        val FACEBOOK_LEGACY_REELS_IDS: Set<String> = setOf(
            "reels_viewer",
            "reels_player",
            "fb_shorts_viewer",
        )

        val CREATION_LABELS = setOf("create reel", "create a reel", "tạo thước phim")
        val PLAYER_LABELS = setOf("original audio", "âm thanh gốc", "remix", "phối lại")
        val YOUTUBE_VIEWER_TITLES = setOf("shorts", "shorts - youtube", "youtube shorts")
        val FACEBOOK_VIEWER_TITLES = setOf(
            "reels", "thước phim", "reels | facebook", "thước phim | facebook",
            "reels - facebook", "thước phim - facebook",
        )
        val PAGE_TITLE_IDS = setOf("page_title", "toolbar_title", "custom_tabs_toolbar_title")
        val BROWSER_URL_BAR_LABELS = setOf(
            "address bar", "thanh địa chỉ", "search or type web address", "tìm kiếm hoặc nhập địa chỉ web",
        )

        val BROWSER_URL_BAR_IDS: Set<String> = setOf(
            "url_bar",
            "mozac_browser_toolbar_url_view",
            "location_bar_edit_text",
            "url_field",
            "omnibox_text",
            "addressbaredit",
            "address_bar",
            "urlbar",
            "omnibartextinput",
            "mozac_browser_toolbar_edit_url_view",
            "custom_tabs_toolbar_url",
        )
    }
}
