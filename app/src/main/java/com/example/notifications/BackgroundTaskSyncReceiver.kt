package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.firebase.RelayDoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object BackgroundSyncScheduler {
    private const val REQUEST_CODE = 77_001
    private const val ACTION_BG_SYNC = "com.example.ACTION_BACKGROUND_TASK_SYNC"
    private const val INTERVAL_MS = 45_000L

    fun scheduleNext(context: Context, delayMs: Long = INTERVAL_MS) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delayMs.coerceAtLeast(15_000L)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            buildPendingIntent(appContext)
        )
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(appContext))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BackgroundTaskSyncReceiver::class.java).apply {
            action = ACTION_BG_SYNC
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class BackgroundTaskSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            BackgroundSyncScheduler.cancel(appContext)
            RelayDoLiveSyncService.stop(appContext)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = RelayDoRepository(appContext)
                repo.fetchUnreadActivitySnapshot().onSuccess { unreadEvents ->
                    unreadEvents
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                        .forEach { event ->
                            RelayDoNotificationManager.dispatchActivityEvent(appContext, event)
                        }
                }
                repo.fetchAssignedTasksSnapshot().onSuccess { assignedTasks ->
                    OverdueReminderScheduler.syncAssignedTasks(appContext, assignedTasks)
                    OverdueReminderScheduler.checkAndFireDueNow(appContext)
                }
            } finally {
                if (Firebase.auth.currentUser != null) {
                    BackgroundSyncScheduler.scheduleNext(appContext)
                }
                pendingResult.finish()
            }
        }
    }
}

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        if (Firebase.auth.currentUser != null) {
            RelayDoLiveSyncService.start(appContext)
            BackgroundSyncScheduler.scheduleNext(appContext, delayMs = 15_000L)
            OverdueReminderScheduler.checkAndFireDueNow(appContext)
        }
    }
}
