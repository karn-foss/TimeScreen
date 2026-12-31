package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.OnBudgetStreak
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.SpaceMonoFontFamily
import com.example.ui.theme.frost
import kotlinx.coroutines.delay

private enum class FreezeTaskTab {
    BREATH,
    PAUSE,
    REFLECT,
}

private enum class BreathPhase(val labelRes: Int, val targetScale: Float) {
    INHALE(R.string.freeze_breath_inhale, 1.0f),
    HOLD_TOP(R.string.freeze_breath_hold, 1.0f),
    EXHALE(R.string.freeze_breath_exhale, 0.56f),
    HOLD_BOTTOM(R.string.freeze_breath_hold, 0.56f),
}

private val REFLECTION_TRIGGERS = listOf("Late Scroll", "Boredom", "Work", "Social", "Habit")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StreakFreezeSheet(
    streak: OnBudgetStreak,
    freezeTimerEndMs: Long,
    onStartTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onCompleteFreeze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val frostColor = palette.frost
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialTab = remember(freezeTimerEndMs) {
        if (freezeTimerEndMs > 0L) FreezeTaskTab.PAUSE else FreezeTaskTab.BREATH
    }
    var selectedTab by remember { mutableStateOf(initialTab) }
    val passesLeft = (streak.maxFreezesPerWeek - streak.freezesUsedLast7Days).coerceAtLeast(0)
    val canComplete = streak.canFreezeToday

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = frostColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, frostColor.copy(alpha = 0.45f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = null,
                        tint = frostColor,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.freeze_sheet_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.ink,
                    )
                    Text(
                        text = stringResource(R.string.freeze_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = frostColor.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, frostColor.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = null,
                        tint = frostColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = when {
                            streak.isFrozenToday -> stringResource(R.string.freeze_card_note)
                            passesLeft == 0 -> stringResource(R.string.freeze_quota_empty)
                            else -> stringResource(
                                R.string.freeze_quota_fmt,
                                passesLeft,
                                streak.maxFreezesPerWeek,
                            )
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = frostColor,
                    )
                }
            }

            if (streak.isFrozenToday) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.paperSubtle,
                    border = BorderStroke(1.dp, frostColor.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = frostColor,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.freeze_stamp_today),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = SpaceMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            ),
                            color = frostColor,
                        )
                        Text(
                            text = stringResource(R.string.freeze_card_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("freeze_done_close_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = frostColor,
                        contentColor = palette.paper,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        fontFamily = SpaceMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val tabs = listOf(
                        Triple(FreezeTaskTab.BREATH, R.string.freeze_tab_breath, Icons.Outlined.SelfImprovement),
                        Triple(FreezeTaskTab.PAUSE, R.string.freeze_tab_pause, Icons.Outlined.Timer),
                        Triple(FreezeTaskTab.REFLECT, R.string.freeze_tab_reflect, Icons.Outlined.EditNote),
                    )
                    tabs.forEach { (tab, labelRes, icon) ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = frostColor.copy(alpha = 0.16f),
                                selectedLabelColor = frostColor,
                                selectedLeadingIconColor = frostColor,
                                labelColor = palette.inkMuted,
                                iconColor = palette.inkMuted,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedTab == tab,
                                borderColor = palette.rule,
                                selectedBorderColor = frostColor,
                            ),
                            modifier = Modifier.testTag("freeze_tab_${tab.name.lowercase()}"),
                        )
                    }
                }

                when (selectedTab) {
                    FreezeTaskTab.BREATH -> BoxBreathingChallenge(
                        enabled = canComplete,
                        frostColor = frostColor,
                        onCompleted = onCompleteFreeze,
                    )
                    FreezeTaskTab.PAUSE -> UnpluggedPauseChallenge(
                        enabled = canComplete,
                        timerEndMs = freezeTimerEndMs,
                        frostColor = frostColor,
                        onStart = onStartTimer,
                        onCancel = onCancelTimer,
                        onClaim = onCompleteFreeze,
                    )
                    FreezeTaskTab.REFLECT -> MindfulCheckInChallenge(
                        enabled = canComplete,
                        frostColor = frostColor,
                        onSubmit = onCompleteFreeze,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxBreathingChallenge(
    enabled: Boolean,
    frostColor: androidx.compose.ui.graphics.Color,
    onCompleted: () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val haptic = LocalHapticFeedback.current
    val totalCycles = 4
    var running by remember { mutableStateOf(false) }
    var cycle by remember { mutableIntStateOf(1) }
    var phaseIndex by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(4) }
    val phases = BreathPhase.entries
    val currentPhase = phases[phaseIndex]

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        for (c in 1..totalCycles) {
            cycle = c
            for (p in phases.indices) {
                phaseIndex = p
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                for (s in 4 downTo 1) {
                    secondsLeft = s
                    delay(1000L)
                }
            }
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        running = false
        onCompleted()
    }

    val targetScale = if (running) currentPhase.targetScale else 0.72f
    val circleScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (running) 3600 else 500, easing = EaseInOutSine),
        label = "breath_scale",
    )
    val ringColor by animateColorAsState(
        targetValue = if (running) frostColor else palette.rule,
        animationSpec = tween(400),
        label = "breath_color",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paperSubtle, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (running) {
                stringResource(R.string.freeze_breath_cycle_fmt, cycle, totalCycles)
            } else {
                stringResource(R.string.freeze_breath_ready)
            },
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SpaceMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (running) frostColor else palette.inkMuted,
        )

        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .scale(circleScale)
                    .background(frostColor.copy(alpha = if (running) 0.22f else 0.10f), CircleShape)
                    .border(2.dp, ringColor, CircleShape),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (running) {
                    Text(
                        text = "$secondsLeft",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = frostColor,
                    )
                    Text(
                        text = stringResource(currentPhase.labelRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = palette.ink,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = null,
                        tint = frostColor,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "4·4·4·4",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.ink,
                    )
                }
            }
        }

        if (running) {
            TextButton(
                onClick = {
                    running = false
                    cycle = 1
                    phaseIndex = 0
                    secondsLeft = 4
                },
                modifier = Modifier.testTag("freeze_breath_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.freeze_pause_cancel),
                    fontFamily = SpaceMonoFontFamily,
                    color = palette.inkMuted,
                )
            }
        } else {
            Button(
                onClick = { running = true },
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("freeze_breath_start_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = frostColor,
                    contentColor = palette.paper,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SelfImprovement,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.freeze_breath_start),
                    fontFamily = SpaceMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun UnpluggedPauseChallenge(
    enabled: Boolean,
    timerEndMs: Long,
    frostColor: androidx.compose.ui.graphics.Color,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onClaim: () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(timerEndMs) {
        if (timerEndMs <= 0L) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= timerEndMs) break
            delay(500L)
        }
    }

    val remainingMs = (timerEndMs - nowMs).coerceAtLeast(0L)
    val isRunning = timerEndMs > 0L && remainingMs > 0L
    val isFinished = timerEndMs > 0L && remainingMs == 0L
    val totalSecs = (remainingMs / 1000L).toInt()
    val mm = (totalSecs / 60).toString().padStart(2, '0')
    val ss = (totalSecs % 60).toString().padStart(2, '0')

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paperSubtle, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = when {
                isRunning -> "$mm:$ss"
                isFinished -> "00:00"
                else -> "05:00"
            },
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = SpaceMonoFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            ),
            color = if (isFinished || isRunning) frostColor else palette.ink,
        )

        Text(
            text = stringResource(R.string.freeze_pause_desc),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkMuted,
            textAlign = TextAlign.Center,
        )

        when {
            isFinished -> {
                Button(
                    onClick = onClaim,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("freeze_pause_claim_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = frostColor,
                        contentColor = palette.paper,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AcUnit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.freeze_pause_claim),
                        fontFamily = SpaceMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            isRunning -> {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("freeze_pause_cancel_button"),
                    border = BorderStroke(1.dp, palette.rule),
                ) {
                    Text(
                        text = stringResource(R.string.freeze_pause_cancel),
                        fontFamily = SpaceMonoFontFamily,
                        color = palette.ink,
                    )
                }
            }
            else -> {
                Button(
                    onClick = onStart,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("freeze_pause_start_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = frostColor,
                        contentColor = palette.paper,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.freeze_pause_start),
                        fontFamily = SpaceMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MindfulCheckInChallenge(
    enabled: Boolean,
    frostColor: androidx.compose.ui.graphics.Color,
    onSubmit: () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    var selectedTrigger by remember { mutableStateOf<String?>(null) }
    var reflectionText by remember { mutableStateOf("") }
    val trimmedLen = reflectionText.trim().length
    val ready = enabled && selectedTrigger != null && trimmedLen >= 12

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paperSubtle, RoundedCornerShape(12.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.freeze_reflect_prompt),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = SpaceMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = palette.ink,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            REFLECTION_TRIGGERS.forEach { trigger ->
                val isSelected = selectedTrigger == trigger
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedTrigger = trigger },
                    label = {
                        Text(
                            text = trigger,
                            fontFamily = SpaceMonoFontFamily,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = frostColor.copy(alpha = 0.16f),
                        selectedLabelColor = frostColor,
                        labelColor = palette.inkMuted,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = palette.rule,
                        selectedBorderColor = frostColor,
                    ),
                )
            }
        }

        OutlinedTextField(
            value = reflectionText,
            onValueChange = { if (it.length <= 160) reflectionText = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.freeze_reflect_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                )
            },
            supportingText = {
                Text(
                    text = "$trimmedLen / 12 min",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = SpaceMonoFontFamily),
                    color = if (trimmedLen >= 12) frostColor else palette.inkMuted,
                )
            },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = frostColor,
                unfocusedBorderColor = palette.rule,
                focusedTextColor = palette.ink,
                unfocusedTextColor = palette.ink,
                cursorColor = frostColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("freeze_reflect_input"),
        )

        Button(
            onClick = onSubmit,
            enabled = ready,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("freeze_reflect_submit_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = frostColor,
                contentColor = palette.paper,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.AcUnit,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.freeze_reflect_submit),
                fontFamily = SpaceMonoFontFamily,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
