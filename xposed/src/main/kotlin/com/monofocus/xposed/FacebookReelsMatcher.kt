package com.monofocus.xposed

/**
 * Pure Kotlin heuristics for identifying Facebook Reels / Watch-Reels UI across
 * both legacy Facebook activities and modern v5xx Fragment/Litho architecture
 * (where Android R.id resource names are stripped to "(name removed)").
 */
object FacebookReelsMatcher {
    const val WATCH_REELS_HOSTED_TAB_ID: Long = 2392950137L

    private val REELS_ACTIVITY_HINTS: Set<String> = setOf(
        "fbshorts",
        "reelsviewer",
        "reelsactivity",
        "shortsviewer",
    )

    private val REELS_FRAGMENT_HINTS: Set<String> = setOf(
        "videohomerootfragment",
        "watchfeedorwarionfragment",
        "fbshorts",
        "reelsviewer",
        "reelsfeed",
        "reelsfragment",
        "shortstabfragment",
        "shortsviewer",
    )

    private val REELS_INTERNAL_URI_PREFIXES: List<String> = listOf(
        "fb://reel",
        "fb://reels",
        "fb://shorts",
        "fb://fbshorts",
        "fb://watch",
    )

    private val EXACT_REELS_LABELS: Set<String> = setOf(
        "reels",
        "thước phim",
    )

    private val TAB_BAR_REELS_PREFIXES: List<String> = listOf(
        "reels",
        "thước phim",
        "video",
        "watch",
    )

    fun isReelsActivityClass(className: String?): Boolean {
        val lower = className?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return REELS_ACTIVITY_HINTS.any { it in lower }
    }

    fun isReelsFragmentClass(className: String?): Boolean {
        val lower = className?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return REELS_FRAGMENT_HINTS.any { it in lower }
    }

    fun isReelsInternalUri(uri: String?): Boolean {
        val lower = uri?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return REELS_INTERNAL_URI_PREFIXES.any { lower.startsWith(it) } ||
            "/reel/" in lower ||
            "/reels/" in lower ||
            "/share/r/" in lower
    }

    fun isReelsFragmentArgs(
        extraLaunchUri: String?,
        hostedTabId: Long?,
    ): Boolean {
        if (hostedTabId == WATCH_REELS_HOSTED_TAB_ID) return true
        return isReelsInternalUri(extraLaunchUri)
    }

    /**
     * Matches tab buttons inside Facebook's TabBarContainerLayout where contentDescription
     * is formatted like "Reels, tab 2 of 6", "Video, tab 2 of 6, 3 new", or "Thước phim, tab 2...".
     */
    fun isReelsTabBarDescription(description: CharSequence?): Boolean {
        val lower = description?.toString()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return TAB_BAR_REELS_PREFIXES.any { prefix ->
            lower == prefix ||
                lower.startsWith("$prefix,") ||
                lower.startsWith("$prefix ") ||
                lower.startsWith("$prefix\u00a0")
        }
    }

    fun isExactReelsLabel(description: CharSequence?): Boolean {
        val lower = description?.toString()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        return lower in EXACT_REELS_LABELS
    }
}
