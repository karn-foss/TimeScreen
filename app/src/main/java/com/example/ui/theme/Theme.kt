package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ReceiptThemeStyle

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

@Composable
fun TimeCheckTheme(
    receiptThemeStyle: ReceiptThemeStyle = ReceiptThemeStyle.CLASSIC,
    content: @Composable () -> Unit,
) {
    val receiptPalette = paletteForStyle(receiptThemeStyle)
    val colorScheme = colorSchemeFromPalette(receiptPalette)

    CompositionLocalProvider(LocalReceiptPalette provides receiptPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
