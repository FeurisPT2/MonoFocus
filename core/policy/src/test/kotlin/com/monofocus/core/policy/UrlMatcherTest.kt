package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlMatcherTest {
    private val matcher = UrlMatcher()

    @Test
    fun matchesYouTubeShortsVariantsAndIgnoresNormalVideos() {
        assertEquals(BlockTarget.YOUTUBE_SHORTS, matcher.matchUrl("https://www.youtube.com/shorts/abc123"))
        assertEquals(BlockTarget.YOUTUBE_SHORTS, matcher.matchUrl("https://m.youtube.com/shorts?feature=share"))
        assertEquals(BlockTarget.YOUTUBE_SHORTS, matcher.matchUrl("youtube.com/shorts"))
        assertEquals(BlockTarget.YOUTUBE_SHORTS, matcher.matchUrl("HTTPS://YOUTUBE-NOCOOKIE.COM/SHORTS/xyz"))

        assertNull(matcher.matchUrl("https://www.youtube.com/watch?v=abc123"))
        assertNull(matcher.matchUrl("https://www.youtube.com/shortcuts"))
        assertNull(matcher.matchUrl("https://www.youtube.com/"))
        assertNull(matcher.matchUrl("youtube shorts funny"))
    }

    @Test
    fun matchesFacebookReelsAndRespectsFbWatchToggle() {
        assertEquals(BlockTarget.FACEBOOK_REELS, matcher.matchUrl("https://www.facebook.com/reel/123456"))
        assertEquals(BlockTarget.FACEBOOK_REELS, matcher.matchUrl("https://m.facebook.com/reels/"))
        assertEquals(BlockTarget.FACEBOOK_REELS, matcher.matchUrl("facebook.com/share/r/abcdef"))
        assertEquals(BlockTarget.FACEBOOK_REELS, matcher.matchUrl("https://web.facebook.com/reel"))

        assertNull(matcher.matchUrl("https://www.facebook.com/watch/?v=1234"))
        assertNull(matcher.matchUrl("https://fb.watch/abc123/"))
        assertEquals(
            BlockTarget.FACEBOOK_REELS,
            matcher.matchUrl("https://fb.watch/abc123/", blockFbWatch = true),
        )
        assertEquals(
            BlockTarget.FACEBOOK_REELS,
            matcher.matchUrl("www.fb.watch/xyz", blockFbWatch = true),
        )
    }

    @Test
    fun matchesTikTokAndDouyinUrls() {
        assertEquals(BlockTarget.TIKTOK, matcher.matchUrl("https://vt.tiktok.com/ZSN123/"))
        assertEquals(BlockTarget.TIKTOK, matcher.matchUrl("vm.tiktok.com/ZM123/"))
        assertEquals(BlockTarget.TIKTOK, matcher.matchUrl("https://v.douyin.com/iABC/"))
        assertNull(matcher.matchUrl("https://example.com/tiktok.com"))
    }

    @Test
    fun fallbackContentTargetDetectsHostOnly() {
        assertEquals(BlockTarget.YOUTUBE_SHORTS, matcher.fallbackContentTargetForHost("m.youtube.com"))
        assertEquals(BlockTarget.FACEBOOK_REELS, matcher.fallbackContentTargetForHost("https://www.facebook.com"))
        assertNull(matcher.fallbackContentTargetForHost("https://fb.watch/abc"))
        assertNull(matcher.fallbackContentTargetForHost("not a url"))
    }
}
