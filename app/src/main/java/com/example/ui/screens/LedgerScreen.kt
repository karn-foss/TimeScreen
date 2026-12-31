package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DurationFormat
import com.example.data.LedgerDaySummary
import com.example.data.LedgerFilter
import com.example.data.MonthlyLedgerSummary
import com.example.data.OnBudgetStreak
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.WeekOverWeekComparison
import com.example.ui.components.PermissionCheckCard
import com.example.ui.components.ReceiptDashedDivider
import com.example.ui.components.ReceiptDoubleDivider
import com.example.ui.components.ReceiptPaperSheet
import com.example.ui.components.TabletopBackground
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.frost
import kotlin.math.abs

@Composable
fun LedgerScreen(
    hasUsageAccess: Boolean,
    isLoading: Boolean,
    isSharingStatement: Boolean,
    selectedFilter: LedgerFilter,
    days: List<LedgerDaySummary>,
    months: List<MonthlyLedgerSummary>,
    archivedDaysCount: Int,
    todayComparison: WeekOverWeekComparison?,
    onBudgetStreak: OnBudgetStreak,
    preferences: ReceiptPreferences,
    onFilterChange: (LedgerFilter) -> Unit,
    onOpenDayOffset: (Int) -> Unit,
    onShareStatement: () -> Unit,
    onOpenFreezeSheet: () -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val budgetMs = preferences.dailyBudgetMinutes * 60_000L

    TabletopBackground(modifier = modifier) {
        if (!hasUsageAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                PermissionCheckCard(
                    onGrantAccess = onGrantAccess,
                    modifier = Modifier.widthIn(max = 480.dp),
                )
            }
            return@TabletopBackground
        }

        val stats = remember(days, budgetMs) {
            var total = 0L
            var active = 0
            var onBudget = 0
            var peak: LedgerDaySummary? = null
            for (d in days) {
                total += d.totalTimeMs
                if (d.totalTimeMs > 0L) {
                    active++
                    if (d.totalTimeMs <= budgetMs) onBudget++
                }
                if (peak == null || d.totalTimeMs > peak.totalTimeMs) peak = d
            }
            object {
                val totalMs = total
                val activeCount = active
                val avgMs = if (active > 0) total / active else 0L
                val onBudgetCount = onBudget
                val peakDay = peak
            }
        }
        val totalMs = stats.totalMs
        val avgMs = stats.avgMs
        val onBudgetCount = stats.onBudgetCount
        val activeTotalDays = stats.activeCount
        val peakDay = stats.peakDay
        val reversedDays = remember(days) { days.asReversed() }
        val reversedMonths = remember(months) { months.asReversed() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.paper.copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_archive_badge, archivedDaysCount),
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.sage,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.ledger_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Weekly / Monthly / 1-Year filter chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            LedgerFilter.WEEKLY to R.string.ledger_range_weekly,
                            LedgerFilter.MONTHLY to R.string.ledger_range_monthly,
                            LedgerFilter.YEARLY to R.string.ledger_range_yearly,
                        ).forEach { (filter, labelRes) ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onFilterChange(filter) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.ink,
                                    selectedLabelColor = palette.paper,
                                ),
                                modifier = Modifier.testTag("ledger_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // On-Budget Streak stamped banner
            item {
                LedgerStreakCard(
                    streak = onBudgetStreak,
                    budgetMinutes = preferences.dailyBudgetMinutes,
                    onOpenFreezeSheet = onOpenFreezeSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .testTag("ledger_streak_card"),
                )
            }

            // Week-over-Week quick comparison banner
            if (todayComparison != null && todayComparison.hasBaseline) {
                item {
                    val pct = todayComparison.percentDiff ?: 0
                    val accent = when {
                        pct > 0 -> palette.crimson
                        pct < 0 -> palette.sage
                        else -> palette.amber
                    }
                    val copy = when {
                        pct > 0 -> stringResource(R.string.comparison_more, pct)
                        pct < 0 -> stringResource(R.string.comparison_less, abs(pct))
                        else -> stringResource(R.string.comparison_same)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.paper,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("ledger_comparison_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        R.string.comparison_label,
                                        todayComparison.lastWeekDayName,
                                    ),
                                    style = ReceiptTextStyles.CourseHeader,
                                    color = palette.inkMuted,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = copy,
                                    style = ReceiptTextStyles.Meta,
                                    color = accent,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    pct > 0 -> "▲ +$pct%"
                                    pct < 0 -> "▼ $pct%"
                                    else -> "= 0%"
                                },
                                style = ReceiptTextStyles.LineItemBold,
                                color = accent,
                            )
                        }
                    }
                }
            }

            if (isLoading && days.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = palette.ink)
                    }
                }
            } else {
                // Summary Ticket + Adaptive Chart (Weekly / Monthly / 1-Year)
                item {
                    ReceiptPaperSheet(
                        modifier = Modifier.widthIn(max = 560.dp),
                        elevation = 8.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                        ) {
                            val chartTitleRes = when (selectedFilter) {
                                LedgerFilter.WEEKLY -> R.string.ledger_chart_title_weekly
                                LedgerFilter.MONTHLY -> R.string.ledger_chart_title_monthly
                                LedgerFilter.YEARLY -> R.string.ledger_chart_title_yearly
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(chartTitleRes),
                                    style = ReceiptTextStyles.ColumnHeader,
                                    color = palette.inkMuted,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (selectedFilter != LedgerFilter.YEARLY) {
                                    TextButton(
                                        onClick = onShareStatement,
                                        enabled = !isSharingStatement && activeTotalDays > 0,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("share_statement_button"),
                                    ) {
                                        if (isSharingStatement) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = palette.ink,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.IosShare,
                                                contentDescription = null,
                                                tint = if (activeTotalDays > 0) palette.ink else palette.inkFaint,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.action_share_statement),
                                            style = ReceiptTextStyles.FooterFinePrint,
                                            color = if (activeTotalDays > 0) palette.ink else palette.inkFaint,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            if (selectedFilter == LedgerFilter.YEARLY) {
                                YearlyMonthlyBarChart(
                                    months = months,
                                    budgetMs = budgetMs,
                                    durationFormat = preferences.durationFormat,
                                )
                            } else {
                                DailyLedgerBarChart(
                                    days = days,
                                    budgetMs = budgetMs,
                                    durationFormat = preferences.durationFormat,
                                    isMonthly = selectedFilter == LedgerFilter.MONTHLY,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            ReceiptDoubleDivider()
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LedgerKpiCell(
                                    label = stringResource(R.string.ledger_total),
                                    value = ReceiptFormatters.formatDuration(
                                        totalMs,
                                        preferences.durationFormat,
                                        showSecondsWhenTiny = false,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                LedgerKpiCell(
                                    label = stringResource(R.string.ledger_average),
                                    value = ReceiptFormatters.formatDuration(
                                        avgMs,
                                        preferences.durationFormat,
                                        showSecondsWhenTiny = false,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LedgerKpiCell(
                                    label = stringResource(R.string.ledger_under_days),
                                    value = "$onBudgetCount / $activeTotalDays",
                                    modifier = Modifier.weight(1f),
                                )
                                LedgerKpiCell(
                                    label = stringResource(R.string.ledger_peak_day),
                                    value = if (peakDay != null && peakDay.totalTimeMs > 0L) {
                                        "${ReceiptFormatters.displayDate(peakDay.dateMillis)} · ${
                                            ReceiptFormatters.formatDuration(
                                                peakDay.totalTimeMs,
                                                preferences.durationFormat,
                                                showSecondsWhenTiny = false,
                                            )
                                        }"
                                    } else "—",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Below-chart Stubs: Monthly summary cards in Yearly view; Daily receipt stubs in Weekly/Monthly
                if (selectedFilter == LedgerFilter.YEARLY) {
                    items(
                        items = reversedMonths,
                        key = { it.monthKey },
                    ) { month ->
                        MonthlyStubCard(
                            month = month,
                            budgetMs = budgetMs,
                            durationFormat = preferences.durationFormat,
                            modifier = Modifier.widthIn(max = 560.dp),
                        )
                    }
                } else {
                    itemsIndexed(
                        items = reversedDays,
                        key = { _, item -> item.dateKey },
                    ) { idx, day ->
                        LedgerStubCard(
                            day = day,
                            budgetMs = budgetMs,
                            durationFormat = preferences.durationFormat,
                            isToday = idx == 0,
                            onClick = { onOpenDayOffset(-idx) },
                            modifier = Modifier.widthIn(max = 560.dp),
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun DailyLedgerBarChart(
    days: List<LedgerDaySummary>,
    budgetMs: Long,
    durationFormat: DurationFormat,
    isMonthly: Boolean,
) {
    val palette = LocalReceiptPalette.current
    val maxMs = remember(days, budgetMs) {
        maxOf(budgetMs, days.maxOfOrNull { it.totalTimeMs } ?: 0L, 60_000L) * 1.15f
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .padding(top = 6.dp)
                .drawWithCache {
                    val gap = if (isMonthly) 3.dp.toPx() else 12.dp.toPx()
                    val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    val budgetStroke = 1.4.dp.toPx()
                    val budgetColor = palette.amber.copy(alpha = 0.85f)
                    onDrawBehind {
                        if (days.isEmpty()) return@onDrawBehind
                        val barWidth = ((size.width - gap * (days.size - 1)) / days.size).coerceAtLeast(3f)
                        val budgetY = size.height - (budgetMs / maxMs).coerceIn(0f, 1f) * size.height
                        drawLine(budgetColor, Offset(0f, budgetY), Offset(size.width, budgetY), budgetStroke, pathEffect = dashEffect)
                        for (i in days.indices) {
                            val day = days[i]
                            val x = i * (barWidth + gap)
                            drawRoundRect(palette.barTrack, Offset(x, 0f), Size(barWidth, size.height), corner)
                            val barHeight = (day.totalTimeMs / maxMs).coerceIn(0f, 1f) * size.height
                            if (barHeight > 2f) {
                                val barColor = if (day.totalTimeMs > budgetMs) palette.crimson else palette.sage
                                drawRoundRect(barColor, Offset(x, size.height - barHeight), Size(barWidth, barHeight), corner)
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
            days.forEachIndexed { idx, day ->
                val label = if (!isMonthly) {
                    ReceiptFormatters.shortWeekday(day.dateMillis).take(3)
                } else {
                    if (idx == 0 || idx == days.lastIndex || (idx + 1) % 6 == 0) {
                        ReceiptFormatters.dayNumber(day.dateMillis)
                    } else ""
                }
                Text(
                    text = label,
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "— — ${stringResource(R.string.ledger_budget_line)}: ${
                ReceiptFormatters.formatDuration(budgetMs, durationFormat, showSecondsWhenTiny = false)
            }",
            style = ReceiptTextStyles.FooterFinePrint,
            color = palette.amber,
        )
    }
}

@Composable
private fun YearlyMonthlyBarChart(
    months: List<MonthlyLedgerSummary>,
    budgetMs: Long,
    durationFormat: DurationFormat,
) {
    val palette = LocalReceiptPalette.current
    val maxMs = remember(months, budgetMs) {
        maxOf(budgetMs, months.maxOfOrNull { it.avgPerActiveDayMs } ?: 0L, 60_000L) * 1.15f
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .padding(top = 6.dp)
                .drawWithCache {
                    val gap = 7.dp.toPx()
                    val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    val budgetStroke = 1.4.dp.toPx()
                    val budgetColor = palette.amber.copy(alpha = 0.85f)
                    onDrawBehind {
                        if (months.isEmpty()) return@onDrawBehind
                        val barWidth = ((size.width - gap * (months.size - 1)) / months.size).coerceAtLeast(6f)
                        val budgetY = size.height - (budgetMs / maxMs).coerceIn(0f, 1f) * size.height
                        drawLine(budgetColor, Offset(0f, budgetY), Offset(size.width, budgetY), budgetStroke, pathEffect = dashEffect)
                        for (i in months.indices) {
                            val month = months[i]
                            val x = i * (barWidth + gap)
                            drawRoundRect(palette.barTrack, Offset(x, 0f), Size(barWidth, size.height), corner)
                            val barHeight = (month.avgPerActiveDayMs / maxMs).coerceIn(0f, 1f) * size.height
                            if (barHeight > 2f) {
                                val barColor = if (month.avgPerActiveDayMs > budgetMs) palette.crimson else palette.sage
                                drawRoundRect(barColor, Offset(x, size.height - barHeight), Size(barWidth, barHeight), corner)
                            }
                        }
                    }
                }
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            months.forEach { month ->
                Text(
                    text = month.shortLabel,
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "— — ${stringResource(R.string.ledger_budget_line)} (daily avg): ${
                ReceiptFormatters.formatDuration(budgetMs, durationFormat, showSecondsWhenTiny = false)
            }",
            style = ReceiptTextStyles.FooterFinePrint,
            color = palette.amber,
        )
    }
}

@Composable
private fun LedgerKpiCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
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
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = ReceiptTextStyles.LineItemBold,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonthlyStubCard(
    month: MonthlyLedgerSummary,
    budgetMs: Long,
    durationFormat: DurationFormat,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val isOver = month.avgPerActiveDayMs > budgetMs
    val accent = when {
        month.activeDays == 0 -> palette.inkFaint
        isOver -> palette.crimson
        else -> palette.sage
    }

    ReceiptPaperSheet(
        modifier = modifier.heightIn(min = 66.dp),
        elevation = 4.dp,
        toothWidth = 12.dp,
        toothHeight = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = month.fullLabel,
                    style = ReceiptTextStyles.LineItemBold,
                    color = palette.ink,
                )
                Text(
                    text = ReceiptFormatters.formatDuration(
                        month.totalTimeMs,
                        durationFormat,
                        showSecondsWhenTiny = false,
                    ),
                    style = ReceiptTextStyles.LineItemBold,
                    color = accent,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (month.activeDays == 0) {
                        stringResource(R.string.ledger_stub_empty)
                    } else {
                        stringResource(R.string.ledger_monthly_stub_days, month.activeDays)
                    },
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                )
                if (month.activeDays > 0) {
                    Text(
                        text = stringResource(
                            R.string.ledger_monthly_avg_fmt,
                            ReceiptFormatters.formatDuration(
                                month.avgPerActiveDayMs,
                                durationFormat,
                                showSecondsWhenTiny = false,
                            ),
                        ),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerStubCard(
    day: LedgerDaySummary,
    budgetMs: Long,
    durationFormat: DurationFormat,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val isOver = day.totalTimeMs > budgetMs
    val accent = when {
        day.totalTimeMs == 0L -> palette.inkFaint
        isOver -> palette.crimson
        else -> palette.sage
    }

    ReceiptPaperSheet(
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag("ledger_stub_${day.dateKey}"),
        elevation = 4.dp,
        toothWidth = 12.dp,
        toothHeight = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = day.checkNumber,
                        style = ReceiptTextStyles.CourseHeader,
                        color = palette.inkFaint,
                    )
                    Text(
                        text = if (isToday) {
                            "${ReceiptFormatters.displayDate(day.dateMillis)} · TODAY"
                        } else {
                            ReceiptFormatters.displayDate(day.dateMillis)
                        },
                        style = ReceiptTextStyles.LineItemBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = ReceiptFormatters.formatDuration(
                        day.totalTimeMs,
                        durationFormat,
                        showSecondsWhenTiny = false,
                    ),
                    style = ReceiptTextStyles.LineItemBold,
                    color = accent,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (day.totalTimeMs == 0L) {
                        stringResource(R.string.ledger_stub_empty)
                    } else {
                        val top = day.topAppName?.let { "Top: $it · " }.orEmpty()
                        top + stringResource(R.string.ledger_stub_items, day.itemCount)
                    },
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (day.totalTimeMs == 0L) "" else if (isOver) "OVER TAB" else "ON BUDGET",
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun LedgerStreakCard(
    streak: OnBudgetStreak,
    budgetMinutes: Int,
    onOpenFreezeSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val capFormatted = ReceiptFormatters.formatMinutesBudget(budgetMinutes)
    val accent = when {
        streak.isFrozenToday -> palette.frost
        streak.todayExceeded -> palette.crimson
        streak.currentDays >= 7 -> palette.amber
        streak.currentDays > 0 -> palette.sage
        else -> palette.inkFaint
    }
    val stampTopText = "${streak.currentDays}D"
    val stampBottomText = stringResource(
        when {
            streak.isFrozenToday -> R.string.freeze_badge_label
            streak.todayExceeded -> R.string.streak_stamp_reset
            else -> R.string.streak_stamp_short
        }
    )
    val bodyCopy = when {
        streak.isFrozenToday -> stringResource(R.string.freeze_card_note)
        streak.todayExceeded -> stringResource(R.string.streak_card_reset, capFormatted)
        streak.currentDays == 0 -> stringResource(R.string.streak_card_empty, capFormatted)
        streak.currentDays == 1 -> stringResource(R.string.streak_card_active_single, capFormatted)
        else -> stringResource(R.string.streak_card_active, streak.currentDays, capFormatted)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.paper,
        shadowElevation = 2.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Rotated vintage double-border rubber stamp badge
                Box(
                    modifier = Modifier
                        .rotate(if (streak.todayExceeded) 5f else -6f)
                        .background(accent.copy(alpha = 0.09f), RoundedCornerShape(8.dp))
                        .border(2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .padding(2.dp)
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (streak.isFrozenToday) "❄ $stampTopText" else stampTopText,
                            style = ReceiptTextStyles.Stamp,
                            color = accent,
                        )
                        Text(
                            text = stampBottomText,
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = accent.copy(alpha = 0.9f),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (streak.isFrozenToday) {
                                stringResource(R.string.freeze_stamp_today)
                            } else {
                                stringResource(R.string.streak_card_title)
                            },
                            style = ReceiptTextStyles.CourseHeader,
                            color = accent,
                        )
                        if (streak.bestDays > 0) {
                            Text(
                                text = stringResource(R.string.streak_best_pill, streak.bestDays),
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkMuted,
                                modifier = Modifier
                                    .background(palette.paperSubtle, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = bodyCopy,
                        style = ReceiptTextStyles.Meta,
                        color = palette.ink,
                    )
                    if (streak.frozenDaysInCurrentStreak > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.freeze_streak_count_note,
                                streak.frozenDaysInCurrentStreak,
                            ),
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.frost,
                        )
                    } else if (streak.currentDays > 0 && !streak.includesToday && !streak.todayExceeded) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.streak_card_through_yesterday, capFormatted),
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.inkFaint,
                        )
                    }
                }
            }
            if (streak.canFreezeToday) {
                ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                TextButton(
                    onClick = onOpenFreezeSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("ledger_freeze_streak_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = null,
                        tint = palette.frost,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (streak.todayExceeded) R.string.freeze_action_save else R.string.freeze_action_button
                        ),
                        style = ReceiptTextStyles.Meta,
                        color = palette.frost,
                    )
                }
            }
        }
    }
}
