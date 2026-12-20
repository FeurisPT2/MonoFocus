package com.monofocus.core.model

object TargetPackages {
    val TIKTOK_PACKAGES: Set<String> = setOf(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill.go",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.aweme",
    )

    val YOUTUBE_PACKAGES: Set<String> = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube",
    )

    val FACEBOOK_PACKAGES: Set<String> = setOf(
        "com.facebook.katana",
        "com.facebook.lite",
    )

    val BROWSER_PACKAGES: Set<String> = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.brave.browser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "com.sec.android.app.sbrowser",
        "com.coccoc.trinhduyet",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.kiwibrowser.browser",
        "com.vivaldi.browser",
        "com.duckduckgo.mobile.android",
    )

    fun targetForNativePackage(packageName: String): BlockTarget? = when (packageName) {
        in TIKTOK_PACKAGES -> BlockTarget.TIKTOK
        in YOUTUBE_PACKAGES -> BlockTarget.YOUTUBE_SHORTS
        in FACEBOOK_PACKAGES -> BlockTarget.FACEBOOK_REELS
        else -> null
    }

    fun allMonitoredPackages(): Set<String> =
        TIKTOK_PACKAGES + YOUTUBE_PACKAGES + FACEBOOK_PACKAGES + BROWSER_PACKAGES
}
