package com.monofocus.ui

import com.monofocus.core.model.Weekday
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
    fun validatesFrictionPhraseIgnoringCaseAndExtraWhitespace() {
        assertTrue(FrictionGuard.isPhraseValid("TOI MUON TAT"))
        assertTrue(FrictionGuard.isPhraseValid("  toi   muon tat  "))
        assertFalse(FrictionGuard.isPhraseValid("toi muon"))
        assertFalse(FrictionGuard.isPhraseValid(""))
    }
}
