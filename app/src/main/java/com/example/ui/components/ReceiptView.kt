package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppUsageLineItem
import com.example.data.DailyReceipt
import com.example.data.OnBudgetStreak
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.UsageCourse
import com.example.data.WeekOverWeekComparison
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.frost
import java.util.Locale
import kotlin.math.abs

private val MutedIconFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.18f) })

@Composable
fun ReceiptView(
    receipt: DailyReceipt,
    preferences: ReceiptPreferences,
    weekComparison: WeekOverWeekComparison?,
    onItemClick: (AppUsageLineItem) -> Unit,
    iconProvider: (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    onBudgetStreak: OnBudgetStreak = OnBudgetStreak(),
    onOpenFreezeSheet: (() -> Unit)? = null,
) {
    val palette = LocalReceiptPalette.current
    val (mainItems, quickPeeks) = remember(receipt.items, preferences.bundleQuickPeeks) {
        receipt.filteredItems(preferences.bundleQuickPeeks)
    }
    val maxItemMs = remember(mainItems) {
        mainItems.maxOfOrNull { it.totalTimeMs }?.coerceAtLeast(1L) ?: 1L
    }
    val totalOpens = remember(receipt.items) { receipt.items.sumOf { it.openCount } }
    val (peeksTotalMs, peeksOpens) = remember(quickPeeks) {
        var ms = 0L
        var opens = 0
        for (p in quickPeeks) {
            ms += p.totalTimeMs
            opens += p.openCount
        }
        ms to opens
    }
    val budgetMs = preferences.dailyBudgetMinutes * 60_000L
    val diffMs = budgetMs - receipt.totalTimeMs
    val isOverBudget = diffMs < 0L
    val isEmpty = receipt.items.isEmpty()

    var quickPeeksExpanded by remember(receipt.dateKey) { mutableStateOf(false) }

    ReceiptPaperSheet(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Diner Header
            Text(
                text = preferences.headerTitle.uppercase(Locale.US),
                style = ReceiptTextStyles.HeaderTitle,
                color = palette.ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.receipt_subtitle),
                style = ReceiptTextStyles.HeaderSubtitle,
                color = palette.inkMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(14.dp))
            ReceiptDoubleDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // Ticket Metadata Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "CHK ${receipt.checkNumber}",
                    style = ReceiptTextStyles.Meta,
                    color = palette.ink,
                )
                Text(
                    text = ReceiptFormatters.receiptDate(receipt.dateMillis),
                    style = ReceiptTextStyles.Meta,
                    color = palette.ink,
                )
            }
            if (preferences.userName.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Text(
                        text = "${stringResource(R.string.receipt_guest_label)}: ${preferences.userName.uppercase(Locale.getDefault())}",
                        style = ReceiptTextStyles.LineItemBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("receipt_guest_name"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(R.string.receipt_table_label)}: ${receipt.deviceLabel}",
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.receipt_pickups_label)}: ${receipt.pickupCount}",
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            ReceiptDashedDivider()
            Spacer(modifier = Modifier.height(8.dp))

            // Column Headers
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.receipt_col_qty),
                    style = ReceiptTextStyles.ColumnHeader,
                    color = palette.inkMuted,
                    modifier = Modifier.width(34.dp),
                )
                Text(
                    text = stringResource(R.string.receipt_col_item),
                    style = ReceiptTextStyles.ColumnHeader,
                    color = palette.inkMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.receipt_col_time),
                    style = ReceiptTextStyles.ColumnHeader,
                    color = palette.inkMuted,
                    textAlign = TextAlign.End,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            ReceiptDashedDivider()

            // Empty Kitchen State (or Archived Summary when Android purged granular app logs)
            if (isEmpty && receipt.isArchivedSummary) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.paperSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.receipt_archived_badge),
                            style = ReceiptTextStyles.CourseHeader,
                            color = palette.amber,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        receipt.archivedTopAppName?.let { top ->
                            Text(
                                text = "TOP APP: ${top.uppercase(Locale.getDefault())}",
                                style = ReceiptTextStyles.LineItemBold,
                                color = palette.ink,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = stringResource(R.string.receipt_archived_note),
                            style = ReceiptTextStyles.Meta,
                            color = palette.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else if (isEmpty) {
                Spacer(modifier = Modifier.height(20.dp))
                Image(
                    painter = painterResource(R.drawable.img_empty_kitchen),
                    contentDescription = stringResource(R.string.empty_day_image_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .alpha(0.92f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.empty_day_title),
                    style = ReceiptTextStyles.FooterFlourish.copy(fontStyle = FontStyle.Italic),
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.empty_day_body),
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
            } else {
                Spacer(modifier = Modifier.height(6.dp))

                if (preferences.groupByCourse) {
                    val grouped = remember(mainItems) {
                        mainItems.groupBy { it.course }
                            .entries
                            .sortedBy { it.key.sortOrder }
                    }
                    grouped.forEachIndexed { groupIdx, (course, courseItems) ->
                        if (groupIdx > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        val courseTotalMs = courseItems.sumOf { it.totalTimeMs }
                        CourseSectionHeader(
                            title = courseLabel(course),
                            totalFormatted = ReceiptFormatters.formatDuration(
                                courseTotalMs,
                                preferences.durationFormat,
                            ),
                        )
                        courseItems.forEach { item ->
                            ReceiptLineItemRow(
                                item = item,
                                preferences = preferences,
                                maxItemMs = maxItemMs,
                                iconBitmap = if (preferences.showAppIcons) {
                                    iconProvider(item.packageName)
                                } else null,
                                onClick = { onItemClick(item) },
                            )
                        }
                    }
                } else {
                    mainItems.forEach { item ->
                        ReceiptLineItemRow(
                            item = item,
                            preferences = preferences,
                            maxItemMs = maxItemMs,
                            iconBitmap = if (preferences.showAppIcons) {
                                iconProvider(item.packageName)
                            } else null,
                            onClick = { onItemClick(item) },
                        )
                    }
                }

                // Bundled Quick Peeks (< 1m apps)
                if (quickPeeks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { quickPeeksExpanded = !quickPeeksExpanded }
                            .padding(vertical = 8.dp, horizontal = 2.dp)
                            .testTag("quick_peeks_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${peeksOpens}x",
                            style = ReceiptTextStyles.Meta,
                            color = palette.inkFaint,
                            modifier = Modifier.width(34.dp),
                        )
                        Icon(
                            imageVector = if (quickPeeksExpanded) {
                                Icons.Outlined.ExpandLess
                            } else {
                                Icons.Outlined.ExpandMore
                            },
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${stringResource(R.string.receipt_quick_peeks)} (${quickPeeks.size})",
                            style = ReceiptTextStyles.Meta,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        DotLeaderGap(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            color = palette.rule,
                        )
                        Text(
                            text = ReceiptFormatters.formatDuration(
                                peeksTotalMs,
                                preferences.durationFormat,
                            ),
                            style = ReceiptTextStyles.Meta,
                            color = palette.inkMuted,
                        )
                    }

                    AnimatedVisibility(
                        visible = quickPeeksExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, bottom = 6.dp)
                        ) {
                            quickPeeks.forEach { peek ->
                                ReceiptLineItemRow(
                                    item = peek,
                                    preferences = preferences,
                                    maxItemMs = maxItemMs,
                                    iconBitmap = if (preferences.showAppIcons) {
                                        iconProvider(peek.packageName)
                                    } else null,
                                    onClick = { onItemClick(peek) },
                                    compact = true,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Totals Section
            ReceiptDashedDivider()
            Spacer(modifier = Modifier.height(10.dp))

            SummaryLineRow(
                label = stringResource(R.string.receipt_subtotal),
                value = ReceiptFormatters.formatDuration(
                    receipt.totalTimeMs,
                    preferences.durationFormat,
                    showSecondsWhenTiny = false,
                ),
                valueColor = palette.ink,
            )
            Spacer(modifier = Modifier.height(5.dp))
            SummaryLineRow(
                label = stringResource(R.string.receipt_daily_budget),
                value = ReceiptFormatters.formatDuration(
                    budgetMs,
                    preferences.durationFormat,
                    showSecondsWhenTiny = false,
                ),
                valueColor = palette.inkMuted,
            )
            Spacer(modifier = Modifier.height(5.dp))
            SummaryLineRow(
                label = stringResource(
                    if (isOverBudget) R.string.receipt_over_budget else R.string.receipt_remaining
                ),
                value = (if (isOverBudget) "+" else "-") + ReceiptFormatters.formatDuration(
                    abs(diffMs),
                    preferences.durationFormat,
                    showSecondsWhenTiny = false,
                ),
                valueColor = if (isOverBudget) palette.crimson else palette.sage,
            )

            Spacer(modifier = Modifier.height(12.dp))
            ReceiptDoubleDivider()
            Spacer(modifier = Modifier.height(12.dp))

            // Hero Total Time Due
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.receipt_total_due),
                        style = ReceiptTextStyles.TotalDueLabel,
                        color = palette.ink,
                    )
                    Text(
                        text = "${receipt.visibleAppCount} apps · $totalOpens opens",
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkFaint,
                    )
                }
                Text(
                    text = ReceiptFormatters.formatDuration(
                        receipt.totalTimeMs,
                        preferences.durationFormat,
                        showSecondsWhenTiny = false,
                    ),
                    style = ReceiptTextStyles.TotalDueValue,
                    color = if (isOverBudget) palette.crimson else palette.ink,
                )
            }

            // Week-over-Week % Comparison Slip
            if (weekComparison != null) {
                Spacer(modifier = Modifier.height(14.dp))
                ReceiptComparisonSlip(
                    comparison = weekComparison,
                    preferences = preferences,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Dynamic Rubber Stamp
            val (stampText, stampColor) = when {
                isEmpty && !receipt.isArchivedSummary -> stringResource(R.string.receipt_stamp_empty) to palette.amber
                isOverBudget -> stringResource(R.string.receipt_stamp_over) to palette.crimson
                receipt.totalTimeMs < budgetMs / 3 -> stringResource(R.string.receipt_stamp_light) to palette.sage
                else -> stringResource(R.string.receipt_stamp_under) to palette.sage
            }
            VintageRubberStamp(
                text = stampText,
                color = stampColor,
                rotationDegrees = if (isOverBudget) 5f else -6f,
            )

            val isTodayReceipt = remember(receipt.dateKey) {
                receipt.dateKey == ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            }
            if (isTodayReceipt && onBudgetStreak.isFrozenToday) {
                Spacer(modifier = Modifier.height(10.dp))
                val frozenLabel = if (onBudgetStreak.currentDays > 0) {
                    "${stringResource(R.string.freeze_badge_label)} · ${onBudgetStreak.currentDays}D"
                } else {
                    stringResource(R.string.freeze_stamp_today)
                }
                val bestLabel = if (onBudgetStreak.bestDays > onBudgetStreak.currentDays) {
                    stringResource(R.string.streak_stamp_best, onBudgetStreak.bestDays)
                } else null
                StampedStreakBadge(
                    streakLabel = frozenLabel,
                    bestLabel = bestLabel,
                    color = palette.frost,
                    symbol = "❄",
                    modifier = Modifier.testTag("receipt_streak_frozen_badge"),
                )
            } else if (isTodayReceipt && !isOverBudget && onBudgetStreak.currentDays > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                val streakColor = if (onBudgetStreak.currentDays >= 7) palette.amber else palette.sage
                val streakLabel = if (onBudgetStreak.currentDays == 1) {
                    stringResource(R.string.streak_stamp_single)
                } else {
                    stringResource(R.string.streak_stamp_label, onBudgetStreak.currentDays)
                }
                val bestLabel = if (onBudgetStreak.bestDays > onBudgetStreak.currentDays) {
                    stringResource(R.string.streak_stamp_best, onBudgetStreak.bestDays)
                } else null
                StampedStreakBadge(
                    streakLabel = streakLabel,
                    bestLabel = bestLabel,
                    color = streakColor,
                    modifier = Modifier.testTag("receipt_streak_badge"),
                )
            }
            if (isTodayReceipt && onBudgetStreak.canFreezeToday && (isOverBudget || onBudgetStreak.currentDays > 0) && onOpenFreezeSheet != null) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onOpenFreezeSheet,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("receipt_save_streak_button"),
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
                            if (isOverBudget) R.string.freeze_action_save else R.string.freeze_action_button
                        ),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.frost,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Thermal Barcode
            ThermalBarcode(
                payload = "${receipt.dateKey}-${receipt.checkNumber}-${receipt.totalTimeMs / 60000L}",
                color = palette.ink,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${receipt.dateKey}  ${receipt.checkNumber.removePrefix("#")}  ${(receipt.totalTimeMs / 60_000L).toString().padStart(4, '0')}",
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.receipt_footer_thanks),
                style = ReceiptTextStyles.FooterFlourish.copy(fontStyle = FontStyle.Italic),
                color = palette.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.receipt_footer_note),
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CourseSectionHeader(
    title: String,
    totalFormatted: String,
) {
    val palette = LocalReceiptPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = ReceiptTextStyles.CourseHeader,
            color = palette.amber,
        )
        Text(
            text = totalFormatted,
            style = ReceiptTextStyles.CourseHeader,
            color = palette.inkFaint,
        )
    }
}

@Composable
private fun ReceiptLineItemRow(
    item: AppUsageLineItem,
    preferences: ReceiptPreferences,
    maxItemMs: Long,
    iconBitmap: ImageBitmap?,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    val palette = LocalReceiptPalette.current
    val fraction = (item.totalTimeMs.toFloat() / maxItemMs.toFloat()).coerceIn(0.03f, 1f)
    val limitMinutes = preferences.perAppLimits[item.packageName]
    val isOverLimit = limitMinutes != null && item.totalTimeMs > limitMinutes * 60_000L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = if (compact) 6.dp else 8.dp, horizontal = 2.dp)
            .testTag("receipt_item_${item.packageName}"),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${item.openCount}x",
                style = if (compact) ReceiptTextStyles.Meta else ReceiptTextStyles.LineItem,
                color = palette.inkMuted,
                modifier = Modifier.width(34.dp),
                maxLines = 1,
            )

            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = item.appName,
                    colorFilter = MutedIconFilter,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .alpha(0.82f),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Text(
                text = item.appName.uppercase(Locale.getDefault()),
                style = if (compact) ReceiptTextStyles.Meta else ReceiptTextStyles.LineItem,
                color = if (compact) palette.inkMuted else palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            if (limitMinutes != null && !compact) {
                Spacer(modifier = Modifier.width(6.dp))
                val capText = if (isOverLimit) {
                    "OVER ${ReceiptFormatters.formatMinutesBudget(limitMinutes)}"
                } else {
                    "CAP ${ReceiptFormatters.formatMinutesBudget(limitMinutes)}"
                }
                Text(
                    text = capText,
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = if (isOverLimit) palette.crimson else palette.sage,
                    maxLines = 1,
                    modifier = Modifier
                        .background(
                            color = (if (isOverLimit) palette.crimson else palette.sage).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }

            DotLeaderGap(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                color = palette.rule.copy(alpha = 0.72f),
            )

            Text(
                text = ReceiptFormatters.formatDuration(
                    item.totalTimeMs,
                    preferences.durationFormat,
                ),
                style = if (compact) ReceiptTextStyles.Meta else ReceiptTextStyles.LineItemBold,
                color = when {
                    isOverLimit -> palette.crimson
                    compact -> palette.inkMuted
                    else -> palette.ink
                },
                textAlign = TextAlign.End,
                maxLines = 1,
            )
        }

        if (preferences.showProportionalBars && !compact) {
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp)
                    .height(2.5.dp)
                    .background(palette.barTrack, RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.5.dp)
                        .background(
                            color = if (isOverLimit) palette.crimson.copy(alpha = 0.85f)
                            else palette.ink.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(2.dp),
                        )
                )
            }
        }
    }
}

@Composable
private fun DotLeaderGap(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Box(
        modifier = modifier
            .height(10.dp)
            .width(12.dp)
            .drawWithCache {
                val y = size.height * 0.72f
                val sw = 1.4.dp.toPx()
                val effect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()), 0f)
                onDrawBehind {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = sw, pathEffect = effect)
                }
            }
    )
}

@Composable
private fun SummaryLineRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    val palette = LocalReceiptPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = ReceiptTextStyles.Meta,
            color = palette.inkMuted,
        )
        Text(
            text = value,
            style = ReceiptTextStyles.LineItemBold,
            color = valueColor,
        )
    }
}

@Composable
private fun ReceiptComparisonSlip(
    comparison: WeekOverWeekComparison,
    preferences: ReceiptPreferences,
) {
    val palette = LocalReceiptPalette.current
    val pct = comparison.percentDiff
    val accentColor = when {
        !comparison.hasBaseline -> palette.inkFaint
        comparison.isMore -> palette.crimson
        comparison.isLess -> palette.sage
        else -> palette.amber
    }
    val headline = when {
        !comparison.hasBaseline -> stringResource(R.string.comparison_no_data)
        pct != null && pct > 0 -> stringResource(R.string.comparison_more, pct)
        pct != null && pct < 0 -> stringResource(R.string.comparison_less, abs(pct))
        else -> stringResource(R.string.comparison_same)
    }
    val badge = when {
        !comparison.hasBaseline -> "—"
        pct != null && pct > 0 -> "▲ +$pct%"
        pct != null && pct < 0 -> "▼ $pct%"
        else -> "= 0%"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paperSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("week_comparison_slip"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.comparison_label, comparison.lastWeekDayName),
                style = ReceiptTextStyles.CourseHeader,
                color = palette.inkMuted,
            )
            Text(
                text = badge,
                style = ReceiptTextStyles.LineItemBold,
                color = accentColor,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = headline,
            style = ReceiptTextStyles.Meta,
            color = if (comparison.hasBaseline) accentColor else palette.inkMuted,
        )
        if (comparison.hasBaseline) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.comparison_last_week_ref,
                    comparison.lastWeekDayName,
                    ReceiptFormatters.formatDuration(
                        comparison.lastWeekTimeMs,
                        preferences.durationFormat,
                        showSecondsWhenTiny = false,
                    ),
                ),
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
            )
        }
    }
}

@Composable
fun courseLabel(course: UsageCourse): String = when (course) {
    UsageCourse.APPETIZERS -> stringResource(R.string.course_appetizers)
    UsageCourse.MAINS -> stringResource(R.string.course_mains)
    UsageCourse.SIDES -> stringResource(R.string.course_sides)
    UsageCourse.HOUSE -> stringResource(R.string.course_house)
}
