package com.monofocus.xposed

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacebookReelsMatcherTest {

    @Test
    fun matchesModernFacebookV5xxReelsFragmentsAndTabArgs() {
        assertTrue(FacebookReelsMatcher.isReelsFragmentClass("com.facebook.video.videohome.fragment.VideoHomeRootFragment"))
        assertTrue(FacebookReelsMatcher.isReelsFragmentClass("com.facebook.video.watch.WatchFeedOrWarionFragment"))
        assertTrue(FacebookReelsMatcher.isReelsFragmentClass("com.facebook.fbshorts.viewer.FbShortsViewerFragment"))
        assertFalse(FacebookReelsMatcher.isReelsFragmentClass("com.facebook.katana.fragment.FbChromeFragment"))

        assertTrue(
            FacebookReelsMatcher.isReelsFragmentArgs(
                extraLaunchUri = "fb://watch",
                hostedTabId = null,
            ),
        )
        assertTrue(
            FacebookReelsMatcher.isReelsFragmentArgs(
                extraLaunchUri = null,
                hostedTabId = FacebookReelsMatcher.WATCH_REELS_HOSTED_TAB_ID,
            ),
        )
        assertFalse(
            FacebookReelsMatcher.isReelsFragmentArgs(
                extraLaunchUri = "fb://feed",
                hostedTabId = 4748854339L,
            ),
        )
    }

    @Test
    fun matchesTabBarReelsDescriptionsWithoutFalsePositives() {
        assertTrue(FacebookReelsMatcher.isReelsTabBarDescription("Reels, tab 2 of 6"))
        assertTrue(FacebookReelsMatcher.isReelsTabBarDescription("Video, tab 2 of 6, 3 new notifications"))
        assertTrue(FacebookReelsMatcher.isReelsTabBarDescription("Thước phim, tab 2 trong số 6"))
        assertTrue(FacebookReelsMatcher.isReelsTabBarDescription("Watch, tab 2 of 6"))
        assertFalse(FacebookReelsMatcher.isReelsTabBarDescription("Home, tab 1 of 6"))
        assertFalse(FacebookReelsMatcher.isReelsTabBarDescription("Notifications, tab 5 of 6"))
        assertFalse(FacebookReelsMatcher.isReelsTabBarDescription("Videos on your feed"))
    }

    @Test
    fun matchesInternalReelsDeepLinks() {
        assertTrue(FacebookReelsMatcher.isReelsInternalUri("fb://reels"))
        assertTrue(FacebookReelsMatcher.isReelsInternalUri("fb://reel/123456"))
        assertTrue(FacebookReelsMatcher.isReelsInternalUri("fb://watch"))
        assertTrue(FacebookReelsMatcher.isReelsInternalUri("https://www.facebook.com/share/r/abc123/"))
        assertFalse(FacebookReelsMatcher.isReelsInternalUri("fb://profile/10001"))
    }
}
