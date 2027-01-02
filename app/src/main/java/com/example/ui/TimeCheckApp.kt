package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.AppTab
import com.example.ui.components.SessionDetailSheet
import com.example.ui.components.StreakFreezeSheet
import com.example.ui.components.TabletopBackground
import com.example.ui.screens.CheckScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.StreakScreen
import com.example.ui.theme.TimeCheckTheme

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.CHECK,
        labelRes = R.string.nav_check,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_check",
    ),
    NavDestination(
        tab = AppTab.LEDGER,
        labelRes = R.string.nav_ledger,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_ledger",
    ),
    NavDestination(
        tab = AppTab.REGISTER,
        labelRes = R.string.nav_register,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_register",
    ),
)

@Composable
fun TimeCheckApp(
    viewModel: MainViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh UsageStats access & live totals whenever user returns from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeCheckPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Return to primary Check tab when pressing system Back from secondary tabs
    BackHandler(
        enabled = state.preferences.onboardingCompleted && !state.isStreakPageOpen && state.selectedTab != AppTab.CHECK
    ) {
        viewModel.selectTab(AppTab.CHECK)
    }

    TimeCheckTheme(
        receiptThemeStyle = state.preferences.receiptThemeStyle,
        appThemeMode = state.preferences.appThemeMode,
    ) {
        if (!state.isPreferencesLoaded) {
            TabletopBackground(modifier = Modifier.fillMaxSize()) {}
            return@TimeCheckTheme
        }

        if (!state.preferences.onboardingCompleted) {
            OnboardingScreen(
                onComplete = viewModel::completeOnboarding,
                modifier = Modifier.fillMaxSize(),
            )
            return@TimeCheckTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Destinations.forEach { dest ->
                                val selected = state.selectedTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                        ) {
                            Destinations.forEach { dest ->
                                val selected = state.selectedTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (state.isStreakPageOpen) {
                            StreakScreen(
                                hasUsageAccess = state.hasUsageAccess,
                                isLoading = state.isLoadingInsights,
                                insights = state.streakInsights,
                                preferences = state.preferences,
                                onBack = viewModel::closeStreakPage,
                                onOpenDayMillis = viewModel::openDayByMillis,
                                onOpenFreezeSheet = viewModel::openFreezeSheet,
                                onGrantAccess = { viewModel.openUsageAccessSettings() },
                            )
                        } else when (state.selectedTab) {
                            AppTab.CHECK -> CheckScreen(
                                hasUsageAccess = state.hasUsageAccess,
                                isLoading = state.isLoadingReceipt,
                                isRefreshing = state.isRefreshing,
                                isSharing = state.isSharing,
                                dayOffset = state.dayOffset,
                                receipt = state.receipt,
                                weekComparison = state.weekComparison,
                                onBudgetStreak = state.onBudgetStreak,
                                printRevision = state.printRevision,
                                preferences = state.preferences,
                                onPreviousDay = { viewModel.stepDay(-1) },
                                onNextDay = { viewModel.stepDay(1) },
                                onJumpToday = { viewModel.jumpToDayOffset(0) },
                                onRefresh = { viewModel.refreshReceipt() },
                                onShare = { viewModel.shareCurrentReceipt() },
                                onGrantAccess = { viewModel.openUsageAccessSettings() },
                                onToggleGroupByCourse = viewModel::setGroupByCourse,
                                onToggleBundlePeeks = viewModel::setBundleQuickPeeks,
                                onOpenStreakPage = viewModel::openStreakPage,
                                onOpenFreezeSheet = viewModel::openFreezeSheet,
                                onItemClick = viewModel::openDetailItem,
                                iconProvider = viewModel::getAppIconBitmap,
                            )

                            AppTab.LEDGER -> LedgerScreen(
                                hasUsageAccess = state.hasUsageAccess,
                                isLoading = state.isLoadingLedger,
                                isSharingStatement = state.isSharingStatement,
                                selectedFilter = state.ledgerFilter,
                                days = state.ledgerDays,
                                months = state.ledgerMonths,
                                archivedDaysCount = state.archivedDaysCount,
                                todayComparison = if (state.dayOffset == 0) state.weekComparison else null,
                                onBudgetStreak = state.onBudgetStreak,
                                preferences = state.preferences,
                                onFilterChange = viewModel::setLedgerFilter,
                                onOpenDayOffset = viewModel::jumpToDayOffset,
                                onShareStatement = viewModel::shareClosingStatement,
                                onOpenFreezeSheet = viewModel::openFreezeSheet,
                                onGrantAccess = { viewModel.openUsageAccessSettings() },
                            )

                            AppTab.REGISTER -> RegisterScreen(
                                hasUsageAccess = state.hasUsageAccess,
                                archivedDaysCount = state.archivedDaysCount,
                                isAutoBackupRunning = state.isAutoBackupRunning,
                                preferences = state.preferences,
                                resolveAppLabel = viewModel::resolveAppLabel,
                                onBudgetChange = viewModel::setDailyBudgetMinutes,
                                onUserNameChange = viewModel::setUserName,
                                onHeaderTitleChange = viewModel::setHeaderTitle,
                                onDurationFormatChange = viewModel::setDurationFormat,
                                onReceiptThemeChange = viewModel::setReceiptThemeStyle,
                                onAppThemeModeChange = viewModel::setAppThemeMode,
                                onDailyNotifToggle = viewModel::setDailyNotificationEnabled,
                                onSendTestBill = viewModel::sendTestBillNotification,
                                onNotifyMessage = viewModel::notifyMessage,
                                onGroupByCourseChange = viewModel::setGroupByCourse,
                                onShowBarsChange = viewModel::setShowBars,
                                onShowIconsChange = viewModel::setShowIcons,
                                onBundlePeeksChange = viewModel::setBundleQuickPeeks,
                                onIncludeSelfChange = viewModel::setIncludeSelfApp,
                                onPerAppAlertsToggle = viewModel::setPerAppAlertsEnabled,
                                onSetAppLimit = viewModel::setPerAppLimit,
                                onRestorePackage = viewModel::restorePackage,
                                onExportBackup = viewModel::exportHistoryBackup,
                                onImportBackup = viewModel::importHistoryBackup,
                                onSetAutoBackupFolder = viewModel::setAutoBackupFolder,
                                onSetAutoBackupSchedule = viewModel::setAutoBackupSchedule,
                                onSetAutoBackupFormat = viewModel::setAutoBackupFormat,
                                onRunAutoBackupNow = viewModel::runAutoBackupNow,
                                onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                            )
                        }
                    }
                }
            }

            state.selectedDetailItem?.let { detailItem ->
                SessionDetailSheet(
                    item = detailItem,
                    totalDayMs = state.receipt?.totalTimeMs ?: detailItem.totalTimeMs,
                    durationFormat = state.preferences.durationFormat,
                    currentLimitMinutes = state.preferences.perAppLimits[detailItem.packageName],
                    iconBitmap = viewModel.getAppIconBitmap(detailItem.packageName),
                    onDismiss = viewModel::dismissDetailItem,
                    onSetAppLimit = viewModel::setPerAppLimit,
                    onHideApp = viewModel::hidePackage,
                )
            }

            if (state.isFreezeSheetOpen) {
                StreakFreezeSheet(
                    streak = state.onBudgetStreak,
                    freezeTimerEndMs = state.preferences.freezeTimerEndMs,
                    onStartTimer = viewModel::startFreezeTimer,
                    onCancelTimer = viewModel::cancelFreezeTimer,
                    onCompleteFreeze = viewModel::completeFreezeToday,
                    onDismiss = viewModel::dismissFreezeSheet,
                )
            }
        }
    }
}
