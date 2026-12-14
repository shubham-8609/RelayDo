package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.model.SharedTask
import com.example.data.model.TaskImportance
import com.example.data.model.TaskStatus
import org.json.JSONObject

data class OverdueReminderEntry(
    val taskId: String,
    val title: String,
    val groupName: String,
    val assignerName: String,
    val dueAtMillis: Long,
    val intervalMinutes: Int,
    val nudgeMessage: String,
    val lastFiredMillis: Long,
    val importance: String = TaskImportance.HIGH.name
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("taskId", taskId)
        put("title", title)
        put("groupName", groupName)
        put("assignerName", assignerName)
        put("dueAtMillis", dueAtMillis)
        put("intervalMinutes", intervalMinutes)
        put("nudgeMessage", nudgeMessage)
        put("lastFiredMillis", lastFiredMillis)
        put("importance", importance)
    }

    companion object {
        fun fromJson(json: JSONObject): OverdueReminderEntry = OverdueReminderEntry(
            taskId = json.optString("taskId"),
            title = json.optString("title"),
            groupName = json.optString("groupName"),
            assignerName = json.optString("assignerName"),
            dueAtMillis = json.optLong("dueAtMillis"),
            intervalMinutes = json.optInt("intervalMinutes", 15).coerceIn(1, 1440),
            nudgeMessage = json.optString("nudgeMessage"),
            lastFiredMillis = json.optLong("lastFiredMillis", 0L),
            importance = json.optString("importance", TaskImportance.HIGH.name)
        )
    }
}

data class PendingTaskSnapshot(
    val count: Int = 0,
    val topTitle: String = "",
    val topImportance: TaskImportance = TaskImportance.MEDIUM
)

object OverdueReminderScheduler {
    private const val PREFS_NAME = "relaydo_overdue_reminders"
    private const val SNAPSHOT_PREFS = "relaydo_pending_snapshot"
    const val EXTRA_TASK_ID = "extra_task_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun snapshotPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)

    fun savePendingSnapshot(context: Context, assignedTasks: List<SharedTask>) {
        val active = assignedTasks.filter { task ->
            task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
        }
        val mostImportant = active.minByOrNull { it.importanceEnum().ordinal }
        snapshotPrefs(context).edit()
            .putInt("count", active.size)
            .putString("topTitle", mostImportant?.title.orEmpty())
            .putString("topImportance", mostImportant?.importance ?: TaskImportance.MEDIUM.name)
            .apply()
    }

    fun readPendingSnapshot(context: Context): PendingTaskSnapshot {
        val sp = snapshotPrefs(context)
        return PendingTaskSnapshot(
            count = sp.getInt("count", 0),
            topTitle = sp.getString("topTitle", "").orEmpty(),
            topImportance = TaskImportance.fromRaw(sp.getString("topImportance", null))
        )
    }

    fun notificationIdFor(taskId: String): Int = 50_000 + (taskId.hashCode() and 0x7FFF)

    fun syncAssignedTasks(context: Context, assignedTasks: List<SharedTask>) {
        val appContext = context.applicationContext
        savePendingSnapshot(appContext, assignedTasks)
        val store = prefs(appContext)
        val existingKeys = store.all.keys.toSet()

        val eligibleTasks = assignedTasks.filter { task ->
            task.id.isNotBlank() &&
                task.persistentOverdueEnabled &&
                task.dueMillis() > 0L &&
                (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
        }
        val activeIds = eligibleTasks.map { it.id }.toSet()

        // Cancel reminders for completed, refused, or deleted tasks
        existingKeys.filterNot { it in activeIds }.forEach { staleId ->
            cancelReminder(appContext, staleId)
        }

        val now = System.currentTimeMillis()
        eligibleTasks.forEach { task ->
            val previous = getEntry(appContext, task.id)
            val entry = OverdueReminderEntry(
                taskId = task.id,
                title = task.title,
                groupName = task.groupName,
                assignerName = task.assignerName,
                dueAtMillis = task.dueMillis(),
                intervalMinutes = task.intervalMinutesInt(),
                nudgeMessage = task.overdueNudgeMessage,
                lastFiredMillis = previous?.lastFiredMillis ?: 0L,
                importance = task.importance
            )
            saveEntry(appContext, entry)

            val intervalMs = entry.intervalMinutes * 60_000L
            val nextTrigger = when {
                now < entry.dueAtMillis -> entry.dueAtMillis
                entry.lastFiredMillis <= 0L -> now + 2_000L
                now - entry.lastFiredMillis >= intervalMs -> now + 1_000L
                else -> entry.lastFiredMillis + intervalMs
            }
            scheduleAlarm(appContext, entry.taskId, nextTrigger)
        }
    }

    fun checkAndFireDueNow(context: Context) {
        val appContext = context.applicationContext
        val store = prefs(appContext)
        val now = System.currentTimeMillis()
        store.all.keys.forEach { taskId ->
            val entry = getEntry(appContext, taskId) ?: return@forEach
            val intervalMs = entry.intervalMinutes * 60_000L
            if (now >= entry.dueAtMillis && (entry.lastFiredMillis == 0L || now - entry.lastFiredMillis >= intervalMs)) {
                fireAndReschedule(appContext, entry)
            }
        }
    }

    fun fireAndReschedule(context: Context, entry: OverdueReminderEntry) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val overdueMins = ((now - entry.dueAtMillis).coerceAtLeast(0L) / 60_000L)
        val overdueText = if (overdueMins < 1L) "just passed its due time" else "overdue by ${overdueMins}m"
        val customNote = entry.nudgeMessage.takeIf { it.isNotBlank() }?.let { " • \"$it\"" } ?: ""
        val importanceEnum = TaskImportance.fromRaw(entry.importance)

        RelayDoNotificationManager.postNotification(
            context = appContext,
            channelId = RelayDoNotificationManager.CHANNEL_OVERDUE,
            notificationId = notificationIdFor(entry.taskId),
            title = "Overdue: ${entry.title}",
            body = "${entry.groupName} (${entry.assignerName}) — $overdueText$customNote. Repeats every ${entry.intervalMinutes}m until completed.",
            importance = importanceEnum,
            ongoing = false
        )

        val updated = entry.copy(lastFiredMillis = now)
        saveEntry(appContext, updated)
        scheduleAlarm(appContext, updated.taskId, now + updated.intervalMinutes * 60_000L)
    }

    fun getEntry(context: Context, taskId: String): OverdueReminderEntry? {
        val raw = prefs(context).getString(taskId, null) ?: return null
        return try {
            OverdueReminderEntry.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    private fun saveEntry(context: Context, entry: OverdueReminderEntry) {
        prefs(context).edit().putString(entry.taskId, entry.toJson().toString()).apply()
    }

    fun cancelReminder(context: Context, taskId: String) {
        val appContext = context.applicationContext
        prefs(appContext).edit().remove(taskId).apply()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(appContext, taskId))
        RelayDoNotificationManager.cancelNotification(appContext, notificationIdFor(taskId))
    }

    fun clearAllReminders(context: Context) {
        val appContext = context.applicationContext
        val keys = prefs(appContext).all.keys.toList()
        keys.forEach { cancelReminder(appContext, it) }
        snapshotPrefs(appContext).edit().clear().apply()
        WorkManagerReminderScheduler.cancel(appContext)
    }

    private fun scheduleAlarm(context: Context, taskId: String, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, taskId)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L),
            pendingIntent
        )
    }

    private fun buildPendingIntent(context: Context, taskId: String): PendingIntent {
        val intent = Intent(context, OverdueNudgeReceiver::class.java).apply {
            action = "com.example.ACTION_OVERDUE_NUDGE.$taskId"
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationIdFor(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
