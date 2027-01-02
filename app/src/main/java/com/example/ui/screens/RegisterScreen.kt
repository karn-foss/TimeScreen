package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.AppChangelog
import com.example.data.AppThemeMode
import com.example.data.AutoBackupSchedule
import com.example.data.BackupFormat
import com.example.data.DurationFormat
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.ReceiptThemeStyle
import com.example.ui.components.ReceiptDashedDivider
import com.example.ui.components.ReceiptThemeGrid
import com.example.ui.components.TabletopBackground
import com.example.ui.theme.LocalReceiptPalette
import com.example.ui.theme.ReceiptTextStyles
import com.example.ui.theme.SpaceMonoFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    hasUsageAccess: Boolean,
    archivedDaysCount: Int,
    isAutoBackupRunning: Boolean,
    preferences: ReceiptPreferences,
    resolveAppLabel: (String) -> String,
    onBudgetChange: (Int) -> Unit,
    onUserNameChange: (String) -> Unit,
    onHeaderTitleChange: (String) -> Unit,
    onDurationFormatChange: (DurationFormat) -> Unit,
    onReceiptThemeChange: (ReceiptThemeStyle) -> Unit,
    onAppThemeModeChange: (AppThemeMode) -> Unit,
    onDailyNotifToggle: (Boolean) -> Unit,
    onSendTestBill: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onGroupByCourseChange: (Boolean) -> Unit,
    onShowBarsChange: (Boolean) -> Unit,
    onShowIconsChange: (Boolean) -> Unit,
    onBundlePeeksChange: (Boolean) -> Unit,
    onIncludeSelfChange: (Boolean) -> Unit,
    onPerAppAlertsToggle: (Boolean) -> Unit,
    onSetAppLimit: (String, Int?) -> Unit,
    onRestorePackage: (String) -> Unit,
    onExportBackup: (Uri, BackupFormat) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onSetAutoBackupFolder: (Uri) -> Unit,
    onSetAutoBackupSchedule: (AutoBackupSchedule) -> Unit,
    onSetAutoBackupFormat: (BackupFormat) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalReceiptPalette.current
    val context = LocalContext.current
    var showTitleDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showHiddenSheet by remember { mutableStateOf(false) }
    var showLimitsSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var showChangelogSheet by remember { mutableStateOf(false) }

    val hasNotifPermission = {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onDailyNotifToggle(true)
        } else {
            onDailyNotifToggle(false)
            onNotifyMessage(context.getString(R.string.notif_permission_needed))
        }
    }
    val testBillPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSendTestBill()
        } else {
            onNotifyMessage(context.getString(R.string.notif_permission_needed))
        }
    }
    val appAlertPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onPerAppAlertsToggle(true)
        } else {
            onPerAppAlertsToggle(false)
            onNotifyMessage(context.getString(R.string.notif_permission_needed))
        }
    }
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.JSON.mimeType),
    ) { uri ->
        if (uri != null) onExportBackup(uri, BackupFormat.JSON)
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.CSV.mimeType),
    ) { uri ->
        if (uri != null) onExportBackup(uri, BackupFormat.CSV)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }
    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) onSetAutoBackupFolder(uri)
    }

    TabletopBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.register_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.ink,
                        )
                        Text(
                            text = stringResource(R.string.register_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted,
                        )
                    }
                    IconButton(
                        onClick = { showThemeSheet = true },
                        modifier = Modifier.testTag("open_theme_picker_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = stringResource(R.string.action_choose_theme),
                            tint = palette.ink,
                        )
                    }
                }
            }

            // Appearance / Dark Theme Section
            item {
                val systemDark = isSystemInDarkTheme()
                val resolvedDark = AppThemeMode.resolveIsDark(preferences.appThemeMode, systemDark)
                SettingsCard(
                    title = stringResource(R.string.setting_section_appearance),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setting_theme_mode_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                AppThemeMode.SYSTEM to R.string.theme_mode_system,
                                AppThemeMode.LIGHT to R.string.theme_mode_light,
                                AppThemeMode.DARK to R.string.theme_mode_dark,
                                AppThemeMode.REGIONAL_TIME to R.string.theme_mode_regional,
                            )
                        ) { (mode, labelRes) ->
                            FilterChip(
                                selected = preferences.appThemeMode == mode,
                                onClick = { onAppThemeModeChange(mode) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.ink,
                                    selectedLabelColor = palette.paper,
                                ),
                                modifier = Modifier.testTag("theme_mode_${mode.id}_chip"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (preferences.appThemeMode == AppThemeMode.REGIONAL_TIME) {
                                if (resolvedDark) R.string.theme_mode_regional_dark_desc
                                else R.string.theme_mode_regional_light_desc
                            } else {
                                R.string.theme_mode_widget_sync_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                    )
                }
            }

            // Daily Budget Section
            item {
                SettingsCard(
                    title = stringResource(R.string.setting_section_budget),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.setting_budget_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.ink,
                        )
                        Text(
                            text = ReceiptFormatters.formatMinutesBudget(preferences.dailyBudgetMinutes),
                            style = ReceiptTextStyles.LineItemBold,
                            color = palette.sage,
                        )
                    }
                    Slider(
                        value = preferences.dailyBudgetMinutes.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(30, 720)
                            onBudgetChange(snapped)
                        },
                        valueRange = 30f..720f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.ink,
                            activeTrackColor = palette.ink,
                            inactiveTrackColor = palette.rule,
                        ),
                        modifier = Modifier.testTag("budget_slider"),
                    )
                    val presets = listOf(60, 120, 180, 240, 360)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { mins ->
                            FilterChip(
                                selected = preferences.dailyBudgetMinutes == mins,
                                onClick = { onBudgetChange(mins) },
                                label = { Text("${mins / 60}h") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.ink,
                                    selectedLabelColor = palette.paper,
                                ),
                                modifier = Modifier.testTag("budget_preset_${mins}m"),
                            )
                        }
                    }
                }
            }

            // Receipt Formatting Section
            item {
                SettingsCard(
                    title = stringResource(R.string.setting_section_receipt),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showNameDialog = true }
                            .padding(vertical = 8.dp)
                            .testTag("edit_user_name_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_user_name),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = preferences.userName.ifBlank {
                                    stringResource(R.string.setting_user_name_empty)
                                },
                                style = ReceiptTextStyles.Meta,
                                color = if (preferences.userName.isBlank()) palette.inkFaint else palette.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.setting_user_name),
                            tint = palette.inkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showTitleDialog = true }
                            .padding(vertical = 8.dp)
                            .testTag("edit_header_title_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_header_name),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = preferences.headerTitle,
                                style = ReceiptTextStyles.Meta,
                                color = palette.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.setting_header_name),
                            tint = palette.inkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.setting_duration_format),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            DurationFormat.HM to R.string.format_hm,
                            DurationFormat.MINUTES to R.string.format_minutes,
                            DurationFormat.CLOCK to R.string.format_clock,
                        ).forEach { (fmt, labelRes) ->
                            FilterChip(
                                selected = preferences.durationFormat == fmt,
                                onClick = { onDurationFormatChange(fmt) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.ink,
                                    selectedLabelColor = palette.paper,
                                ),
                                modifier = Modifier.testTag("format_${fmt.id}_chip"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.setting_paper_theme),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ReceiptThemeGrid(
                        selectedStyle = preferences.receiptThemeStyle,
                        onSelectStyle = onReceiptThemeChange,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))

                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_group_courses),
                        description = stringResource(R.string.setting_group_courses_desc),
                        checked = preferences.groupByCourse,
                        onCheckedChange = onGroupByCourseChange,
                        testTag = "switch_group_courses",
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_show_bars),
                        description = stringResource(R.string.setting_show_bars_desc),
                        checked = preferences.showProportionalBars,
                        onCheckedChange = onShowBarsChange,
                        testTag = "switch_show_bars",
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_show_icons),
                        description = stringResource(R.string.setting_show_icons_desc),
                        checked = preferences.showAppIcons,
                        onCheckedChange = onShowIconsChange,
                        testTag = "switch_show_icons",
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_bundle_peeks),
                        description = stringResource(R.string.setting_bundle_peeks_desc),
                        checked = preferences.bundleQuickPeeks,
                        onCheckedChange = onBundlePeeksChange,
                        testTag = "switch_bundle_peeks",
                    )
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_include_self),
                        description = stringResource(R.string.setting_include_self_desc),
                        checked = preferences.includeSelfApp,
                        onCheckedChange = onIncludeSelfChange,
                        testTag = "switch_include_self",
                    )
                }
            }

            // Daily 22:00 Bill Notification Section
            item {
                val notifGranted = hasNotifPermission()
                SettingsCard(
                    title = stringResource(R.string.setting_section_notif),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable {
                                val next = !preferences.dailyNotificationEnabled
                                if (next && !hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onDailyNotifToggle(next)
                                }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("daily_notif_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = if (preferences.dailyNotificationEnabled && notifGranted) palette.sage else palette.inkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_daily_notif_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(
                                    when {
                                        preferences.dailyNotificationEnabled && notifGranted ->
                                            R.string.setting_daily_notif_on
                                        preferences.dailyNotificationEnabled && !notifGranted ->
                                            R.string.setting_daily_notif_denied
                                        else -> R.string.setting_daily_notif_off
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (preferences.dailyNotificationEnabled && notifGranted) palette.sage else palette.inkMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = preferences.dailyNotificationEnabled && notifGranted,
                            onCheckedChange = { next ->
                                if (next && !hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onDailyNotifToggle(next)
                                }
                            },
                            modifier = Modifier.testTag("daily_notif_switch"),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            if (!hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                testBillPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestBill()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_test_bill_button"),
                    ) {
                        Text(stringResource(R.string.action_send_test_bill))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))
                    SettingsSwitchRow(
                        title = stringResource(R.string.setting_per_app_alerts),
                        description = stringResource(R.string.setting_per_app_alerts_desc),
                        checked = preferences.perAppAlertsEnabled && notifGranted,
                        onCheckedChange = { next ->
                            if (next && !hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                appAlertPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onPerAppAlertsToggle(next)
                            }
                        },
                        testTag = "switch_per_app_alerts",
                    )
                }
            }

            // Access & Privacy Section
            item {
                SettingsCard(
                    title = stringResource(R.string.setting_section_privacy),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable(onClick = onOpenUsageSettings)
                            .padding(vertical = 8.dp)
                            .testTag("usage_access_settings_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (hasUsageAccess) Icons.Outlined.CheckCircle else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = if (hasUsageAccess) palette.sage else palette.crimson,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_usage_access),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(
                                    if (hasUsageAccess) R.string.setting_access_granted
                                    else R.string.setting_access_missing
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasUsageAccess) palette.sage else palette.crimson,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkFaint,
                        )
                    }

                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showHiddenSheet = true }
                            .padding(vertical = 8.dp)
                            .testTag("hidden_apps_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.setting_hidden_apps,
                                    preferences.hiddenPackages.size,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(R.string.setting_hidden_apps_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkFaint,
                        )
                    }

                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showLimitsSheet = true }
                            .padding(vertical = 8.dp)
                            .testTag("app_limits_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = palette.amber,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.setting_app_limits,
                                    preferences.perAppLimits.size,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(R.string.setting_app_limits_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkFaint,
                        )
                    }

                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.55f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = palette.sage,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_history_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(R.string.setting_history_desc, archivedDaysCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PrivacyTip,
                            contentDescription = null,
                            tint = palette.inkFaint,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(top = 2.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.setting_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkFaint,
                        )
                    }
                }
            }

            // Local Backup & Restore Section
            item {
                SettingsCard(
                    title = stringResource(R.string.setting_section_backup),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setting_backup_desc, archivedDaysCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
                                exportJsonLauncher.launch("timecheck_backup_$todayKey.json")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_json_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_export_json))
                        }
                        OutlinedButton(
                            onClick = {
                                val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
                                exportCsvLauncher.launch("timecheck_backup_$todayKey.csv")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_export_csv))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "*/*",
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("import_backup_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Upload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.action_import_backup))
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.7f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Scheduled Auto-Backup controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Backup,
                            contentDescription = null,
                            tint = palette.amber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.autobackup_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.paperSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = if (preferences.autoBackupTreeUri != null) palette.sage else palette.inkFaint,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preferences.autoBackupFolderLabel
                                    ?: stringResource(R.string.autobackup_folder_none),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (preferences.autoBackupTreeUri != null) palette.ink else palette.inkMuted,
                                maxLines = 1,
                            )
                            Text(
                                text = if (preferences.lastAutoBackupMs > 0L) {
                                    stringResource(
                                        R.string.autobackup_last_fmt,
                                        ReceiptFormatters.displayDate(preferences.lastAutoBackupMs),
                                        ReceiptFormatters.shortClockTime(preferences.lastAutoBackupMs),
                                    )
                                } else {
                                    stringResource(R.string.autobackup_never)
                                },
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkFaint,
                            )
                        }
                        TextButton(
                            onClick = { autoBackupFolderLauncher.launch(null) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("autobackup_folder_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    if (preferences.autoBackupTreeUri == null) {
                                        R.string.autobackup_choose_folder
                                    } else {
                                        R.string.autobackup_change_folder
                                    }
                                ),
                                color = palette.ink,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.autobackup_schedule_label),
                        style = ReceiptTextStyles.FooterFinePrint,
                        color = palette.inkMuted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val schedules = listOf(
                            AutoBackupSchedule.OFF to R.string.autobackup_sched_off,
                            AutoBackupSchedule.DAILY to R.string.autobackup_sched_daily,
                            AutoBackupSchedule.WEEKLY to R.string.autobackup_sched_weekly,
                            AutoBackupSchedule.BIWEEKLY to R.string.autobackup_sched_biweekly,
                            AutoBackupSchedule.MONTHLY to R.string.autobackup_sched_monthly,
                        )
                        schedules.forEach { (sched, labelRes) ->
                            val selected = preferences.autoBackupSchedule == sched
                            FilterChip(
                                selected = selected,
                                onClick = { onSetAutoBackupSchedule(sched) },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.ink,
                                    selectedLabelColor = palette.paper,
                                ),
                                modifier = Modifier.testTag("autobackup_sched_${sched.id}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.autobackup_format_label),
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkMuted,
                            )
                            BackupFormat.entries.forEach { fmt ->
                                val selected = preferences.autoBackupFormat == fmt
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetAutoBackupFormat(fmt) },
                                    label = { Text(fmt.extension.uppercase()) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.sage,
                                        selectedLabelColor = palette.paper,
                                    ),
                                    modifier = Modifier.testTag("autobackup_fmt_${fmt.extension}"),
                                )
                            }
                        }
                        Button(
                            onClick = onRunAutoBackupNow,
                            enabled = !isAutoBackupRunning && preferences.autoBackupTreeUri != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.ink,
                                contentColor = palette.paper,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("autobackup_run_now_button"),
                        ) {
                            if (isAutoBackupRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.paper,
                                )
                            } else {
                                Text(text = stringResource(R.string.autobackup_run_now))
                            }
                        }
                    }
                    if (!preferences.lastAutoBackupStatus.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preferences.lastAutoBackupStatus,
                            style = ReceiptTextStyles.FooterFinePrint,
                            color = palette.inkMuted,
                        )
                    }
                }
            }

            // Support & Feedback Section
            item {
                SettingsCard(
                    title = stringResource(R.string.setting_section_feedback),
                    modifier = Modifier.widthIn(max = 560.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showFeedbackSheet = true }
                            .padding(vertical = 8.dp)
                            .testTag("feedback_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Feedback,
                            contentDescription = null,
                            tint = palette.sage,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_feedback_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(R.string.setting_feedback_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = palette.inkFaint,
                        )
                    }
                }
            }

            // Prominent Version & Changelog Card
            item {
                val latestRelease = AppChangelog.latest
                SettingsCard(
                    title = stringResource(R.string.setting_section_version),
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .testTag("version_changelog_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.ink,
                        ) {
                            Text(
                                text = stringResource(R.string.version_badge_fmt, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = palette.paper,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TimeCheck",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.ink,
                            )
                            Text(
                                text = stringResource(R.string.version_build_fmt, BuildConfig.VERSION_CODE),
                                style = ReceiptTextStyles.FooterFinePrint,
                                color = palette.inkMuted,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.sage.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.sage.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = stringResource(R.string.changelog_latest_pill),
                                style = ReceiptTextStyles.FooterFinePrint.copy(fontWeight = FontWeight.Bold),
                                color = palette.sage,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.version_whats_new),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    latestRelease.highlights.take(3).forEach { note ->
                        Row(
                            modifier = Modifier.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.amber,
                            )
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showChangelogSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("view_changelog_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NewReleases,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.action_view_changelog))
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showNameDialog) {
        var draft by remember(preferences.userName) {
            mutableStateOf(preferences.userName)
        }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = palette.paper,
            titleContentColor = palette.ink,
            textContentColor = palette.ink,
            title = { Text(stringResource(R.string.setting_user_name)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 24) draft = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.setting_user_name_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_name_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUserNameChange(draft)
                        showNameDialog = false
                    },
                    modifier = Modifier.testTag("save_user_name_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showTitleDialog) {
        var draft by remember(preferences.headerTitle) {
            mutableStateOf(preferences.headerTitle)
        }
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            containerColor = palette.paper,
            titleContentColor = palette.ink,
            textContentColor = palette.ink,
            title = { Text(stringResource(R.string.setting_header_name)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 28) draft = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.setting_header_hint)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("header_title_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onHeaderTitleChange(draft)
                        showTitleDialog = false
                    },
                    modifier = Modifier.testTag("save_header_title_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showHiddenSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHiddenSheet = false },
            containerColor = palette.paper,
            contentColor = palette.ink,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.hidden_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (preferences.hiddenPackages.isEmpty()) {
                    Text(
                        text = stringResource(R.string.hidden_sheet_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    val hiddenList = preferences.hiddenPackages.toList().sorted()
                    hiddenList.forEach { pkg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = resolveAppLabel(pkg),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.ink,
                                )
                                Text(
                                    text = pkg,
                                    style = ReceiptTextStyles.FooterFinePrint,
                                    color = palette.inkFaint,
                                )
                            }
                            TextButton(
                                onClick = { onRestorePackage(pkg) },
                                modifier = Modifier.testTag("restore_app_$pkg"),
                            ) {
                                Text(stringResource(R.string.hidden_sheet_restore))
                            }
                        }
                        ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    if (showLimitsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLimitsSheet = false },
            containerColor = palette.paper,
            contentColor = palette.ink,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.limits_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (preferences.perAppLimits.isEmpty()) {
                    Text(
                        text = stringResource(R.string.limits_sheet_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    val limitList = preferences.perAppLimits.entries.sortedBy { resolveAppLabel(it.key) }
                    limitList.forEach { (pkg, mins) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = resolveAppLabel(pkg),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.ink,
                                )
                                Text(
                                    text = "${ReceiptFormatters.formatMinutesBudget(mins)} / day",
                                    style = ReceiptTextStyles.FooterFinePrint,
                                    color = palette.amber,
                                )
                            }
                            TextButton(
                                onClick = {
                                    val next = (mins - 15).coerceAtLeast(5)
                                    onSetAppLimit(pkg, next)
                                },
                                modifier = Modifier.testTag("limit_minus_$pkg"),
                            ) { Text("-15m") }
                            TextButton(
                                onClick = {
                                    val next = (mins + 15).coerceAtMost(480)
                                    onSetAppLimit(pkg, next)
                                },
                                modifier = Modifier.testTag("limit_plus_$pkg"),
                            ) { Text("+15m") }
                            TextButton(
                                onClick = { onSetAppLimit(pkg, null) },
                                modifier = Modifier.testTag("limit_remove_$pkg"),
                            ) {
                                Text(
                                    text = stringResource(R.string.limits_sheet_remove),
                                    color = palette.crimson,
                                )
                            }
                        }
                        ReceiptDashedDivider(color = palette.rule.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = palette.paper,
            contentColor = palette.ink,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.sheet_themes_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(14.dp))
                ReceiptThemeGrid(
                    selectedStyle = preferences.receiptThemeStyle,
                    onSelectStyle = { style ->
                        onReceiptThemeChange(style)
                        showThemeSheet = false
                    },
                )
            }
        }
    }

    if (showFeedbackSheet) {
        val topics = listOf(
            stringResource(R.string.feedback_topic_suggestion),
            stringResource(R.string.feedback_topic_bug),
            stringResource(R.string.feedback_topic_feature),
        )
        var selectedTopic by remember { mutableStateOf(topics.first()) }
        var feedbackText by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showFeedbackSheet = false },
            containerColor = palette.paper,
            contentColor = palette.ink,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.feedback_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.feedback_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted,
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(topics) { topic ->
                        FilterChip(
                            selected = selectedTopic == topic,
                            onClick = { selectedTopic = topic },
                            label = { Text(topic) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.ink,
                                selectedLabelColor = palette.paper,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { if (it.length <= 1500) feedbackText = it },
                    placeholder = { Text(stringResource(R.string.feedback_message_hint)) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_message_input"),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val subject = "TimeCheck [$selectedTopic] · v${BuildConfig.VERSION_NAME}"
                        val body = buildString {
                            val trimmed = feedbackText.trim()
                            if (trimmed.isNotEmpty()) {
                                append(trimmed)
                                append("\n\n")
                            }
                            append("—\n")
                            append("App: TimeCheck v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n")
                            append("Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
                        }
                        val mailto = "mailto:$FEEDBACK_RECIPIENT" +
                            "?subject=${Uri.encode(subject)}" +
                            "&body=${Uri.encode(body)}"
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(mailto)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(intent)
                            showFeedbackSheet = false
                        } catch (_: ActivityNotFoundException) {
                            onNotifyMessage(context.getString(R.string.feedback_no_mail_app))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ink,
                        contentColor = palette.paper,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_feedback_button"),
                ) {
                    Text(stringResource(R.string.feedback_send_button))
                }
            }
        }
    }

    if (showChangelogSheet) {
        ModalBottomSheet(
            onDismissRequest = { showChangelogSheet = false },
            containerColor = palette.paper,
            contentColor = palette.ink,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NewReleases,
                        contentDescription = null,
                        tint = palette.amber,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.changelog_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.ink,
                    )
                }

                AppChangelog.releases.forEachIndexed { index, release ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.paperSubtle,
                        border = BorderStroke(
                            1.dp,
                            if (index == 0) palette.sage.copy(alpha = 0.55f) else palette.rule,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.version_badge_fmt, release.versionName),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = SpaceMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = palette.ink,
                                    )
                                    Text(
                                        text = stringResource(R.string.version_build_fmt, release.versionCode),
                                        style = ReceiptTextStyles.FooterFinePrint,
                                        color = palette.inkFaint,
                                    )
                                }
                                if (index == 0) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = palette.sage.copy(alpha = 0.16f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.changelog_latest_pill),
                                            style = ReceiptTextStyles.FooterFinePrint.copy(fontWeight = FontWeight.Bold),
                                            color = palette.sage,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = release.dateLabel,
                                        style = ReceiptTextStyles.FooterFinePrint,
                                        color = palette.inkMuted,
                                    )
                                }
                            }
                            release.highlights.forEach { bullet ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (index == 0) palette.sage else palette.amber,
                                    )
                                    Text(
                                        text = bullet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.ink,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val FEEDBACK_RECIPIENT = "pwnj9gx6u@mozmail.com"

@Composable
private fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalReceiptPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.paper,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = ReceiptTextStyles.CourseHeader,
                color = palette.amber,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val palette = LocalReceiptPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
