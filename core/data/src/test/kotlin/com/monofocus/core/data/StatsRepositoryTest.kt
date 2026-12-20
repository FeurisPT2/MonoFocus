package com.monofocus.core.data

import com.monofocus.core.data.db.BlockEventDao
import com.monofocus.core.data.db.BlockEventEntity
import com.monofocus.core.data.db.MechanismCountRow
import com.monofocus.core.data.db.TargetCountRow
import com.monofocus.core.data.repository.StatsRepository
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsRepositoryTest {

    @Test
    fun appliesPerTargetCooldownAndAllowsAfterExpiry() = runTest {
        val fakeDao = FakeBlockEventDao()
        val repo = StatsRepository(fakeDao, defaultCooldownMillis = 15_000L)

        // First YT Shorts event accepted
        assertTrue(
            repo.recordBlockEvent(
                BlockTarget.YOUTUBE_SHORTS,
                BlockMechanism.ACCESSIBILITY_APP,
                "com.google.android.youtube",
                timestampMillis = 10_000L,
            ),
        )
        // Duplicate within 15s rejected
        assertFalse(
            repo.recordBlockEvent(
                BlockTarget.YOUTUBE_SHORTS,
                BlockMechanism.ACCESSIBILITY_APP,
                "com.google.android.youtube",
                timestampMillis = 24_999L,
            ),
        )
        // Different target within 15s accepted
        assertTrue(
            repo.recordBlockEvent(
                BlockTarget.TIKTOK,
                BlockMechanism.DNS_VPN,
                "com.ss.android.ugc.trill",
                timestampMillis = 12_000L,
            ),
        )
        // Same target right at cooldown expiry accepted
        assertTrue(
            repo.recordBlockEvent(
                BlockTarget.YOUTUBE_SHORTS,
                BlockMechanism.ACCESSIBILITY_APP,
                "com.google.android.youtube",
                timestampMillis = 25_000L,
            ),
        )

        assertEquals(3, fakeDao.size())
    }

    @Test
    fun concurrentDuplicateCallsOnlyRecordOnce() = runTest {
        val fakeDao = FakeBlockEventDao()
        val repo = StatsRepository(fakeDao, defaultCooldownMillis = 20_000L)

        val results = (1..8).map {
            async {
                repo.recordBlockEvent(
                    target = BlockTarget.FACEBOOK_REELS,
                    mechanism = BlockMechanism.ACCESSIBILITY_APP,
                    packageName = "com.facebook.katana",
                    timestampMillis = 100_000L,
                )
            }
        }.awaitAll()

        assertEquals(1, results.count { it })
        assertEquals(1, fakeDao.size())
    }

    @Test
    fun observesAggregatedSummary() = runTest {
        val zone = ZoneOffset.UTC
        val refDate = LocalDate.of(2026, 12, 20)
        val fakeDao = FakeBlockEventDao()
        val repo = StatsRepository(fakeDao, defaultCooldownMillis = 1_000L)

        val todayMs = refDate.atTime(9, 0).toInstant(zone).toEpochMilli()
        val threeDaysAgoMs = refDate.minusDays(3).atTime(14, 0).toInstant(zone).toEpochMilli()

        repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "com.ss.android.ugc.trill", todayMs)
        repo.recordBlockEvent(BlockTarget.YOUTUBE_SHORTS, BlockMechanism.ACCESSIBILITY_APP, "com.google.android.youtube", threeDaysAgoMs)

        val summary = repo.observeSummary(zoneId = zone, referenceDate = refDate).first()
        assertEquals(1, summary.todayCount)
        assertEquals(2, summary.last7DaysCount)
        assertEquals(2, summary.totalCount)
        assertEquals(10, summary.estimatedSavedMinutes)
        assertEquals(7, summary.dailyCounts.size)
        assertEquals(1, summary.countsByTarget[BlockTarget.TIKTOK])
        assertEquals(1, summary.countsByMechanism[BlockMechanism.ACCESSIBILITY_APP])
    }

    private class FakeBlockEventDao : BlockEventDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<BlockEventEntity>>(emptyList())

        fun size(): Int = items.value.size

        override suspend fun insert(event: BlockEventEntity): Long {
            val id = nextId++
            items.value = items.value + event.copy(id = id)
            return id
        }

        override suspend fun latestTimestampForTarget(target: String): Long? =
            items.value.filter { it.target == target }.maxOfOrNull { it.timestampMillis }

        override fun observeCountSince(sinceMillis: Long): Flow<Int> =
            items.map { list -> list.count { it.timestampMillis >= sinceMillis } }

        override fun observeTotalCount(): Flow<Int> =
            items.map { it.size }

        override fun observeEventsSince(sinceMillis: Long): Flow<List<BlockEventEntity>> =
            items.map { list ->
                list.filter { it.timestampMillis >= sinceMillis }.sortedByDescending { it.timestampMillis }
            }

        override fun observeRecentEvents(limit: Int): Flow<List<BlockEventEntity>> =
            items.map { list -> list.sortedByDescending { it.timestampMillis }.take(limit) }

        override fun observeTargetCountsSince(sinceMillis: Long): Flow<List<TargetCountRow>> =
            items.map { list ->
                list.filter { it.timestampMillis >= sinceMillis }
                    .groupingBy { it.target }
                    .eachCount()
                    .map { (k, v) -> TargetCountRow(k, v) }
            }

        override fun observeMechanismCountsSince(sinceMillis: Long): Flow<List<MechanismCountRow>> =
            items.map { list ->
                list.filter { it.timestampMillis >= sinceMillis }
                    .groupingBy { it.mechanism }
                    .eachCount()
                    .map { (k, v) -> MechanismCountRow(k, v) }
            }

        override suspend fun deleteOlderThan(beforeMillis: Long): Int {
            val before = items.value.size
            items.value = items.value.filter { it.timestampMillis >= beforeMillis }
            return before - items.value.size
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }
}
