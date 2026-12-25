package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widget.WidgetSyncWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * Handles inline notification action buttons ("Mark Done" & "Snooze 15m")
 * without forcing the user to open the full app.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)?.takeIf { it.isNotBlank() } ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val appContext = context.applicationContext

        if (notificationId >= 0) {
            RelayDoNotificationManager.cancelNotification(appContext, notificationId)
        }
        if (Firebase.auth.currentUser == null) return

        when (intent.action) {
            ACTION_MARK_DONE -> {
                WidgetSyncWorker.enqueueCompleteTaskById(appContext, taskId)
            }
            ACTION_SNOOZE_15M -> {
                OverdueReminderScheduler.snoozeReminder(appContext, taskId, SNOOZE_DURATION_MS)
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "com.example.notifications.ACTION_MARK_DONE"
        const val ACTION_SNOOZE_15M = "com.example.notifications.ACTION_SNOOZE_15M"
        const val EXTRA_TASK_ID = "extra_action_task_id"
        const val EXTRA_NOTIFICATION_ID = "extra_action_notification_id"
        const val SNOOZE_DURATION_MS = 15L * 60_000L
    }
}
