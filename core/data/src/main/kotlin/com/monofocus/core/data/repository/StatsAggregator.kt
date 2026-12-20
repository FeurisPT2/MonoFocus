package com.monofocus.core.data.repository

import com.monofocus.core.data.db.DailyStatsRow
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.DailyBlockCount
import com.monofocus.core.model.StatsSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object StatsAggregator {
    const val DEFAULT_MINUTES_SAVED_PER_BLOCK: Int = 5

    fun buildSummary(
        rows: List<DailyStatsRow>,
        endDate: LocalDate,
        totalCount: Int,
        zoneId: ZoneId,
    ): StatsSummary {
        val rowsByDay = rows.groupBy { it.dayIndex }
        val weekTargets = mutableMapOf<BlockTarget, Int>()
        val weekMechanisms = mutableMapOf<BlockMechanism, Int>()
        val dailyCounts = List(7) { index ->
            val targets = mutableMapOf<BlockTarget, Int>()
            val mechanisms = mutableMapOf<BlockMechanism, Int>()
            for (row in rowsByDay[index].orEmpty()) {
                val target = BlockTarget.entries.firstOrNull { it.name == row.target } ?: continue
                val mechanism = BlockMechanism.entries.firstOrNull { it.name == row.mechanism } ?: continue
                targets[target] = targets.getOrDefault(target, 0) + row.count
                mechanisms[mechanism] = mechanisms.getOrDefault(mechanism, 0) + row.count
                weekTargets[target] = weekTargets.getOrDefault(target, 0) + row.count
                weekMechanisms[mechanism] = weekMechanisms.getOrDefault(mechanism, 0) + row.count
            }
            DailyBlockCount(
                dateIso = endDate.minusDays(6L - index).toString(),
                count = targets.values.sum(),
                countsByTarget = targets,
                countsByMechanism = mechanisms,
            )
        }
        val weeklyCount = dailyCounts.sumOf { it.count }
        return StatsSummary(
            todayCount = dailyCounts.last().count,
            last7DaysCount = weeklyCount,
            totalCount = totalCount,
            estimatedSavedMinutes = estimateSavedMinutes(weeklyCount),
            dailyCounts = dailyCounts,
            countsByTarget = weekTargets,
            countsByMechanism = weekMechanisms,
            zoneId = zoneId,
        )
    }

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
