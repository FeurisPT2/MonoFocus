package com.monofocus.core.data.repository

import com.monofocus.core.data.db.BlockEventDao
import com.monofocus.core.data.db.BlockEventEntity
import com.monofocus.core.data.db.toDomain
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.StatsSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.io.Writer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class StatsRepository(
    private val blockEventDao: BlockEventDao,
    private val defaultCooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val currentZone: () -> ZoneId = ZoneId::systemDefault,
    private val cooldownProvider: (suspend () -> Long)? = null,
) {
    private val recordMutex = Mutex()

    suspend fun recordBlockEvent(
        target: BlockTarget,
        mechanism: BlockMechanism,
        packageName: String,
        timestampMillis: Long = clockMillis(),
        cooldownMillis: Long? = null,
    ): Boolean = recordMutex.withLock {
        // Asynchronous hooks can report a block after the local service has recorded it.
        val cooldown = try {
            cooldownMillis ?: cooldownProvider?.invoke() ?: defaultCooldownMillis
        } catch (_: IOException) {
            // A transient DataStore read failure must not interrupt blocking.
            defaultCooldownMillis
        }
        if (cooldown > 0) {
            val radius = cooldown - 1L
            val from = timestampMillis.coerceAtLeast(Long.MIN_VALUE + radius) - radius
            val through = timestampMillis.coerceAtMost(Long.MAX_VALUE - radius) + radius
            if (blockEventDao.hasEventInRange(target.name, from, through)) return@withLock false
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

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSummary(): Flow<StatsSummary> = flow {
        // Re-evaluate on collection, at midnight and on clock/time zone changes.
        // distinctUntilChanged keeps Room subscribed without repeating the queries.
        while (true) {
            val now = clockMillis()
            val zone = currentZone()
            val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            emit(date to zone)
            val tomorrow = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((tomorrow - now).coerceIn(1L, 30_000L))
        }
    }.distinctUntilChanged().flatMapLatest { (date, zone) -> observeSummary(zone, date) }

    fun observeSummary(
        zoneId: ZoneId = ZoneId.systemDefault(),
        referenceDate: LocalDate = LocalDate.now(zoneId),
    ): Flow<StatsSummary> {
        fun midnight(daysAgo: Long) =
            referenceDate.minusDays(daysAgo).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return combine(
            blockEventDao.observeWeeklyCounts(
                midnight(6), midnight(5), midnight(4), midnight(3),
                midnight(2), midnight(1), midnight(0), midnight(-1),
            ),
            blockEventDao.observeTotalCount(),
        ) { rows, totalCount -> StatsAggregator.buildSummary(rows, referenceDate, totalCount, zoneId) }
    }

    /** The IO caller owns the writer. Only controlled values appear in the exported CSV. */
    suspend fun exportCsv(writer: Writer): Int {
        val lastId = blockEventDao.latestId() ?: 0L
        writer.write("timestamp_utc,target,mechanism\r\n")
        var afterId = 0L
        var count = 0
        while (afterId < lastId) {
            val page = blockEventDao.exportPage(afterId, lastId, limit = 500)
            if (page.isEmpty()) break
            for (row in page) {
                val target = BlockTarget.entries.firstOrNull { it.name == row.target } ?: continue
                val mechanism = BlockMechanism.entries.firstOrNull { it.name == row.mechanism } ?: continue
                val timestamp = Instant.ofEpochMilli(row.timestampMillis)
                writer.write("$timestamp,${target.name},${mechanism.name}\r\n")
                count++
            }
            afterId = page.last().id
        }
        return count
    }

    suspend fun pruneOlderThanDays(days: Int = DEFAULT_RETENTION_DAYS): Int {
        require(days > 0) { "days must be positive" }
        val cutoffMillis = clockMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        return blockEventDao.deleteOlderThan(cutoffMillis)
    }

    suspend fun clearAll() {
        recordMutex.withLock { blockEventDao.clearAll() }
    }

    companion object {
        const val DEFAULT_COOLDOWN_MILLIS: Long = 15_000L
        const val DEFAULT_RETENTION_DAYS: Int = 90
    }
}
