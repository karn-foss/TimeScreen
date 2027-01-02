package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.ReceiptDashedDivider
import com.example.ui.components.ReceiptDoubleDivider
import com.example.ui.components.ReceiptPaperSheet
import com.example.ui.components.TabletopBackground
import com.example.ui.components.VintageRubberStamp
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.SpaceMonoFontFamily
import java.util.Locale

@Composable
fun OnboardingScreen(
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var nameDraft by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = step == 1) {
        step = 0
    }

    TabletopBackground(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        initialOffsetX = { if (forward) it / 3 else -it / 3 },
                    ) + fadeIn(tween(220))
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(180),
                        targetOffsetX = { if (forward) -it / 4 else it / 4 },
                    ) + fadeOut(tween(150))
                    slideIn togetherWith slideOut
                },
                modifier = Modifier.widthIn(max = 460.dp),
                label = "onboarding_step_transition",
            ) { currentStep ->
                if (currentStep == 0) {
                    PrivacyPledgeStep(
                        onContinue = { step = 1 },
                    )
                } else {
                    AskNameStep(
                        name = nameDraft,
                        onNameChange = { if (it.length <= 24) nameDraft = it },
                        onBack = { step = 0 },
                        onFinish = { onComplete(nameDraft.trim()) },
                        onSkip = { onComplete("") },
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacyPledgeStep(
    onContinue: () -> Unit,
) {
    val palette = LocalReceiptPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        StepIndicatorRow(currentStep = 1, totalSteps = 2)

        ReceiptPaperSheet(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_privacy_sheet"),
            elevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.sage.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = palette.sage,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.app_name).uppercase(Locale.US),
                    style = ReceiptTextStyles.HeaderTitle,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.onboarding_privacy_subtitle),
                    style = ReceiptTextStyles.HeaderSubtitle,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(14.dp))
                ReceiptDoubleDivider()
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.onboarding_privacy_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))
                ReceiptDashedDivider()
                Spacer(modifier = Modifier.height(14.dp))

                PrivacyPledgeRow(
                    icon = Icons.Outlined.Block,
                    title = stringResource(R.string.onboarding_pledge_no_ads_title),
                    description = stringResource(R.string.onboarding_pledge_no_ads_desc),
                )
                Spacer(modifier = Modifier.height(12.dp))
                ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                Spacer(modifier = Modifier.height(12.dp))

                PrivacyPledgeRow(
                    icon = Icons.Outlined.Analytics,
                    title = stringResource(R.string.onboarding_pledge_no_analytics_title),
                    description = stringResource(R.string.onboarding_pledge_no_analytics_desc),
                )
                Spacer(modifier = Modifier.height(12.dp))
                ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                Spacer(modifier = Modifier.height(12.dp))

                PrivacyPledgeRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.onboarding_pledge_no_spying_title),
                    description = stringResource(R.string.onboarding_pledge_no_spying_desc),
                )

                Spacer(modifier = Modifier.height(16.dp))
                ReceiptDoubleDivider()
                Spacer(modifier = Modifier.height(16.dp))

                VintageRubberStamp(
                    text = stringResource(R.string.onboarding_privacy_stamp),
                    color = palette.sage,
                    rotationDegrees = -4f,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.onboarding_privacy_footnote),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkFaint,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Button(
            onClick = onContinue,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.ink,
                contentColor = palette.paper,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("onboarding_continue_button"),
        ) {
            Text(
                text = stringResource(R.string.onboarding_continue),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = SpaceMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AskNameStep(
    name: String,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onSkip: () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    val trimmed = name.trim()
    val previewName = trimmed.ifEmpty { stringResource(R.string.onboarding_guest_placeholder) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("onboarding_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = palette.ink,
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                StepIndicatorRow(currentStep = 2, totalSteps = 2)
            }
            Spacer(modifier = Modifier.width(48.dp))
        }

        ReceiptPaperSheet(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_sheet"),
            elevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.amber.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.onboarding_name_subtitle),
                    style = ReceiptTextStyles.HeaderSubtitle,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.onboarding_name_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_name_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(16.dp))
                ReceiptDashedDivider()
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.paperSubtle,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.onboarding_guest_preview,
                                previewName.uppercase(Locale.getDefault()),
                            ),
                            style = ReceiptTextStyles.LineItemBold,
                            color = if (trimmed.isEmpty()) palette.inkFaint else palette.ink,
                        )
                        Text(
                            text = "#01",
                            style = ReceiptTextStyles.Meta,
                            color = palette.inkFaint,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.onboarding_name_label)) },
                    placeholder = { Text(stringResource(R.string.onboarding_name_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (trimmed.isNotEmpty()) onFinish()
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.ink,
                        unfocusedBorderColor = palette.rule,
                        focusedLabelColor = palette.ink,
                        unfocusedLabelColor = palette.inkMuted,
                        focusedTextColor = palette.ink,
                        unfocusedTextColor = palette.ink,
                        cursorColor = palette.ink,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.onboarding_privacy_footnote),
                    style = ReceiptTextStyles.FooterFinePrint,
                    color = palette.inkFaint,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(
                onClick = onFinish,
                enabled = trimmed.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.ink,
                    contentColor = palette.paper,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("onboarding_finish_button"),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_finish),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SpaceMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                )
            }
            TextButton(
                onClick = onSkip,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_skip_button"),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_skip),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkMuted,
                )
            }
        }
    }
}

@Composable
private fun PrivacyPledgeRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val palette = LocalReceiptPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = palette.sage.copy(alpha = 0.12f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.sage,
                modifier = Modifier
                    .padding(8.dp)
                    .size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = ReceiptTextStyles.LineItemBold,
                color = palette.ink,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        }
        Text(
            text = stringResource(R.string.onboarding_pledge_zero),
            style = ReceiptTextStyles.CourseHeader,
            color = palette.sage,
        )
    }
}

@Composable
private fun StepIndicatorRow(
    currentStep: Int,
    totalSteps: Int,
) {
    val palette = LocalReceiptPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (i in 1..totalSteps) {
            val active = i == currentStep
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(if (active) 22.dp else 8.dp)
                    .background(
                        color = if (active) palette.ink else palette.rule,
                        shape = CircleShape,
                    ),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.onboarding_step_fmt, currentStep),
            style = ReceiptTextStyles.FooterFinePrint,
            color = palette.inkMuted,
        )
    }
}
