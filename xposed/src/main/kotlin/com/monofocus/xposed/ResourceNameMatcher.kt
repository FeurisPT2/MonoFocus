package com.monofocus.xposed

import com.monofocus.core.model.BlockTarget

/** Pure Kotlin matcher determining which Android resource entry names belong to Shorts/Reels UI. */
object ResourceNameMatcher {
    private val YOUTUBE_EXACT_IDS: Set<String> = setOf(
        "pivot_bar_shorts",
        "shorts_tab",
        "reel_watch_player",
        "reel_player_page_container",
        "reel_video_player",
        "shorts_player_view",
        "reel_shelf",
        "reel_multiple_items_shelf",
        "shorts_shelf",
    )

    private val YOUTUBE_PREFIXES: List<String> = listOf(
        "reel_player_",
        "shorts_player_",
        "reel_shelf_",
        "shorts_shelf_",
    )

    private val FACEBOOK_EXACT_IDS: Set<String> = setOf(
        "reels_tab",
        "fb_shorts",
        "reels_viewer",
        "reels_player",
        "fb_shorts_viewer",
        "reels_tray",
    )

    private val FACEBOOK_SUBSTRINGS: List<String> = listOf(
        "fb_shorts_",
        "reels_viewer",
        "reels_player",
    )

    fun shouldHideResource(target: BlockTarget, entryName: String?): Boolean {
        val normalized = entryName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return when (target) {
            BlockTarget.YOUTUBE_SHORTS ->
                normalized in YOUTUBE_EXACT_IDS || YOUTUBE_PREFIXES.any { normalized.startsWith(it) }

            BlockTarget.FACEBOOK_REELS ->
                normalized in FACEBOOK_EXACT_IDS || FACEBOOK_SUBSTRINGS.any { it in normalized }

            BlockTarget.TIKTOK -> false
        }
    }
}
