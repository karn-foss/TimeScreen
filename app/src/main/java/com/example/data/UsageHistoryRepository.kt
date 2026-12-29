package com.example.data

import com.example.data.db.DailyUsageDao
import com.example.data.db.DailyUsageRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Persists daily screen time summary totals in Room for up to 365 days (1 full year),
 * protecting long-term history after Android's UsageStatsManager expires older days.
 */
class UsageHistoryRepository(private val dao: DailyUsageDao) {

    val archivedCountFlow: Flow<Int> = dao.observeCount()

    fun observeYearHistory(): Flow<List<DailyUsageRecordEntity>> {
        val cutoffKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-(MAX_HISTORY_DAYS - 1)))
        return dao.observeSince(cutoffKey)
    }

    suspend fun getByDateKey(dateKey: String): DailyUsageRecordEntity? =
        withContext(Dispatchers.IO) { dao.getByDateKey(dateKey) }

    suspend fun getSince(daysBack: Int): List<DailyUsageRecordEntity> =
        withContext(Dispatchers.IO) {
            val clamped = daysBack.coerceIn(1, MAX_HISTORY_DAYS)
            val minKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-(clamped - 1)))
            dao.getSince(minKey)
        }

    suspend fun getAll(): List<DailyUsageRecordEntity> =
        withContext(Dispatchers.IO) { dao.getAll() }

    /**
     * Upserts a daily record while guarding against overwriting a previously recorded
     * non-zero day with an empty zero (e.g., once UsageStatsManager purges older data).
     */
    suspend fun saveIfBetter(summary: LedgerDaySummary) = withContext(Dispatchers.IO) {
        val existing = dao.getByDateKey(summary.dateKey)
        if (existing != null && existing.totalTimeMs > 0L && summary.totalTimeMs == 0L) {
            return@withContext
        }
        // Only overwrite non-empty existing history if new reading is non-zero
        // (and for today, always accept the freshest value even if filters changed).
        val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
        val shouldWrite = when {
            existing == null -> summary.totalTimeMs > 0L || summary.dateKey == todayKey
            summary.dateKey == todayKey -> true
            summary.totalTimeMs >= existing.totalTimeMs -> true
            else -> false
        }
        if (shouldWrite) {
            dao.upsert(summary.toEntity())
        }
        pruneExpired()
    }

    suspend fun saveBatchPreservingHistory(summaries: List<LedgerDaySummary>) =
        withContext(Dispatchers.IO) {
            if (summaries.isEmpty()) return@withContext
            val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            val existingMap = dao.getSince(summaries.minOf { it.dateKey })
                .associateBy { it.dateKey }
            val toUpsert = summaries.mapNotNull { incoming ->
                val existing = existingMap[incoming.dateKey]
                when {
                    existing == null && (incoming.totalTimeMs > 0L || incoming.dateKey == todayKey) ->
                        incoming.toEntity()
                    existing != null && incoming.dateKey == todayKey ->
                        incoming.toEntity()
                    existing != null && incoming.totalTimeMs >= existing.totalTimeMs && incoming.totalTimeMs > 0L ->
                        incoming.toEntity()
                    else -> null
                }
            }
            if (toUpsert.isNotEmpty()) {
                dao.upsertAll(toUpsert)
            }
            pruneExpired()
        }

    /**
     * Merges restored backup records into the local Room archive without overwriting
     * strictly higher existing daily totals, returning the count of records imported/updated.
     */
    suspend fun importRecords(records: List<LedgerDaySummary>): Int = withContext(Dispatchers.IO) {
        if (records.isEmpty()) return@withContext 0
        val cutoffKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-(MAX_HISTORY_DAYS - 1)))
        val eligible = records.filter { it.dateKey >= cutoffKey && it.totalTimeMs >= 0L }
        if (eligible.isEmpty()) return@withContext 0

        val existingMap = dao.getAll().associateBy { it.dateKey }
        val toUpsert = eligible.mapNotNull { incoming ->
            val existing = existingMap[incoming.dateKey]
            when {
                existing == null && incoming.totalTimeMs > 0L -> incoming.toEntity()
                existing != null && incoming.totalTimeMs > existing.totalTimeMs -> incoming.toEntity()
                existing != null && incoming.totalTimeMs == existing.totalTimeMs &&
                    existing.topAppName.isNullOrBlank() && !incoming.topAppName.isNullOrBlank() ->
                    incoming.toEntity()
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            dao.upsertAll(toUpsert)
        }
        pruneExpired()
        toUpsert.size
    }

    suspend fun pruneExpired() = withContext(Dispatchers.IO) {
        val cutoffKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-(MAX_HISTORY_DAYS - 1)))
        dao.pruneOlderThan(cutoffKey)
    }

    private fun LedgerDaySummary.toEntity(): DailyUsageRecordEntity = DailyUsageRecordEntity(
        dateKey = dateKey,
        dateMillis = dateMillis,
        checkNumber = checkNumber,
        totalTimeMs = totalTimeMs,
        itemCount = itemCount,
        pickupCount = pickupCount,
        topAppName = topAppName,
        updatedAtMs = System.currentTimeMillis(),
    )

    companion object {
        const val MAX_HISTORY_DAYS = 365
    }
}
