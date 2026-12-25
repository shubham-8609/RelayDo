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
import com.example.RelayDoApplication
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ActivityEventType
import com.example.domain.model.TaskImportance
import com.example.ui.theme.ThemePreferencesStore
import org.json.JSONArray
import java.util.Calendar

object RelayDoNotificationManager {
    const val CHANNEL_URGENT = "relaydo_urgent_priority"
    const val CHANNEL_ASSIGNED = "relaydo_assigned_tasks"
    const val CHANNEL_OVERDUE = "relaydo_persistent_overdue"
    const val CHANNEL_UPDATES = "relaydo_task_updates"
    const val CHANNEL_LIVE_SYNC = "relaydo_live_sync_status"

    const val LIVE_SYNC_NOTIFICATION_ID = 4_001
    const val EXTRA_TASK_ID = "extra_notif_task_id"
    const val EXTRA_TARGET_TAB = "extra_notif_target_tab"
    const val EXTRA_OPEN_ASSIGN = "extra_open_assign"

    private const val SEEN_PREFS = "relaydo_seen_notifications"
    private const val KEY_SEEN_IDS_ORDERED = "seen_event_ids_ordered"
    private const val KEY_SEEDED_PREFIX = "history_seeded_"
    private const val MAX_SEEN_IDS = 250

    @Volatile
    private var cachedSeenIds: LinkedHashSet<String>? = null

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
    private fun loadOrderedSeenIds(context: Context): LinkedHashSet<String> {
        cachedSeenIds?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SEEN_IDS_ORDERED, null) ?: return LinkedHashSet<String>().also {
            cachedSeenIds = it
        }
        val result = LinkedHashSet<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id.isNotBlank()) result.add(id)
            }
        }
        cachedSeenIds = result
        return result
    }

    @Synchronized
    private fun saveOrderedSeenIds(context: Context, ids: LinkedHashSet<String>) {
        val trimmedList = if (ids.size > MAX_SEEN_IDS) {
            ids.toList().takeLast(MAX_SEEN_IDS)
        } else {
            ids.toList()
        }
        val normalized = LinkedHashSet(trimmedList)
        cachedSeenIds = normalized
        val arr = JSONArray(trimmedList)
        context.applicationContext
            .getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEEN_IDS_ORDERED, arr.toString())
            .apply()
    }

    /**
     * Prevents cold-start notification floods when signing into a new device by marking
     * existing historical unread alerts seen on the very first load for [userId].
     */
    @Synchronized
    fun seedInitialHistoryIfFirstLaunch(
        context: Context,
        userId: String,
        events: List<ActivityEvent>
    ): Boolean {
        if (userId.isBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
        val seedKey = "$KEY_SEEDED_PREFIX$userId"
        if (prefs.getBoolean(seedKey, false)) return false

        val now = System.currentTimeMillis()
        // Only suppress alerts older than 2 minutes on first sign-in; truly fresh alerts still notify!
        val historicalIds = events.filter { event ->
            val createdMs = event.createdAt?.toDate()?.time ?: 0L
            event.id.isNotBlank() && (event.read || (createdMs in 1L..(now - 120_000L)))
        }.map { it.id }

        markSeenIds(context, historicalIds)
        prefs.edit().putBoolean(seedKey, true).apply()
        return true
    }

    @Synchronized
    fun markSeenIds(context: Context, ids: Collection<String>) {
        val valid = ids.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        val current = loadOrderedSeenIds(context)
        var changed = false
        valid.forEach { id ->
            if (current.add(id)) {
                changed = true
            }
        }
        if (changed) {
            saveOrderedSeenIds(context, current)
        }
    }

    @Synchronized
    fun markEventAsSeenIfNew(context: Context, id: String): Boolean {
        if (id.isBlank()) return false
        val current = loadOrderedSeenIds(context)
        if (!current.add(id)) return false
        saveOrderedSeenIds(context, current)
        return true
    }

    @Synchronized
    fun hasSeenId(context: Context, id: String): Boolean {
        if (id.isBlank()) return true
        return id in loadOrderedSeenIds(context)
    }

    @Synchronized
    fun clearSeenIds(context: Context) {
        cachedSeenIds = LinkedHashSet()
        context.applicationContext
            .getSharedPreferences(SEEN_PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun isQuietHoursActive(context: Context): Boolean {
        val appearance = (context.applicationContext as? RelayDoApplication)
            ?.appContainer
            ?.themePreferencesStore
            ?.state
            ?.value
            ?: ThemePreferencesStore(context.applicationContext).state.value
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return appearance.isWithinQuietHours(hour)
    }

    fun dispatchActivityEvent(context: Context, event: ActivityEvent): Boolean {
        if (event.id.isBlank()) return false

        if (!event.notifyImmediately) {
            markSeenIds(context, listOf(event.id))
            return false
        }

        if (!hasNotificationPermission(context)) {
            return false
        }

        val importance = event.importanceEnum()
        if (importance != TaskImportance.URGENT && isQuietHoursActive(context)) {
            markSeenIds(context, listOf(event.id))
            return false
        }

        // Atomic check-and-mark eliminates duplicate/triple posts across concurrent dispatchers
        if (!markEventAsSeenIfNew(context, event.id)) {
            return false
        }

        val type = event.typeEnum()
        val isHighImpact = importance == TaskImportance.URGENT || importance == TaskImportance.HIGH

        val channel = when {
            type == ActivityEventType.MANUAL_NUDGE -> CHANNEL_OVERDUE
            (type == ActivityEventType.TASK_ASSIGNED ||
                type == ActivityEventType.TASK_REASSIGNED ||
                type == ActivityEventType.TASK_EDITED) && isHighImpact -> CHANNEL_URGENT
            type == ActivityEventType.TASK_ASSIGNED ||
                type == ActivityEventType.TASK_REASSIGNED ||
                type == ActivityEventType.TASK_EDITED -> CHANNEL_ASSIGNED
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
            ActivityEventType.TASK_EDITED -> "${importanceTag}Updated Task: ${event.taskTitle}"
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

        val targetTab = when (type) {
            ActivityEventType.TASK_ASSIGNED,
            ActivityEventType.TASK_REASSIGNED,
            ActivityEventType.TASK_EDITED,
            ActivityEventType.MANUAL_NUDGE,
            ActivityEventType.RESCHEDULE_APPROVED,
            ActivityEventType.RESCHEDULE_DECLINED -> "INBOX"
            ActivityEventType.TASK_COMPLETED,
            ActivityEventType.TASK_REFUSED,
            ActivityEventType.RESCHEDULE_PROPOSED -> "SENT"
            ActivityEventType.GROUP_JOINED,
            ActivityEventType.MEMBER_LEFT -> "GROUPS"
            ActivityEventType.TASK_DELETED -> "ACTIVITY"
        }

        val includeActions = !type.isGroupScoped() &&
            (type == ActivityEventType.TASK_ASSIGNED ||
                type == ActivityEventType.TASK_REASSIGNED ||
                type == ActivityEventType.MANUAL_NUDGE)

        return postNotification(
            context = context,
            channelId = channel,
            notificationId = 10_000 + (event.id.hashCode() and 0x7FFF),
            title = title,
            body = event.message,
            importance = importance,
            ongoing = false,
            taskId = if (type.isGroupScoped()) null else event.taskId.takeIf { it.isNotBlank() },
            targetTab = targetTab,
            includeTaskActions = includeActions
        )
    }

    fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        importance: TaskImportance = TaskImportance.MEDIUM,
        ongoing: Boolean = false,
        taskId: String? = null,
        targetTab: String? = null,
        includeTaskActions: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!taskId.isNullOrBlank()) putExtra(EXTRA_TASK_ID, taskId)
            if (!targetTab.isNullOrBlank()) putExtra(EXTRA_TARGET_TAB, targetTab)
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

        if (includeTaskActions && !taskId.isNullOrBlank()) {
            val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_DONE
                putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val donePending = PendingIntent.getBroadcast(
                context,
                notificationId * 3 + 1,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_notif_medium, "Mark Done", donePending)

            val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_SNOOZE_15M
                putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                notificationId * 3 + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_notif_low, "Snooze 15m", snoozePending)
        }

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
