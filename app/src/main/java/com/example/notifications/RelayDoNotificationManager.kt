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
    const val CHANNEL_LIVE_SYNC = "relaydo_live_sync_status"

    const val LIVE_SYNC_NOTIFICATION_ID = 4_001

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
            setShowBadge(true)
        }

        val assignedChannel = NotificationChannel(
            CHANNEL_ASSIGNED,
            context.getString(R.string.notif_channel_tasks_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_tasks_desc)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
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
            setShowBadge(true)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            context.getString(R.string.notif_channel_updates_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_updates_desc)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val liveSyncChannel = NotificationChannel(
            CHANNEL_LIVE_SYNC,
            "Live Team Sync",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps real-time task notifications connected while your phone is locked."
            enableVibration(false)
            enableLights(false)
            setSound(null, null)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }

        manager.createNotificationChannels(
            listOf(urgentChannel, assignedChannel, overdueChannel, updatesChannel, liveSyncChannel)
        )
    }

    fun buildLiveSyncNotification(context: Context): Notification {
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            LIVE_SYNC_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_LIVE_SYNC)
            .setSmallIcon(R.drawable.ic_notif_medium)
            .setContentTitle("RelayDo Live Sync")
            .setContentText("Listening for instant team tasks & alerts")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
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
        TaskImportance.URGENT -> Color.parseColor("#E53935")
        TaskImportance.HIGH -> Color.parseColor("#FB8C00")
        TaskImportance.MEDIUM -> Color.parseColor("#3B82F6")
        TaskImportance.LOW -> Color.parseColor("#16A085")
    }

    @Synchronized
    fun markSeenIds(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.addAll(ids.filter { it.isNotBlank() })
        val trimmed = if (current.size > 300) current.toList().takeLast(250).toSet() else current
        prefs.edit().putStringSet(KEY_SEEN_IDS, trimmed).apply()
    }

    @Synchronized
    fun hasSeenId(context: Context, id: String): Boolean {
        if (id.isBlank()) return true
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.contains(id) == true
    }

    @Synchronized
    fun clearSeenIds(context: Context) {
        context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    /**
     * Dispatches a system notification for a real-time ActivityEvent.
     * IMPORTANT: Only marks the event ID as seen AFTER posting succeeds (or when quiet mode is set)
     * so events arriving before permission grant are never silently swallowed.
     */
    fun dispatchActivityEvent(context: Context, event: ActivityEvent): Boolean {
        if (event.id.isBlank() || hasSeenId(context, event.id)) return false

        // Respect assigner's "assign without notifying immediately" option
        if (!event.notifyImmediately) {
            markSeenIds(context, listOf(event.id))
            return false
        }

        if (!hasNotificationPermission(context)) {
            return false
        }

        val type = event.typeEnum()
        val importance = event.importanceEnum()
        val isHighImpact = importance == TaskImportance.URGENT || importance == TaskImportance.HIGH

        val channel = when {
            type == ActivityEventType.MANUAL_NUDGE -> CHANNEL_OVERDUE
            (type == ActivityEventType.TASK_ASSIGNED || type == ActivityEventType.TASK_REASSIGNED) && isHighImpact -> CHANNEL_URGENT
            type == ActivityEventType.TASK_ASSIGNED || type == ActivityEventType.TASK_REASSIGNED -> CHANNEL_ASSIGNED
            else -> CHANNEL_UPDATES
        }

        val importanceTag = when (importance) {
            TaskImportance.URGENT -> "[URGENT] "
            TaskImportance.HIGH -> "[HIGH] "
            else -> ""
        }

        val title = when (type) {
            ActivityEventType.TASK_ASSIGNED -> "${importanceTag}New Task: ${event.taskTitle}"
            ActivityEventType.TASK_REASSIGNED -> "${importanceTag}Reassigned Task: ${event.taskTitle}"
            ActivityEventType.TASK_COMPLETED -> "Completed: ${event.taskTitle}"
            ActivityEventType.TASK_REFUSED -> "Refused: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_PROPOSED -> "New Time Suggested: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_APPROVED -> "New Time Approved: ${event.taskTitle}"
            ActivityEventType.RESCHEDULE_DECLINED -> "Due Time Kept: ${event.taskTitle}"
            ActivityEventType.MANUAL_NUDGE -> "${importanceTag}Nudge: ${event.taskTitle}"
            ActivityEventType.TASK_DELETED -> "Task Deleted: ${event.taskTitle}"
            ActivityEventType.GROUP_JOINED -> "Teammate Joined: ${event.groupName}"
            ActivityEventType.MEMBER_LEFT -> "Teammate Left: ${event.groupName}"
        }

        val posted = postNotification(
            context = context,
            channelId = channel,
            notificationId = 10_000 + (event.id.hashCode() and 0x7FFF),
            title = title,
            body = event.message,
            importance = importance,
            ongoing = false
        )
        if (posted) {
            markSeenIds(context, listOf(event.id))
        }
        return posted
    }

    fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        importance: TaskImportance = TaskImportance.MEDIUM,
        ongoing: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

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
            .setColorized(importance == TaskImportance.URGENT)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText("${importance.label} priority")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(!ongoing)
            .setOngoing(ongoing)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_LIGHTS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(
                if (importance == TaskImportance.URGENT || channelId == CHANNEL_OVERDUE) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_MESSAGE
                }
            )
            .setPriority(
                if (importance == TaskImportance.URGENT || importance == TaskImportance.HIGH || channelId == CHANNEL_OVERDUE) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
