package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.AutoBackupManager
import com.example.data.AutoBackupResult
import com.example.data.AutoBackupSchedule
import com.example.data.PreferencesRepository
import com.example.data.UsageHistoryRepository
import com.example.data.db.TimeCheckDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutoBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = PreferencesRepository(appContext)
                val prefs = prefsRepo.getCurrentPreferences()
                if (prefs.autoBackupSchedule == AutoBackupSchedule.OFF || prefs.autoBackupTreeUri.isNullOrBlank()) {
                    AutoBackupScheduler.cancel(appContext)
                    return@launch
                }

                val historyRepo = UsageHistoryRepository(TimeCheckDatabase.getInstance(appContext).dailyUsageDao())
                val now = System.currentTimeMillis()
                val status = when (val result = AutoBackupManager.runBackupToDirectory(appContext, prefs, historyRepo)) {
                    is AutoBackupResult.Success -> appContext.getString(
                        R.string.autobackup_success,
                        result.count,
                        result.format.extension.uppercase(),
                    )
                    AutoBackupResult.Empty -> appContext.getString(R.string.autobackup_empty)
                    AutoBackupResult.NoFolder -> appContext.getString(R.string.autobackup_need_folder)
                    is AutoBackupResult.Failure -> appContext.getString(R.string.autobackup_error)
                }
                prefsRepo.recordAutoBackupResult(now, status)
                AutoBackupScheduler.schedule(appContext, prefs.autoBackupSchedule)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
