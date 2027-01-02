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
    YOU_TONAL("you_tonal"),
    YOU_EXPRESSIVE("you_expressive"),
    YOU_VIBRANT("you_vibrant"),
    YOU_MONOCHROME("you_monochrome"),
    CLASSIC("classic"),
    ESPRESSO("espresso"),
    SAKURA("sakura"),
    MATCHA("matcha"),
    BLUEPRINT("blueprint"),
    GOLDEN("golden");

    val isMaterialYou: Boolean
        get() = this == YOU_TONAL ||
            this == YOU_EXPRESSIVE ||
            this == YOU_VIBRANT ||
            this == YOU_MONOCHROME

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

enum class AutoBackupSchedule(
    val id: String,
    val intervalDays: Int,
) {
    OFF("off", 0),
    DAILY("daily", 1),
    WEEKLY("weekly", 7),
    BIWEEKLY("biweekly", 14),
    MONTHLY("monthly", 30);

    companion object {
        fun fromId(id: String?): AutoBackupSchedule =
            entries.firstOrNull { it.id == id } ?: OFF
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
    val frozenDateKeys: Set<String> = emptySet(),
    val freezeTimerEndMs: Long = 0L,
    val autoBackupTreeUri: String? = null,
    val autoBackupFolderLabel: String? = null,
    val autoBackupSchedule: AutoBackupSchedule = AutoBackupSchedule.OFF,
    val autoBackupFormat: BackupFormat = BackupFormat.JSON,
    val lastAutoBackupMs: Long = 0L,
    val lastAutoBackupStatus: String? = null,
    val onboardingCompleted: Boolean = false,
    val userName: String = "",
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
    val isFrozenToday: Boolean = false,
    val frozenDaysInCurrentStreak: Int = 0,
    val totalFrozenDays: Int = 0,
    val freezesUsedLast7Days: Int = 0,
    val maxFreezesPerWeek: Int = MAX_FREEZES_PER_WEEK,
) {
    val canFreezeToday: Boolean
        get() = !isFrozenToday && freezesUsedLast7Days < maxFreezesPerWeek

    companion object {
        const val MAX_FREEZES_PER_WEEK = 2

        fun compute(
            recordsByKey: Map<String, Long>,
            todayTotalMs: Long?,
            budgetMs: Long,
            frozenDateKeys: Set<String> = emptySet(),
            maxLookbackDays: Int = LedgerFilter.YEARLY.days,
        ): OnBudgetStreak {
            if (budgetMs <= 0L) return OnBudgetStreak()

            val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            val effectiveTodayMs = todayTotalMs ?: recordsByKey[todayKey] ?: 0L
            val isFrozenToday = todayKey in frozenDateKeys
            val todayExceeded = !isFrozenToday && effectiveTodayMs > budgetMs
            val includesToday = isFrozenToday || effectiveTodayMs in 1L..budgetMs

            var freezesLast7 = 0
            for (d in 0 until 7) {
                val key = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(-d))
                if (key in frozenDateKeys) freezesLast7++
            }

            var current = 0
            var frozenInCurrent = 0
            if (!todayExceeded) {
                var offset = if (includesToday) 0 else -1
                while (offset >= -(maxLookbackDays - 1)) {
                    val key = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(offset))
                    val ms = if (offset == 0) effectiveTodayMs else (recordsByKey[key] ?: 0L)
                    val frozen = key in frozenDateKeys
                    if (frozen || ms in 1L..budgetMs) {
                        current++
                        if (frozen) frozenInCurrent++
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
                if (key in frozenDateKeys || ms in 1L..budgetMs) {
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
                isFrozenToday = isFrozenToday,
                frozenDaysInCurrentStreak = frozenInCurrent,
                totalFrozenDays = frozenDateKeys.size,
                freezesUsedLast7Days = freezesLast7,
                maxFreezesPerWeek = MAX_FREEZES_PER_WEEK,
            )
        }
    }
}

@Immutable
data class HourlyUsageProfile(
    val avgMsByHour: List<Long> = List(24) { 0L },
    val sampledDays: Int = 0,
    val peakHour: Int? = null,
    val peakAvgMs: Long = 0L,
) {
    val hasData: Boolean get() = sampledDays > 0 && peakHour != null && peakAvgMs > 0L
}

@Immutable
data class HourlyDayBreakdown(
    val msByHour: List<Long> = List(24) { 0L },
    val peakHour: Int? = null,
    val peakMs: Long = 0L,
    val lateNightMs: Long = 0L,
    val longestUnpluggedMs: Long = 0L,
    val unpluggedStartMs: Long? = null,
    val unpluggedEndMs: Long? = null,
) {
    val hasData: Boolean get() = msByHour.any { it > 0L }

    companion object {
        fun isLateNightHour(hour: Int): Boolean = hour >= 22 || hour < 4

        fun compute(receipt: DailyReceipt): HourlyDayBreakdown {
            val allSessions = receipt.items.flatMap { it.sessions }
            if (allSessions.isEmpty()) return HourlyDayBreakdown()

            val dayStartMs = receipt.dateMillis
            val dayEndMs = dayStartMs + 86_400_000L
            val totals = LongArray(24)
            val hourCal = Calendar.getInstance()

            for (session in allSessions) {
                var segStart = maxOf(session.startTimeMs, dayStartMs)
                val segEnd = minOf(session.endTimeMs, dayEndMs)
                while (segStart < segEnd) {
                    hourCal.timeInMillis = segStart
                    val hour = hourCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                    hourCal.set(Calendar.MINUTE, 0)
                    hourCal.set(Calendar.SECOND, 0)
                    hourCal.set(Calendar.MILLISECOND, 0)
                    hourCal.add(Calendar.HOUR_OF_DAY, 1)
                    val sliceEnd = minOf(segEnd, hourCal.timeInMillis)
                    val sliceMs = (sliceEnd - segStart).coerceAtLeast(0L)
                    if (sliceMs > 0L) totals[hour] += sliceMs
                    segStart = sliceEnd
                }
            }

            var peakIdx: Int? = null
            var peakVal = 0L
            var lateNight = 0L
            for (h in 0 until 24) {
                val v = totals[h]
                if (v > peakVal) {
                    peakVal = v
                    peakIdx = h
                }
                if (isLateNightHour(h)) {
                    lateNight += v
                }
            }

            // Merge all active app sessions across the day to find real continuous unplugged stretches
            val sorted = allSessions
                .map { maxOf(it.startTimeMs, dayStartMs) to minOf(it.endTimeMs, dayEndMs) }
                .filter { it.second > it.first }
                .sortedBy { it.first }

            var bestGapMs = 0L
            var bestGapStart: Long? = null
            var bestGapEnd: Long? = null

            if (sorted.isNotEmpty()) {
                val merged = ArrayList<Pair<Long, Long>>(sorted.size)
                merged.add(sorted.first())
                for (i in 1 until sorted.size) {
                    val prev = merged.last()
                    val cur = sorted[i]
                    if (cur.first <= prev.second + 15_000L) {
                        merged[merged.lastIndex] = prev.first to maxOf(prev.second, cur.second)
                    } else {
                        merged.add(cur)
                    }
                }

                // Prefer true awake unplugged stretches between consecutive sessions first
                for (i in 0 until merged.lastIndex) {
                    val gapStart = merged[i].second
                    val gapEnd = merged[i + 1].first
                    val gapMs = gapEnd - gapStart
                    if (gapMs > bestGapMs) {
                        bestGapMs = gapMs
                        bestGapStart = gapStart
                        bestGapEnd = gapEnd
                    }
                }

                // Fallback when there is only 1 merged span in the entire day
                if (bestGapMs < 60_000L) {
                    val effectiveEnd = minOf(dayEndMs, System.currentTimeMillis())
                    val morningGap = merged.first().first - dayStartMs
                    if (morningGap > bestGapMs) {
                        bestGapMs = morningGap
                        bestGapStart = dayStartMs
                        bestGapEnd = merged.first().first
                    }
                    val afterGap = effectiveEnd - merged.last().second
                    if (afterGap > bestGapMs) {
                        bestGapMs = afterGap
                        bestGapStart = merged.last().second
                        bestGapEnd = effectiveEnd
                    }
                }
            }

            return HourlyDayBreakdown(
                msByHour = totals.toList(),
                peakHour = peakIdx,
                peakMs = peakVal,
                lateNightMs = lateNight,
                longestUnpluggedMs = if (bestGapMs >= 60_000L) bestGapMs else 0L,
                unpluggedStartMs = if (bestGapMs >= 60_000L) bestGapStart else null,
                unpluggedEndMs = if (bestGapMs >= 60_000L) bestGapEnd else null,
            )
        }
    }
}

@Immutable
data class PeriodAppStat(
    val packageName: String,
    val appName: String,
    val totalTimeMs: Long,
)

@Immutable
data class ClosingStatement(
    val filter: LedgerFilter,
    val startMillis: Long,
    val endMillis: Long,
    val days: List<LedgerDaySummary>,
    val totalTimeMs: Long,
    val activeDays: Int,
    val avgPerActiveDayMs: Long,
    val onBudgetDays: Int,
    val totalPickups: Int,
    val bestDay: LedgerDaySummary?,
    val worstDay: LedgerDaySummary?,
    val topApps: List<PeriodAppStat>,
    val previousPeriodTotalMs: Long,
    val percentDiffVsPrevious: Int?,
) {
    val periodDays: Int get() = filter.days
    val hasPreviousBaseline: Boolean get() = previousPeriodTotalMs >= 60_000L && percentDiffVsPrevious != null
}

@Immutable
data class WeekdayUsageStat(
    val dayOfWeek: Int,
    val shortLabel: String,
    val fullLabel: String,
    val avgMs: Long,
    val activeDayCount: Int,
)

@Immutable
data class StreakInsights(
    val streak: OnBudgetStreak = OnBudgetStreak(),
    val longestStreakStartMillis: Long? = null,
    val longestStreakEndMillis: Long? = null,
    val highestDay: LedgerDaySummary? = null,
    val lowestDay: LedgerDaySummary? = null,
    val overallAvgMs: Long = 0L,
    val totalActiveDays: Int = 0,
    val onBudgetDays: Int = 0,
    val weekdayStats: List<WeekdayUsageStat> = emptyList(),
    val heaviestWeekday: WeekdayUsageStat? = null,
    val hourlyProfile: HourlyUsageProfile = HourlyUsageProfile(),
) {
    companion object {
        private val WEEKDAY_ORDER = listOf(
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY,
            Calendar.SUNDAY,
        )

        fun compute(
            allRecords: List<LedgerDaySummary>,
            todayTotalMs: Long?,
            todayFallback: LedgerDaySummary?,
            budgetMs: Long,
            hourlyProfile: HourlyUsageProfile = HourlyUsageProfile(),
            frozenDateKeys: Set<String> = emptySet(),
        ): StreakInsights {
            val todayCal = ReceiptFormatters.startOfDay(0)
            val todayKey = ReceiptFormatters.dateKey(todayCal)
            val byKey = LinkedHashMap<String, LedgerDaySummary>(allRecords.size + 1)
            for (rec in allRecords) {
                byKey[rec.dateKey] = rec
            }
            if (todayTotalMs != null) {
                val existing = byKey[todayKey]
                val mergedToday = when {
                    todayFallback != null && todayFallback.dateKey == todayKey -> todayFallback.copy(totalTimeMs = todayTotalMs)
                    existing != null -> existing.copy(totalTimeMs = todayTotalMs)
                    else -> LedgerDaySummary(
                        dateKey = todayKey,
                        dateMillis = todayCal.timeInMillis,
                        checkNumber = ReceiptFormatters.checkNumber(todayCal),
                        totalTimeMs = todayTotalMs,
                        itemCount = 0,
                        pickupCount = 0,
                        topAppName = null,
                    )
                }
                byKey[todayKey] = mergedToday
            }

            val totalsByKey = byKey.mapValues { it.value.totalTimeMs }
            val effectiveTodayMs = todayTotalMs ?: totalsByKey[todayKey] ?: 0L

            // Build chronological scan range from oldest stored record (or today) up to today
            val activeRecords = byKey.values.filter { it.totalTimeMs > 0L }.sortedBy { it.dateKey }
            val earliestCal = if (activeRecords.isNotEmpty()) {
                Calendar.getInstance().apply {
                    timeInMillis = activeRecords.first().dateMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            } else {
                todayCal.clone() as Calendar
            }
            val spanDays = (((todayCal.timeInMillis - earliestCal.timeInMillis) / 86_400_000L).toInt() + 1)
                .coerceIn(1, 3650)

            var best = 0
            var bestStartMs: Long? = null
            var bestEndMs: Long? = null
            var run = 0
            var runStartMs: Long? = null
            val cursor = earliestCal.clone() as Calendar
            for (i in 0 until spanDays) {
                val key = ReceiptFormatters.dateKey(cursor)
                val isToday = key == todayKey
                val ms = if (isToday) effectiveTodayMs else (totalsByKey[key] ?: 0L)
                if (budgetMs > 0L && (key in frozenDateKeys || ms in 1L..budgetMs)) {
                    if (run == 0) runStartMs = cursor.timeInMillis
                    run++
                    if (run >= best) {
                        best = run
                        bestStartMs = runStartMs
                        bestEndMs = cursor.timeInMillis
                    }
                } else {
                    run = 0
                    runStartMs = null
                }
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }

            val streakBase = OnBudgetStreak.compute(
                recordsByKey = totalsByKey,
                todayTotalMs = effectiveTodayMs,
                budgetMs = budgetMs,
                frozenDateKeys = frozenDateKeys,
                maxLookbackDays = spanDays.coerceAtLeast(LedgerFilter.YEARLY.days),
            ).let { it.copy(bestDays = maxOf(it.bestDays, best)) }

            val highest = activeRecords.maxByOrNull { it.totalTimeMs }
            val lowest = activeRecords.minByOrNull { it.totalTimeMs }
            val totalMs = activeRecords.sumOf { it.totalTimeMs }
            val avgMs = if (activeRecords.isNotEmpty()) totalMs / activeRecords.size else 0L
            val onBudgetCount = if (budgetMs > 0L) {
                activeRecords.count { it.totalTimeMs <= budgetMs }
            } else 0

            val totalsByDow = LongArray(8)
            val countsByDow = IntArray(8)
            val dowCal = Calendar.getInstance()
            for (rec in activeRecords) {
                dowCal.timeInMillis = rec.dateMillis
                val dow = dowCal.get(Calendar.DAY_OF_WEEK)
                if (dow in 1..7) {
                    totalsByDow[dow] += rec.totalTimeMs
                    countsByDow[dow]++
                }
            }
            val weekdayStats = WEEKDAY_ORDER.map { dow ->
                val cnt = countsByDow[dow]
                val avg = if (cnt > 0) totalsByDow[dow] / cnt else 0L
                WeekdayUsageStat(
                    dayOfWeek = dow,
                    shortLabel = ReceiptFormatters.weekdayShort(dow),
                    fullLabel = ReceiptFormatters.weekdayFull(dow),
                    avgMs = avg,
                    activeDayCount = cnt,
                )
            }
            val heaviestWeekday = weekdayStats.filter { it.activeDayCount > 0 }.maxByOrNull { it.avgMs }

            return StreakInsights(
                streak = streakBase,
                longestStreakStartMillis = if (best > 0) bestStartMs else null,
                longestStreakEndMillis = if (best > 0) bestEndMs else null,
                highestDay = highest,
                lowestDay = lowest,
                overallAvgMs = avgMs,
                totalActiveDays = activeRecords.size,
                onBudgetDays = onBudgetCount,
                weekdayStats = weekdayStats,
                heaviestWeekday = heaviestWeekday,
                hourlyProfile = hourlyProfile,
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

    fun shortMonthDay(millis: Long): String =
        formatter("MMM d", Locale.getDefault()).format(millis)

    fun statementDateRange(startMillis: Long, endMillis: Long): String {
        val start = formatter("MMM d", Locale.US).format(startMillis).uppercase(Locale.US)
        val end = formatter("MMM d, yyyy", Locale.US).format(endMillis).uppercase(Locale.US)
        return "$start – $end"
    }

    fun shortClockTime(millis: Long): String =
        formatter("h:mm a", Locale.getDefault()).format(millis)

    fun weekdayShort(dayOfWeek: Int): String {
        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, dayOfWeek) }
        return formatter("EEE", Locale.getDefault()).format(cal.time).uppercase(Locale.getDefault()).take(3)
    }

    fun weekdayFull(dayOfWeek: Int): String {
        val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, dayOfWeek) }
        return formatter("EEEE", Locale.getDefault()).format(cal.time)
    }

    fun hourWindowLabel(hourOfDay: Int): String {
        val start = hourOfDay.coerceIn(0, 23)
        val end = (start + 1) % 24
        return "${hourShortLabel(start)} – ${hourShortLabel(end)}"
    }

    fun hourShortLabel(hourOfDay: Int): String {
        val h = ((hourOfDay % 24) + 24) % 24
        return when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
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
