package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppTab
import com.example.data.AppThemeMode
import com.example.data.AppUsageLineItem
import com.example.data.AutoBackupManager
import com.example.data.AutoBackupResult
import com.example.data.AutoBackupSchedule
import com.example.data.BackupFormat
import com.example.data.ClosingStatement
import com.example.data.DailyReceipt
import com.example.data.DurationFormat
import com.example.data.HistoryBackupManager
import com.example.data.LedgerDaySummary
import com.example.data.LedgerFilter
import com.example.data.MonthlyLedgerSummary
import com.example.data.OnBudgetStreak
import com.example.data.PreferencesRepository
import com.example.data.ReceiptFormatters
import com.example.data.ReceiptPreferences
import com.example.data.ReceiptThemeStyle
import com.example.data.StreakInsights
import com.example.data.UsageHistoryRepository
import com.example.data.UsageStatsRepository
import com.example.data.WeekOverWeekComparison
import com.example.data.db.DailyUsageRecordEntity
import com.example.data.db.TimeCheckDatabase
import com.example.notifications.AppLimitNotifier
import com.example.notifications.AutoBackupScheduler
import com.example.notifications.DailyBillScheduler
import com.example.notifications.DailyReceiptReceiver
import com.example.share.ClosingStatementRenderer
import com.example.share.ReceiptImageRenderer
import com.example.widgets.ReceiptWidgetUpdater
import java.util.Calendar
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MainUiState(
    val selectedTab: AppTab = AppTab.CHECK,
    val hasUsageAccess: Boolean = false,
    val dayOffset: Int = 0,
    val receipt: DailyReceipt? = null,
    val weekComparison: WeekOverWeekComparison? = null,
    val onBudgetStreak: OnBudgetStreak = OnBudgetStreak(),
    val isStreakPageOpen: Boolean = false,
    val isFreezeSheetOpen: Boolean = false,
    val streakInsights: StreakInsights? = null,
    val isLoadingInsights: Boolean = false,
    val isLoadingReceipt: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSharing: Boolean = false,
    val isSharingStatement: Boolean = false,
    val isAutoBackupRunning: Boolean = false,
    val printRevision: Int = 0,
    val ledgerFilter: LedgerFilter = LedgerFilter.WEEKLY,
    val ledgerDays: List<LedgerDaySummary> = emptyList(),
    val ledgerMonths: List<MonthlyLedgerSummary> = emptyList(),
    val archivedDaysCount: Int = 0,
    val isLoadingLedger: Boolean = false,
    val isPreferencesLoaded: Boolean = false,
    val preferences: ReceiptPreferences = ReceiptPreferences(),
    val selectedDetailItem: AppUsageLineItem? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val usageRepo = UsageStatsRepository(application)
    private val historyRepo = UsageHistoryRepository(
        TimeCheckDatabase.getInstance(application).dailyUsageDao()
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var lastFilterSig: Pair<Boolean, Set<String>>? = null
    private var lastWidgetSig: String? = null
    private var lastFrozenSig: Set<String>? = null
    private var lastNotifEnabled: Boolean? = null
    private var latestTodayTotalMs: Long? = null

    init {
        val granted = usageRepo.hasUsageAccess()
        _uiState.update { it.copy(hasUsageAccess = granted) }

        viewModelScope.launch {
            historyRepo.archivedCountFlow.collect { count ->
                _uiState.update { it.copy(archivedDaysCount = count) }
            }
        }

        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                val filterSig = prefs.includeSelfApp to prefs.hiddenPackages
                val prevFilter = lastFilterSig
                val filterChanged = prevFilter != null && prevFilter != filterSig
                lastFilterSig = filterSig

                val widgetSig = "${prefs.appThemeMode}|${prefs.receiptThemeStyle}|${prefs.headerTitle}|${prefs.durationFormat}|${prefs.dailyBudgetMinutes}|${prefs.includeSelfApp}|${prefs.hiddenPackages.hashCode()}|${prefs.perAppLimits.hashCode()}"
                val prevWidget = lastWidgetSig
                val widgetChanged = prevWidget != null && prevWidget != widgetSig
                lastWidgetSig = widgetSig

                val prevFrozen = lastFrozenSig
                val frozenChanged = prevFrozen != null && prevFrozen != prefs.frozenDateKeys
                lastFrozenSig = prefs.frozenDateKeys

                val budgetChanged = _uiState.value.preferences.dailyBudgetMinutes != prefs.dailyBudgetMinutes
                _uiState.update { it.copy(preferences = prefs, isPreferencesLoaded = true) }

                if (prefs.dailyNotificationEnabled && lastNotifEnabled != true) {
                    DailyBillScheduler.scheduleDaily22(application)
                }
                lastNotifEnabled = prefs.dailyNotificationEnabled

                if (widgetChanged || (prevWidget == null && !granted)) {
                    ReceiptWidgetUpdater.updateAllWidgets(application)
                }
                if (filterChanged && _uiState.value.hasUsageAccess) {
                    loadReceipt(isManualRefresh = false)
                    loadLedger(syncFromSystem = true)
                    if (_uiState.value.isStreakPageOpen) loadStreakInsights(syncFromSystem = false)
                } else if ((budgetChanged || frozenChanged) && _uiState.value.hasUsageAccess) {
                    if (budgetChanged && _uiState.value.ledgerFilter == LedgerFilter.YEARLY && _uiState.value.ledgerDays.isNotEmpty()) {
                        recomputeMonthlySummaries()
                    }
                    refreshStreak()
                    if (_uiState.value.isStreakPageOpen) loadStreakInsights(syncFromSystem = false)
                }
            }
        }

        if (granted) {
            loadReceipt(isManualRefresh = false)
            loadLedger(syncFromSystem = true)
        }
    }

    fun onResumeCheckPermission() {
        val granted = usageRepo.hasUsageAccess()
        val prev = _uiState.value.hasUsageAccess
        _uiState.update { it.copy(hasUsageAccess = granted) }
        if (granted && (!prev || _uiState.value.receipt == null || _uiState.value.dayOffset == 0)) {
            loadReceipt(isManualRefresh = false)
            if (!prev || _uiState.value.ledgerDays.isEmpty()) {
                loadLedger(syncFromSystem = true)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab, isStreakPageOpen = false) }
        if (tab == AppTab.LEDGER && _uiState.value.hasUsageAccess && _uiState.value.ledgerDays.isEmpty()) {
            loadLedger(syncFromSystem = true)
        }
    }

    fun openStreakPage() {
        _uiState.update { it.copy(isStreakPageOpen = true) }
        loadStreakInsights(syncFromSystem = true)
    }

    fun closeStreakPage() {
        _uiState.update { it.copy(isStreakPageOpen = false) }
    }

    fun openFreezeSheet() {
        _uiState.update { it.copy(isFreezeSheetOpen = true) }
    }

    fun dismissFreezeSheet() {
        _uiState.update { it.copy(isFreezeSheetOpen = false) }
    }

    fun startFreezeTimer() {
        viewModelScope.launch {
            prefsRepo.setFreezeTimerEndMs(System.currentTimeMillis() + 5L * 60_000L)
        }
    }

    fun cancelFreezeTimer() {
        viewModelScope.launch {
            prefsRepo.setFreezeTimerEndMs(0L)
        }
    }

    fun completeFreezeToday() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            val currentStreak = _uiState.value.onBudgetStreak
            if (!currentStreak.canFreezeToday) return@launch
            prefsRepo.freezeDate(todayKey)
            val updatedFrozen = _uiState.value.preferences.frozenDateKeys + todayKey
            _uiState.update {
                it.copy(
                    preferences = it.preferences.copy(
                        frozenDateKeys = updatedFrozen,
                        freezeTimerEndMs = 0L,
                    ),
                    isFreezeSheetOpen = false,
                )
            }
            refreshStreak(frozenOverride = updatedFrozen)
            if (_uiState.value.isStreakPageOpen) {
                loadStreakInsights(syncFromSystem = false)
            }
            _snackbarEvents.emit(context.getString(R.string.freeze_complete_toast))
        }
    }

    fun openDayByMillis(dateMillis: Long) {
        val todayMs = ReceiptFormatters.startOfDay(0).timeInMillis
        val targetCal = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffDays = kotlin.math.round((targetCal.timeInMillis - todayMs).toDouble() / 86_400_000.0).toInt()
        val clamped = diffDays.coerceIn(-(UsageHistoryRepository.MAX_HISTORY_DAYS - 1), 0)
        _uiState.update {
            it.copy(
                dayOffset = clamped,
                selectedTab = AppTab.CHECK,
                isStreakPageOpen = false,
            )
        }
        loadReceipt(isManualRefresh = false)
    }

    fun stepDay(delta: Int) {
        val nextOffset = (_uiState.value.dayOffset + delta).coerceIn(-(UsageHistoryRepository.MAX_HISTORY_DAYS - 1), 0)
        if (nextOffset == _uiState.value.dayOffset) return
        _uiState.update { it.copy(dayOffset = nextOffset) }
        loadReceipt(isManualRefresh = false)
    }

    fun jumpToDayOffset(offset: Int) {
        val clamped = offset.coerceIn(-(UsageHistoryRepository.MAX_HISTORY_DAYS - 1), 0)
        _uiState.update {
            it.copy(
                dayOffset = clamped,
                selectedTab = AppTab.CHECK,
                isStreakPageOpen = false,
            )
        }
        loadReceipt(isManualRefresh = false)
    }

    fun refreshReceipt() {
        if (!_uiState.value.hasUsageAccess) return
        loadReceipt(isManualRefresh = true)
        loadLedger(syncFromSystem = true)
    }

    fun setLedgerFilter(filter: LedgerFilter) {
        if (filter == _uiState.value.ledgerFilter) return
        _uiState.update { it.copy(ledgerFilter = filter) }
        loadLedger(syncFromSystem = false)
    }

    fun openDetailItem(item: AppUsageLineItem) {
        _uiState.update { it.copy(selectedDetailItem = item) }
    }

    fun dismissDetailItem() {
        _uiState.update { it.copy(selectedDetailItem = null) }
    }

    fun hidePackage(packageName: String) {
        viewModelScope.launch {
            prefsRepo.hidePackage(packageName)
            _uiState.update { it.copy(selectedDetailItem = null) }
        }
    }

    fun restorePackage(packageName: String) {
        viewModelScope.launch {
            prefsRepo.restorePackage(packageName)
        }
    }

    fun setPerAppLimit(packageName: String, minutes: Int?) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            prefsRepo.setPerAppLimit(packageName, minutes)
            val currentReceipt = _uiState.value.receipt
            if (minutes != null && currentReceipt != null && _uiState.value.dayOffset == 0) {
                AppLimitNotifier.checkAndNotify(
                    context = context,
                    receipt = currentReceipt,
                    prefs = _uiState.value.preferences.copy(
                        perAppLimits = _uiState.value.preferences.perAppLimits + (packageName to minutes),
                    ),
                )
            }
        }
    }

    fun setPerAppAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPerAppAlertsEnabled(enabled) }
    }

    fun setDailyBudgetMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setDailyBudgetMinutes(minutes) }
    }

    fun setHeaderTitle(title: String) {
        viewModelScope.launch { prefsRepo.setHeaderTitle(title) }
    }

    fun completeOnboarding(name: String) {
        viewModelScope.launch { prefsRepo.completeOnboarding(name) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch { prefsRepo.setUserName(name) }
    }

    fun setDurationFormat(format: DurationFormat) {
        viewModelScope.launch { prefsRepo.setDurationFormat(format) }
    }

    fun setReceiptThemeStyle(style: ReceiptThemeStyle) {
        viewModelScope.launch { prefsRepo.setReceiptThemeStyle(style) }
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsRepo.setAppThemeMode(mode) }
    }

    fun setDailyNotificationEnabled(enabled: Boolean) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            prefsRepo.setDailyNotificationEnabled(enabled)
            if (enabled) {
                DailyBillScheduler.scheduleDaily22(context)
            } else {
                DailyBillScheduler.cancelDaily(context)
            }
        }
    }

    fun sendTestBillNotification() {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val posted = DailyReceiptReceiver.postTodayBillNotification(context)
            val msg = if (posted) {
                context.getString(R.string.notif_test_sent)
            } else {
                context.getString(R.string.notif_permission_needed)
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch { _snackbarEvents.emit(message) }
    }

    fun exportHistoryBackup(uri: Uri, format: BackupFormat) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            try {
                val records = historyRepo.getAll().map { entity ->
                    LedgerDaySummary(
                        dateKey = entity.dateKey,
                        dateMillis = entity.dateMillis,
                        checkNumber = entity.checkNumber,
                        totalTimeMs = entity.totalTimeMs,
                        itemCount = entity.itemCount,
                        pickupCount = entity.pickupCount,
                        topAppName = entity.topAppName,
                    )
                }
                if (records.isEmpty()) {
                    _snackbarEvents.emit(context.getString(R.string.backup_export_empty))
                    return@launch
                }
                val count = HistoryBackupManager.exportToUri(
                    context = context,
                    uri = uri,
                    format = format,
                    records = records,
                    dailyBudgetMinutes = _uiState.value.preferences.dailyBudgetMinutes,
                )
                _snackbarEvents.emit(
                    context.getString(
                        R.string.backup_export_success,
                        count,
                        format.extension.uppercase(),
                    )
                )
            } catch (_: Exception) {
                _snackbarEvents.emit(context.getString(R.string.backup_export_error))
            }
        }
    }

    fun importHistoryBackup(uri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            try {
                val parsed = HistoryBackupManager.importFromUri(context, uri)
                if (parsed.records.isEmpty()) {
                    _snackbarEvents.emit(context.getString(R.string.backup_import_empty))
                    return@launch
                }
                val importedCount = historyRepo.importRecords(parsed.records)
                loadLedger(syncFromSystem = false)
                refreshStreak()
                if (_uiState.value.isStreakPageOpen) {
                    loadStreakInsights(syncFromSystem = false)
                }
                ReceiptWidgetUpdater.updateAllWidgets(context)
                val msg = if (importedCount > 0) {
                    context.getString(R.string.backup_import_success, importedCount)
                } else {
                    context.getString(R.string.backup_import_uptodate, parsed.records.size)
                }
                _snackbarEvents.emit(msg)
            } catch (_: Exception) {
                _snackbarEvents.emit(context.getString(R.string.backup_import_error))
            }
        }
    }

    fun setAutoBackupFolder(treeUri: Uri) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
                val label = AutoBackupManager.extractFolderLabel(treeUri)
                prefsRepo.setAutoBackupDirectory(treeUri.toString(), label)
                val currentSched = _uiState.value.preferences.autoBackupSchedule
                if (currentSched != AutoBackupSchedule.OFF) {
                    AutoBackupScheduler.schedule(context, currentSched)
                }
                _snackbarEvents.emit(context.getString(R.string.autobackup_folder_saved, label))
            } catch (_: Exception) {
                _snackbarEvents.emit(context.getString(R.string.autobackup_folder_error))
            }
        }
    }

    fun setAutoBackupSchedule(schedule: AutoBackupSchedule) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            prefsRepo.setAutoBackupSchedule(schedule)
            if (schedule == AutoBackupSchedule.OFF) {
                AutoBackupScheduler.cancel(context)
            } else if (!_uiState.value.preferences.autoBackupTreeUri.isNullOrBlank()) {
                AutoBackupScheduler.schedule(context, schedule)
            } else {
                _snackbarEvents.emit(context.getString(R.string.autobackup_need_folder))
            }
        }
    }

    fun setAutoBackupFormat(format: BackupFormat) {
        viewModelScope.launch { prefsRepo.setAutoBackupFormat(format) }
    }

    fun runAutoBackupNow() {
        val context = getApplication<Application>()
        if (_uiState.value.isAutoBackupRunning) return
        val prefs = _uiState.value.preferences
        if (prefs.autoBackupTreeUri.isNullOrBlank()) {
            viewModelScope.launch {
                _snackbarEvents.emit(context.getString(R.string.autobackup_need_folder))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoBackupRunning = true) }
            try {
                val now = System.currentTimeMillis()
                val statusMsg = when (val result = AutoBackupManager.runBackupToDirectory(context, prefs, historyRepo)) {
                    is AutoBackupResult.Success -> context.getString(
                        R.string.autobackup_success,
                        result.count,
                        result.format.extension.uppercase(),
                    )
                    AutoBackupResult.NoFolder -> context.getString(R.string.autobackup_need_folder)
                    AutoBackupResult.Empty -> context.getString(R.string.autobackup_empty)
                    is AutoBackupResult.Failure -> context.getString(R.string.autobackup_error)
                }
                prefsRepo.recordAutoBackupResult(now, statusMsg)
                _snackbarEvents.emit(statusMsg)
            } finally {
                _uiState.update { it.copy(isAutoBackupRunning = false) }
            }
        }
    }

    fun setGroupByCourse(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGroupByCourse(enabled) }
    }

    fun setShowBars(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowProportionalBars(enabled) }
    }

    fun setShowIcons(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowAppIcons(enabled) }
    }

    fun setBundleQuickPeeks(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBundleQuickPeeks(enabled) }
    }

    fun setIncludeSelfApp(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setIncludeSelfApp(enabled) }
    }

    fun getAppIconBitmap(packageName: String): ImageBitmap? =
        usageRepo.getAppIconBitmap(packageName)

    fun resolveAppLabel(packageName: String): String =
        usageRepo.resolveAppLabel(packageName)

    fun openUsageAccessSettings() {
        val context = getApplication<Application>()
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    fun shareCurrentReceipt() {
        val current = _uiState.value.receipt ?: return
        val prefs = _uiState.value.preferences
        val comparison = _uiState.value.weekComparison
        if (_uiState.value.isSharing) return
        val context = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(isSharing = true) }
            try {
                val uri = ReceiptImageRenderer.renderAndGetShareUri(
                    context = context,
                    receipt = current,
                    preferences = prefs,
                    comparison = comparison,
                )
                ReceiptImageRenderer.launchShareIntent(context, uri, current.checkNumber)
            } catch (_: Exception) {
                _snackbarEvents.emit(context.getString(R.string.receipt_share_error))
            } finally {
                _uiState.update { it.copy(isSharing = false) }
            }
        }
    }

    fun shareClosingStatement() {
        val filter = _uiState.value.ledgerFilter
        if (filter == LedgerFilter.YEARLY) return
        if (_uiState.value.isSharingStatement) return
        val days = _uiState.value.ledgerDays
        val activeDays = days.filter { it.totalTimeMs > 0L }
        val context = getApplication<Application>()
        if (activeDays.isEmpty()) {
            viewModelScope.launch {
                _snackbarEvents.emit(context.getString(R.string.statement_empty_error))
            }
            return
        }
        val prefs = _uiState.value.preferences
        val budgetMs = prefs.dailyBudgetMinutes * 60_000L
        viewModelScope.launch {
            _uiState.update { it.copy(isSharingStatement = true) }
            try {
                val periodDays = filter.days
                val doubleRangeMap = historyRepo.getSince(periodDays * 2).associateBy { it.dateKey }
                val prevStartCal = ReceiptFormatters.startOfDay(-(periodDays * 2 - 1))
                var prevTotalMs = 0L
                for (i in 0 until periodDays) {
                    val key = ReceiptFormatters.dateKey(prevStartCal)
                    prevTotalMs += doubleRangeMap[key]?.totalTimeMs ?: 0L
                    prevStartCal.add(Calendar.DAY_OF_YEAR, 1)
                }

                val totalMs = activeDays.sumOf { it.totalTimeMs }
                val avgMs = totalMs / activeDays.size
                val onBudgetCount = activeDays.count { it.totalTimeMs <= budgetMs }
                val totalPickups = activeDays.sumOf { it.pickupCount }
                val bestDay = activeDays.minByOrNull { it.totalTimeMs }
                val worstDay = activeDays.maxByOrNull { it.totalTimeMs }
                val pctDiff = if (prevTotalMs >= 60_000L) {
                    kotlin.math.round(((totalMs - prevTotalMs).toDouble() / prevTotalMs.toDouble()) * 100.0).toInt()
                } else null
                val topApps = usageRepo.loadPeriodTopApps(days = periodDays, preferences = prefs, limit = 5)

                val statement = ClosingStatement(
                    filter = filter,
                    startMillis = days.first().dateMillis,
                    endMillis = days.last().dateMillis,
                    days = days,
                    totalTimeMs = totalMs,
                    activeDays = activeDays.size,
                    avgPerActiveDayMs = avgMs,
                    onBudgetDays = onBudgetCount,
                    totalPickups = totalPickups,
                    bestDay = bestDay,
                    worstDay = worstDay,
                    topApps = topApps,
                    previousPeriodTotalMs = prevTotalMs,
                    percentDiffVsPrevious = pctDiff,
                )
                val uri = ClosingStatementRenderer.renderAndGetShareUri(context, statement, prefs)
                ClosingStatementRenderer.launchShareIntent(context, uri, filter)
            } catch (_: Exception) {
                _snackbarEvents.emit(context.getString(R.string.statement_share_error))
            } finally {
                _uiState.update { it.copy(isSharingStatement = false) }
            }
        }
    }

    private fun loadReceipt(isManualRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingReceipt = !isManualRefresh,
                    isRefreshing = isManualRefresh,
                )
            }
            val offset = _uiState.value.dayOffset
            val prefs = _uiState.value.preferences
            val liveReceipt = usageRepo.loadDailyReceipt(
                dayOffsetFromToday = offset,
                preferences = prefs,
            )

            // Save live summary into Room 1-year archive (or fall back to archive if Android expired details)
            val finalReceipt = if (liveReceipt.totalTimeMs > 0L) {
                val topApp = liveReceipt.items.maxByOrNull { it.totalTimeMs }?.appName
                historyRepo.saveIfBetter(
                    LedgerDaySummary(
                        dateKey = liveReceipt.dateKey,
                        dateMillis = liveReceipt.dateMillis,
                        checkNumber = liveReceipt.checkNumber,
                        totalTimeMs = liveReceipt.totalTimeMs,
                        itemCount = liveReceipt.items.size,
                        pickupCount = liveReceipt.pickupCount,
                        topAppName = topApp,
                    )
                )
                liveReceipt
            } else {
                val archived = historyRepo.getByDateKey(liveReceipt.dateKey)
                if (archived != null && archived.totalTimeMs > 0L) {
                    liveReceipt.copy(
                        totalTimeMs = archived.totalTimeMs,
                        pickupCount = archived.pickupCount,
                        isArchivedSummary = true,
                        archivedTopAppName = archived.topAppName,
                        archivedItemCount = archived.itemCount,
                    )
                } else {
                    liveReceipt
                }
            }

            // Compute exact comparison vs. same day 1 week earlier (offset - 7)
            val lastWeekCal = ReceiptFormatters.startOfDay(offset - 7)
            val lastWeekKey = ReceiptFormatters.dateKey(lastWeekCal)
            val lastWeekArchived = historyRepo.getByDateKey(lastWeekKey)
            val lastWeekTotalMs = if (lastWeekArchived != null && lastWeekArchived.totalTimeMs > 0L) {
                lastWeekArchived.totalTimeMs
            } else {
                val fetched = usageRepo.loadDaySummary(offset - 7, prefs)
                if (fetched != null && fetched.totalTimeMs > 0L) {
                    historyRepo.saveIfBetter(fetched)
                    fetched.totalTimeMs
                } else 0L
            }
            val comparison = WeekOverWeekComparison.compute(
                currentTimeMs = finalReceipt.totalTimeMs,
                lastWeekTimeMs = lastWeekTotalMs,
                lastWeekDateMillis = lastWeekCal.timeInMillis,
            )

            _uiState.update {
                it.copy(
                    receipt = finalReceipt,
                    weekComparison = comparison,
                    isLoadingReceipt = false,
                    isRefreshing = false,
                    printRevision = it.printRevision + 1,
                )
            }
            if (offset == 0) {
                latestTodayTotalMs = finalReceipt.totalTimeMs
                refreshStreak(finalReceipt.totalTimeMs)
                AppLimitNotifier.checkAndNotify(getApplication(), finalReceipt, prefs)
                ReceiptWidgetUpdater.updateAllWidgets(getApplication())
            }
        }
    }

    private fun loadLedger(syncFromSystem: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLedger = true) }
            val prefs = _uiState.value.preferences
            val filter = _uiState.value.ledgerFilter

            // Sync up to 30 days from UsageStatsManager into Room archive (preserving older saved days)
            if (syncFromSystem && _uiState.value.hasUsageAccess) {
                val freshBatch = usageRepo.loadLedger(days = 30, preferences = prefs)
                historyRepo.saveBatchPreservingHistory(freshBatch)
            }

            // Read full range back from Room 1-year archive, filling calendar gaps with empty stubs
            val recordsByKey = historyRepo.getSince(filter.days).associateBy { it.dateKey }
            val filledDays = buildContinuousDayList(filter.days, recordsByKey)
            val monthlySummaries = if (filter == LedgerFilter.YEARLY) {
                buildMonthlySummaries(recordsByKey, prefs.dailyBudgetMinutes * 60_000L)
            } else {
                emptyList()
            }

            _uiState.update {
                it.copy(
                    ledgerDays = filledDays,
                    ledgerMonths = monthlySummaries,
                    isLoadingLedger = false,
                )
            }
            refreshStreak()
        }
    }

    private fun refreshStreak(
        todayTotalMsOverride: Long? = null,
        frozenOverride: Set<String>? = null,
    ) {
        viewModelScope.launch {
            val prefs = _uiState.value.preferences
            val budgetMs = prefs.dailyBudgetMinutes * 60_000L
            val allRecords = historyRepo.getAll()
            val totalsByKey = allRecords.associate { it.dateKey to it.totalTimeMs }
            val streak = OnBudgetStreak.compute(
                recordsByKey = totalsByKey,
                todayTotalMs = todayTotalMsOverride ?: latestTodayTotalMs,
                budgetMs = budgetMs,
                frozenDateKeys = frozenOverride ?: prefs.frozenDateKeys,
            )
            _uiState.update { it.copy(onBudgetStreak = streak) }
        }
    }

    fun loadStreakInsights(syncFromSystem: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInsights = true) }
            val prefs = _uiState.value.preferences
            val budgetMs = prefs.dailyBudgetMinutes * 60_000L
            if (syncFromSystem && _uiState.value.hasUsageAccess) {
                val freshBatch = usageRepo.loadLedger(days = 30, preferences = prefs)
                historyRepo.saveBatchPreservingHistory(freshBatch)
            }
            val entities = historyRepo.getAll()
            val summaries = entities.map { entity ->
                LedgerDaySummary(
                    dateKey = entity.dateKey,
                    dateMillis = entity.dateMillis,
                    checkNumber = entity.checkNumber,
                    totalTimeMs = entity.totalTimeMs,
                    itemCount = entity.itemCount,
                    pickupCount = entity.pickupCount,
                    topAppName = entity.topAppName,
                )
            }
            val currentReceipt = _uiState.value.receipt
            val todayKey = ReceiptFormatters.dateKey(ReceiptFormatters.startOfDay(0))
            val todayFallback = if (currentReceipt != null && currentReceipt.dateKey == todayKey) {
                LedgerDaySummary(
                    dateKey = currentReceipt.dateKey,
                    dateMillis = currentReceipt.dateMillis,
                    checkNumber = currentReceipt.checkNumber,
                    totalTimeMs = currentReceipt.totalTimeMs,
                    itemCount = currentReceipt.items.size,
                    pickupCount = currentReceipt.pickupCount,
                    topAppName = currentReceipt.items.maxByOrNull { it.totalTimeMs }?.appName,
                )
            } else null
            val hourlyProfile = if (_uiState.value.hasUsageAccess) {
                usageRepo.loadHourlyAverageProfile(days = 10, preferences = prefs)
            } else {
                com.example.data.HourlyUsageProfile()
            }
            val insights = StreakInsights.compute(
                allRecords = summaries,
                todayTotalMs = latestTodayTotalMs,
                todayFallback = todayFallback,
                budgetMs = budgetMs,
                hourlyProfile = hourlyProfile,
                frozenDateKeys = prefs.frozenDateKeys,
            )
            _uiState.update {
                it.copy(
                    onBudgetStreak = insights.streak,
                    streakInsights = insights,
                    isLoadingInsights = false,
                )
            }
        }
    }

    private fun recomputeMonthlySummaries() {
        if (_uiState.value.ledgerFilter != LedgerFilter.YEARLY) return
        viewModelScope.launch {
            val budgetMs = _uiState.value.preferences.dailyBudgetMinutes * 60_000L
            val recordsByKey = historyRepo.getSince(LedgerFilter.YEARLY.days).associateBy { it.dateKey }
            _uiState.update {
                if (it.ledgerFilter == LedgerFilter.YEARLY) {
                    it.copy(ledgerMonths = buildMonthlySummaries(recordsByKey, budgetMs))
                } else it
            }
        }
    }

    private fun buildContinuousDayList(
        days: Int,
        recordsByKey: Map<String, DailyUsageRecordEntity>,
    ): List<LedgerDaySummary> {
        val list = ArrayList<LedgerDaySummary>(days)
        val cal = ReceiptFormatters.startOfDay(-(days - 1))
        for (i in 0 until days) {
            val key = ReceiptFormatters.dateKey(cal)
            val entity = recordsByKey[key]
            list.add(
                if (entity != null) {
                    LedgerDaySummary(
                        dateKey = entity.dateKey,
                        dateMillis = entity.dateMillis,
                        checkNumber = entity.checkNumber,
                        totalTimeMs = entity.totalTimeMs,
                        itemCount = entity.itemCount,
                        pickupCount = entity.pickupCount,
                        topAppName = entity.topAppName,
                    )
                } else {
                    LedgerDaySummary(
                        dateKey = key,
                        dateMillis = cal.timeInMillis,
                        checkNumber = ReceiptFormatters.checkNumber(cal),
                        totalTimeMs = 0L,
                        itemCount = 0,
                        pickupCount = 0,
                        topAppName = null,
                    )
                }
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return list
    }

    private fun buildMonthlySummaries(
        recordsByKey: Map<String, DailyUsageRecordEntity>,
        budgetMs: Long,
    ): List<MonthlyLedgerSummary> {
        val groupedByMonth = recordsByKey.values.groupBy { ReceiptFormatters.monthKey(it.dateMillis) }
        val months = ArrayList<MonthlyLedgerSummary>(12)
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -11)
        }
        for (i in 0 until 12) {
            val millis = cal.timeInMillis
            val key = ReceiptFormatters.monthKey(millis)
            val records = groupedByMonth[key].orEmpty()
            var total = 0L
            var activeCount = 0
            var onBudget = 0
            for (rec in records) {
                if (rec.totalTimeMs > 0L) {
                    total += rec.totalTimeMs
                    activeCount++
                    if (rec.totalTimeMs <= budgetMs) onBudget++
                }
            }
            months.add(
                MonthlyLedgerSummary(
                    monthKey = key,
                    shortLabel = ReceiptFormatters.monthShortLabel(millis),
                    fullLabel = ReceiptFormatters.monthFullLabel(millis),
                    totalTimeMs = total,
                    activeDays = activeCount,
                    avgPerActiveDayMs = if (activeCount > 0) total / activeCount else 0L,
                    onBudgetDays = onBudget,
                )
            )
            cal.add(Calendar.MONTH, 1)
        }
        return months
    }
}
