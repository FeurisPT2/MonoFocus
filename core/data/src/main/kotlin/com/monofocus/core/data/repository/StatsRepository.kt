package com.monofocus.core.data.repository

import com.monofocus.core.data.db.BlockEventDao
import com.monofocus.core.data.db.BlockEventEntity
import com.monofocus.core.data.db.toDomain
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.StatsSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class StatsRepository(
    private val blockEventDao: BlockEventDao,
    private val defaultCooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val recordMutex = Mutex()

    suspend fun recordBlockEvent(
        target: BlockTarget,
        mechanism: BlockMechanism,
        packageName: String,
        timestampMillis: Long = clockMillis(),
        cooldownMillis: Long = defaultCooldownMillis,
    ): Boolean = recordMutex.withLock {
        val lastTimestamp = blockEventDao.latestTimestampForTarget(target.name)
        if (lastTimestamp != null &&
            timestampMillis >= lastTimestamp &&
            (timestampMillis - lastTimestamp) < cooldownMillis
        ) {
            return@withLock false
        }

        blockEventDao.insert(
            BlockEventEntity(
                timestampMillis = timestampMillis,
                target = target.name,
                mechanism = mechanism.name,
                packageName = packageName,
            ),
        )
        true
    }

    fun observeRecentEvents(limit: Int = 50): Flow<List<BlockEvent>> =
        blockEventDao.observeRecentEvents(limit).map { rows ->
            rows.mapNotNull { it.toDomain() }
        }

    fun observeSummary(
        zoneId: ZoneId = ZoneId.systemDefault(),
        referenceDate: LocalDate = LocalDate.now(zoneId),
    ): Flow<StatsSummary> {
        val startDate = referenceDate.minusDays(6L)
        val sinceSevenDaysMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val todayIso = referenceDate.toString()

        return combine(
            blockEventDao.observeEventsSince(sinceSevenDaysMillis),
            blockEventDao.observeTotalCount(),
            blockEventDao.observeTargetCountsSince(sinceSevenDaysMillis),
            blockEventDao.observeMechanismCountsSince(sinceSevenDaysMillis),
        ) { eventRows, totalCount, targetRows, mechanismRows ->
            val domainEvents = eventRows.mapNotNull { it.toDomain() }
            val dailyCounts = StatsAggregator.buildDailyCounts(
                events = domainEvents,
                endDate = referenceDate,
                days = 7,
                zoneId = zoneId,
            )
            val todayCount = dailyCounts.firstOrNull { it.dateIso == todayIso }?.count ?: 0
            val last7DaysCount = dailyCounts.sumOf { it.count }

            val countsByTarget = buildMap {
                for (row in targetRows) {
                    runCatching { BlockTarget.valueOf(row.target) }.getOrNull()?.let { target ->
                        put(target, row.count)
                    }
                }
            }
            val countsByMechanism = buildMap {
                for (row in mechanismRows) {
                    runCatching { BlockMechanism.valueOf(row.mechanism) }.getOrNull()?.let { mech ->
                        put(mech, row.count)
                    }
                }
            }

            StatsSummary(
                todayCount = todayCount,
                last7DaysCount = last7DaysCount,
                totalCount = totalCount,
                estimatedSavedMinutes = StatsAggregator.estimateSavedMinutes(last7DaysCount),
                dailyCounts = dailyCounts,
                countsByTarget = countsByTarget,
                countsByMechanism = countsByMechanism,
            )
        }
    }

    suspend fun pruneOlderThanDays(days: Int = DEFAULT_RETENTION_DAYS): Int {
        require(days > 0) { "days must be positive" }
        val cutoffMillis = clockMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        return blockEventDao.deleteOlderThan(cutoffMillis)
    }

    suspend fun clearAll() {
        blockEventDao.clearAll()
    }

    companion object {
        const val DEFAULT_COOLDOWN_MILLIS: Long = 15_000L
        const val DEFAULT_RETENTION_DAYS: Int = 90
    }
}
