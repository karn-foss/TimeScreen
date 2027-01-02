package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppUsageLineItem
import com.example.data.DailyReceipt
import com.example.data.HourlyDayBreakdown
import com.example.data.OnBudgetStreak
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.UsageHistoryRepository
import com.example.data.WeekOverWeekComparison
import com.example.ui.components.HourlyBreakdownCard
import com.example.ui.components.PermissionCheckCard
import com.example.ui.components.ReceiptView
import com.example.ui.components.TabletopBackground
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.frost

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckScreen(
    hasUsageAccess: Boolean,
    isLoading: Boolean,
    isRefreshing: Boolean,
    isSharing: Boolean,
    dayOffset: Int,
    receipt: DailyReceipt?,
    weekComparison: WeekOverWeekComparison?,
    onBudgetStreak: OnBudgetStreak,
    printRevision: Int,
    preferences: ReceiptPreferences,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onRefresh: () -> Unit,
    onShare: () -> Unit,
    onGrantAccess: () -> Unit,
    onToggleGroupByCourse: (Boolean) -> Unit,
    onToggleBundlePeeks: (Boolean) -> Unit,
    onOpenStreakPage: () -> Unit,
    onOpenFreezeSheet: () -> Unit,
    onItemClick: (AppUsageLineItem) -> Unit,
    iconProvider: (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val scrollState = rememberScrollState()

    TabletopBackground(modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Controls Bar (Day Stepper + Reprint + Share)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.paper.copy(alpha = 0.85f),
                    tonalElevation = 2.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val minOffset = -(UsageHistoryRepository.MAX_HISTORY_DAYS - 1)
                        IconButton(
                            onClick = onPreviousDay,
                            enabled = hasUsageAccess && dayOffset > minOffset,
                            modifier = Modifier.testTag("previous_day_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.action_previous_day),
                                tint = if (hasUsageAccess && dayOffset > minOffset) palette.ink else palette.inkFaint,
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            val dateMillis = receipt?.dateMillis
                                ?: ReceiptFormatters.startOfDay(dayOffset).timeInMillis
                            Text(
                                text = when (dayOffset) {
                                    0 -> stringResource(R.string.action_jump_today)
                                    -1 -> "Yesterday"
                                    else -> ReceiptFormatters.displayDate(dateMillis)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = ReceiptFormatters.displayDate(dateMillis),
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkFaint,
                                maxLines = 1,
                            )
                        }

                        IconButton(
                            onClick = onNextDay,
                            enabled = hasUsageAccess && dayOffset < 0,
                            modifier = Modifier.testTag("next_day_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.action_next_day),
                                tint = if (hasUsageAccess && dayOffset < 0) palette.ink else palette.inkFaint,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                val streakActive = onBudgetStreak.currentDays > 0
                val streakFrozen = onBudgetStreak.isFrozenToday
                val streakTint = when {
                    streakFrozen -> palette.frost
                    onBudgetStreak.todayExceeded -> palette.crimson
                    onBudgetStreak.currentDays >= 7 -> palette.amber
                    streakActive -> palette.sage
                    else -> palette.ink
                }
                val streakIcon = when {
                    streakFrozen -> Icons.Outlined.AcUnit
                    streakActive -> Icons.Filled.LocalFireDepartment
                    else -> Icons.Outlined.LocalFireDepartment
                }
                IconButton(
                    onClick = onOpenStreakPage,
                    modifier = Modifier.testTag("open_streak_page_button"),
                ) {
                    Icon(
                        imageVector = streakIcon,
                        contentDescription = stringResource(
                            if (streakFrozen) R.string.freeze_stamp_today else R.string.action_open_streaks
                        ),
                        tint = streakTint,
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = hasUsageAccess && !isRefreshing,
                    modifier = Modifier.testTag("reprint_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.action_reprint),
                        tint = if (hasUsageAccess) palette.ink else palette.inkFaint,
                    )
                }

                IconButton(
                    onClick = onShare,
                    enabled = hasUsageAccess && receipt != null && !isSharing,
                    modifier = Modifier.testTag("share_receipt_button"),
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.ink,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = stringResource(R.string.action_share),
                            tint = if (hasUsageAccess && receipt != null) palette.ink else palette.inkFaint,
                        )
                    }
                }
            }

            if (!hasUsageAccess) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    PermissionCheckCard(
                        onGrantAccess = onGrantAccess,
                        modifier = Modifier.widthIn(max = 480.dp),
                    )
                }
            } else {
                if (preferences.userName.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 6.dp)
                            .testTag("home_user_greeting"),
                    ) {
                        Text(
                            text = stringResource(R.string.home_greeting_fmt, preferences.userName),
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.home_greeting_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Quick Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !preferences.groupByCourse,
                        onClick = { onToggleGroupByCourse(false) },
                        label = {
                            Text(
                                text = stringResource(R.string.receipt_filter_all),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.ink,
                            selectedLabelColor = palette.paper,
                        ),
                        modifier = Modifier.testTag("filter_flat_chip"),
                    )
                    FilterChip(
                        selected = preferences.groupByCourse,
                        onClick = { onToggleGroupByCourse(true) },
                        label = {
                            Text(
                                text = stringResource(R.string.receipt_filter_courses),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.ink,
                            selectedLabelColor = palette.paper,
                        ),
                        modifier = Modifier.testTag("filter_courses_chip"),
                    )
                    FilterChip(
                        selected = preferences.bundleQuickPeeks,
                        onClick = { onToggleBundlePeeks(!preferences.bundleQuickPeeks) },
                        label = {
                            Text(
                                text = stringResource(R.string.receipt_filter_peeks),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.sage,
                            selectedLabelColor = palette.paper,
                        ),
                        modifier = Modifier.testTag("filter_peeks_chip"),
                    )
                    if (dayOffset < 0) {
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = onJumpToday,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.testTag("jump_today_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_jump_today),
                                color = palette.ink,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(top = 8.dp, bottom = 28.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        if (isLoading && receipt == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 72.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = palette.ink)
                            }
                        } else if (receipt != null) {
                            AnimatedContent(
                                targetState = Pair(receipt.dateKey, printRevision),
                                transitionSpec = {
                                    (slideInVertically(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        initialOffsetY = { -it / 5 },
                                    ) + fadeIn(tween(220))) togetherWith fadeOut(tween(120))
                                },
                                label = "receipt_feed_animation",
                            ) { _ ->
                                val hourlyBreakdown = remember(receipt) {
                                    HourlyDayBreakdown.compute(receipt)
                                }
                                Column(
                                    modifier = Modifier.widthIn(max = 500.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    ReceiptView(
                                        receipt = receipt,
                                        preferences = preferences,
                                        weekComparison = weekComparison,
                                        onItemClick = onItemClick,
                                        iconProvider = iconProvider,
                                        modifier = Modifier.fillMaxWidth(),
                                        onBudgetStreak = onBudgetStreak,
                                        onOpenFreezeSheet = onOpenFreezeSheet,
                                    )
                                    if (!receipt.isArchivedSummary && hourlyBreakdown.hasData) {
                                        HourlyBreakdownCard(
                                            breakdown = hourlyBreakdown,
                                            durationFormat = preferences.durationFormat,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
