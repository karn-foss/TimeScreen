package com.example.data

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class UsageCourse(val sortOrder: Int) {
    APPETIZERS(0),
    MAINS(1),
    SIDES(2),
    HOUSE(3),
}

enum class DurationFormat(val id: String) {
    HM("hm"),
    MINUTES("minutes"),
    CLOCK("clock");

    companion object {
        fun fromId(id: String?): DurationFormat =
            entries.firstOrNull { it.id == id } ?: HM
    }
}

enum class ReceiptThemeStyle(val id: String) {
    CLASSIC("classic"),
    ESPRESSO("espresso"),
    SAKURA("sakura"),
    MATCHA("matcha"),
    BLUEPRINT("blueprint"),
    GOLDEN("golden");

    companion object {
        fun fromId(id: String?): ReceiptThemeStyle = when (id) {
            "dark" -> ESPRESSO
            "cream", "auto" -> CLASSIC
            else -> entries.firstOrNull { it.id == id } ?: CLASSIC
        }
    }
}

@Immutable
data class ReceiptPreferences(
    val dailyBudgetMinutes: Int = 240,
    val headerTitle: String = "TIMECHECK BISTRO",
    val durationFormat: DurationFormat = DurationFormat.HM,
    val groupByCourse: Boolean = false,
    val showProportionalBars: Boolean = true,
    val showAppIcons: Boolean = true,
    val bundleQuickPeeks: Boolean = true,
    val includeSelfApp: Boolean = false,
    val receiptThemeStyle: ReceiptThemeStyle = ReceiptThemeStyle.CLASSIC,
    val dailyNotificationEnabled: Boolean = false,
    val hiddenPackages: Set<String> = emptySet(),
)

@Immutable
data class AppSession(
    val startTimeMs: Long,
    val endTimeMs: Long,
) {
    val durationMs: Long get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)
}

@Immutable
data class AppUsageLineItem(
    val packageName: String,
    val appName: String,
    val totalTimeMs: Long,
    val openCount: Int,
    val course: UsageCourse,
    val sessions: List<AppSession>,
) {
    val averageSessionMs: Long
        get() = if (openCount > 0) totalTimeMs / openCount else totalTimeMs
}

@Immutable
data class DailyReceipt(
    val dateKey: String,
    val dateMillis: Long,
    val checkNumber: String,
    val deviceLabel: String,
    val pickupCount: Int,
    val items: List<AppUsageLineItem>,
    val totalTimeMs: Long,
    val isFallbackEstimate: Boolean = false,
    val isArchivedSummary: Boolean = false,
    val archivedTopAppName: String? = null,
    val archivedItemCount: Int = 0,
) {
    val visibleAppCount: Int get() = if (isArchivedSummary && items.isEmpty()) archivedItemCount else items.size

    fun filteredItems(
        bundleQuickPeeks: Boolean,
    ): Pair<List<AppUsageLineItem>, List<AppUsageLineItem>> {
        if (!bundleQuickPeeks) return items to emptyList()
        val main = mutableListOf<AppUsageLineItem>()
        val peeks = mutableListOf<AppUsageLineItem>()
        for (item in items) {
            if (item.totalTimeMs < 60_000L) peeks.add(item) else main.add(item)
        }
        return main to peeks
    }
}

enum class LedgerFilter(val days: Int) {
    WEEKLY(7),
    MONTHLY(30),
    YEARLY(365),
}

@Immutable
data class LedgerDaySummary(
    val dateKey: String,
    val dateMillis: Long,
    val checkNumber: String,
    val totalTimeMs: Long,
    val itemCount: Int,
    val pickupCount: Int,
    val topAppName: String?,
)

@Immutable
data class MonthlyLedgerSummary(
    val monthKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val totalTimeMs: Long,
    val activeDays: Int,
    val avgPerActiveDayMs: Long,
    val onBudgetDays: Int,
)

@Immutable
data class WeekOverWeekComparison(
    val currentTimeMs: Long,
    val lastWeekTimeMs: Long,
    val lastWeekDateMillis: Long,
    val lastWeekDayName: String,
    val percentDiff: Int?,
) {
    val hasBaseline: Boolean get() = lastWeekTimeMs > 0L && percentDiff != null
    val isMore: Boolean get() = (percentDiff ?: 0) > 0
    val isLess: Boolean get() = (percentDiff ?: 0) < 0

    companion object {
        fun compute(
            currentTimeMs: Long,
            lastWeekTimeMs: Long,
            lastWeekDateMillis: Long,
        ): WeekOverWeekComparison {
            val dayName = ReceiptFormatters.shortWeekday(lastWeekDateMillis)
            val pct = if (lastWeekTimeMs >= 60_000L) {
                val ratio = (currentTimeMs - lastWeekTimeMs).toDouble() / lastWeekTimeMs.toDouble()
                kotlin.math.round(ratio * 100.0).toInt()
            } else null
            return WeekOverWeekComparison(
                currentTimeMs = currentTimeMs,
                lastWeekTimeMs = lastWeekTimeMs,
                lastWeekDateMillis = lastWeekDateMillis,
                lastWeekDayName = dayName,
                percentDiff = pct,
            )
        }
    }
}

enum class AppTab {
    CHECK,
    LEDGER,
    REGISTER,
}

object ReceiptFormatters {
    fun dateKey(calendar: Calendar): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        return fmt.format(calendar.time)
    }

    fun startOfDay(offsetDaysFromToday: Int): Calendar {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, offsetDaysFromToday)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun endOfDay(startOfDay: Calendar): Long {
        val now = System.currentTimeMillis()
        val end = (startOfDay.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        return minOf(end, now)
    }

    fun checkNumber(calendar: Calendar): String {
        val fmt = SimpleDateFormat("MMdd", Locale.US)
        return "#${fmt.format(calendar.time)}"
    }

    fun displayDate(millis: Long): String {
        val fmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun receiptDate(millis: Long): String {
        val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        return fmt.format(Date(millis)).uppercase(Locale.US)
    }

    fun shortWeekday(millis: Long): String {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        return fmt.format(Date(millis)).uppercase(Locale.getDefault())
    }

    fun dayNumber(millis: Long): String {
        val fmt = SimpleDateFormat("d", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun monthKey(millis: Long): String {
        val fmt = SimpleDateFormat("yyyyMM", Locale.US)
        return fmt.format(Date(millis))
    }

    fun monthShortLabel(millis: Long): String {
        val fmt = SimpleDateFormat("MMM", Locale.getDefault())
        return fmt.format(Date(millis)).uppercase(Locale.getDefault()).take(1)
    }

    fun monthFullLabel(millis: Long): String {
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun sessionTimeRange(startMs: Long, endMs: Long): String {
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        return "${fmt.format(Date(startMs))} – ${fmt.format(Date(endMs))}"
    }

    fun formatDuration(
        millis: Long,
        format: DurationFormat = DurationFormat.HM,
        showSecondsWhenTiny: Boolean = true,
    ): String {
        val safeMs = millis.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val totalMinutes = totalSeconds / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val seconds = totalSeconds % 60L

        return when (format) {
            DurationFormat.HM -> when {
                hours > 0 -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
                minutes > 0 -> "${minutes}m"
                showSecondsWhenTiny && seconds > 0 -> "${seconds}s"
                else -> "0m"
            }

            DurationFormat.MINUTES -> when {
                totalMinutes > 0 -> "${totalMinutes}m"
                showSecondsWhenTiny && seconds > 0 -> "${seconds}s"
                else -> "0m"
            }

            DurationFormat.CLOCK -> when {
                hours > 0 || minutes > 0 ->
                    "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}"
                showSecondsWhenTiny && seconds > 0 ->
                    "0:${seconds.toString().padStart(2, '0')}"
                else -> "00:00"
            }
        }
    }

    fun formatMinutesBudget(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m.toString().padStart(2, '0')}m"
            h > 0 -> "${h}h 00m"
            else -> "${m}m"
        }
    }
}
