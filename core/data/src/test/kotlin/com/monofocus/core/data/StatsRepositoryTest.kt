package com.monofocus.core.data

import com.monofocus.core.data.db.BlockEventDao
import com.monofocus.core.data.db.BlockEventEntity
import com.monofocus.core.data.db.DailyStatsRow
import com.monofocus.core.data.db.StatsExportRow
import com.monofocus.core.data.repository.StatsRepository
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.StringWriter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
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
    fun cooldownHandlesDelayedReportsAndChangesWithoutRestarting() = runTest {
        var cooldown = 30_000L
        val repo = StatsRepository(FakeBlockEventDao(), cooldownProvider = { cooldown })
        suspend fun report(time: Long, explicitCooldown: Long? = null) = repo.recordBlockEvent(
            BlockTarget.TIKTOK, BlockMechanism.LSPOSED_HOOK, "app", time, explicitCooldown,
        )
        assertTrue(repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "dns", 100_000L))
        assertTrue(report(160_000L))
        assertFalse(report(98_000L))
        assertFalse(report(119_000L))
        cooldown = 10_000L
        assertTrue(report(119_000L))
        assertTrue(report(119_001L, explicitCooldown = 0L))
    }

    @Test
    fun fallsBackToDefaultCooldownOnSettingsReadFailure() = runTest {
        val repo = StatsRepository(FakeBlockEventDao(), cooldownProvider = { throw IOException() })
        assertTrue(repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "dns", 0L))
        assertFalse(repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "dns", 14_999L))
        assertTrue(repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "dns", 15_000L))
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
        assertEquals(mapOf(BlockTarget.TIKTOK to 1), summary.dailyCounts.last().countsByTarget)
        assertEquals(mapOf(BlockMechanism.ACCESSIBILITY_APP to 1), summary.dailyCounts[3].countsByMechanism)
    }

    @Test
    fun respectsLocalMidnightAndExcludesFutureDaysFromEveryBreakdown() = runTest {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 8) // Spring daylight-saving transition, 23 h day
        val repo = StatsRepository(FakeBlockEventDao(), defaultCooldownMillis = 0L)
        val first = date.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val today = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val tomorrow = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        for (ts in listOf(first - 1, first, today - 1, today, tomorrow - 1, tomorrow)) {
            repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "app", ts)
        }
        val summary = repo.observeSummary(zone, date).first()
        assertEquals(6, summary.totalCount)
        assertEquals(4, summary.last7DaysCount)
        assertEquals(2, summary.todayCount)
        assertEquals(listOf(1, 0, 0, 0, 0, 1, 2), summary.dailyCounts.map { it.count })
        assertEquals(mapOf(BlockTarget.TIKTOK to 4), summary.countsByTarget)
        assertEquals(mapOf(BlockMechanism.DNS_VPN to 4), summary.countsByMechanism)
    }

    @Test
    fun reopensWeekAtMidnightWithoutDatabaseWrites() = runTest {
        val now = Instant.parse("2026-12-31T23:59:59Z").toEpochMilli()
        val repo = StatsRepository(
            FakeBlockEventDao(),
            clockMillis = { now + testScheduler.currentTime },
            currentZone = { ZoneOffset.UTC },
        )
        repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "app")
        val summaries = repo.observeSummary().take(2).toList()
        assertEquals(listOf(1, 0), summaries.map { it.todayCount })
        assertEquals("2027-01-01", summaries.last().dailyCounts.last().dateIso)
        assertEquals(1, summaries.last().dailyCounts[5].count)
    }

    @Test
    fun recomputesSameDateWhenOnlyTimeZoneChanges() = runTest {
        val now = Instant.parse("2026-12-20T09:00:00Z").toEpochMilli()
        val repo = StatsRepository(
            FakeBlockEventDao(),
            clockMillis = { now + testScheduler.currentTime },
            currentZone = { if (testScheduler.currentTime < 30_000L) ZoneOffset.UTC else ZoneOffset.ofHours(7) },
        )
        val event = Instant.parse("2026-12-19T20:00:00Z").toEpochMilli()
        repo.recordBlockEvent(BlockTarget.TIKTOK, BlockMechanism.DNS_VPN, "app", event)
        val summaries = repo.observeSummary().take(2).toList()
        assertEquals(listOf(0, 1), summaries.map { it.todayCount })
        assertEquals(listOf(1, 1), summaries.map { it.last7DaysCount })
        assertEquals(listOf(ZoneOffset.UTC, ZoneOffset.ofHours(7)), summaries.map { it.zoneId })
    }

    @Test
    fun csvExportsAllPagesOfValidEventsAndOmitsPrivateData() = runTest {
        val dao = FakeBlockEventDao()
        val repo = StatsRepository(dao)
        repeat(501) { index ->
            dao.insert(BlockEventEntity(0, index * 1_000L, "TIKTOK", "DNS_VPN", "secret.package"))
        }
        dao.insert(BlockEventEntity(0, 0, "TIKTOK", "=bad", "private"))
        dao.insert(BlockEventEntity(0, 0, "unknown", "DNS_VPN", "private"))
        val output = StringWriter()
        assertEquals(501, repo.exportCsv(output))
        val csv = output.toString()
        assertTrue(csv.startsWith("timestamp_utc,target,mechanism\r\n1970-01-01T00:00:00Z,TIKTOK,DNS_VPN\r\n"))
        assertTrue(csv.endsWith("1970-01-01T00:08:20Z,TIKTOK,DNS_VPN\r\n"))
        assertEquals(502, csv.count { it == '\n' })
        assertFalse(csv.contains("secret"))
        assertFalse(csv.contains("bad"))
        repo.clearAll()
        val afterClear = StringWriter()
        assertEquals(0, repo.exportCsv(afterClear))
        assertEquals("timestamp_utc,target,mechanism\r\n", afterClear.toString())
        assertEquals(0, repo.observeSummary().first().totalCount)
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

        override suspend fun hasEventInRange(target: String, fromMillis: Long, throughMillis: Long) =
            items.value.any { it.target == target && it.timestampMillis in fromMillis..throughMillis }

        override fun observeTotalCount(): Flow<Int> =
            items.map { it.size }

        override fun observeRecentEvents(limit: Int): Flow<List<BlockEventEntity>> =
            items.map { list -> list.sortedByDescending { it.timestampMillis }.take(limit) }

        override fun observeWeeklyCounts(
            day0: Long, day1: Long, day2: Long, day3: Long, day4: Long,
            day5: Long, today: Long, tomorrow: Long,
        ): Flow<List<DailyStatsRow>> = items.map { list ->
            val days = listOf(day0, day1, day2, day3, day4, day5, today)
            list.filter { it.timestampMillis in day0 until tomorrow }
                .groupingBy { event ->
                    val bucket = days.indexOfLast { it <= event.timestampMillis }
                    Triple(bucket, event.target, event.mechanism)
                }.eachCount().map { (key, count) -> DailyStatsRow(key.first, key.second, key.third, count) }
        }

        override suspend fun latestId(): Long? = items.value.lastOrNull()?.id

        override suspend fun exportPage(afterId: Long, lastId: Long, limit: Int): List<StatsExportRow> =
            items.value.filter { it.id > afterId && it.id <= lastId }.take(limit).map {
                StatsExportRow(it.id, it.timestampMillis, it.target, it.mechanism)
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
