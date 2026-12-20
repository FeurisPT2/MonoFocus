package com.monofocus.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockEventEntity::class,
        ScheduleRuleEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MonoFocusDatabase : RoomDatabase() {
    abstract fun blockEventDao(): BlockEventDao
    abstract fun scheduleRuleDao(): ScheduleRuleDao

    companion object {
        private const val DB_NAME = "monofocus.db"

        fun create(context: Context): MonoFocusDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MonoFocusDatabase::class.java,
                DB_NAME,
            ).build()
    }
}
