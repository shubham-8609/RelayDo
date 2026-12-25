package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RelayDoApplication
import com.example.data.logging.RelayDiagnostics
import com.example.ui.theme.ThemePreferencesStore
import com.example.widget.RelayDoWidgetUpdater
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Restores stored future & overdue reminders, re-syncs WorkManager schedules, and refreshes
 * home screen widgets safely via goAsync() off the Main thread across reboot/package/clock updates.
 */
class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                withTimeout(8_000L) {
                    if (Firebase.auth.currentUser != null) {
                        val prefs = (appContext as? RelayDoApplication)
                            ?.appContainer
                            ?.themePreferencesStore
                            ?.state
                            ?.value
                            ?: ThemePreferencesStore(appContext).state.value
                        OverdueReminderScheduler.rescheduleAllStoredAlarms(appContext)
                        WorkManagerReminderScheduler.sync(
                            context = appContext,
                            enabled = prefs.workManagerReminderEnabled,
                            intervalHours = prefs.workManagerIntervalHours
                        )
                        if (action != Intent.ACTION_BOOT_COMPLETED && prefs.liveBackgroundSyncEnabled) {
                            RelayDoLiveSyncService.start(appContext)
                        }
                    }
                    RelayDoWidgetUpdater.updateAll(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
                RelayDiagnostics.recordError("BootRescheduleReceiver", "Unhandled coroutine error", t)
            }
        )

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
