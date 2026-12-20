package com.monofocus.core.data

import com.monofocus.core.data.repository.StatsAggregator
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.DailyBlockCount
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsAggregatorTest {

    @Test
    fun buildsSevenConsecutiveDailyBucketsFillingZeros() {
        val zone = ZoneOffset.UTC
        val endDate = LocalDate.of(2026, 12, 20)

        fun eventOn(date: LocalDate, hour: Int = 10) = BlockEvent(
            timestampMillis = date.atTime(hour, 0).toInstant(zone).toEpochMilli(),
            target = BlockTarget.YOUTUBE_SHORTS,
            mechanism = BlockMechanism.ACCESSIBILITY_APP,
            packageName = "com.google.android.youtube",
        )

        val events = listOf(
            eventOn(LocalDate.of(2026, 12, 13)), // outside 7-day window (ignored)
            eventOn(LocalDate.of(2026, 12, 14), 8),
            eventOn(LocalDate.of(2026, 12, 14), 19),
            eventOn(LocalDate.of(2026, 12, 18), 12),
            eventOn(LocalDate.of(2026, 12, 20), 9),
            eventOn(LocalDate.of(2026, 12, 20), 15),
            eventOn(LocalDate.of(2026, 12, 20), 21),
        )

        val result = StatsAggregator.buildDailyCounts(events, endDate = endDate, days = 7, zoneId = zone)

        assertEquals(
            listOf(
                DailyBlockCount("2026-12-14", 2),
                DailyBlockCount("2026-12-15", 0),
                DailyBlockCount("2026-12-16", 0),
                DailyBlockCount("2026-12-17", 0),
                DailyBlockCount("2026-12-18", 1),
                DailyBlockCount("2026-12-19", 0),
                DailyBlockCount("2026-12-20", 3),
            ),
            result,
        )
    }

    @Test
    fun estimatesSavedMinutesNonNegatively() {
        assertEquals(0, StatsAggregator.estimateSavedMinutes(0))
        assertEquals(0, StatsAggregator.estimateSavedMinutes(-3))
        assertEquals(35, StatsAggregator.estimateSavedMinutes(7, minutesPerBlock = 5))
    }
}
