package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DailyUsageRecordEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TimeCheckDatabase : RoomDatabase() {
    abstract fun dailyUsageDao(): DailyUsageDao

    companion object {
        @Volatile
        private var INSTANCE: TimeCheckDatabase? = null

        fun getInstance(context: Context): TimeCheckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TimeCheckDatabase::class.java,
                    "timecheck_history.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
