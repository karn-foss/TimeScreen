package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.ReceiptThemeStyle

// Shared Accent Constants
val ForestEspresso = Color(0xFF1F2C22)
val ForestEspressoDeep = Color(0xFF151E17)
val SageStamp = Color(0xFF256347)
val SageStampLight = Color(0xFF66B38B)
val CrimsonStamp = Color(0xFFB32D22)
val CrimsonStampLight = Color(0xFFEC746A)
val AmberAccent = Color(0xFFA86716)
val AmberAccentLight = Color(0xFFE0A452)

@Immutable
data class ReceiptPalette(
    val tabletopTop: Color,
    val tabletopBottom: Color,
    val paper: Color,
    val paperSubtle: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val rule: Color,
    val sage: Color,
    val crimson: Color,
    val amber: Color,
    val barTrack: Color,
    val isPaperDark: Boolean,
)

// 1. Classic Bistro (warm cream thermal paper on travertine counter)
val ClassicReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFECE6DB),
    tabletopBottom = Color(0xFFD9D0C2),
    paper = Color(0xFFFCF9F1),
    paperSubtle = Color(0xFFF3EEE2),
    ink = Color(0xFF1E1B17),
    inkMuted = Color(0xFF5D564C),
    inkFaint = Color(0xFF8C8375),
    rule = Color(0xFFB9B0A0),
    sage = SageStamp,
    crimson = CrimsonStamp,
    amber = AmberAccent,
    barTrack = Color(0x181E1B17),
    isPaperDark = false,
)

// 2. Midnight Espresso (smoked dark receipt on walnut tabletop)
val EspressoReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF1B1714),
    tabletopBottom = Color(0xFF100D0B),
    paper = Color(0xFF24201C),
    paperSubtle = Color(0xFF2E2923),
    ink = Color(0xFFF3EDE2),
    inkMuted = Color(0xFFB8AFA1),
    inkFaint = Color(0xFF877E70),
    rule = Color(0xFF4D463D),
    sage = SageStampLight,
    crimson = CrimsonStampLight,
    amber = AmberAccentLight,
    barTrack = Color(0x24F3EDE2),
    isPaperDark = true,
)

// 3. Sakura Tea (soft blush washi paper, plum-espresso ink)
val SakuraReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFF2E2E0),
    tabletopBottom = Color(0xFFE3CCC9),
    paper = Color(0xFFFFF5F4),
    paperSubtle = Color(0xFFF9E9E7),
    ink = Color(0xFF3A2227),
    inkMuted = Color(0xFF7A555D),
    inkFaint = Color(0xFFA68189),
    rule = Color(0xFFD4B0B6),
    sage = Color(0xFF3B6E5C),
    crimson = Color(0xFFBC3A4C),
    amber = Color(0xFFB46543),
    barTrack = Color(0x183A2227),
    isPaperDark = false,
)

// 4. Matcha Cafe (pale sage cotton paper, deep forest ink)
val MatchaReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFDCE3D5),
    tabletopBottom = Color(0xFFC4CFB9),
    paper = Color(0xFFF3F7EE),
    paperSubtle = Color(0xFFE6EDE0),
    ink = Color(0xFF192E22),
    inkMuted = Color(0xFF4C6355),
    inkFaint = Color(0xFF7A8E80),
    rule = Color(0xFFAEBFA9),
    sage = Color(0xFF2A6F4E),
    crimson = Color(0xFFB8452C),
    amber = Color(0xFF9C721D),
    barTrack = Color(0x18192E22),
    isPaperDark = false,
)

// 5. Blueprint Ledger (architectural drafting blue ticket, chalk ink)
val BlueprintReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF0C1A29),
    tabletopBottom = Color(0xFF07111C),
    paper = Color(0xFF132A40),
    paperSubtle = Color(0xFF1B3752),
    ink = Color(0xFFECF5FF),
    inkMuted = Color(0xFFA3C2E0),
    inkFaint = Color(0xFF6B8FB3),
    rule = Color(0xFF3B6387),
    sage = Color(0xFF5AD1A4),
    crimson = Color(0xFFFF7A70),
    amber = Color(0xFFF2BE63),
    barTrack = Color(0x28ECF5FF),
    isPaperDark = true,
)

// 6. Golden Diner (retro buttered-amber guest check, roasted brown ink)
val GoldenReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFE8D5B5),
    tabletopBottom = Color(0xFFD2B990),
    paper = Color(0xFFFEF5DC),
    paperSubtle = Color(0xFFF5E7C1),
    ink = Color(0xFF362214),
    inkMuted = Color(0xFF6E4E34),
    inkFaint = Color(0xFF9A7B60),
    rule = Color(0xFFCBB082),
    sage = Color(0xFF326A41),
    crimson = Color(0xFFB92E24),
    amber = Color(0xFFA85E0D),
    barTrack = Color(0x18362214),
    isPaperDark = false,
)

fun paletteForStyle(style: ReceiptThemeStyle): ReceiptPalette = when (style) {
    ReceiptThemeStyle.CLASSIC -> ClassicReceiptPalette
    ReceiptThemeStyle.ESPRESSO -> EspressoReceiptPalette
    ReceiptThemeStyle.SAKURA -> SakuraReceiptPalette
    ReceiptThemeStyle.MATCHA -> MatchaReceiptPalette
    ReceiptThemeStyle.BLUEPRINT -> BlueprintReceiptPalette
    ReceiptThemeStyle.GOLDEN -> GoldenReceiptPalette
}

val LocalReceiptPalette = staticCompositionLocalOf { ClassicReceiptPalette }
