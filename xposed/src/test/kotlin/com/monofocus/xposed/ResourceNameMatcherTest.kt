package com.monofocus.xposed

import com.monofocus.core.model.BlockTarget
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceNameMatcherTest {

    @Test
    fun matchesYouTubeShortsIdsAndIgnoresUnrelatedViews() {
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "pivot_bar_shorts"))
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "REEL_WATCH_PLAYER"))
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "reel_player_overlay_container"))
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "shorts_shelf_item"))

        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "watch_player"))
        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "home_feed_recycler"))
        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, null))
        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.YOUTUBE_SHORTS, "   "))
    }

    @Test
    fun matchesFacebookReelsIdsAndIgnoresUnrelatedViews() {
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.FACEBOOK_REELS, "reels_tab"))
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.FACEBOOK_REELS, "fb_shorts_viewer"))
        assertTrue(ResourceNameMatcher.shouldHideResource(BlockTarget.FACEBOOK_REELS, "custom_reels_player_root"))

        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.FACEBOOK_REELS, "news_feed_story"))
        assertFalse(ResourceNameMatcher.shouldHideResource(BlockTarget.TIKTOK, "reels_tab"))
    }
}
