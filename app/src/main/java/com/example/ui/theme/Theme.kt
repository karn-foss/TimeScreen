package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppThemeMode
import com.example.data.ReceiptThemeStyle
import kotlinx.coroutines.delay

private fun colorSchemeFromPalette(p: ReceiptPalette) = if (p.isPaperDark) {
    darkColorScheme(
        primary = p.ink,
        onPrimary = p.paper,
        primaryContainer = p.paperSubtle,
        onPrimaryContainer = p.ink,
        secondary = p.sage,
        onSecondary = p.tabletopBottom,
        secondaryContainer = p.paperSubtle,
        onSecondaryContainer = p.sage,
        tertiary = p.crimson,
        onTertiary = Color.White,
        background = p.tabletopTop,
        onBackground = p.ink,
        surface = p.paper,
        onSurface = p.ink,
        surfaceVariant = p.paperSubtle,
        onSurfaceVariant = p.inkMuted,
        outline = p.rule,
        outlineVariant = p.rule.copy(alpha = 0.5f),
        surfaceContainerLowest = p.tabletopBottom,
        surfaceContainerLow = p.paper,
        surfaceContainer = p.tabletopTop,
        surfaceContainerHigh = p.paperSubtle,
        surfaceContainerHighest = p.paperSubtle,
    )
} else {
    lightColorScheme(
        primary = p.ink,
        onPrimary = p.paper,
        primaryContainer = p.paperSubtle,
        onPrimaryContainer = p.ink,
        secondary = p.sage,
        onSecondary = Color.White,
        secondaryContainer = p.paperSubtle,
        onSecondaryContainer = p.sage,
        tertiary = p.crimson,
        onTertiary = Color.White,
        background = p.tabletopTop,
        onBackground = p.ink,
        surface = p.paper,
        onSurface = p.ink,
        surfaceVariant = p.paperSubtle,
        onSurfaceVariant = p.inkMuted,
        outline = p.rule,
        outlineVariant = p.rule.copy(alpha = 0.5f),
        surfaceContainerLowest = p.paper,
        surfaceContainerLow = p.paperSubtle,
        surfaceContainer = p.paperSubtle,
        surfaceContainerHigh = p.tabletopTop,
        surfaceContainerHighest = p.tabletopBottom,
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun TimeCheckTheme(
    receiptThemeStyle: ReceiptThemeStyle = ReceiptThemeStyle.CLASSIC,
    appThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(appThemeMode) {
        if (appThemeMode == AppThemeMode.REGIONAL_TIME) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(60_000L)
            }
        }
    }

    val isDark = AppThemeMode.resolveIsDark(appThemeMode, systemDark, nowMillis)
    val receiptPalette = paletteForStyle(receiptThemeStyle, isDark)
    val colorScheme = colorSchemeFromPalette(receiptPalette)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalReceiptPalette provides receiptPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
