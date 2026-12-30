package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DurationFormat
import com.example.data.HourlyDayBreakdown
import com.example.data.ReceiptFormatters
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles

/**
 * Compact 24-hour bar chart card displayed below the daily receipt on the Check tab,
 * highlighting the longest continuous unplugged stretch and late-night (10 PM–4 AM) usage.
 */
@Composable
fun HourlyBreakdownCard(
    breakdown: HourlyDayBreakdown,
    durationFormat: DurationFormat,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val maxHourMs = remember(breakdown) {
        maxOf(breakdown.peakMs, 60_000L) * 1.12f
    }
    val chartDesc = stringResource(R.string.hourly_chart_desc)
    val lateNightActive = breakdown.lateNightMs > 0L
    val lateNightAccent = when {
        breakdown.lateNightMs >= 30 * 60_000L -> palette.crimson
        lateNightActive -> palette.amber
        else -> palette.sage
    }

    ReceiptPaperSheet(
        modifier = modifier.testTag("hourly_breakdown_card"),
        elevation = 4.dp,
        toothWidth = 12.dp,
        toothHeight = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.hourly_card_title),
                        style = ReceiptTextStyles.ColumnHeader,
                        color = palette.inkMuted,
                    )
                }
                val peakHour = breakdown.peakHour
                if (peakHour != null && breakdown.peakMs > 0L) {
                    Text(
                        text = stringResource(
                            R.string.hourly_peak_fmt,
                            ReceiptFormatters.hourShortLabel(peakHour),
                            ReceiptFormatters.formatDuration(breakdown.peakMs, durationFormat, false),
                        ),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.ink,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 24-hour vertical bar chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .semantics { contentDescription = chartDesc }
                    .drawWithCache {
                        val count = 24
                        val gap = 2.dp.toPx()
                        val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        val lateShade = palette.amber.copy(alpha = 0.08f)
                        val trackColor = palette.barTrack
                        val normalColor = palette.sage.copy(alpha = 0.85f)
                        val peakColor = palette.ink
                        val lateColor = palette.amber
                        val lateHeavyColor = palette.crimson
                        onDrawBehind {
                            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                            // Subtle tint behind late-night bands (0..3 and 22..23)
                            drawRoundRect(
                                color = lateShade,
                                topLeft = Offset(0f, 0f),
                                size = Size(4 * (barW + gap) - gap, size.height),
                                cornerRadius = corner,
                            )
                            val nightStartX = 22 * (barW + gap)
                            drawRoundRect(
                                color = lateShade,
                                topLeft = Offset(nightStartX, 0f),
                                size = Size(size.width - nightStartX, size.height),
                                cornerRadius = corner,
                            )
                            for (h in 0 until count) {
                                val x = h * (barW + gap)
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barW, size.height),
                                    cornerRadius = corner,
                                )
                                val ms = breakdown.msByHour.getOrElse(h) { 0L }
                                if (ms > 0L) {
                                    val barH = ((ms / maxHourMs).coerceIn(0.05f, 1f)) * size.height
                                    val isLate = HourlyDayBreakdown.isLateNightHour(h)
                                    val isPeak = h == breakdown.peakHour
                                    val fill = when {
                                        isLate && ms >= 20 * 60_000L -> lateHeavyColor
                                        isLate -> lateColor
                                        isPeak -> peakColor
                                        else -> normalColor
                                    }
                                    drawRoundRect(
                                        color = fill,
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = corner,
                                    )
                                }
                            }
                        }
                    },
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("12A", "6A", "12P", "6P", "11P").forEach { tick ->
                    Text(
                        text = tick,
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkFaint,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(color = palette.sage.copy(alpha = 0.85f), label = stringResource(R.string.hourly_normal_tag))
                LegendDot(color = palette.ink, label = stringResource(R.string.hourly_peak_tag))
                LegendDot(color = palette.amber, label = stringResource(R.string.hourly_late_night_tag))
            }

            Spacer(modifier = Modifier.height(10.dp))
            ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(10.dp))

            // Highlight cells: Longest Unplugged Stretch & Late-Night Usage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(palette.paperSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("hourly_unplugged_cell"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Spa,
                            contentDescription = null,
                            tint = palette.sage,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.hourly_unplugged_label),
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.inkFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (breakdown.longestUnpluggedMs > 0L) {
                            ReceiptFormatters.formatDuration(breakdown.longestUnpluggedMs, durationFormat, false)
                        } else {
                            "—"
                        },
                        style = ReceiptTextStyles.LineItemBold,
                        color = if (breakdown.longestUnpluggedMs > 0L) palette.sage else palette.inkFaint,
                        maxLines = 1,
                    )
                    val s = breakdown.unpluggedStartMs
                    val e = breakdown.unpluggedEndMs
                    Text(
                        text = if (s != null && e != null) {
                            "${ReceiptFormatters.shortClockTime(s)} – ${ReceiptFormatters.shortClockTime(e)}"
                        } else {
                            stringResource(R.string.hourly_unplugged_none)
                        },
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(palette.paperSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("hourly_late_night_cell"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = null,
                            tint = lateNightAccent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.hourly_late_night_label),
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.inkFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = ReceiptFormatters.formatDuration(breakdown.lateNightMs, durationFormat, false),
                        style = ReceiptTextStyles.LineItemBold,
                        color = lateNightAccent,
                        maxLines = 1,
                    )
                    Text(
                        text = if (lateNightActive) {
                            val pct = ((breakdown.lateNightMs * 100.0) / breakdown.msByHour.sum().coerceAtLeast(1L)).toInt()
                            "$pct% of daily total"
                        } else {
                            stringResource(R.string.hourly_late_night_clear)
                        },
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val palette = LocalReceiptPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = ReceiptTextStyles.FooterFinePrint,
            color = palette.inkFaint,
            maxLines = 1,
        )
    }
}
