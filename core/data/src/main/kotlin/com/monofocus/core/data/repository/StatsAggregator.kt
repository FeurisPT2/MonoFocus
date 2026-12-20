package com.monofocus.core.data.repository

import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.DailyBlockCount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object StatsAggregator {
    const val DEFAULT_MINUTES_SAVED_PER_BLOCK: Int = 5

    fun buildDailyCounts(
        events: List<BlockEvent>,
        endDate: LocalDate,
        days: Int = 7,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<DailyBlockCount> {
        require(days > 0) { "days must be positive" }
        val startDate = endDate.minusDays((days - 1).toLong())
        val countsByDate = HashMap<LocalDate, Int>()

        for (event in events) {
            val eventDate = Instant.ofEpochMilli(event.timestampMillis).atZone(zoneId).toLocalDate()
            if (!eventDate.isBefore(startDate) && !eventDate.isAfter(endDate)) {
                countsByDate[eventDate] = (countsByDate[eventDate] ?: 0) + 1
            }
        }

        return (0 until days).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            DailyBlockCount(
                dateIso = date.toString(),
                count = countsByDate[date] ?: 0,
            )
        }
    }

    fun estimateSavedMinutes(
        blockCount: Int,
        minutesPerBlock: Int = DEFAULT_MINUTES_SAVED_PER_BLOCK,
    ): Int = blockCount.coerceAtLeast(0) * minutesPerBlock.coerceAtLeast(0)
}
