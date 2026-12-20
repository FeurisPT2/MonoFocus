package com.monofocus.ui

import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.ScheduleRule
import com.monofocus.core.model.Weekday
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiFormattersTest {

    @Test
    fun formatsMinutesAndDurations() {
        assertEquals("00:00", UiFormatters.formatMinuteOfDay(0))
        assertEquals("08:05", UiFormatters.formatMinuteOfDay(8 * 60 + 5))
        assertEquals("23:59", UiFormatters.formatMinuteOfDay(1439))

        assertEquals("0p", UiFormatters.formatSavedDuration(0))
        assertEquals("45p", UiFormatters.formatSavedDuration(45))
        assertEquals("2g", UiFormatters.formatSavedDuration(120))
        assertEquals("2g 15p", UiFormatters.formatSavedDuration(135))
    }

    @Test
    fun formatsDaysSummaryAndShortDates() {
        assertEquals("Chưa chọn ngày", UiFormatters.formatDaysSummary(emptySet()))
        assertEquals("Mỗi ngày", UiFormatters.formatDaysSummary(Weekday.ALL))
        assertEquals(
            "T2 – T6",
            UiFormatters.formatDaysSummary(
                setOf(Weekday.MONDAY, Weekday.TUESDAY, Weekday.WEDNESDAY, Weekday.THURSDAY, Weekday.FRIDAY),
            ),
        )
        assertEquals("T2, CN", UiFormatters.formatDaysSummary(setOf(Weekday.SUNDAY, Weekday.MONDAY)))
        assertEquals("20/12", UiFormatters.formatShortDateLabel("2026-12-20"))
    }

    @Test
    fun calculatesRuleDurationMinutesIncludingOvernight() {
        val workRule = ScheduleRule(
            name = "Work",
            startMinuteOfDay = 8 * 60,
            endMinuteOfDay = 17 * 60 + 30,
            days = Weekday.ALL,
            targets = setOf(BlockTarget.YOUTUBE_SHORTS),
        )
        val nightRule = ScheduleRule(
            name = "Night",
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
            days = Weekday.ALL,
            targets = setOf(BlockTarget.TIKTOK),
        )
        val sameTimeRule = ScheduleRule(
            name = "Same",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 9 * 60,
            days = Weekday.ALL,
            targets = setOf(BlockTarget.FACEBOOK_REELS),
        )

        assertEquals(570, UiFormatters.ruleDurationMinutes(workRule))
        assertEquals(540, UiFormatters.ruleDurationMinutes(nightRule))
        assertEquals(0, UiFormatters.ruleDurationMinutes(sameTimeRule))
    }

    @Test
    fun formatsNextTransitionRelativeToNow() {
        val now = LocalDateTime.of(2026, 12, 18, 10, 0) // Friday
        val todayTransition = LocalDateTime.of(2026, 12, 18, 17, 30)
        val tomorrowTransition = LocalDateTime.of(2026, 12, 19, 7, 0)
        val nextMondayTransition = LocalDateTime.of(2026, 12, 21, 8, 0)

        assertEquals("Hôm nay 17:30", UiFormatters.formatNextTransition(todayTransition, now))
        assertEquals("Ngày mai 07:00", UiFormatters.formatNextTransition(tomorrowTransition, now))
        assertEquals("T2 08:00", UiFormatters.formatNextTransition(nextMondayTransition, now))
    }

    @Test
    fun formatsDailyAverageWithoutLocaleJitter() {
        assertEquals("0", UiFormatters.formatDailyAverage(0.0))
        assertEquals("0", UiFormatters.formatDailyAverage(-1.2))
        assertEquals("2", UiFormatters.formatDailyAverage(2.0))
        assertEquals("1.4", UiFormatters.formatDailyAverage(10.0 / 7.0))
        assertEquals("2", UiFormatters.formatDailyAverage(1.96))
    }

    @Test
    fun validatesFrictionPhraseIgnoringCaseAndExtraWhitespace() {
        assertTrue(FrictionGuard.isPhraseValid("TOI MUON TAT"))
        assertTrue(FrictionGuard.isPhraseValid("  toi   muon tat  "))
        assertFalse(FrictionGuard.isPhraseValid("toi muon"))
        assertFalse(FrictionGuard.isPhraseValid(""))
    }
}
