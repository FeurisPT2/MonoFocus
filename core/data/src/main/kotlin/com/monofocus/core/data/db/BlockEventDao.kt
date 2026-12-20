package com.monofocus.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TargetCountRow(
    val target: String,
    val count: Int,
)

data class MechanismCountRow(
    val mechanism: String,
    val count: Int,
)

@Dao
interface BlockEventDao {
    @Insert
    suspend fun insert(event: BlockEventEntity): Long

    @Query("SELECT MAX(timestampMillis) FROM block_events WHERE target = :target")
    suspend fun latestTimestampForTarget(target: String): Long?

    @Query("SELECT COUNT(*) FROM block_events WHERE timestampMillis >= :sinceMillis")
    fun observeCountSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM block_events")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM block_events WHERE timestampMillis >= :sinceMillis ORDER BY timestampMillis DESC")
    fun observeEventsSince(sinceMillis: Long): Flow<List<BlockEventEntity>>

    @Query("SELECT * FROM block_events ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 50): Flow<List<BlockEventEntity>>

    @Query(
        "SELECT target, COUNT(*) AS count FROM block_events " +
            "WHERE timestampMillis >= :sinceMillis GROUP BY target",
    )
    fun observeTargetCountsSince(sinceMillis: Long): Flow<List<TargetCountRow>>

    @Query(
        "SELECT mechanism, COUNT(*) AS count FROM block_events " +
            "WHERE timestampMillis >= :sinceMillis GROUP BY mechanism",
    )
    fun observeMechanismCountsSince(sinceMillis: Long): Flow<List<MechanismCountRow>>

    @Query("DELETE FROM block_events WHERE timestampMillis < :beforeMillis")
    suspend fun deleteOlderThan(beforeMillis: Long): Int

    @Query("DELETE FROM block_events")
    suspend fun clearAll()
}
