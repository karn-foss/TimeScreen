package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyUsageDao {
    @Query("SELECT * FROM daily_usage_history ORDER BY dateKey ASC")
    fun observeAll(): Flow<List<DailyUsageRecordEntity>>

    @Query("SELECT * FROM daily_usage_history WHERE dateKey >= :minDateKey ORDER BY dateKey ASC")
    fun observeSince(minDateKey: String): Flow<List<DailyUsageRecordEntity>>

    @Query("SELECT COUNT(*) FROM daily_usage_history")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM daily_usage_history WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDateKey(dateKey: String): DailyUsageRecordEntity?

    @Query("SELECT * FROM daily_usage_history WHERE dateKey >= :minDateKey ORDER BY dateKey ASC")
    suspend fun getSince(minDateKey: String): List<DailyUsageRecordEntity>

    @Query("SELECT * FROM daily_usage_history ORDER BY dateKey ASC")
    suspend fun getAll(): List<DailyUsageRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: DailyUsageRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<DailyUsageRecordEntity>)

    @Query("DELETE FROM daily_usage_history WHERE dateKey < :minDateKey")
    suspend fun pruneOlderThan(minDateKey: String)
}
