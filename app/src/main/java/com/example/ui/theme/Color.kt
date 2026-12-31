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
val FrostStamp = Color(0xFF1F6FA8)
val FrostStampLight = Color(0xFF79C2F5)

val ReceiptPalette.frost: Color
    get() = if (isPaperDark) FrostStampLight else FrostStamp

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

// Dark & light adaptive counterparts so System / Light / Dark / Regional Time transform every theme
val ClassicDarkReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF171512),
    tabletopBottom = Color(0xFF0E0C0A),
    paper = Color(0xFF221F1B),
    paperSubtle = Color(0xFF2C2822),
    ink = Color(0xFFF3EEE3),
    inkMuted = Color(0xFFB5ADA0),
    inkFaint = Color(0xFF837B6F),
    rule = Color(0xFF474139),
    sage = SageStampLight,
    crimson = CrimsonStampLight,
    amber = AmberAccentLight,
    barTrack = Color(0x24F3EEE3),
    isPaperDark = true,
)

val SakuraDarkReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF1C1315),
    tabletopBottom = Color(0xFF120B0D),
    paper = Color(0xFF281B1E),
    paperSubtle = Color(0xFF342428),
    ink = Color(0xFFFAEAE8),
    inkMuted = Color(0xFFCFAEB2),
    inkFaint = Color(0xFF9E7D82),
    rule = Color(0xFF593D43),
    sage = Color(0xFF77C9A6),
    crimson = Color(0xFFFF8A9B),
    amber = Color(0xFFF0B08A),
    barTrack = Color(0x24FAEAE8),
    isPaperDark = true,
)

val MatchaDarkReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF111813),
    tabletopBottom = Color(0xFF0B100D),
    paper = Color(0xFF1A241E),
    paperSubtle = Color(0xFF233028),
    ink = Color(0xFFE8F1E4),
    inkMuted = Color(0xFFA7BFA9),
    inkFaint = Color(0xFF758D78),
    rule = Color(0xFF3A4F40),
    sage = Color(0xFF75CFA0),
    crimson = Color(0xFFF08D73),
    amber = Color(0xFFE8C16E),
    barTrack = Color(0x24E8F1E4),
    isPaperDark = true,
)

val GoldenDarkReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFF1B140E),
    tabletopBottom = Color(0xFF120D09),
    paper = Color(0xFF261C14),
    paperSubtle = Color(0xFF32261C),
    ink = Color(0xFFFBEFD4),
    inkMuted = Color(0xFFCDB492),
    inkFaint = Color(0xFF9B8263),
    rule = Color(0xFF57422F),
    sage = Color(0xFF77C893),
    crimson = Color(0xFFF27E72),
    amber = Color(0xFFF4B65E),
    barTrack = Color(0x24FBEFD4),
    isPaperDark = true,
)

val EspressoLightReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFEAE3DA),
    tabletopBottom = Color(0xFFD6CCC0),
    paper = Color(0xFFF9F4EE),
    paperSubtle = Color(0xFFEEE6DC),
    ink = Color(0xFF2B231D),
    inkMuted = Color(0xFF6B5F55),
    inkFaint = Color(0xFF998C80),
    rule = Color(0xFFC4B6A6),
    sage = SageStamp,
    crimson = CrimsonStamp,
    amber = AmberAccent,
    barTrack = Color(0x182B231D),
    isPaperDark = false,
)

val BlueprintLightReceiptPalette = ReceiptPalette(
    tabletopTop = Color(0xFFDCEAF6),
    tabletopBottom = Color(0xFFC5DCEE),
    paper = Color(0xFFF2F8FD),
    paperSubtle = Color(0xFFE3EFF9),
    ink = Color(0xFF102A43),
    inkMuted = Color(0xFF3D6182),
    inkFaint = Color(0xFF6B8BAA),
    rule = Color(0xFF9FBED9),
    sage = Color(0xFF1C7C5D),
    crimson = Color(0xFFBA2D33),
    amber = Color(0xFFA86B14),
    barTrack = Color(0x18102A43),
    isPaperDark = false,
)

fun paletteForStyle(style: ReceiptThemeStyle): ReceiptPalette = when (style) {
    ReceiptThemeStyle.YOU_TONAL,
    ReceiptThemeStyle.YOU_EXPRESSIVE,
    ReceiptThemeStyle.YOU_VIBRANT,
    ReceiptThemeStyle.YOU_MONOCHROME -> ClassicReceiptPalette
    ReceiptThemeStyle.CLASSIC -> ClassicReceiptPalette
    ReceiptThemeStyle.ESPRESSO -> EspressoReceiptPalette
    ReceiptThemeStyle.SAKURA -> SakuraReceiptPalette
    ReceiptThemeStyle.MATCHA -> MatchaReceiptPalette
    ReceiptThemeStyle.BLUEPRINT -> BlueprintReceiptPalette
    ReceiptThemeStyle.GOLDEN -> GoldenReceiptPalette
}

fun paletteForStyle(style: ReceiptThemeStyle, isDark: Boolean): ReceiptPalette =
    if (isDark) {
        when (style) {
            ReceiptThemeStyle.YOU_TONAL,
            ReceiptThemeStyle.YOU_EXPRESSIVE,
            ReceiptThemeStyle.YOU_VIBRANT,
            ReceiptThemeStyle.YOU_MONOCHROME -> ClassicDarkReceiptPalette
            ReceiptThemeStyle.CLASSIC -> ClassicDarkReceiptPalette
            ReceiptThemeStyle.ESPRESSO -> EspressoReceiptPalette
            ReceiptThemeStyle.SAKURA -> SakuraDarkReceiptPalette
            ReceiptThemeStyle.MATCHA -> MatchaDarkReceiptPalette
            ReceiptThemeStyle.BLUEPRINT -> BlueprintReceiptPalette
            ReceiptThemeStyle.GOLDEN -> GoldenDarkReceiptPalette
        }
    } else {
        when (style) {
            ReceiptThemeStyle.YOU_TONAL,
            ReceiptThemeStyle.YOU_EXPRESSIVE,
            ReceiptThemeStyle.YOU_VIBRANT,
            ReceiptThemeStyle.YOU_MONOCHROME -> ClassicReceiptPalette
            ReceiptThemeStyle.CLASSIC -> ClassicReceiptPalette
            ReceiptThemeStyle.ESPRESSO -> EspressoLightReceiptPalette
            ReceiptThemeStyle.SAKURA -> SakuraReceiptPalette
            ReceiptThemeStyle.MATCHA -> MatchaReceiptPalette
            ReceiptThemeStyle.BLUEPRINT -> BlueprintLightReceiptPalette
            ReceiptThemeStyle.GOLDEN -> GoldenReceiptPalette
        }
    }

val LocalReceiptPalette = staticCompositionLocalOf { ClassicReceiptPalette }
