package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.RelayDoApplication
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.policy.TaskAccessPolicy
import com.example.ui.theme.ThemePreferencesStore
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
    const val EXTRA_IS_PRE_DUE = "extra_is_pre_due"
    private const val QUIET_HOURS_DEFER_MS = 30L * 60_000L
    private const val PRE_DUE_REQUEST_OFFSET = 100_000

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun snapshotPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(SNAPSHOT_PREFS, Context.MODE_PRIVATE)

    fun savePendingSnapshot(context: Context, assignedTasks: List<SharedTask>) {
        val active = assignedTasks.filter { task ->
            !task.deleted &&
                (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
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

    @Synchronized
    fun syncAssignedTasks(
        context: Context,
        assignedTasks: List<SharedTask>,
        activeGroupIds: Set<String> = emptySet(),
        groupsLoaded: Boolean = false
    ) {
        val appContext = context.applicationContext
        val activeTeamTasks = if (groupsLoaded) {
            assignedTasks.filterNot { task ->
                task.deleted || TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)
            }
        } else {
            assignedTasks.filterNot { it.deleted }
        }
        savePendingSnapshot(appContext, activeTeamTasks)

        val store = prefs(appContext)
        val existingKeys = store.all.keys.toSet()

        val eligibleTasks = activeTeamTasks.filter { task ->
            task.id.isNotBlank() &&
                task.persistentOverdueEnabled &&
                task.dueMillis() > 0L &&
                (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
        }
        val activeIds = eligibleTasks.map { it.id }.toSet()

        // Cancel reminders for completed, refused, left-team, or deleted tasks
        existingKeys.filterNot { it in activeIds }.forEach { staleId ->
            cancelReminder(appContext, staleId)
        }

        val appearance = (appContext as? RelayDoApplication)
            ?.appContainer
            ?.themePreferencesStore
            ?.state
            ?.value
            ?: ThemePreferencesStore(appContext).state.value
        val preDueMs = appearance.preDueReminderMinutes.coerceIn(0, 120) * 60_000L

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
            scheduleAlarm(appContext, entry.taskId, computeNextTriggerMillis(entry, now))
            if (preDueMs > 0L && entry.dueAtMillis - preDueMs > now + 5_000L) {
                schedulePreDueAlarm(appContext, entry.taskId, entry.dueAtMillis - preDueMs)
            } else {
                cancelPreDueAlarm(appContext, entry.taskId)
            }
        }
    }

    private fun computeNextTriggerMillis(entry: OverdueReminderEntry, now: Long): Long {
        val intervalMs = entry.intervalMinutes * 60_000L
        return when {
            now < entry.dueAtMillis -> entry.dueAtMillis
            entry.lastFiredMillis <= 0L -> now + 2_000L
            now - entry.lastFiredMillis >= intervalMs -> now + 1_000L
            else -> entry.lastFiredMillis + intervalMs
        }
    }

    /**
     * Re-arms all stored alarms (including future ones) after device reboot, package update,
     * or wall-clock/timezone changes, and immediately fires any that are already overdue.
     */
    @Synchronized
    fun rescheduleAllStoredAlarms(context: Context) {
        val appContext = context.applicationContext
        val store = prefs(appContext)
        val now = System.currentTimeMillis()
        store.all.keys.forEach { taskId ->
            val entry = getEntry(appContext, taskId) ?: return@forEach
            val intervalMs = entry.intervalMinutes * 60_000L
            if (now >= entry.dueAtMillis && (entry.lastFiredMillis == 0L || now - entry.lastFiredMillis >= intervalMs)) {
                fireAndReschedule(appContext, entry)
            } else {
                scheduleAlarm(appContext, entry.taskId, computeNextTriggerMillis(entry, now))
            }
        }
    }

    @Synchronized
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

    fun firePreDueReminder(context: Context, entry: OverdueReminderEntry) {
        val appContext = context.applicationContext
        val importanceEnum = TaskImportance.fromRaw(entry.importance)
        if (importanceEnum != TaskImportance.URGENT && RelayDoNotificationManager.isQuietHoursActive(appContext)) {
            return
        }
        val minsLeft = ((entry.dueAtMillis - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L)
            .coerceAtLeast(1L)
        RelayDoNotificationManager.postNotification(
            context = appContext,
            channelId = RelayDoNotificationManager.CHANNEL_ASSIGNED,
            notificationId = notificationIdFor(entry.taskId) + PRE_DUE_REQUEST_OFFSET,
            title = "Due soon: ${entry.title}",
            body = "${entry.groupName} (${entry.assignerName}) — due in ~${minsLeft}m.",
            importance = importanceEnum,
            ongoing = false,
            taskId = entry.taskId,
            targetTab = "INBOX",
            includeTaskActions = true
        )
    }

    @Synchronized
    fun snoozeReminder(context: Context, taskId: String, snoozeDurationMs: Long = 15L * 60_000L) {
        val appContext = context.applicationContext
        val entry = getEntry(appContext, taskId) ?: return
        val nextAt = System.currentTimeMillis() + snoozeDurationMs.coerceAtLeast(60_000L)
        saveEntry(appContext, entry.copy(lastFiredMillis = System.currentTimeMillis()))
        scheduleAlarm(appContext, taskId, nextAt)
    }

    fun fireAndReschedule(context: Context, entry: OverdueReminderEntry) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val importanceEnum = TaskImportance.fromRaw(entry.importance)
        if (importanceEnum != TaskImportance.URGENT && RelayDoNotificationManager.isQuietHoursActive(appContext)) {
            scheduleAlarm(appContext, entry.taskId, now + QUIET_HOURS_DEFER_MS)
            return
        }

        val overdueMins = ((now - entry.dueAtMillis).coerceAtLeast(0L) / 60_000L)
        val overdueText = if (overdueMins < 1L) "just passed its due time" else "overdue by ${overdueMins}m"
        val customNote = entry.nudgeMessage.takeIf { it.isNotBlank() }?.let { " • \"$it\"" } ?: ""

        RelayDoNotificationManager.postNotification(
            context = appContext,
            channelId = RelayDoNotificationManager.CHANNEL_OVERDUE,
            notificationId = notificationIdFor(entry.taskId),
            title = "Overdue: ${entry.title}",
            body = "${entry.groupName} (${entry.assignerName}) — $overdueText$customNote. Repeats every ${entry.intervalMinutes}m until completed.",
            importance = importanceEnum,
            ongoing = false,
            taskId = entry.taskId,
            targetTab = "INBOX",
            includeTaskActions = true
        )

        val updated = entry.copy(lastFiredMillis = now)
        saveEntry(appContext, updated)
        scheduleAlarm(appContext, updated.taskId, now + updated.intervalMinutes * 60_000L)
    }

    @Synchronized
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

    @Synchronized
    fun cancelReminder(context: Context, taskId: String) {
        val appContext = context.applicationContext
        prefs(appContext).edit().remove(taskId).apply()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(appContext, taskId))
        cancelPreDueAlarm(appContext, taskId)
        RelayDoNotificationManager.cancelNotification(appContext, notificationIdFor(taskId))
        RelayDoNotificationManager.cancelNotification(appContext, notificationIdFor(taskId) + PRE_DUE_REQUEST_OFFSET)
    }

    private fun schedulePreDueAlarm(context: Context, taskId: String, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L),
            buildPreDuePendingIntent(context, taskId)
        )
    }

    private fun cancelPreDueAlarm(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPreDuePendingIntent(context, taskId))
    }

    private fun buildPreDuePendingIntent(context: Context, taskId: String): PendingIntent {
        val intent = Intent(context, OverdueNudgeReceiver::class.java).apply {
            action = "com.example.ACTION_PRE_DUE_REMINDER.$taskId"
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_IS_PRE_DUE, true)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationIdFor(taskId) + PRE_DUE_REQUEST_OFFSET,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Synchronized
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
