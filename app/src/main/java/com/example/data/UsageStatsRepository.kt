package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageStatsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val labelCache = ConcurrentHashMap<String, String>()
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()
    private val courseCache = ConcurrentHashMap<String, UsageCourse>()

    private fun getLaunchablePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        return resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private val homeLauncherPackages: Set<String> by lazy {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private val systemOverlayPackages = setOf(
        "com.android.systemui",
        "android",
    )

    private val isSystemCache = ConcurrentHashMap<String, Boolean>()

    /**
     * Keeps only real user apps and named, launchable system apps (e.g., Settings, Phone, Camera).
     * Excludes raw `com.xxx`, `org.xxx`, `android.xxx` labels and non-app system plumbing.
     */
    private fun isVisibleApp(
        packageName: String,
        launchable: Set<String>,
        queryCache: MutableMap<String, Boolean>? = null,
    ): Boolean {
        queryCache?.get(packageName)?.let { return it }
        val visible = computeIsVisibleApp(packageName, launchable)
        if (queryCache != null) queryCache[packageName] = visible
        return visible
    }

    private fun computeIsVisibleApp(packageName: String, launchable: Set<String>): Boolean {
        if (packageName in homeLauncherPackages || packageName in systemOverlayPackages) return false
        val label = resolveAppLabel(packageName).trim()
        if (label.isEmpty()) return false
        if (label.startsWith("com.", ignoreCase = true) ||
            label.startsWith("org.", ignoreCase = true) ||
            label.startsWith("android.", ignoreCase = true)
        ) {
            return false
        }
        if (label.count { it == '.' } >= 2 && !label.contains(' ')) return false

        if (packageName in launchable) return true
        if (packageManager.getLaunchIntentForPackage(packageName) != null) return true

        val isSystem = isSystemCache[packageName] ?: try {
            val info = getApplicationInfoSafe(packageName)
            ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0).also {
                isSystemCache[packageName] = it
            }
        } catch (_: Exception) {
            return false
        }
        // Keep real user-installed apps even if they expose a non-standard entry point
        return !isSystem
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getDeviceLabel(): String {
        val model = Build.MODEL?.trim().orEmpty()
        return model.take(14).uppercase(Locale.US).ifBlank { "ANDROID" }
    }

    suspend fun loadDailyReceipt(
        dayOffsetFromToday: Int,
        preferences: ReceiptPreferences,
    ): DailyReceipt = withContext(Dispatchers.IO) {
        val startCal = ReceiptFormatters.startOfDay(dayOffsetFromToday)
        val startMs = startCal.timeInMillis
        val endMs = ReceiptFormatters.endOfDay(startCal)
        val dateKey = ReceiptFormatters.dateKey(startCal)
        val checkNum = ReceiptFormatters.checkNumber(startCal)

        if (!hasUsageAccess() || usageStatsManager == null || endMs <= startMs) {
            return@withContext DailyReceipt(
                dateKey = dateKey,
                dateMillis = startMs,
                checkNumber = checkNum,
                deviceLabel = getDeviceLabel(),
                pickupCount = 0,
                items = emptyList(),
                totalTimeMs = 0L,
            )
        }

        val excluded = buildExcludedSet(preferences)
        val launchable = getLaunchablePackages()
        val visibilityCache = HashMap<String, Boolean>()
        val eventResult = queryForegroundSessions(startMs, endMs, excluded)

        // Build accurate items from reconstructed UsageEvents sessions
        val eventItemsByPkg = HashMap<String, AppUsageLineItem>()
        for ((pkg, sessions) in eventResult.sessionsByPackage) {
            if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
            val mergedSessions = mergeSessions(sessions)
            val total = mergedSessions.sumOf { it.durationMs }
            if (total < 1_000L) continue
            eventItemsByPkg[pkg] = AppUsageLineItem(
                packageName = pkg,
                appName = resolveAppLabel(pkg),
                totalTimeMs = total,
                openCount = mergedSessions.size,
                course = resolveCourse(pkg),
                sessions = mergedSessions.sortedByDescending { it.startTimeMs },
            )
        }

        // Reconcile against OS INTERVAL_DAILY UsageStats (matches Digital Wellbeing / Settings)
        // to recover any app whose events were truncated, missed, or started outside the buffer.
        val bucketStats = queryDailyBucketTotals(startMs, endMs, excluded)
        var usedFallback = eventItemsByPkg.isEmpty() && bucketStats.isNotEmpty()

        for ((pkg, osTotalMs) in bucketStats) {
            if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
            val existing = eventItemsByPkg[pkg]
            if (existing == null && osTotalMs >= 1_000L) {
                eventItemsByPkg[pkg] = AppUsageLineItem(
                    packageName = pkg,
                    appName = resolveAppLabel(pkg),
                    totalTimeMs = osTotalMs,
                    openCount = 1,
                    course = resolveCourse(pkg),
                    sessions = emptyList(),
                )
                usedFallback = true
            } else if (existing != null && osTotalMs > existing.totalTimeMs + 60_000L) {
                // Only lift strictly lower event totals when the OS bucket started strictly today
                // and recorded meaningfully more time (prevents double-counting midnight rollovers).
                eventItemsByPkg[pkg] = existing.copy(totalTimeMs = osTotalMs)
                usedFallback = true
            }
        }

        val finalItems = eventItemsByPkg.values.sortedByDescending { it.totalTimeMs }
        val totalMs = finalItems.sumOf { it.totalTimeMs }

        DailyReceipt(
            dateKey = dateKey,
            dateMillis = startMs,
            checkNumber = checkNum,
            deviceLabel = getDeviceLabel(),
            pickupCount = eventResult.pickupCount,
            items = finalItems,
            totalTimeMs = totalMs,
            isFallbackEstimate = usedFallback,
        )
    }

    suspend fun loadLedger(
        days: Int,
        preferences: ReceiptPreferences,
    ): List<LedgerDaySummary> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) return@withContext emptyList()
        val excluded = buildExcludedSet(preferences)
        val launchable = getLaunchablePackages()
        val visibilityCache = HashMap<String, Boolean>()
        val result = ArrayList<LedgerDaySummary>(days)
        for (offset in -(days - 1)..0) {
            loadDaySummaryInternal(offset, excluded, launchable, visibilityCache)?.let { result.add(it) }
        }
        result
    }

    suspend fun loadDaySummary(
        dayOffsetFromToday: Int,
        preferences: ReceiptPreferences,
    ): LedgerDaySummary? = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) return@withContext null
        loadDaySummaryInternal(
            dayOffsetFromToday,
            buildExcludedSet(preferences),
            getLaunchablePackages(),
            HashMap(),
        )
    }

    /**
     * Averages real foreground screen time across each hour of day (0..23) over the recent
     * UsageEvents retention window (typically up to ~10 days on Android).
     */
    suspend fun loadHourlyAverageProfile(
        days: Int = 10,
        preferences: ReceiptPreferences,
    ): HourlyUsageProfile = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) return@withContext HourlyUsageProfile()
        val excluded = buildExcludedSet(preferences)
        val launchable = getLaunchablePackages()
        val visibilityCache = HashMap<String, Boolean>()
        val totalsByHour = LongArray(24)
        var sampledDays = 0
        val hourCal = Calendar.getInstance()

        for (offset in -(days - 1)..0) {
            val startCal = ReceiptFormatters.startOfDay(offset)
            val startMs = startCal.timeInMillis
            val endMs = ReceiptFormatters.endOfDay(startCal)
            if (endMs <= startMs) continue

            val eventResult = queryForegroundSessions(startMs, endMs, excluded)
            var dayTotalMs = 0L
            for ((pkg, sessions) in eventResult.sessionsByPackage) {
                if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
                for (session in mergeSessions(sessions)) {
                    var segStart = session.startTimeMs
                    val segEnd = session.endTimeMs
                    while (segStart < segEnd) {
                        hourCal.timeInMillis = segStart
                        val hour = hourCal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                        hourCal.set(Calendar.MINUTE, 0)
                        hourCal.set(Calendar.SECOND, 0)
                        hourCal.set(Calendar.MILLISECOND, 0)
                        hourCal.add(Calendar.HOUR_OF_DAY, 1)
                        val nextHourMs = hourCal.timeInMillis
                        val sliceEnd = minOf(segEnd, nextHourMs)
                        val sliceMs = (sliceEnd - segStart).coerceAtLeast(0L)
                        if (sliceMs > 0L) {
                            totalsByHour[hour] += sliceMs
                            dayTotalMs += sliceMs
                        }
                        segStart = sliceEnd
                    }
                }
            }
            if (dayTotalMs >= 60_000L) {
                sampledDays++
            }
        }

        if (sampledDays == 0) return@withContext HourlyUsageProfile()

        val avgList = List(24) { h -> totalsByHour[h] / sampledDays }
        var peakIdx = 0
        var peakVal = 0L
        for (h in 0 until 24) {
            if (avgList[h] > peakVal) {
                peakVal = avgList[h]
                peakIdx = h
            }
        }
        HourlyUsageProfile(
            avgMsByHour = avgList,
            sampledDays = sampledDays,
            peakHour = if (peakVal > 0L) peakIdx else null,
            peakAvgMs = peakVal,
        )
    }

    /**
     * Aggregates foreground usage per visible app across the last [days] days (used by
     * Weekly & Monthly Closing Statement summary receipts).
     */
    suspend fun loadPeriodTopApps(
        days: Int,
        preferences: ReceiptPreferences,
        limit: Int = 5,
    ): List<PeriodAppStat> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null || days <= 0) return@withContext emptyList()
        val excluded = buildExcludedSet(preferences)
        val launchable = getLaunchablePackages()
        val visibilityCache = HashMap<String, Boolean>()
        val aggregated = HashMap<String, Long>()

        for (offset in -(days - 1)..0) {
            val startCal = ReceiptFormatters.startOfDay(offset)
            val startMs = startCal.timeInMillis
            val endMs = ReceiptFormatters.endOfDay(startCal)
            if (endMs <= startMs) continue

            val dayTotals = HashMap<String, Long>()
            if (offset >= -9) {
                val eventResult = queryForegroundSessions(startMs, endMs, excluded)
                for ((pkg, sessions) in eventResult.sessionsByPackage) {
                    if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
                    val total = mergeSessions(sessions).sumOf { it.durationMs }
                    if (total >= 1_000L) dayTotals[pkg] = total
                }
            }
            val bucketStats = queryDailyBucketTotals(startMs, endMs, excluded)
            for ((pkg, osTotalMs) in bucketStats) {
                if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
                val existing = dayTotals[pkg]
                if (existing == null || osTotalMs > existing + 60_000L) {
                    dayTotals[pkg] = osTotalMs
                }
            }
            for ((pkg, ms) in dayTotals) {
                aggregated[pkg] = (aggregated[pkg] ?: 0L) + ms
            }
        }

        aggregated.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { (pkg, totalMs) ->
                PeriodAppStat(
                    packageName = pkg,
                    appName = resolveAppLabel(pkg),
                    totalTimeMs = totalMs,
                )
            }
    }

    private fun loadDaySummaryInternal(
        offset: Int,
        excluded: Set<String>,
        launchable: Set<String>,
        visibilityCache: MutableMap<String, Boolean>,
    ): LedgerDaySummary? {
        val startCal = ReceiptFormatters.startOfDay(offset)
        val startMs = startCal.timeInMillis
        val endMs = ReceiptFormatters.endOfDay(startCal)
        if (endMs <= startMs) return null

        val totals = HashMap<String, Long>()
        var pickups = 0

        if (offset >= -9) {
            val eventResult = queryForegroundSessions(startMs, endMs, excluded)
            pickups = eventResult.pickupCount
            for ((pkg, sessions) in eventResult.sessionsByPackage) {
                if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
                val total = mergeSessions(sessions).sumOf { it.durationMs }
                if (total >= 1_000L) totals[pkg] = total
            }
        }

        val bucketStats = queryDailyBucketTotals(startMs, endMs, excluded)
        for ((pkg, osTotalMs) in bucketStats) {
            if (pkg in excluded || !isVisibleApp(pkg, launchable, visibilityCache)) continue
            val existing = totals[pkg]
            if (existing == null || osTotalMs > existing + 60_000L) {
                totals[pkg] = osTotalMs
            }
        }

        val topEntry = totals.maxByOrNull { it.value }
        return LedgerDaySummary(
            dateKey = ReceiptFormatters.dateKey(startCal),
            dateMillis = startMs,
            checkNumber = ReceiptFormatters.checkNumber(startCal),
            totalTimeMs = totals.values.sum(),
            itemCount = totals.size,
            pickupCount = pickups,
            topAppName = topEntry?.let { resolveAppLabel(it.key) },
        )
    }

    fun resolveAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val resolved = try {
            val appInfo = getApplicationInfoSafe(packageName)
            packageManager.getApplicationLabel(appInfo).toString().trim()
        } catch (_: Exception) {
            packageName
        }
        labelCache[packageName] = resolved
        return resolved
    }

    fun getAppIconBitmap(packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it }
        return try {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap
            } else {
                val width = drawable.intrinsicWidth.coerceIn(48, 96)
                val height = drawable.intrinsicHeight.coerceIn(48, 96)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
            val img = bitmap.asImageBitmap()
            iconCache[packageName] = img
            img
        } catch (_: Exception) {
            null
        }
    }

    private fun buildExcludedSet(preferences: ReceiptPreferences): Set<String> {
        val base = homeLauncherPackages + systemOverlayPackages + preferences.hiddenPackages
        return if (preferences.includeSelfApp) base else base + context.packageName
    }

    private data class EventQueryResult(
        val sessionsByPackage: Map<String, List<AppSession>>,
        val pickupCount: Int,
    )

    /**
     * Accurately reconstructs foreground app sessions by tracking individual Activity components
     * (`pkg|className`). This prevents an outgoing Activity A's delayed `ACTIVITY_STOPPED` event
     * from prematurely terminating newly resumed Activity B inside the same app (e.g., YouTube,
     * Instagram, WhatsApp, Chrome, Settings).
     */
    private fun queryForegroundSessions(
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String>,
    ): EventQueryResult {
        val manager = usageStatsManager ?: return EventQueryResult(emptyMap(), 0)
        // Look back up to 12 hours before midnight so sessions spanning midnight are captured
        val queryStart = (startMs - 12 * 60 * 60 * 1000L).coerceAtLeast(0L)
        val events = try {
            manager.queryEvents(queryStart, endMs)
        } catch (_: Exception) {
            return EventQueryResult(emptyMap(), 0)
        } ?: return EventQueryResult(emptyMap(), 0)

        val event = UsageEvents.Event()
        // Maps pkg -> (componentKey -> resumedTimestamp)
        val activeComponentsByPkg = HashMap<String, MutableMap<String, Long>>()
        // Maps pkg -> start of current continuous foreground span
        val pkgSpanStart = HashMap<String, Long>()
        val sessionsByPkg = HashMap<String, MutableList<AppSession>>()
        var pickups = 0

        val scratchKeys = ArrayList<String>(4)

        fun closePackageSpan(pkg: String, closeAt: Long) {
            val start = pkgSpanStart.remove(pkg) ?: return
            activeComponentsByPkg.remove(pkg)
            if (pkg !in excludedPackages) {
                recordSession(pkg, start, closeAt, startMs, endMs, sessionsByPkg)
            }
        }

        fun closeAllExcept(keepPkg: String?, closeAt: Long) {
            if (pkgSpanStart.isEmpty()) return
            scratchKeys.clear()
            for (key in pkgSpanStart.keys) {
                if (key != keepPkg) scratchKeys.add(key)
            }
            for (i in 0 until scratchKeys.size) {
                closePackageSpan(scratchKeys[i], closeAt)
            }
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val ts = event.timeStamp
            val pkg = event.packageName ?: continue

            when (event.eventType) {
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    if (ts in startMs..endMs) pickups++
                }

                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (pkg in homeLauncherPackages) {
                        // Returning to the Home launcher closes whatever app was open
                        closeAllExcept(null, ts)
                    } else if (pkg !in systemOverlayPackages) {
                        // Switching to a different app closes previous app's span
                        closeAllExcept(pkg, ts)
                        val comp = "$pkg|${event.className ?: "default"}"
                        val comps = activeComponentsByPkg.getOrPut(pkg) { HashMap() }
                        comps[comp] = ts
                        if (!pkgSpanStart.containsKey(pkg)) {
                            pkgSpanStart[pkg] = ts
                        }
                    }
                    // System UI (notification shade/volume slider) intentionally does NOT close active app
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val comps = activeComponentsByPkg[pkg] ?: continue
                    val comp = "$pkg|${event.className ?: "default"}"
                    if (comps.remove(comp) != null && comps.isEmpty()) {
                        // Only close the app's session when its LAST active activity paused/stopped
                        closePackageSpan(pkg, ts)
                    }
                }

                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> {
                    closeAllExcept(null, ts)
                }
            }
        }

        // Any app still in the foreground right now stays open until endMs (cap at 12h safety)
        for ((pkg, start) in pkgSpanStart) {
            if (pkg in excludedPackages) continue
            val cappedEnd = minOf(endMs, start + 12 * 60 * 60 * 1000L)
            if (cappedEnd > start) {
                recordSession(pkg, start, cappedEnd, startMs, endMs, sessionsByPkg)
            }
        }

        return EventQueryResult(sessionsByPkg, pickups)
    }

    private fun recordSession(
        pkg: String,
        rawStart: Long,
        rawEnd: Long,
        dayStart: Long,
        dayEnd: Long,
        out: MutableMap<String, MutableList<AppSession>>,
    ) {
        val clippedStart = maxOf(rawStart, dayStart)
        val clippedEnd = minOf(rawEnd, dayEnd)
        val duration = clippedEnd - clippedStart
        if (duration < 1_000L || duration > 16 * 60 * 60 * 1000L) return
        val list = out.getOrPut(pkg) { mutableListOf() }
        list.add(AppSession(clippedStart, clippedEnd))
    }

    private fun mergeSessions(raw: List<AppSession>): List<AppSession> {
        if (raw.size <= 1) return raw
        val sorted = raw.sortedBy { it.startTimeMs }
        val merged = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val prev = merged.last()
            val cur = sorted[i]
            // Merge overlapping or contiguous micro-transitions within 3 seconds
            if (cur.startTimeMs <= prev.endTimeMs + 3_000L) {
                merged[merged.lastIndex] = AppSession(
                    startTimeMs = prev.startTimeMs,
                    endTimeMs = maxOf(prev.endTimeMs, cur.endTimeMs),
                )
            } else {
                merged.add(cur)
            }
        }
        return merged
    }

    /**
     * Reads OS-aggregated daily foreground totals (`totalTimeInForeground`) strictly for buckets
     * that were actually used inside [startMs, endMs] and started within the same day window.
     */
    private fun queryDailyBucketTotals(
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String>,
    ): Map<String, Long> {
        val manager = usageStatsManager ?: return emptyMap()
        val stats: List<UsageStats> = try {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
        } catch (_: Exception) {
            emptyList()
        } ?: emptyList()

        val merged = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (pkg in excludedPackages) continue
            // Ensure bucket was genuinely active on this day (prevents pulling yesterday's rollover)
            if (stat.lastTimeUsed < startMs) continue
            if (stat.firstTimeStamp < startMs - 6 * 60 * 60 * 1000L) continue
            val fg = stat.totalTimeInForeground
            if (fg >= 1_000L) {
                merged[pkg] = maxOf(merged[pkg] ?: 0L, fg)
            }
        }
        return merged
    }

    private fun resolveCourse(packageName: String): UsageCourse {
        courseCache[packageName]?.let { return it }
        val lower = packageName.lowercase(Locale.US)
        val course = when {
            lower.containsAny(
                "messaging", "mms", "dialer", "phone", "whatsapp", "telegram",
                "signal", "discord", "slack", "teams", "gmail", "mail", "outlook",
                "messenger", "messages", "contacts", "meet", "zoom", "skype"
            ) -> UsageCourse.APPETIZERS

            lower.containsAny(
                "youtube", "netflix", "tiktok", "instagram", "facebook", "twitter",
                "reddit", "snapchat", "twitch", "spotify", "music", "pinterest",
                "threads", "bluesky", "hulu", "disney", "max", "primevideo", "game"
            ) -> UsageCourse.MAINS

            lower.containsAny(
                "chrome", "firefox", "browser", "docs", "sheets", "slides", "drive",
                "notion", "notes", "keep", "calendar", "maps", "news", "kindle",
                "medium", "github", "vscode", "camera", "photos", "gallery", "pdf"
            ) -> UsageCourse.SIDES

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                try {
                    when (getApplicationInfoSafe(packageName).category) {
                        ApplicationInfo.CATEGORY_SOCIAL,
                        ApplicationInfo.CATEGORY_VIDEO,
                        ApplicationInfo.CATEGORY_AUDIO,
                        ApplicationInfo.CATEGORY_GAME -> UsageCourse.MAINS
                        ApplicationInfo.CATEGORY_NEWS,
                        ApplicationInfo.CATEGORY_PRODUCTIVITY,
                        ApplicationInfo.CATEGORY_IMAGE,
                        ApplicationInfo.CATEGORY_MAPS -> UsageCourse.SIDES
                        else -> UsageCourse.HOUSE
                    }
                } catch (_: Exception) {
                    UsageCourse.HOUSE
                }
            }

            else -> UsageCourse.HOUSE
        }
        courseCache[packageName] = course
        return course
    }

    private fun getApplicationInfoSafe(packageName: String): ApplicationInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
