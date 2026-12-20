package com.monofocus.core.policy

import com.monofocus.core.model.BlockTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMatcherTest {
    private val matcher = DomainMatcher()

    @Test
    fun matchesTikTokAndDouyinExactAndSubdomains() {
        assertTrue(matcher.isTikTokDomain("tiktok.com"))
        assertTrue(matcher.isTikTokDomain("WWW.TIKTOK.COM."))
        assertTrue(matcher.isTikTokDomain("  vt.tiktok.com  "))
        assertTrue(matcher.isTikTokDomain("api16-normal-c-useast1a.tiktokv.com"))
        assertTrue(matcher.isTikTokDomain("p16-sign-va.tiktokcdn.com"))
        assertTrue(matcher.isTikTokDomain("lf16-tiktok-web.ttwstatic.com"))
        assertTrue(matcher.isTikTokDomain("mon.byteoversea.com"))
        assertTrue(matcher.isTikTokDomain("v.douyin.com"))
        assertEquals(BlockTarget.TIKTOK, matcher.matchTarget("musical.ly"))
    }

    @Test
    fun rejectsLookalikesAndUnrelatedDomains() {
        assertFalse(matcher.isTikTokDomain("notatiktok.com"))
        assertFalse(matcher.isTikTokDomain("tiktok.com.evil.org"))
        assertFalse(matcher.isTikTokDomain("youtube.com"))
        assertFalse(matcher.isTikTokDomain("   "))
        assertNull(matcher.matchTarget("example.com"))
    }

    @Test
    fun supportsExtraCustomDomains() {
        val custom = DomainMatcher(extraTikTokDomains = setOf("CustomTikTok.Local."))
        assertTrue(custom.isTikTokDomain("sub.customtiktok.local"))
        assertFalse(custom.isTikTokDomain("notcustomtiktok.local"))
    }
}
