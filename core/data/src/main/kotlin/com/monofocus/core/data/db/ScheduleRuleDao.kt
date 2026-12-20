package com.monofocus.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleRuleDao {
    @Query("SELECT * FROM schedule_rules ORDER BY startMinuteOfDay ASC, id ASC")
    fun observeAll(): Flow<List<ScheduleRuleEntity>>

    @Query("SELECT * FROM schedule_rules ORDER BY startMinuteOfDay ASC, id ASC")
    suspend fun getAll(): List<ScheduleRuleEntity>

    @Query("SELECT * FROM schedule_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduleRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: ScheduleRuleEntity): Long

    @Query("UPDATE schedule_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM schedule_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}
