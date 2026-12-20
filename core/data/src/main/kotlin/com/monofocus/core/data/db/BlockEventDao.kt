package com.monofocus.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DailyStatsRow(
    val dayIndex: Int,
    val target: String,
    val mechanism: String,
    val count: Int,
)

data class StatsExportRow(
    val id: Long,
    val timestampMillis: Long,
    val target: String,
    val mechanism: String,
)

@Dao
interface BlockEventDao {
    @Insert
    suspend fun insert(event: BlockEventEntity): Long

    @Query(
        "SELECT EXISTS(SELECT 1 FROM block_events WHERE target = :target " +
            "AND timestampMillis BETWEEN :fromMillis AND :throughMillis)",
    )
    suspend fun hasEventInRange(target: String, fromMillis: Long, throughMillis: Long): Boolean

    @Query("SELECT COUNT(*) FROM block_events")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM block_events ORDER BY timestampMillis DESC, id DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 50): Flow<List<BlockEventEntity>>

    // Use local midnights from java.time so DST and a change of timezone are handled
    // consistently. Only grouped counts cross the cursor, even for a busy DNS filter.
    @Query(
        """
        SELECT CASE
            WHEN timestampMillis < :day1 THEN 0
            WHEN timestampMillis < :day2 THEN 1
            WHEN timestampMillis < :day3 THEN 2
            WHEN timestampMillis < :day4 THEN 3
            WHEN timestampMillis < :day5 THEN 4
            WHEN timestampMillis < :today THEN 5
            ELSE 6
        END AS dayIndex, target, mechanism, COUNT(*) AS count
        FROM block_events
        WHERE timestampMillis >= :day0 AND timestampMillis < :tomorrow
        GROUP BY dayIndex, target, mechanism
        """,
    )
    fun observeWeeklyCounts(
        day0: Long,
        day1: Long,
        day2: Long,
        day3: Long,
        day4: Long,
        day5: Long,
        today: Long,
        tomorrow: Long,
    ): Flow<List<DailyStatsRow>>

    @Query("SELECT MAX(id) FROM block_events")
    suspend fun latestId(): Long?

    @Query(
        "SELECT id, timestampMillis, target, mechanism FROM block_events " +
            "WHERE id > :afterId AND id <= :lastId ORDER BY id LIMIT :limit",
    )
    suspend fun exportPage(afterId: Long, lastId: Long, limit: Int): List<StatsExportRow>

    @Query("DELETE FROM block_events WHERE timestampMillis < :beforeMillis")
    suspend fun deleteOlderThan(beforeMillis: Long): Int

    @Query("DELETE FROM block_events")
    suspend fun clearAll()
}
