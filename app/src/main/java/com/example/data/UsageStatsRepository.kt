package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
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

    private val launchablePackages: Set<String> by lazy {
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
        resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private val launcherPackages: Set<String> by lazy {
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
        resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet() + setOf(
            "com.android.systemui",
            "android",
        )
    }

    /**
     * Keeps only real user apps and named, launchable system apps (e.g. Settings, Phone, Camera).
     * Excludes raw `com.xxx` fallback labels and internal background system packages.
     */
    private fun isVisibleApp(packageName: String): Boolean {
        if (packageName in launcherPackages) return false
        val label = resolveAppLabel(packageName).trim()
        if (label.isEmpty()) return false
        if (label.startsWith("com.", ignoreCase = true) ||
            label.startsWith("org.", ignoreCase = true) ||
            label.startsWith("android.", ignoreCase = true)
        ) {
            return false
        }
        // Reject raw dotted package names that slipped through as labels
        if (label.count { it == '.' } >= 2 && !label.contains(' ')) return false

        // Keep if it is a launchable app OR explicitly resolved as a real user app / named system app
        if (packageName in launchablePackages) return true

        return try {
            val info = getApplicationInfoSafe(packageName)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            // Non-launchable pure system components are excluded; user apps with real names are kept
            !isSystem || isUpdatedSystem && packageManager.getLaunchIntentForPackage(packageName) != null
        } catch (_: Exception) {
            false
        }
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
        val eventResult = queryForegroundSessions(startMs, endMs, excluded)

        val (items, isFallback) = if (eventResult.sessionsByPackage.isNotEmpty()) {
            val built = eventResult.sessionsByPackage.entries.mapNotNull { (pkg, sessions) ->
                if (!isVisibleApp(pkg)) return@mapNotNull null
                val total = sessions.sumOf { it.durationMs }
                if (total < 1_000L) return@mapNotNull null
                AppUsageLineItem(
                    packageName = pkg,
                    appName = resolveAppLabel(pkg),
                    totalTimeMs = total,
                    openCount = sessions.size,
                    course = resolveCourse(pkg),
                    sessions = sessions.sortedByDescending { it.startTimeMs },
                )
            }.sortedByDescending { it.totalTimeMs }
            built to false
        } else {
            val fallback = queryDailyAggregateFallback(startMs, endMs, excluded)
                .filter { isVisibleApp(it.packageName) }
            fallback to fallback.isNotEmpty()
        }

        val totalMs = items.sumOf { it.totalTimeMs }

        DailyReceipt(
            dateKey = dateKey,
            dateMillis = startMs,
            checkNumber = checkNum,
            deviceLabel = getDeviceLabel(),
            pickupCount = eventResult.pickupCount,
            items = items,
            totalTimeMs = totalMs,
            isFallbackEstimate = isFallback,
        )
    }

    suspend fun loadLedger(
        days: Int,
        preferences: ReceiptPreferences,
    ): List<LedgerDaySummary> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) return@withContext emptyList()
        val excluded = buildExcludedSet(preferences)
        val result = mutableListOf<LedgerDaySummary>()
        for (offset in -(days - 1)..0) {
            loadDaySummaryInternal(offset, excluded)?.let { result.add(it) }
        }
        result
    }

    suspend fun loadDaySummary(
        dayOffsetFromToday: Int,
        preferences: ReceiptPreferences,
    ): LedgerDaySummary? = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || usageStatsManager == null) return@withContext null
        loadDaySummaryInternal(dayOffsetFromToday, buildExcludedSet(preferences))
    }

    private fun loadDaySummaryInternal(
        offset: Int,
        excluded: Set<String>,
    ): LedgerDaySummary? {
        val startCal = ReceiptFormatters.startOfDay(offset)
        val startMs = startCal.timeInMillis
        val endMs = ReceiptFormatters.endOfDay(startCal)
        if (endMs <= startMs) return null
        // Use granular events for recent 9 days; use faster INTERVAL_DAILY aggregate for older days
        val eventResult = if (offset >= -9) {
            queryForegroundSessions(startMs, endMs, excluded)
        } else {
            EventQueryResult(emptyMap(), 0)
        }
        val totals = if (eventResult.sessionsByPackage.isNotEmpty()) {
            eventResult.sessionsByPackage
                .filterKeys { isVisibleApp(it) }
                .mapValues { (_, list) -> list.sumOf { it.durationMs } }
                .filterValues { it >= 1_000L }
        } else {
            queryDailyAggregateFallback(startMs, endMs, excluded)
                .filter { isVisibleApp(it.packageName) }
                .associate { it.packageName to it.totalTimeMs }
        }
        val topEntry = totals.maxByOrNull { it.value }
        return LedgerDaySummary(
            dateKey = ReceiptFormatters.dateKey(startCal),
            dateMillis = startMs,
            checkNumber = ReceiptFormatters.checkNumber(startCal),
            totalTimeMs = totals.values.sum(),
            itemCount = totals.size,
            pickupCount = eventResult.pickupCount,
            topAppName = topEntry?.let { resolveAppLabel(it.key) },
        )
    }

    fun resolveAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val resolved = try {
            val appInfo = getApplicationInfoSafe(packageName)
            packageManager.getApplicationLabel(appInfo).toString().trim()
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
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
        val base = launcherPackages + preferences.hiddenPackages
        return if (preferences.includeSelfApp) base else base + context.packageName
    }

    private data class EventQueryResult(
        val sessionsByPackage: Map<String, List<AppSession>>,
        val pickupCount: Int,
    )

    private fun queryForegroundSessions(
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String>,
    ): EventQueryResult {
        val manager = usageStatsManager ?: return EventQueryResult(emptyMap(), 0)
        // Look slightly before midnight so sessions spanning midnight aren't lost
        val queryStart = (startMs - 4 * 60 * 60 * 1000L).coerceAtLeast(0L)
        val events = try {
            manager.queryEvents(queryStart, endMs)
        } catch (_: Exception) {
            return EventQueryResult(emptyMap(), 0)
        } ?: return EventQueryResult(emptyMap(), 0)

        val event = UsageEvents.Event()
        val activeStarts = HashMap<String, Long>()
        val sessionsByPkg = HashMap<String, MutableList<AppSession>>()
        var pickups = 0

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val ts = event.timeStamp
            val pkg = event.packageName ?: continue

            when (event.eventType) {
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    if (ts in startMs..endMs) pickups++
                }

                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (pkg !in excludedPackages) {
                        // Close any previously dangling session on another package safely
                        if (activeStarts.isNotEmpty() && !activeStarts.containsKey(pkg)) {
                            activeStarts.entries.toList().forEach { (openPkg, openStart) ->
                                recordSession(openPkg, openStart, ts, startMs, endMs, sessionsByPkg)
                                activeStarts.remove(openPkg)
                            }
                        }
                        if (!activeStarts.containsKey(pkg)) {
                            activeStarts[pkg] = ts
                        }
                    } else {
                        // Entering launcher/system UI closes current foreground app
                        activeStarts.entries.toList().forEach { (openPkg, openStart) ->
                            recordSession(openPkg, openStart, ts, startMs, endMs, sessionsByPkg)
                            activeStarts.remove(openPkg)
                        }
                    }
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val openStart = activeStarts.remove(pkg)
                    if (openStart != null) {
                        recordSession(pkg, openStart, ts, startMs, endMs, sessionsByPkg)
                    }
                }

                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    activeStarts.entries.toList().forEach { (openPkg, openStart) ->
                        recordSession(openPkg, openStart, ts, startMs, endMs, sessionsByPkg)
                        activeStarts.remove(openPkg)
                    }
                }
            }
        }

        // Cap any still-open foreground app at endMs (only realistic if within 2 hours of endMs)
        activeStarts.forEach { (openPkg, openStart) ->
            val cappedEnd = minOf(endMs, openStart + 2 * 60 * 60 * 1000L)
            if (cappedEnd > openStart) {
                recordSession(openPkg, openStart, cappedEnd, startMs, endMs, sessionsByPkg)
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
        // Ignore ultra-short phantom flickers (< 1s) or impossible glitches (> 12h single session)
        if (duration < 1_000L || duration > 12 * 60 * 60 * 1000L) return
        val list = out.getOrPut(pkg) { mutableListOf() }
        // Merge consecutive micro-transitions of the same app within 3 seconds
        val last = list.lastOrNull()
        if (last != null && clippedStart - last.endTimeMs in 0L..3_000L) {
            list[list.lastIndex] = AppSession(last.startTimeMs, clippedEnd)
        } else {
            list.add(AppSession(clippedStart, clippedEnd))
        }
    }

    private fun queryDailyAggregateFallback(
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String>,
    ): List<AppUsageLineItem> {
        val manager = usageStatsManager ?: return emptyList()
        val stats = try {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
        } catch (_: Exception) {
            emptyList()
        } ?: emptyList()

        val merged = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (pkg in excludedPackages) continue
            val fg = stat.totalTimeInForeground
            if (fg >= 1_000L) {
                merged[pkg] = maxOf(merged[pkg] ?: 0L, fg)
            }
        }

        return merged.entries.map { (pkg, totalMs) ->
            AppUsageLineItem(
                packageName = pkg,
                appName = resolveAppLabel(pkg),
                totalTimeMs = totalMs,
                openCount = 1,
                course = resolveCourse(pkg),
                sessions = emptyList(),
            )
        }.sortedByDescending { it.totalTimeMs }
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
