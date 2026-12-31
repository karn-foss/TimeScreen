package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AutoBackupSchedule
import com.example.data.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context).getCurrentPreferences()
                if (prefs.dailyNotificationEnabled) {
                    DailyBillScheduler.scheduleDaily22(context)
                }
                if (prefs.autoBackupSchedule != AutoBackupSchedule.OFF && !prefs.autoBackupTreeUri.isNullOrBlank()) {
                    AutoBackupScheduler.schedule(context, prefs.autoBackupSchedule)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
