package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityEventType
import com.example.data.model.TaskImportance

object RelayDoNotificationManager {
    const val CHANNEL_URGENT = "relaydo_urgent_priority"
    const val CHANNEL_ASSIGNED = "relaydo_assigned_tasks"
    const val CHANNEL_OVERDUE = "relaydo_persistent_overdue"
    const val CHANNEL_UPDATES = "relaydo_task_updates"

    private const val SEEN_PREFS = "relaydo_seen_notifications"
    private const val KEY_SEEN_IDS = "seen_event_ids"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            "Urgent & High-Priority Tasks",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "High-impact lockscreen alerts for Urgent and High priority tasks."
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 260, 120, 320)
            enableLights(true)
            lightColor = Color.parseColor("#E53935")
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val assignedChannel = NotificationChannel(
            CHANNEL_ASSIGNED,
            context.getString(R.string.notif_channel_tasks_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_tasks_desc)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val overdueChannel = NotificationChannel(
            CHANNEL_OVERDUE,
            context.getString(R.string.notif_channel_overdue_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_overdue_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 100, 220)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            context.getString(R.string.notif_channel_updates_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_updates_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(
            listOf(urgentChannel, assignedChannel, overdueChannel, updatesChannel)
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @DrawableRes
    fun smallIconForImportance(importance: TaskImportance): Int = when (importance) {
        TaskImportance.URGENT -> R.drawable.ic_notif_urgent
        TaskImportance.HIGH -> R.drawable.ic_notif_high
        TaskImportance.MEDIUM -> R.drawable.ic_notif_medium
        TaskImportance.LOW -> R.drawable.ic_notif_low
    }

    fun accentColorForImportance(importance: TaskImportance): Int = when (importance) {
        TaskImportance.URGENT -> Color.parseColor("#D32F2F")
        TaskImportance.HIGH -> Color.parseColor("#F57C00")
        TaskImportance.MEDIUM -> Color.parseColor("#4737B5")
        TaskImportance.LOW -> Color.parseColor("#1E6B52")
    }

    fun markSeenIds(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.addAll(ids.filter { it.isNotBlank() })
        val trimmed = if (current.size > 300) current.toList().takeLast(250).toSet() else current
        prefs.edit().putStringSet(KEY_SEEN_IDS, trimmed).apply()
    }

    fun hasSeenId(context: Context, id: String): Boolean {
        if (id.isBlank()) return true
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.contains(id) == true
    }

    fun clearSeenIds(context: Context) {
        context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    fun dispatchActivityEvent(context: Context, event: ActivityEvent) {
        if (event.id.isBlank() || hasSeenId(context, event.id)) return
        markSeenIds(context, listOf(event.id))

        // Respect assigner's "assign without notifying immediately" option
        if (!event.notifyImmediately) return

        val type = event.typeEnum()
        val importance = event.importanceEnum()
        val isHighImpact = importance == TaskImportance.URGENT || importance == TaskImportance.HIGH

        val channel = when {
            type == ActivityEventType.MANUAL_NUDGE -> CHANNEL_OVERDUE
            type == ActivityEventType.TASK_ASSIGNED && isHighImpact -> CHANNEL_URGENT
            type == ActivityEventType.TASK_ASSIGNED -> CHANNEL_ASSIGNED
            else -> CHANNEL_UPDATES
        }

        val importanceTag = when (importance) {
            TaskImportance.URGENT -> "[URGENT] "
            TaskImportance.HIGH -> "[HIGH] "
            else -> ""
        }

        val title = when (type) {
            ActivityEventType.TASK_ASSIGNED -> "${importanceTag}New Task: ${event.taskTitle}"
            ActivityEventType.TASK_COMPLETED -> "Completed: ${event.taskTitle}"
            ActivityEventType.TASK_REFUSED -> "Refused: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_PROPOSED -> "New Time Suggested: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_APPROVED -> "New Time Approved: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_DECLINED -> "Due Time Kept: ${event.taskTitle}"
            ActivityEventType.MANUAL_NUDGE -> "${importanceTag}Nudge: ${event.taskTitle}"
        }

        postNotification(
            context = context,
            channelId = channel,
            notificationId = 10_000 + (event.id.hashCode() and 0x7FFF),
            title = title,
            body = event.message,
            importance = importance,
            ongoing = false
        )
    }

    fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        importance: TaskImportance = TaskImportance.MEDIUM,
        ongoing: Boolean = false
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIconForImportance(importance))
            .setColor(accentColorForImportance(importance))
            .setContentTitle(title)
            .setContentText(body)
            .setSubText("${importance.label} priority")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(!ongoing)
            .setOngoing(ongoing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(
                if (importance == TaskImportance.URGENT || channelId == CHANNEL_OVERDUE) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_REMINDER
                }
            )
            .setPriority(
                if (importance == TaskImportance.URGENT || importance == TaskImportance.HIGH || channelId == CHANNEL_OVERDUE) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore cleanly
        }
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
