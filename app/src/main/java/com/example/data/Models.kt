package com.example.data

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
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

enum class AppThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    REGIONAL_TIME("regional_time");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM

        fun isNightByLocalTime(nowMillis: Long = System.currentTimeMillis()): Boolean {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            return hour < 6 || hour >= 18
        }

        fun resolveIsDark(
            mode: AppThemeMode,
            systemIsDark: Boolean,
            nowMillis: Long = System.currentTimeMillis(),
        ): Boolean = when (mode) {
            SYSTEM -> systemIsDark
            LIGHT -> false
            DARK -> true
            REGIONAL_TIME -> isNightByLocalTime(nowMillis)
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
    val includeSelfApp: Boolean = true,
    val receiptThemeStyle: ReceiptThemeStyle = ReceiptThemeStyle.CLASSIC,
    val appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dailyNotificationEnabled: Boolean = false,
    val hiddenPackages: Set<String> = emptySet(),
    val perAppLimits: Map<String, Int> = emptyMap(),
    val perAppAlertsEnabled: Boolean = true,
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

@Immutable
data class OnBudgetStreak(
    val currentDays: Int = 0,
    val bestDays: Int = 0,
    val includesToday: Boolean = false,
    val todayExceeded: Boolean = false,
) {
    companion object {
        fun compute(
            recordsByKey: Map<String, Long>,
            todayTotalMs: Long?,
            budgetMs: Long,
            maxLookbackDays: Int = LedgerFilter.YEARLY.days,
        ): OnBudgetStreak {
            if (budgetMs <= 0L) return OnBudgetStreak()

            val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            val effectiveTodayMs = todayTotalMs ?: recordsByKey[todayKey] ?: 0L
            val todayExceeded = effectiveTodayMs > budgetMs
            val includesToday = effectiveTodayMs in 1L..budgetMs

            var current = 0
            if (!todayExceeded) {
                var offset = if (includesToday) 0 else -1
                while (offset >= -(maxLookbackDays - 1)) {
                    val key = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(offset))
                    val ms = if (offset == 0) effectiveTodayMs else (recordsByKey[key] ?: 0L)
                    if (ms in 1L..budgetMs) {
                        current++
                        offset--
                    } else {
                        break
                    }
                }
            }

            var best = 0
            var run = 0
            val cal = ReceiptFormatters.startOfDay(-(maxLookbackDays - 1))
            for (i in 0 until maxLookbackDays) {
                val isToday = i == maxLookbackDays - 1
                val key = ReceiptFormatters.dateKey(cal)
                val ms = if (isToday) effectiveTodayMs else (recordsByKey[key] ?: 0L)
                if (ms in 1L..budgetMs) {
                    run++
                    if (run > best) best = run
                } else {
                    run = 0
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }

            return OnBudgetStreak(
                currentDays = current,
                bestDays = best,
                includesToday = includesToday,
                todayExceeded = todayExceeded,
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
    private val formatters = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
        override fun initialValue(): HashMap<String, SimpleDateFormat> = HashMap(8)
    }

    private fun formatter(pattern: String, locale: Locale): SimpleDateFormat {
        val map = formatters.get()!!
        val key = "$pattern|${locale.toLanguageTag()}"
        return map[key] ?: SimpleDateFormat(pattern, locale).also { map[key] = it }
    }

    fun dateKey(calendar: Calendar): String =
        formatter("yyyyMMdd", Locale.US).format(calendar.time)

    fun startOfDay(offsetDaysFromToday: Int): Calendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, offsetDaysFromToday)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun endOfDay(startOfDay: Calendar): Long {
        val now = System.currentTimeMillis()
        val end = (startOfDay.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        return minOf(end, now)
    }

    fun checkNumber(calendar: Calendar): String =
        "#${formatter("MMdd", Locale.US).format(calendar.time)}"

    fun displayDate(millis: Long): String =
        formatter("EEE, MMM d", Locale.getDefault()).format(millis)

    fun receiptDate(millis: Long): String =
        formatter("MMM dd, yyyy", Locale.US).format(millis).uppercase(Locale.US)

    fun shortWeekday(millis: Long): String =
        formatter("EEE", Locale.getDefault()).format(millis).uppercase(Locale.getDefault())

    fun dayNumber(millis: Long): String =
        formatter("d", Locale.getDefault()).format(millis)

    fun monthKey(millis: Long): String =
        formatter("yyyyMM", Locale.US).format(millis)

    fun monthShortLabel(millis: Long): String =
        formatter("MMM", Locale.getDefault()).format(millis).uppercase(Locale.getDefault()).take(1)

    fun monthFullLabel(millis: Long): String =
        formatter("MMMM yyyy", Locale.getDefault()).format(millis)

    fun sessionTimeRange(startMs: Long, endMs: Long): String {
        val fmt = formatter("h:mm a", Locale.getDefault())
        return "${fmt.format(startMs)} – ${fmt.format(endMs)}"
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
