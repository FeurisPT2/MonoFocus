package com.monofocus.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FocusConfigCodecTest {

    @Test
    fun roundTripsFullConfigWithSchedules() {
        val original = FocusConfig(
            masterEnabled = true,
            targetModes = mapOf(
                BlockTarget.YOUTUBE_SHORTS to BlockMode.SCHEDULED,
                BlockTarget.TIKTOK to BlockMode.ALWAYS,
                BlockTarget.FACEBOOK_REELS to BlockMode.DISABLED,
            ),
            blockFbWatchUrls = true,
            blockToastEnabled = false,
            strictModeEnabled = true,
            strictCooldownSeconds = 30,
            rootSuspendTikTok = false,
            rootUidFirewallTikTok = true,
            operationMode = OperationMode.ROOT,
            operationModeSelected = true,
            schedules = listOf(
                ScheduleRule(
                    id = 42L,
                    name = "Work hours",
                    startMinuteOfDay = 8 * 60,
                    endMinuteOfDay = 17 * 60 + 30,
                    days = setOf(Weekday.MONDAY, Weekday.TUESDAY, Weekday.FRIDAY),
                    targets = setOf(BlockTarget.YOUTUBE_SHORTS, BlockTarget.TIKTOK),
                    enabled = true,
                ),
            ),
        )

        val encoded = FocusConfigCodec.encode(original)
        val decoded = FocusConfigCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun ignoresUnknownJsonFields() {
        val raw = """
            {
                "masterEnabled": false,
                "futureField": "should-be-ignored"
            }
        """.trimIndent()

        val decoded = FocusConfigCodec.decode(raw)
        assertNotNull(decoded)
        assertEquals(false, decoded!!.masterEnabled)
        assertEquals(BlockMode.ALWAYS, decoded.targetModes[BlockTarget.TIKTOK])
        assertEquals(OperationMode.NON_ROOT, decoded.operationMode)
        assertEquals(false, decoded.operationModeSelected)
    }

    @Test
    fun returnsNullForBlankOrMalformedJson() {
        assertNull(FocusConfigCodec.decode(null))
        assertNull(FocusConfigCodec.decode(""))
        assertNull(FocusConfigCodec.decode("   "))
        assertNull(FocusConfigCodec.decode("{broken json"))
    }
}
