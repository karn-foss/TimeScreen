package com.example.widgets

import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import com.example.R

enum class StyledLayoutVariant(@LayoutRes val layoutRes: Int, val fontVariant: Int) {
    GLASS(R.layout.widget_styled_glass, ReceiptWidgetListService.FONT_SANS),
    HUD(R.layout.widget_styled_hud, ReceiptWidgetListService.FONT_MONO),
    EDITORIAL(R.layout.widget_styled_editorial, ReceiptWidgetListService.FONT_SERIF),
}

data class StyledVisualPalette(
    @DrawableRes val bgRes: Int,
    @DrawableRes val badgeBgRes: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
    val alert: Int,
    val badgeText: Int,
    val divider: Int,
    val iconTint: Int,
)

data class StyledWidgetSpec(
    val variant: StyledLayoutVariant,
    val headerLabel: String,
    val badgeUnder: String,
    val badgeOver: String,
    val badgeEmpty: String,
    val emptyRowsText: String,
    val light: StyledVisualPalette,
    val dark: StyledVisualPalette,
) {
    fun palette(isDark: Boolean): StyledVisualPalette = if (isDark) dark else light
}

enum class StyledWidgetLook(
    val providerClassName: String,
    val spec: StyledWidgetSpec,
) {
    GLASS(
        providerClassName = TimeCheckGlassWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.GLASS,
            headerLabel = "TIMECHECK",
            badgeUnder = "BALANCED",
            badgeOver = "OVER CAP",
            badgeEmpty = "CLEAR",
            emptyRowsText = "No app activity yet",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_glass,
                badgeBgRes = R.drawable.bg_widget_glass_badge,
                ink = 0xFF0F172A.toInt(),
                muted = 0xFF475569.toInt(),
                accent = 0xFF007AFF.toInt(),
                alert = 0xFFE11D48.toInt(),
                badgeText = 0xFF0F172A.toInt(),
                divider = 0x240F172A.toInt(),
                iconTint = 0xFF0F172A.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_glass_dark,
                badgeBgRes = R.drawable.bg_widget_glass_badge_dark,
                ink = 0xFFF8FAFC.toInt(),
                muted = 0xFFCBD5E1.toInt(),
                accent = 0xFF60A5FA.toInt(),
                alert = 0xFFFB7185.toInt(),
                badgeText = 0xFFF8FAFC.toInt(),
                divider = 0x33FFFFFF.toInt(),
                iconTint = 0xFFF8FAFC.toInt(),
            ),
        ),
    ),
    M3(
        providerClassName = TimeCheckM3WidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.GLASS,
            headerLabel = "TimeCheck",
            badgeUnder = "On track",
            badgeOver = "Over cap",
            badgeEmpty = "Quiet day",
            emptyRowsText = "Nothing logged today",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_m3,
                badgeBgRes = R.drawable.bg_widget_m3_badge,
                ink = 0xFF1D192B.toInt(),
                muted = 0xFF625B71.toInt(),
                accent = 0xFF6750A4.toInt(),
                alert = 0xFFB3261E.toInt(),
                badgeText = 0xFFFFFFFF.toInt(),
                divider = 0x336750A4.toInt(),
                iconTint = 0xFF1D192B.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_m3_dark,
                badgeBgRes = R.drawable.bg_widget_m3_badge_dark,
                ink = 0xFFE6E0E9.toInt(),
                muted = 0xFFCAC4D0.toInt(),
                accent = 0xFFD0BCFF.toInt(),
                alert = 0xFFF2B8B5.toInt(),
                badgeText = 0xFF381E72.toInt(),
                divider = 0x40D0BCFF.toInt(),
                iconTint = 0xFFE6E0E9.toInt(),
            ),
        ),
    ),
    GAMING(
        providerClassName = TimeCheckGamingWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.HUD,
            headerLabel = "// DAILY XP",
            badgeUnder = "NOMINAL",
            badgeOver = "CRITICAL",
            badgeEmpty = "STANDBY",
            emptyRowsText = "NO ACTIVE SESSIONS",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_gaming_light,
                badgeBgRes = R.drawable.bg_widget_gaming_badge_light,
                ink = 0xFF0F172A.toInt(),
                muted = 0xFF334155.toInt(),
                accent = 0xFF059669.toInt(),
                alert = 0xFFDC2626.toInt(),
                badgeText = 0xFF065F46.toInt(),
                divider = 0x44059669.toInt(),
                iconTint = 0xFF059669.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_gaming,
                badgeBgRes = R.drawable.bg_widget_gaming_badge,
                ink = 0xFFF0FDF4.toInt(),
                muted = 0xFF86EFAC.toInt(),
                accent = 0xFF39FF88.toInt(),
                alert = 0xFFFF3B5C.toInt(),
                badgeText = 0xFF39FF88.toInt(),
                divider = 0x4439FF88.toInt(),
                iconTint = 0xFF39FF88.toInt(),
            ),
        ),
    ),
    CYBER(
        providerClassName = TimeCheckCyberWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.HUD,
            headerLabel = "SYS // CHECK",
            badgeUnder = "IN SYNC",
            badgeOver = "OVERLOAD",
            badgeEmpty = "IDLE",
            emptyRowsText = "AWAITING TELEMETRY",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_cyber_light,
                badgeBgRes = R.drawable.bg_widget_cyber_badge_light,
                ink = 0xFF4A044E.toInt(),
                muted = 0xFF86198F.toInt(),
                accent = 0xFF0891B2.toInt(),
                alert = 0xFFDB2777.toInt(),
                badgeText = 0xFF164E63.toInt(),
                divider = 0x44DB2777.toInt(),
                iconTint = 0xFFDB2777.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_cyber,
                badgeBgRes = R.drawable.bg_widget_cyber_badge,
                ink = 0xFFFCE7F3.toInt(),
                muted = 0xFFC084FC.toInt(),
                accent = 0xFF00F0FF.toInt(),
                alert = 0xFFFF2A85.toInt(),
                badgeText = 0xFF00F0FF.toInt(),
                divider = 0x5500F0FF.toInt(),
                iconTint = 0xFF00F0FF.toInt(),
            ),
        ),
    ),
    TERMINAL(
        providerClassName = TimeCheckTerminalWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.HUD,
            headerLabel = "[TIMECHECK:~$]",
            badgeUnder = "OK",
            badgeOver = "WARN",
            badgeEmpty = "EMPTY",
            emptyRowsText = "> no entries found",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_terminal_light,
                badgeBgRes = R.drawable.bg_widget_terminal_badge_light,
                ink = 0xFF14532D.toInt(),
                muted = 0xFF166534.toInt(),
                accent = 0xFF15803D.toInt(),
                alert = 0xFFB45309.toInt(),
                badgeText = 0xFF14532D.toInt(),
                divider = 0x3A15803D.toInt(),
                iconTint = 0xFF15803D.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_terminal,
                badgeBgRes = R.drawable.bg_widget_terminal_badge,
                ink = 0xFF4AF626.toInt(),
                muted = 0xFF2F9E44.toInt(),
                accent = 0xFF4AF626.toInt(),
                alert = 0xFFFFB000.toInt(),
                badgeText = 0xFF4AF626.toInt(),
                divider = 0x3A4AF626.toInt(),
                iconTint = 0xFF4AF626.toInt(),
            ),
        ),
    ),
    NEWSPAPER(
        providerClassName = TimeCheckNewspaperWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.EDITORIAL,
            headerLabel = "THE DAILY CHECK",
            badgeUnder = "ON CAP",
            badgeOver = "OVER CAP",
            badgeEmpty = "NO PRINT",
            emptyRowsText = "No stories filed today",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_newspaper,
                badgeBgRes = R.drawable.bg_widget_newspaper_badge,
                ink = 0xFF141414.toInt(),
                muted = 0xFF4A4A4A.toInt(),
                accent = 0xFF256347.toInt(),
                alert = 0xFFA31621.toInt(),
                badgeText = 0xFFF7F4EE.toInt(),
                divider = 0xFF141414.toInt(),
                iconTint = 0xFF141414.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_newspaper_dark,
                badgeBgRes = R.drawable.bg_widget_newspaper_badge_dark,
                ink = 0xFFF5F1E8.toInt(),
                muted = 0xFFC2BDB2.toInt(),
                accent = 0xFF7AD3A4.toInt(),
                alert = 0xFFFF858F.toInt(),
                badgeText = 0xFF141414.toInt(),
                divider = 0xFFE5E0D5.toInt(),
                iconTint = 0xFFF5F1E8.toInt(),
            ),
        ),
    ),
    BLUEPRINT(
        providerClassName = TimeCheckBlueprintWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.EDITORIAL,
            headerLabel = "DWG · TIMECHECK",
            badgeUnder = "SPEC OK",
            badgeOver = "EXCEEDS",
            badgeEmpty = "BLANK",
            emptyRowsText = "NO DATA RECORDED",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_blueprint_light,
                badgeBgRes = R.drawable.bg_widget_blueprint_badge_light,
                ink = 0xFF1E3A8A.toInt(),
                muted = 0xFF1D4ED8.toInt(),
                accent = 0xFF1D4ED8.toInt(),
                alert = 0xFFB45309.toInt(),
                badgeText = 0xFF1E3A8A.toInt(),
                divider = 0x551D4ED8.toInt(),
                iconTint = 0xFF1E3A8A.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_blueprint,
                badgeBgRes = R.drawable.bg_widget_blueprint_badge,
                ink = 0xFFF0F8FF.toInt(),
                muted = 0xFF9ECDF5.toInt(),
                accent = 0xFF7CC4FA.toInt(),
                alert = 0xFFFFD166.toInt(),
                badgeText = 0xFFEAF4FF.toInt(),
                divider = 0x667CC4FA.toInt(),
                iconTint = 0xFFEAF4FF.toInt(),
            ),
        ),
    ),
    PASTEL(
        providerClassName = TimeCheckPastelWidgetProvider::class.java.name,
        spec = StyledWidgetSpec(
            variant = StyledLayoutVariant.GLASS,
            headerLabel = "Daily Balance",
            badgeUnder = "Cozy",
            badgeOver = "Busy day",
            badgeEmpty = "Fresh",
            emptyRowsText = "No apps used yet",
            light = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_pastel,
                badgeBgRes = R.drawable.bg_widget_pastel_badge,
                ink = 0xFF3A261C.toInt(),
                muted = 0xFF7F5A45.toInt(),
                accent = 0xFF2A9D8F.toInt(),
                alert = 0xFFD64550.toInt(),
                badgeText = 0xFFFFF8F0.toInt(),
                divider = 0x223A261C.toInt(),
                iconTint = 0xFF3A261C.toInt(),
            ),
            dark = StyledVisualPalette(
                bgRes = R.drawable.bg_widget_pastel_dark,
                badgeBgRes = R.drawable.bg_widget_pastel_badge_dark,
                ink = 0xFFFDEBD8.toInt(),
                muted = 0xFFDDBCA3.toInt(),
                accent = 0xFF64DFCE.toInt(),
                alert = 0xFFFF8591.toInt(),
                badgeText = 0xFF2C1810.toInt(),
                divider = 0x33FDEBD8.toInt(),
                iconTint = 0xFFFDEBD8.toInt(),
            ),
        ),
    );

    companion object {
        fun byProviderClass(className: String): StyledWidgetLook? =
            entries.firstOrNull { it.providerClassName == className }
    }
}

enum class SquareWidgetLook(
    val providerClassName: String,
    val baseLook: StyledWidgetLook?,
    val headerLabel: String,
    val progressViewId: Int,
    val fontVariant: Int,
) {
    GLASS(
        providerClassName = TimeCheckSquareGlassWidgetProvider::class.java.name,
        baseLook = StyledWidgetLook.GLASS,
        headerLabel = "TIMECHECK",
        progressViewId = R.id.ws2_prog_glass,
        fontVariant = ReceiptWidgetListService.FONT_SANS,
    ),
    M3(
        providerClassName = TimeCheckSquareM3WidgetProvider::class.java.name,
        baseLook = StyledWidgetLook.M3,
        headerLabel = "TimeCheck",
        progressViewId = R.id.ws2_prog_m3,
        fontVariant = ReceiptWidgetListService.FONT_SANS,
    ),
    GAMING(
        providerClassName = TimeCheckSquareGamingWidgetProvider::class.java.name,
        baseLook = StyledWidgetLook.GAMING,
        headerLabel = "// XP CUBE",
        progressViewId = R.id.ws2_prog_neon,
        fontVariant = ReceiptWidgetListService.FONT_MONO,
    ),
    RETRO(
        providerClassName = TimeCheckSquareRetroWidgetProvider::class.java.name,
        baseLook = null,
        headerLabel = "★ CHECK ★",
        progressViewId = R.id.ws2_prog_retro,
        fontVariant = ReceiptWidgetListService.FONT_MONO,
    );

    companion object {
        fun byProviderClass(className: String): SquareWidgetLook? =
            entries.firstOrNull { it.providerClassName == className }
    }
}
