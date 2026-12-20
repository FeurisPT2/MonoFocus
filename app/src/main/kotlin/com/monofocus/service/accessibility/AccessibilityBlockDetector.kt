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

            if (node.isSelected && isExactLabel(node, "shorts")) {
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

        var hasFullscreenVerticalPager = false
        val matchedSignals = HashSet<String>()

        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue

            val id = node.idName
            if (id != null && FACEBOOK_LEGACY_REELS_IDS.any { it in id }) {
                return DetectionResult(
                    target = BlockTarget.FACEBOOK_REELS,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    action = BlockAction.NAVIGATE_BACK,
                    reason = "fb_legacy_id:$id",
                )
            }

            val cls = node.className?.lowercase().orEmpty()
            if (PAGER_CLASS_HINTS.any { it in cls }) {
                val heightOk = window.screenHeight <= 0 ||
                    node.boundsHeight >= (window.screenHeight * 0.65f)
                if (heightOk) {
                    hasFullscreenVerticalPager = true
                }
            }

            val textLower = node.text?.trim()?.lowercase().orEmpty()
            val descLower = node.contentDescription?.trim()?.lowercase().orEmpty()
            collectFacebookReelsSignals(textLower, descLower, node.isSelected, matchedSignals)
        }

        if (hasFullscreenVerticalPager && matchedSignals.size >= 2) {
            return DetectionResult(
                target = BlockTarget.FACEBOOK_REELS,
                mechanism = BlockMechanism.ACCESSIBILITY_APP,
                action = BlockAction.NAVIGATE_BACK,
                reason = "fb_litho_signals:${matchedSignals.sorted().joinToString(",")}",
            )
        }

        return null
    }

    private fun collectFacebookReelsSignals(
        textLower: String,
        descLower: String,
        isSelected: Boolean,
        out: MutableSet<String>,
    ) {
        val isReelsLabel = textLower == "reels" || descLower == "reels" ||
            textLower == "thước phim" || descLower == "thước phim"
        if (isReelsLabel && (isSelected || out.contains("reels_label_seen"))) {
            out.add("reels_tab_active")
        } else if (isReelsLabel) {
            out.add("reels_label_seen")
        }

        if (containsAny(textLower, descLower, "create reel", "tạo thước phim")) {
            out.add("create_reel")
        }
        if (containsAny(textLower, descLower, "original audio", "âm thanh gốc")) {
            out.add("original_audio")
        }
        if (containsAny(textLower, descLower, "remix", "phối lại")) {
            out.add("remix")
        }
        if (containsAny(textLower, descLower, "add a comment", "thêm bình luận")) {
            out.add("comment_prompt")
        }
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

            val fallbackMatched = when (hostTarget) {
                BlockTarget.YOUTUBE_SHORTS -> hasYouTubeShortsWebFallback(window)
                BlockTarget.FACEBOOK_REELS -> hasFacebookReelsWebFallback(window)
                BlockTarget.TIKTOK -> true
            }
            if (fallbackMatched) {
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
            if (!node.isVisibleToUser) continue
            val id = node.idName
            val rawText = node.text?.trim().orEmpty()
            if (rawText.isEmpty()) continue

            val isKnownUrlBar = id != null && id in BROWSER_URL_BAR_IDS
            val isEditableHost = node.className?.endsWith("EditText") == true &&
                !rawText.any { it.isWhitespace() } &&
                "." in rawText
            if (isKnownUrlBar || isEditableHost) {
                urls.add(rawText)
            }
        }
        return urls.toList()
    }

    private fun hasYouTubeShortsWebFallback(window: WindowSnapshot): Boolean {
        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue
            val textLower = node.text?.lowercase().orEmpty()
            val descLower = node.contentDescription?.lowercase().orEmpty()
            if ("/shorts/" in textLower || "/shorts/" in descLower) return true
            if (node.isSelected && isExactLabel(node, "shorts")) return true
        }
        return false
    }

    private fun hasFacebookReelsWebFallback(window: WindowSnapshot): Boolean {
        var hasReelsLabel = false
        var hasSecondaryReelCue = false
        for (node in window.nodes) {
            if (!node.isVisibleToUser) continue
            val textLower = node.text?.trim()?.lowercase().orEmpty()
            val descLower = node.contentDescription?.trim()?.lowercase().orEmpty()
            if (containsAny(textLower, descLower, "/reel/", "/reels/", "/share/r/")) {
                return true
            }
            if (textLower == "reels" || descLower == "reels" ||
                textLower == "thước phim" || descLower == "thước phim"
            ) {
                hasReelsLabel = true
            }
            if (containsAny(
                    textLower,
                    descLower,
                    "create reel",
                    "tạo thước phim",
                    "original audio",
                    "âm thanh gốc",
                )
            ) {
                hasSecondaryReelCue = true
            }
        }
        return hasReelsLabel && hasSecondaryReelCue
    }

    private fun isExactLabel(node: UiNodeSnapshot, expectedLower: String): Boolean {
        val t = node.text?.trim()?.lowercase()
        val d = node.contentDescription?.trim()?.lowercase()
        return t == expectedLower || d == expectedLower
    }

    private fun containsAny(textLower: String, descLower: String, vararg phrases: String): Boolean =
        phrases.any { phrase -> phrase in textLower || phrase in descLower }

    private companion object {
        val YOUTUBE_FULLSCREEN_PLAYER_IDS: Set<String> = setOf(
            "reel_watch_player",
            "reel_player_page_container",
            "reel_video_player",
            "shorts_player_view",
            "reel_player_overlay_container",
            "reel_dyn_remix",
            "reel_dyn_like",
            "reel_dyn_comment",
        )

        val FACEBOOK_REELS_ACTIVITY_HINTS: Set<String> = setOf(
            "fbshorts",
            "reelsviewer",
            "reels_viewer",
            "shortsviewer",
        )

        val FACEBOOK_LEGACY_REELS_IDS: Set<String> = setOf(
            "reels_viewer",
            "fb_shorts",
            "reels_player",
            "fb_shorts_viewer",
        )

        val PAGER_CLASS_HINTS: Set<String> = setOf(
            "viewpager2",
            "viewpager",
            "recyclerview",
        )

        val BROWSER_URL_BAR_IDS: Set<String> = setOf(
            "url_bar",
            "mozac_browser_toolbar_url_view",
            "location_bar_edit_text",
            "url_field",
            "search_box_text",
            "omnibox_text",
            "addressbaredit",
        )
    }
}
