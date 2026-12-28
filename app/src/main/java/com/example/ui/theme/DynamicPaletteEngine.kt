package com.example.ui.theme

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.data.ReceiptThemeStyle

data class MaterialYouWidgetColors(
    val bg: Int,
    val badgeBg: Int,
    val badgeText: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
    val alert: Int,
    val divider: Int,
    val progressTrack: Int,
)

/**
 * Generates authentic Material You (M3) wallpaper-based palettes across four distinct schemes:
 * - Tonal Spot: balanced, calm harmony anchored to the device wallpaper seed
 * - Expressive: shifted complementary accents and richer tinted containers
 * - Vibrant: higher-chroma energetic wallpaper accents with crisp contrast
 * - Monochrome: refined editorial grayscale lightly cast by the wallpaper hue
 *
 * Uses Android 12+ system dynamic colors when available, falls back to WallpaperColors on
 * Android 8.1–11, and uses a classic M3 indigo seed on older/headless environments.
 */
object DynamicPaletteEngine {

    private const val FALLBACK_SEED = 0xFF6750A4.toInt()

    private data class WallpaperSeeds(
        val primary: Int,
        val secondary: Int,
        val tertiary: Int,
    )

    private fun extractWallpaperSeeds(context: Context): WallpaperSeeds {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return try {
                val p = ContextCompat.getColor(context, android.R.color.system_accent1_500)
                val s = ContextCompat.getColor(context, android.R.color.system_accent2_500)
                val t = ContextCompat.getColor(context, android.R.color.system_accent3_500)
                WallpaperSeeds(primary = p, secondary = s, tertiary = t)
            } catch (_: Exception) {
                extractFromWallpaperManager(context)
            }
        }
        return extractFromWallpaperManager(context)
    }

    private fun extractFromWallpaperManager(context: Context): WallpaperSeeds {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                val wc = WallpaperManager.getInstance(context)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                if (wc != null) {
                    val p = wc.primaryColor.toArgb()
                    val s = wc.secondaryColor?.toArgb() ?: shiftHue(p, 35f, 0.7f)
                    val t = wc.tertiaryColor?.toArgb() ?: shiftHue(p, 120f, 0.9f)
                    return WallpaperSeeds(primary = p, secondary = s, tertiary = t)
                }
            } catch (_: Exception) {
                // Permission/headless fallback below
            }
        }
        return WallpaperSeeds(
            primary = FALLBACK_SEED,
            secondary = shiftHue(FALLBACK_SEED, 35f, 0.75f),
            tertiary = shiftHue(FALLBACK_SEED, 120f, 0.85f),
        )
    }

    fun resolveReceiptPalette(
        context: Context,
        style: ReceiptThemeStyle,
        isDark: Boolean,
    ): ReceiptPalette {
        if (!style.isMaterialYou) {
            return paletteForStyle(style, isDark)
        }
        val seeds = extractWallpaperSeeds(context)
        return buildPalette(seeds, style, isDark)
    }

    fun resolveM3WidgetColors(
        context: Context,
        style: ReceiptThemeStyle,
        isDark: Boolean,
    ): MaterialYouWidgetColors {
        val effectiveStyle = if (style.isMaterialYou) style else ReceiptThemeStyle.YOU_TONAL
        val p = resolveReceiptPalette(context, effectiveStyle, isDark)
        val badgeBg = when (effectiveStyle) {
            ReceiptThemeStyle.YOU_EXPRESSIVE -> p.amber.toArgb()
            ReceiptThemeStyle.YOU_VIBRANT -> p.sage.toArgb()
            ReceiptThemeStyle.YOU_MONOCHROME -> p.ink.toArgb()
            else -> p.sage.toArgb()
        }
        val badgeText = if (ColorUtils.calculateLuminance(badgeBg) > 0.45) {
            0xFF121212.toInt()
        } else {
            0xFFFFFFFF.toInt()
        }
        return MaterialYouWidgetColors(
            bg = p.paperSubtle.toArgb(),
            badgeBg = badgeBg,
            badgeText = badgeText,
            ink = p.ink.toArgb(),
            muted = p.inkMuted.toArgb(),
            accent = p.sage.toArgb(),
            alert = p.crimson.toArgb(),
            divider = p.rule.copy(alpha = 0.5f).toArgb(),
            progressTrack = p.barTrack.toArgb(),
        )
    }

    private fun buildPalette(
        seeds: WallpaperSeeds,
        style: ReceiptThemeStyle,
        isDark: Boolean,
    ): ReceiptPalette {
        val pHsl = FloatArray(3)
        ColorUtils.colorToHSL(seeds.primary, pHsl)
        val sHsl = FloatArray(3)
        ColorUtils.colorToHSL(seeds.secondary, sHsl)
        val tHsl = FloatArray(3)
        ColorUtils.colorToHSL(seeds.tertiary, tHsl)

        val h1 = pHsl[0]
        val h2 = sHsl[0]
        val h3 = tHsl[0]

        return when (style) {
            ReceiptThemeStyle.YOU_EXPRESSIVE -> buildExpressivePalette(h1, h2, h3, isDark)
            ReceiptThemeStyle.YOU_VIBRANT -> buildVibrantPalette(h1, h2, h3, isDark)
            ReceiptThemeStyle.YOU_MONOCHROME -> buildMonoPalette(h1, isDark)
            else -> buildTonalPalette(h1, h2, h3, isDark)
        }
    }

    private fun buildTonalPalette(h1: Float, h2: Float, h3: Float, isDark: Boolean): ReceiptPalette {
        return if (isDark) {
            ReceiptPalette(
                tabletopTop = hslColor(h1, 0.16f, 0.08f),
                tabletopBottom = hslColor(h1, 0.18f, 0.05f),
                paper = hslColor(h1, 0.16f, 0.13f),
                paperSubtle = hslColor(h1, 0.20f, 0.18f),
                ink = hslColor(h1, 0.22f, 0.92f),
                inkMuted = hslColor(h2, 0.16f, 0.72f),
                inkFaint = hslColor(h2, 0.14f, 0.54f),
                rule = hslColor(h1, 0.18f, 0.30f),
                sage = hslColor(h1, 0.58f, 0.72f),
                crimson = hslColor(4f, 0.72f, 0.72f),
                amber = hslColor(wrapHue(h3 + 22f), 0.62f, 0.72f),
                barTrack = hslColor(h1, 0.20f, 0.90f, alpha = 0.14f),
                isPaperDark = true,
            )
        } else {
            ReceiptPalette(
                tabletopTop = hslColor(h1, 0.28f, 0.90f),
                tabletopBottom = hslColor(h1, 0.26f, 0.83f),
                paper = hslColor(h1, 0.32f, 0.97f),
                paperSubtle = hslColor(h1, 0.34f, 0.92f),
                ink = hslColor(h1, 0.32f, 0.13f),
                inkMuted = hslColor(h2, 0.20f, 0.34f),
                inkFaint = hslColor(h2, 0.16f, 0.52f),
                rule = hslColor(h1, 0.22f, 0.74f),
                sage = hslColor(h1, 0.56f, 0.34f),
                crimson = hslColor(4f, 0.70f, 0.42f),
                amber = hslColor(wrapHue(h3 + 20f), 0.62f, 0.38f),
                barTrack = hslColor(h1, 0.25f, 0.20f, alpha = 0.10f),
                isPaperDark = false,
            )
        }
    }

    private fun buildExpressivePalette(h1: Float, h2: Float, h3: Float, isDark: Boolean): ReceiptPalette {
        val accentHue = wrapHue(h1)
        val secondaryHue = wrapHue(h1 + 52f)
        val tertiaryHue = wrapHue(h3 + 135f)
        return if (isDark) {
            ReceiptPalette(
                tabletopTop = hslColor(h2, 0.28f, 0.08f),
                tabletopBottom = hslColor(h2, 0.30f, 0.045f),
                paper = hslColor(accentHue, 0.26f, 0.14f),
                paperSubtle = hslColor(secondaryHue, 0.28f, 0.20f),
                ink = hslColor(accentHue, 0.30f, 0.94f),
                inkMuted = hslColor(secondaryHue, 0.26f, 0.76f),
                inkFaint = hslColor(secondaryHue, 0.20f, 0.56f),
                rule = hslColor(accentHue, 0.30f, 0.34f),
                sage = hslColor(accentHue, 0.78f, 0.72f),
                crimson = hslColor(352f, 0.85f, 0.72f),
                amber = hslColor(tertiaryHue, 0.82f, 0.72f),
                barTrack = hslColor(accentHue, 0.30f, 0.92f, alpha = 0.16f),
                isPaperDark = true,
            )
        } else {
            ReceiptPalette(
                tabletopTop = hslColor(secondaryHue, 0.42f, 0.89f),
                tabletopBottom = hslColor(h1, 0.38f, 0.81f),
                paper = hslColor(accentHue, 0.46f, 0.97f),
                paperSubtle = hslColor(secondaryHue, 0.48f, 0.91f),
                ink = hslColor(accentHue, 0.44f, 0.13f),
                inkMuted = hslColor(secondaryHue, 0.30f, 0.33f),
                inkFaint = hslColor(secondaryHue, 0.22f, 0.51f),
                rule = hslColor(accentHue, 0.34f, 0.72f),
                sage = hslColor(accentHue, 0.72f, 0.34f),
                crimson = hslColor(352f, 0.78f, 0.44f),
                amber = hslColor(tertiaryHue, 0.74f, 0.36f),
                barTrack = hslColor(accentHue, 0.40f, 0.20f, alpha = 0.12f),
                isPaperDark = false,
            )
        }
    }

    private fun buildVibrantPalette(h1: Float, h2: Float, h3: Float, isDark: Boolean): ReceiptPalette {
        val vividPrimary = wrapHue(h1)
        val vividComp = wrapHue(h1 + 145f)
        val vividWarn = wrapHue(h3 + 30f)
        return if (isDark) {
            ReceiptPalette(
                tabletopTop = hslColor(vividPrimary, 0.34f, 0.07f),
                tabletopBottom = hslColor(vividPrimary, 0.36f, 0.04f),
                paper = hslColor(vividPrimary, 0.32f, 0.13f),
                paperSubtle = hslColor(vividPrimary, 0.38f, 0.19f),
                ink = hslColor(vividPrimary, 0.32f, 0.95f),
                inkMuted = hslColor(h2, 0.34f, 0.78f),
                inkFaint = hslColor(h2, 0.26f, 0.58f),
                rule = hslColor(vividPrimary, 0.42f, 0.38f),
                sage = hslColor(vividPrimary, 0.90f, 0.70f),
                crimson = hslColor(355f, 0.92f, 0.70f),
                amber = hslColor(vividWarn, 0.90f, 0.68f),
                barTrack = hslColor(vividPrimary, 0.40f, 0.90f, alpha = 0.18f),
                isPaperDark = true,
            )
        } else {
            ReceiptPalette(
                tabletopTop = hslColor(vividPrimary, 0.52f, 0.88f),
                tabletopBottom = hslColor(vividComp, 0.40f, 0.82f),
                paper = hslColor(vividPrimary, 0.50f, 0.965f),
                paperSubtle = hslColor(vividPrimary, 0.56f, 0.90f),
                ink = hslColor(vividPrimary, 0.56f, 0.14f),
                inkMuted = hslColor(vividPrimary, 0.38f, 0.32f),
                inkFaint = hslColor(vividPrimary, 0.28f, 0.50f),
                rule = hslColor(vividPrimary, 0.42f, 0.70f),
                sage = hslColor(vividPrimary, 0.84f, 0.36f),
                crimson = hslColor(355f, 0.84f, 0.44f),
                amber = hslColor(vividWarn, 0.80f, 0.36f),
                barTrack = hslColor(vividPrimary, 0.45f, 0.20f, alpha = 0.12f),
                isPaperDark = false,
            )
        }
    }

    private fun buildMonoPalette(h1: Float, isDark: Boolean): ReceiptPalette {
        return if (isDark) {
            ReceiptPalette(
                tabletopTop = hslColor(h1, 0.05f, 0.07f),
                tabletopBottom = hslColor(h1, 0.05f, 0.04f),
                paper = hslColor(h1, 0.05f, 0.12f),
                paperSubtle = hslColor(h1, 0.06f, 0.18f),
                ink = hslColor(h1, 0.06f, 0.93f),
                inkMuted = hslColor(h1, 0.05f, 0.70f),
                inkFaint = hslColor(h1, 0.04f, 0.50f),
                rule = hslColor(h1, 0.05f, 0.28f),
                sage = hslColor(h1, 0.10f, 0.84f),
                crimson = hslColor(4f, 0.58f, 0.70f),
                amber = hslColor(38f, 0.48f, 0.72f),
                barTrack = hslColor(h1, 0.04f, 0.92f, alpha = 0.14f),
                isPaperDark = true,
            )
        } else {
            ReceiptPalette(
                tabletopTop = hslColor(h1, 0.06f, 0.90f),
                tabletopBottom = hslColor(h1, 0.06f, 0.84f),
                paper = hslColor(h1, 0.05f, 0.98f),
                paperSubtle = hslColor(h1, 0.06f, 0.93f),
                ink = hslColor(h1, 0.08f, 0.11f),
                inkMuted = hslColor(h1, 0.06f, 0.34f),
                inkFaint = hslColor(h1, 0.05f, 0.54f),
                rule = hslColor(h1, 0.06f, 0.76f),
                sage = hslColor(h1, 0.10f, 0.24f),
                crimson = hslColor(4f, 0.62f, 0.40f),
                amber = hslColor(38f, 0.50f, 0.36f),
                barTrack = hslColor(h1, 0.06f, 0.15f, alpha = 0.10f),
                isPaperDark = false,
            )
        }
    }

    private fun shiftHue(color: Int, degrees: Float, satFactor: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[0] = wrapHue(hsl[0] + degrees)
        hsl[1] = (hsl[1] * satFactor).coerceIn(0.1f, 0.95f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun wrapHue(h: Float): Float {
        var x = h % 360f
        if (x < 0f) x += 360f
        return x
    }

    private fun hslColor(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
        val argb = ColorUtils.HSLToColor(floatArrayOf(wrapHue(h), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f)))
        return Color(argb).copy(alpha = alpha)
    }
}
