package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppUsageLineItem
import com.example.data.DurationFormat
import com.example.data.ReceiptFormatters
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailSheet(
    item: AppUsageLineItem,
    totalDayMs: Long,
    durationFormat: DurationFormat,
    currentLimitMinutes: Int?,
    iconBitmap: ImageBitmap?,
    onDismiss: () -> Unit,
    onSetAppLimit: (String, Int?) -> Unit,
    onHideApp: (String) -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sharePercent = if (totalDayMs > 0L) {
        ((item.totalTimeMs.toFloat() / totalDayMs.toFloat()) * 100f).roundToInt()
    } else 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.paper,
        contentColor = palette.ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_kitchen_ticket),
                style = ReceiptTextStyles.CourseHeader,
                color = palette.amber,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = item.appName,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = courseLabel(item.course),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkFaint,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            ReceiptDoubleDivider()
            Spacer(modifier = Modifier.height(14.dp))

            // 2x2 Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DetailMetricBox(
                    label = stringResource(R.string.detail_total_served),
                    value = ReceiptFormatters.formatDuration(item.totalTimeMs, durationFormat),
                    modifier = Modifier.weight(1f),
                )
                DetailMetricBox(
                    label = stringResource(R.string.detail_share_of_tab),
                    value = "$sharePercent%",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DetailMetricBox(
                    label = stringResource(R.string.detail_times_opened),
                    value = "${item.openCount}×",
                    modifier = Modifier.weight(1f),
                )
                DetailMetricBox(
                    label = stringResource(R.string.detail_avg_session),
                    value = ReceiptFormatters.formatDuration(item.averageSessionMs, durationFormat),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            PerAppLimitControl(
                packageName = item.packageName,
                usedMs = item.totalTimeMs,
                currentLimitMinutes = currentLimitMinutes,
                durationFormat = durationFormat,
                onSetAppLimit = onSetAppLimit,
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.detail_sessions_title),
                style = ReceiptTextStyles.ColumnHeader,
                color = palette.inkMuted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            ReceiptDashedDivider()
            Spacer(modifier = Modifier.height(6.dp))

            if (item.sessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_no_sessions),
                    style = ReceiptTextStyles.Meta,
                    color = palette.inkFaint,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((item.sessions.size * 42).coerceIn(56, 220).dp),
                ) {
                    items(item.sessions.take(30)) { session ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ReceiptFormatters.sessionTimeRange(
                                    session.startTimeMs,
                                    session.endTimeMs,
                                ).uppercase(Locale.US),
                                style = ReceiptTextStyles.Meta,
                                color = palette.inkMuted,
                            )
                            Text(
                                text = ReceiptFormatters.formatDuration(
                                    session.durationMs,
                                    durationFormat,
                                ),
                                style = ReceiptTextStyles.LineItemBold,
                                color = palette.ink,
                            )
                        }
                        ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.45f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = { onHideApp(item.packageName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("hide_app_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_hide_app))
            }
        }
    }
}

@Composable
private fun DetailMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    Box(
        modifier = modifier
            .background(palette.paperSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column {
            Text(
                text = label,
                style = ReceiptTextStyles.FooterFinePrint,
                color = palette.inkFaint,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = ReceiptTextStyles.LineItemBold,
                color = palette.ink,
            )
        }
    }
}

@Composable
private fun PerAppLimitControl(
    packageName: String,
    usedMs: Long,
    currentLimitMinutes: Int?,
    durationFormat: DurationFormat,
    onSetAppLimit: (String, Int?) -> Unit,
) {
    val palette = LocalReceiptPalette.current
    var sliderDraft by remember(packageName, currentLimitMinutes) {
        mutableStateOf(currentLimitMinutes)
    }
    val activeLimit = sliderDraft
    val statusText = if (activeLimit == null) {
        stringResource(R.string.detail_app_limit_none)
    } else {
        val capMs = activeLimit * 60_000L
        val capStr = ReceiptFormatters.formatMinutesBudget(activeLimit)
        if (usedMs > capMs) {
            stringResource(
                R.string.detail_app_limit_over,
                capStr,
                ReceiptFormatters.formatDuration(usedMs - capMs, durationFormat, false),
            )
        } else {
            stringResource(
                R.string.detail_app_limit_remaining,
                capStr,
                ReceiptFormatters.formatDuration(capMs - usedMs, durationFormat, false),
            )
        }
    }
    val isOver = activeLimit != null && usedMs > activeLimit * 60_000L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paperSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.detail_app_limit_title),
                style = ReceiptTextStyles.CourseHeader,
                color = palette.amber,
            )
            Text(
                text = statusText,
                style = ReceiptTextStyles.FooterFinePrint,
                color = when {
                    isOver -> palette.crimson
                    activeLimit != null -> palette.sage
                    else -> palette.inkMuted
                },
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        val presets: List<Int?> = listOf(null, 15, 30, 45, 60, 120)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(presets) { mins ->
                val label = when (mins) {
                    null -> stringResource(R.string.detail_app_limit_off)
                    60 -> "1h"
                    120 -> "2h"
                    else -> "${mins}m"
                }
                FilterChip(
                    selected = activeLimit == mins,
                    onClick = {
                        sliderDraft = mins
                        onSetAppLimit(packageName, mins)
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isOver && activeLimit == mins) palette.crimson else palette.ink,
                        selectedLabelColor = palette.paper,
                    ),
                    modifier = Modifier.testTag("app_limit_chip_${mins ?: "off"}"),
                )
            }
        }
        if (activeLimit != null) {
            Slider(
                value = activeLimit.toFloat(),
                onValueChange = { raw ->
                    sliderDraft = ((raw / 5f).roundToInt() * 5).coerceIn(5, 240)
                },
                onValueChangeFinished = {
                    onSetAppLimit(packageName, sliderDraft)
                },
                valueRange = 5f..240f,
                colors = SliderDefaults.colors(
                    thumbColor = if (isOver) palette.crimson else palette.ink,
                    activeTrackColor = if (isOver) palette.crimson else palette.ink,
                    inactiveTrackColor = palette.rule,
                ),
                modifier = Modifier.testTag("app_limit_slider"),
            )
        }
    }
}
