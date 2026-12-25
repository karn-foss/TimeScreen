package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_usage_history")
data class DailyUsageRecordEntity(
    @PrimaryKey val dateKey: String,
    val dateMillis: Long,
    val checkNumber: String,
    val totalTimeMs: Long,
    val itemCount: Int,
    val pickupCount: Int,
    val topAppName: String?,
    val updatedAtMs: Long,
)
