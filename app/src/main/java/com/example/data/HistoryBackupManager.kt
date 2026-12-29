package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

enum class BackupFormat(
    val extension: String,
    val mimeType: String,
) {
    JSON("json", "application/json"),
    CSV("csv", "text/csv"),
}

data class ParsedBackup(
    val format: BackupFormat,
    val records: List<LedgerDaySummary>,
    val dailyBudgetMinutes: Int?,
)

/**
 * Exports and imports the local 1-year screen time history archive as either JSON or CSV
 * through Android's zero-permission Storage Access Framework (system file picker).
 */
object HistoryBackupManager {

    private const val BACKUP_VERSION = 1
    private const val CSV_HEADER = "dateKey,dateMillis,checkNumber,totalTimeMs,itemCount,pickupCount,topAppName"
    private const val MAX_IMPORT_RECORDS = 1000
    private val DATE_KEY_REGEX = Regex("^\\d{8}$")

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        format: BackupFormat,
        records: List<LedgerDaySummary>,
        dailyBudgetMinutes: Int,
    ): Int = withContext(Dispatchers.IO) {
        val sorted = records.sortedBy { it.dateKey }
        val payload = when (format) {
            BackupFormat.JSON -> serializeJson(sorted, dailyBudgetMinutes)
            BackupFormat.CSV -> serializeCsv(sorted)
        }
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("Could not open output stream")
        out.use { stream ->
            stream.write(payload.toByteArray(StandardCharsets.UTF_8))
            stream.flush()
        }
        sorted.size
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): ParsedBackup = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).readText()
        } ?: throw IllegalStateException("Could not open backup file")

        val trimmed = raw.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty")
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseJson(trimmed)
        } else {
            parseCsv(trimmed)
        }
    }

    private fun serializeJson(records: List<LedgerDaySummary>, dailyBudgetMinutes: Int): String {
        val arr = JSONArray()
        for (rec in records) {
            arr.put(
                JSONObject().apply {
                    put("dateKey", rec.dateKey)
                    put("dateMillis", rec.dateMillis)
                    put("checkNumber", rec.checkNumber)
                    put("totalTimeMs", rec.totalTimeMs)
                    put("itemCount", rec.itemCount)
                    put("pickupCount", rec.pickupCount)
                    if (rec.topAppName != null) {
                        put("topAppName", rec.topAppName)
                    } else {
                        put("topAppName", JSONObject.NULL)
                    }
                }
            )
        }
        return JSONObject().apply {
            put("app", "TimeCheck")
            put("version", BACKUP_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("dailyBudgetMinutes", dailyBudgetMinutes)
            put("records", arr)
        }.toString(2)
    }

    private fun serializeCsv(records: List<LedgerDaySummary>): String {
        val sb = StringBuilder(records.size * 64 + 80)
        sb.append(CSV_HEADER).append('\n')
        for (rec in records) {
            sb.append(csvEscape(rec.dateKey)).append(',')
            sb.append(rec.dateMillis).append(',')
            sb.append(csvEscape(rec.checkNumber)).append(',')
            sb.append(rec.totalTimeMs).append(',')
            sb.append(rec.itemCount).append(',')
            sb.append(rec.pickupCount).append(',')
            sb.append(csvEscape(rec.topAppName.orEmpty()))
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun parseJson(text: String): ParsedBackup {
        val array: JSONArray
        var budgetMins: Int? = null
        if (text.startsWith("{")) {
            val root = JSONObject(text)
            array = root.optJSONArray("records")
                ?: throw IllegalArgumentException("JSON backup missing 'records' array")
            if (root.has("dailyBudgetMinutes") && !root.isNull("dailyBudgetMinutes")) {
                val b = root.optInt("dailyBudgetMinutes", -1)
                if (b in 30..720) budgetMins = b
            }
        } else {
            array = JSONArray(text)
        }

        val list = ArrayList<LedgerDaySummary>(minOf(array.length(), MAX_IMPORT_RECORDS))
        for (i in 0 until minOf(array.length(), MAX_IMPORT_RECORDS)) {
            val obj = array.optJSONObject(i) ?: continue
            val dateKey = obj.optString("dateKey", "").trim()
            if (!DATE_KEY_REGEX.matches(dateKey)) continue
            val dateMillis = obj.optLong("dateMillis", -1L)
            if (dateMillis <= 0L) continue
            val totalTimeMs = obj.optLong("totalTimeMs", -1L).coerceIn(0L, 24L * 60 * 60 * 1000L * 2)
            val itemCount = obj.optInt("itemCount", 0).coerceIn(0, 1000)
            val pickupCount = obj.optInt("pickupCount", 0).coerceIn(0, 10_000)
            val checkNum = obj.optString("checkNumber", "").trim().take(12)
                .ifEmpty { "#${dateKey.takeLast(4)}" }
            val topApp = if (obj.isNull("topAppName")) null else {
                obj.optString("topAppName", "").trim().take(64).ifEmpty { null }
            }
            list.add(
                LedgerDaySummary(
                    dateKey = dateKey,
                    dateMillis = dateMillis,
                    checkNumber = checkNum,
                    totalTimeMs = totalTimeMs,
                    itemCount = itemCount,
                    pickupCount = pickupCount,
                    topAppName = topApp,
                )
            )
        }
        return ParsedBackup(BackupFormat.JSON, list, budgetMins)
    }

    private fun parseCsv(text: String): ParsedBackup {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return ParsedBackup(BackupFormat.CSV, emptyList(), null)

        val firstCols = parseCsvLine(lines.first())
        val hasHeader = firstCols.firstOrNull()?.equals("dateKey", ignoreCase = true) == true
        val startIndex = if (hasHeader) 1 else 0

        val list = ArrayList<LedgerDaySummary>(minOf(lines.size, MAX_IMPORT_RECORDS))
        for (i in startIndex until lines.size) {
            if (list.size >= MAX_IMPORT_RECORDS) break
            val cols = parseCsvLine(lines[i])
            if (cols.size < 4) continue
            val dateKey = cols[0].trim()
            if (!DATE_KEY_REGEX.matches(dateKey)) continue
            val dateMillis = cols[1].trim().toLongOrNull() ?: continue
            if (dateMillis <= 0L) continue
            val checkNum = cols[2].trim().take(12).ifEmpty { "#${dateKey.takeLast(4)}" }
            val totalTimeMs = cols[3].trim().toLongOrNull()?.coerceIn(0L, 24L * 60 * 60 * 1000L * 2) ?: continue
            val itemCount = cols.getOrNull(4)?.trim()?.toIntOrNull()?.coerceIn(0, 1000) ?: 0
            val pickupCount = cols.getOrNull(5)?.trim()?.toIntOrNull()?.coerceIn(0, 10_000) ?: 0
            val topApp = cols.getOrNull(6)?.trim()?.take(64)?.ifEmpty { null }
            list.add(
                LedgerDaySummary(
                    dateKey = dateKey,
                    dateMillis = dateMillis,
                    checkNumber = checkNum,
                    totalTimeMs = totalTimeMs,
                    itemCount = itemCount,
                    pickupCount = pickupCount,
                    topAppName = topApp,
                )
            )
        }
        return ParsedBackup(BackupFormat.CSV, list, null)
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuote) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = ArrayList<String>(7)
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                inQuotes && ch == '"' -> {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
