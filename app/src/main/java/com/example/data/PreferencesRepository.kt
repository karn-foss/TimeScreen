package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.receiptDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "timecheck_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DAILY_BUDGET_MINUTES = intPreferencesKey("daily_budget_minutes")
        val HEADER_TITLE = stringPreferencesKey("header_title")
        val DURATION_FORMAT = stringPreferencesKey("duration_format")
        val GROUP_BY_COURSE = booleanPreferencesKey("group_by_course")
        val SHOW_BARS = booleanPreferencesKey("show_bars")
        val SHOW_APP_ICONS = booleanPreferencesKey("show_app_icons")
        val BUNDLE_QUICK_PEEKS = booleanPreferencesKey("bundle_quick_peeks")
        val INCLUDE_SELF_APP = booleanPreferencesKey("include_self_app_v2")
        val RECEIPT_THEME_STYLE = stringPreferencesKey("paper_theme_mode")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val DAILY_NOTIFICATION_ENABLED = booleanPreferencesKey("daily_notification_enabled")
        val HIDDEN_PACKAGES = stringSetPreferencesKey("hidden_packages")
    }

    val preferencesFlow: Flow<ReceiptPreferences> = context.receiptDataStore.data.map { prefs ->
        ReceiptPreferences(
            dailyBudgetMinutes = prefs[Keys.DAILY_BUDGET_MINUTES] ?: 240,
            headerTitle = prefs[Keys.HEADER_TITLE]?.takeIf { it.isNotBlank() } ?: "TIMECHECK BISTRO",
            durationFormat = DurationFormat.fromId(prefs[Keys.DURATION_FORMAT]),
            groupByCourse = prefs[Keys.GROUP_BY_COURSE] ?: false,
            showProportionalBars = prefs[Keys.SHOW_BARS] ?: true,
            showAppIcons = prefs[Keys.SHOW_APP_ICONS] ?: true,
            bundleQuickPeeks = prefs[Keys.BUNDLE_QUICK_PEEKS] ?: true,
            includeSelfApp = prefs[Keys.INCLUDE_SELF_APP] ?: true,
            receiptThemeStyle = ReceiptThemeStyle.fromId(prefs[Keys.RECEIPT_THEME_STYLE]),
            appThemeMode = AppThemeMode.fromId(prefs[Keys.APP_THEME_MODE]),
            dailyNotificationEnabled = prefs[Keys.DAILY_NOTIFICATION_ENABLED] ?: false,
            hiddenPackages = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet(),
        )
    }

    suspend fun getCurrentPreferences(): ReceiptPreferences = preferencesFlow.first()

    suspend fun setDailyBudgetMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(30, 720)
        context.receiptDataStore.edit { it[Keys.DAILY_BUDGET_MINUTES] = clamped }
    }

    suspend fun setHeaderTitle(title: String) {
        val cleaned = title.trim().take(28).ifBlank { "TIMECHECK BISTRO" }
        context.receiptDataStore.edit { it[Keys.HEADER_TITLE] = cleaned }
    }

    suspend fun setDurationFormat(format: DurationFormat) {
        context.receiptDataStore.edit { it[Keys.DURATION_FORMAT] = format.id }
    }

    suspend fun setGroupByCourse(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.GROUP_BY_COURSE] = enabled }
    }

    suspend fun setShowProportionalBars(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.SHOW_BARS] = enabled }
    }

    suspend fun setShowAppIcons(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.SHOW_APP_ICONS] = enabled }
    }

    suspend fun setBundleQuickPeeks(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.BUNDLE_QUICK_PEEKS] = enabled }
    }

    suspend fun setIncludeSelfApp(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.INCLUDE_SELF_APP] = enabled }
    }

    suspend fun setReceiptThemeStyle(style: ReceiptThemeStyle) {
        context.receiptDataStore.edit { it[Keys.RECEIPT_THEME_STYLE] = style.id }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        context.receiptDataStore.edit { it[Keys.APP_THEME_MODE] = mode.id }
    }

    suspend fun setDailyNotificationEnabled(enabled: Boolean) {
        context.receiptDataStore.edit { it[Keys.DAILY_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun hidePackage(packageName: String) {
        context.receiptDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.HIDDEN_PACKAGES] = current + packageName
        }
    }

    suspend fun restorePackage(packageName: String) {
        context.receiptDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.HIDDEN_PACKAGES] = current - packageName
        }
    }
}
