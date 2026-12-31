package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DurationFormat
import com.example.data.HourlyUsageProfile
import com.example.data.LedgerDaySummary
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.StreakInsights
import com.example.data.WeekdayUsageStat
import com.example.ui.components.PermissionCheckCard
import com.example.ui.components.ReceiptDashedDivider
import com.example.ui.components.ReceiptDoubleDivider
import com.example.ui.components.ReceiptPaperSheet
import com.example.ui.components.TabletopBackground
import com.example.ui.components.VintageRubberStamp
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.frost

@Composable
fun StreakScreen(
    hasUsageAccess: Boolean,
    isLoading: Boolean,
    insights: StreakInsights?,
    preferences: ReceiptPreferences,
    onBack: () -> Unit,
    onOpenDayMillis: (Long) -> Unit,
    onOpenFreezeSheet: () -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val palette = LocalReceiptPalette.current
    val budgetMs = preferences.dailyBudgetMinutes * 60_000L
    val capFormatted = ReceiptFormatters.formatMinutesBudget(preferences.dailyBudgetMinutes)

    TabletopBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("streak_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = palette.ink,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.streak_page_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.streak_page_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!hasUsageAccess) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    PermissionCheckCard(
                        onGrantAccess = onGrantAccess,
                        modifier = Modifier.widthIn(max = 480.dp),
                    )
                }
            } else if (isLoading && insights == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.ink)
                }
            } else {
                val data = insights ?: StreakInsights()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Hero Streak Stamp Sheet
                    item {
                        StreakHeroReceiptCard(
                            insights = data,
                            budgetMs = budgetMs,
                            capFormatted = capFormatted,
                            durationFormat = preferences.durationFormat,
                            onOpenFreezeSheet = onOpenFreezeSheet,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .testTag("streak_hero_card"),
                        )
                    }

                    // All-Time Extremes Card (Highest / Lowest / Overall Avg)
                    item {
                        ExtremesSummaryCard(
                            insights = data,
                            budgetMs = budgetMs,
                            capFormatted = capFormatted,
                            durationFormat = preferences.durationFormat,
                            onOpenDayMillis = onOpenDayMillis,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .testTag("streak_extremes_card"),
                        )
                    }

                    // Heavy Usage Time (based on average hourly UsageEvents)
                    item {
                        HeavyUsageTimeCard(
                            hourlyProfile = data.hourlyProfile,
                            durationFormat = preferences.durationFormat,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .testTag("streak_heavy_time_card"),
                        )
                    }

                    // Heavy Usage Day (based on average by weekday across all saved days)
                    item {
                        HeavyUsageDayCard(
                            weekdayStats = data.weekdayStats,
                            heaviestWeekday = data.heaviestWeekday,
                            budgetMs = budgetMs,
                            durationFormat = preferences.durationFormat,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .testTag("streak_heavy_day_card"),
                        )
                    }

                    item { Spacer(modifier = Modifier.height(14.dp)) }
                }
            }
        }
    }
}

@Composable
private fun StreakHeroReceiptCard(
    insights: StreakInsights,
    budgetMs: Long,
    capFormatted: String,
    durationFormat: DurationFormat,
    onOpenFreezeSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val streak = insights.streak
    val accent = when {
        streak.isFrozenToday -> palette.frost
        streak.todayExceeded -> palette.crimson
        streak.currentDays >= 7 -> palette.amber
        streak.currentDays > 0 -> palette.sage
        else -> palette.inkMuted
    }
    val stampText = when {
        streak.isFrozenToday -> "❄ ${stringResource(R.string.freeze_stamp_today)}"
        streak.todayExceeded -> stringResource(R.string.streak_stamp_reset)
        streak.currentDays == 0 -> stringResource(R.string.receipt_stamp_empty)
        streak.currentDays == 1 -> stringResource(R.string.streak_stamp_single)
        else -> stringResource(R.string.streak_stamp_label, streak.currentDays)
    }
    val longestRange = if (insights.longestStreakStartMillis != null && insights.longestStreakEndMillis != null) {
        val start = ReceiptFormatters.shortMonthDay(insights.longestStreakStartMillis)
        val end = ReceiptFormatters.shortMonthDay(insights.longestStreakEndMillis)
        if (start == end) start else "$start – $end"
    } else null
    val ratePct = if (insights.totalActiveDays > 0) {
        (insights.onBudgetDays * 100) / insights.totalActiveDays
    } else 0
    val passesLeft = (streak.maxFreezesPerWeek - streak.freezesUsedLast7Days).coerceAtLeast(0)

    ReceiptPaperSheet(modifier = modifier, elevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.streak_card_title),
                style = ReceiptTextStyles.ColumnHeader,
                color = palette.inkMuted,
            )
            Spacer(modifier = Modifier.height(12.dp))
            VintageRubberStamp(
                text = stampText,
                color = accent,
                rotationDegrees = if (streak.todayExceeded && !streak.isFrozenToday) 5f else -5f,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    streak.isFrozenToday -> stringResource(R.string.freeze_card_note)
                    streak.todayExceeded -> stringResource(R.string.streak_card_reset, capFormatted)
                    streak.currentDays == 0 -> stringResource(R.string.streak_card_empty, capFormatted)
                    streak.currentDays == 1 -> stringResource(R.string.streak_card_active_single, capFormatted)
                    else -> stringResource(R.string.streak_card_active, streak.currentDays, capFormatted)
                },
                style = ReceiptTextStyles.Meta,
                color = palette.ink,
                textAlign = TextAlign.Center,
            )
            if (streak.frozenDaysInCurrentStreak > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.freeze_streak_count_note,
                        streak.frozenDaysInCurrentStreak,
                    ),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.frost,
                    textAlign = TextAlign.Center,
                )
            } else if (streak.currentDays > 0 && !streak.includesToday && !streak.todayExceeded) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.streak_card_through_yesterday, capFormatted),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkFaint,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onOpenFreezeSheet,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (streak.isFrozenToday) palette.frost.copy(alpha = 0.16f) else palette.frost,
                    contentColor = if (streak.isFrozenToday) palette.frost else palette.paper,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("streak_freeze_open_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AcUnit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        when {
                            streak.isFrozenToday -> R.string.freeze_action_frozen
                            streak.todayExceeded -> R.string.freeze_action_save
                            else -> R.string.freeze_action_button
                        }
                    ),
                    style = ReceiptTextStyles.Meta,
                )
            }
            if (!streak.isFrozenToday) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (passesLeft > 0) {
                        stringResource(R.string.freeze_quota_fmt, passesLeft, streak.maxFreezesPerWeek)
                    } else {
                        stringResource(R.string.freeze_quota_empty)
                    },
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            ReceiptDoubleDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StreakKpiBox(
                    label = stringResource(R.string.streak_page_current_label),
                    value = stringResource(R.string.streak_page_days_count_fmt, streak.currentDays),
                    valueColor = accent,
                    modifier = Modifier.weight(1f),
                )
                StreakKpiBox(
                    label = stringResource(R.string.streak_page_longest_label),
                    value = stringResource(R.string.streak_page_days_count_fmt, streak.bestDays),
                    subValue = longestRange,
                    valueColor = if (streak.bestDays >= 7) palette.amber else palette.sage,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StreakKpiBox(
                    label = stringResource(R.string.streak_page_on_budget_rate),
                    value = if (insights.totalActiveDays > 0) {
                        "$ratePct% (${insights.onBudgetDays}/${insights.totalActiveDays})"
                    } else "—",
                    valueColor = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                StreakKpiBox(
                    label = stringResource(R.string.streak_page_avg_label),
                    value = if (insights.totalActiveDays > 0) {
                        ReceiptFormatters.formatDuration(insights.overallAvgMs, durationFormat, false)
                    } else "—",
                    subValue = if (insights.totalActiveDays > 0) {
                        stringResource(
                            if (insights.overallAvgMs <= budgetMs) R.string.streak_page_under_cap_fmt
                            else R.string.streak_page_over_cap_fmt,
                            capFormatted,
                        )
                    } else null,
                    valueColor = if (insights.totalActiveDays > 0 && insights.overallAvgMs > budgetMs) {
                        palette.crimson
                    } else palette.sage,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.streak_page_analyzed_days, insights.totalActiveDays),
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StreakKpiBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    subValue: String? = null,
) {
    val palette = LocalReceiptPalette.current
    Column(
        modifier = modifier
            .background(palette.paperSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = ReceiptTextStyles.FooterFinePrint,
            color = palette.inkFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = ReceiptTextStyles.LineItemBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subValue.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subValue,
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExtremesSummaryCard(
    insights: StreakInsights,
    budgetMs: Long,
    capFormatted: String,
    durationFormat: DurationFormat,
    onOpenDayMillis: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.paper,
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.streak_page_extremes_title),
                style = ReceiptTextStyles.CourseHeader,
                color = palette.amber,
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (insights.highestDay == null && insights.lowestDay == null) {
                Text(
                    text = stringResource(R.string.streak_page_no_records),
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                )
            } else {
                insights.highestDay?.let { high ->
                    ExtremeDayRow(
                        label = stringResource(R.string.streak_page_highest_label),
                        icon = Icons.AutoMirrored.Outlined.TrendingUp,
                        accent = palette.crimson,
                        day = high,
                        durationFormat = durationFormat,
                        onClick = { onOpenDayMillis(high.dateMillis) },
                        testTag = "streak_highest_day_row",
                    )
                }
                if (insights.highestDay != null && insights.lowestDay != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                    Spacer(modifier = Modifier.height(6.dp))
                }
                insights.lowestDay?.let { low ->
                    ExtremeDayRow(
                        label = stringResource(R.string.streak_page_lowest_label),
                        icon = Icons.AutoMirrored.Outlined.TrendingDown,
                        accent = palette.sage,
                        day = low,
                        durationFormat = durationFormat,
                        onClick = { onOpenDayMillis(low.dateMillis) },
                        testTag = "streak_lowest_day_row",
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtremeDayRow(
    label: String,
    icon: ImageVector,
    accent: Color,
    day: LedgerDaySummary,
    durationFormat: DurationFormat,
    onClick: () -> Unit,
    testTag: String,
) {
    val palette = LocalReceiptPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = ReceiptTextStyles.FooterFinePrint,
                color = accent,
            )
            Text(
                text = "${ReceiptFormatters.displayDate(day.dateMillis)} · ${day.checkNumber}",
                style = ReceiptTextStyles.LineItemBold,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val metaText = if (!day.topAppName.isNullOrBlank()) {
                "${stringResource(R.string.streak_page_top_app_fmt, day.topAppName)} · ${stringResource(R.string.streak_page_tap_to_view)}"
            } else {
                stringResource(R.string.streak_page_tap_to_view)
            }
            Text(
                text = metaText,
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = ReceiptFormatters.formatDuration(day.totalTimeMs, durationFormat, false),
            style = ReceiptTextStyles.TotalDueValue,
            color = accent,
        )
    }
}

@Composable
private fun HeavyUsageTimeCard(
    hourlyProfile: HourlyUsageProfile,
    durationFormat: DurationFormat,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.paper,
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.streak_page_heavy_time_title),
                        style = ReceiptTextStyles.CourseHeader,
                        color = palette.amber,
                    )
                }
                if (hourlyProfile.hasData) {
                    Text(
                        text = stringResource(
                            R.string.streak_page_peak_avg_fmt,
                            ReceiptFormatters.formatDuration(hourlyProfile.peakAvgMs, durationFormat, false),
                        ),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.crimson,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (!hourlyProfile.hasData || hourlyProfile.peakHour == null) {
                Text(
                    text = stringResource(R.string.streak_page_heavy_time_empty),
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                )
            } else {
                Text(
                    text = ReceiptFormatters.hourWindowLabel(hourlyProfile.peakHour),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.ink,
                )
                Text(
                    text = stringResource(R.string.streak_page_heavy_time_sub, hourlyProfile.sampledDays),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkMuted,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val maxHourMs = remember(hourlyProfile.avgMsByHour) {
                    maxOf(hourlyProfile.avgMsByHour.maxOrNull() ?: 0L, 60_000L).toFloat()
                }
                val peakHour = hourlyProfile.peakHour
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .drawWithCache {
                            val gap = 2.5.dp.toPx()
                            val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            val trackColor = palette.barTrack
                            val normalColor = palette.sage.copy(alpha = 0.72f)
                            val heavyColor = palette.amber
                            val peakColor = palette.crimson
                            val heavyThreshold = maxHourMs * 0.7f
                            onDrawBehind {
                                val count = hourlyProfile.avgMsByHour.size
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                                for (h in 0 until count) {
                                    val x = h * (barW + gap)
                                    drawRoundRect(trackColor, Offset(x, 0f), Size(barW, size.height), corner)
                                    val ms = hourlyProfile.avgMsByHour[h]
                                    if (ms > 0L) {
                                        val bh = (ms / maxHourMs).coerceIn(0.04f, 1f) * size.height
                                        val c = when {
                                            h == peakHour -> peakColor
                                            ms >= heavyThreshold -> heavyColor
                                            else -> normalColor
                                        }
                                        drawRoundRect(c, Offset(x, size.height - bh), Size(barW, bh), corner)
                                    }
                                }
                            }
                        }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("12a", "6a", "12p", "6p", "11p").forEach { lbl ->
                        Text(
                            text = lbl,
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.inkFaint,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeavyUsageDayCard(
    weekdayStats: List<WeekdayUsageStat>,
    heaviestWeekday: WeekdayUsageStat?,
    budgetMs: Long,
    durationFormat: DurationFormat,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.paper,
        shadowElevation = 3.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.streak_page_heavy_day_title),
                        style = ReceiptTextStyles.CourseHeader,
                        color = palette.amber,
                    )
                }
                if (heaviestWeekday != null) {
                    Text(
                        text = stringResource(
                            R.string.streak_page_peak_avg_fmt,
                            ReceiptFormatters.formatDuration(heaviestWeekday.avgMs, durationFormat, false),
                        ),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.crimson,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (heaviestWeekday == null || weekdayStats.isEmpty()) {
                Text(
                    text = stringResource(R.string.streak_page_heavy_day_empty),
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                )
            } else {
                Text(
                    text = heaviestWeekday.fullLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.ink,
                )
                Text(
                    text = stringResource(R.string.streak_page_heavy_day_sub),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkMuted,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val maxDayMs = remember(weekdayStats, budgetMs) {
                    maxOf(budgetMs, weekdayStats.maxOfOrNull { it.avgMs } ?: 0L, 60_000L) * 1.15f
                }
                val heaviestDow = heaviestWeekday.dayOfWeek
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .drawWithCache {
                            val gap = 10.dp.toPx()
                            val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            val budgetStroke = 1.4.dp.toPx()
                            val budgetColor = palette.amber.copy(alpha = 0.85f)
                            val trackColor = palette.barTrack
                            val peakColor = palette.crimson
                            val overColor = palette.amber
                            val underColor = palette.sage
                            onDrawBehind {
                                val count = weekdayStats.size
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                                val budgetY = size.height - (budgetMs / maxDayMs).coerceIn(0f, 1f) * size.height
                                drawLine(budgetColor, Offset(0f, budgetY), Offset(size.width, budgetY), budgetStroke, pathEffect = dashEffect)
                                for (i in weekdayStats.indices) {
                                    val stat = weekdayStats[i]
                                    val x = i * (barW + gap)
                                    drawRoundRect(trackColor, Offset(x, 0f), Size(barW, size.height), corner)
                                    if (stat.avgMs > 0L) {
                                        val bh = (stat.avgMs / maxDayMs).coerceIn(0.03f, 1f) * size.height
                                        val color = when {
                                            stat.dayOfWeek == heaviestDow -> peakColor
                                            stat.avgMs > budgetMs -> overColor
                                            else -> underColor
                                        }
                                        drawRoundRect(color, Offset(x, size.height - bh), Size(barW, bh), corner)
                                    }
                                }
                            }
                        }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    weekdayStats.forEach { stat ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stat.shortLabel,
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = if (stat.dayOfWeek == heaviestDow) palette.crimson else palette.inkMuted,
                                maxLines = 1,
                            )
                            Text(
                                text = if (stat.avgMs > 0L) {
                                    ReceiptFormatters.formatDuration(stat.avgMs, durationFormat, false)
                                } else "—",
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkFaint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
