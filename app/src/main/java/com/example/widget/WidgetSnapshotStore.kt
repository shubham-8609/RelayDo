package com.example.widget

import android.content.Context
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.policy.TaskAccessPolicy
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

data class WidgetTaskItem(
    val id: String,
    val groupId: String,
    val groupName: String,
    val assignerId: String,
    val assignerName: String,
    val assigneeId: String,
    val assigneeName: String,
    val title: String,
    val importance: String,
    val cadence: String,
    val status: String,
    val dueAtMillis: Long,
    val allowRefusal: Boolean,
    val persistentOverdueEnabled: Boolean,
    val overdueIntervalMinutes: Int,
    val overdueNudgeMessage: String
) {
    fun importanceEnum(): TaskImportance = TaskImportance.fromRaw(importance)

    fun toSharedTask(): SharedTask = SharedTask(
        id = id,
        groupId = groupId,
        groupName = groupName,
        assignerId = assignerId,
        assignerName = assignerName,
        assigneeId = assigneeId,
        assigneeName = assigneeName,
        title = title,
        importance = importance,
        cadence = cadence,
        status = status,
        dueAt = dueAtMillis.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
        allowRefusal = allowRefusal,
        persistentOverdueEnabled = persistentOverdueEnabled,
        overdueIntervalMinutes = overdueIntervalMinutes.toLong(),
        overdueNudgeMessage = overdueNudgeMessage
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("groupId", groupId)
        put("groupName", groupName)
        put("assignerId", assignerId)
        put("assignerName", assignerName)
        put("assigneeId", assigneeId)
        put("assigneeName", assigneeName)
        put("title", title)
        put("importance", importance)
        put("cadence", cadence)
        put("status", status)
        put("dueAtMillis", dueAtMillis)
        put("allowRefusal", allowRefusal)
        put("persistentOverdueEnabled", persistentOverdueEnabled)
        put("overdueIntervalMinutes", overdueIntervalMinutes)
        put("overdueNudgeMessage", overdueNudgeMessage)
    }

    companion object {
        fun fromSharedTask(task: SharedTask): WidgetTaskItem = WidgetTaskItem(
            id = task.id,
            groupId = task.groupId,
            groupName = task.groupName,
            assignerId = task.assignerId,
            assignerName = task.assignerName,
            assigneeId = task.assigneeId,
            assigneeName = task.assigneeName,
            title = task.title,
            importance = task.importance,
            cadence = task.cadence,
            status = task.status,
            dueAtMillis = task.dueMillis(),
            allowRefusal = task.allowRefusal,
            persistentOverdueEnabled = task.persistentOverdueEnabled,
            overdueIntervalMinutes = task.intervalMinutesInt(),
            overdueNudgeMessage = task.overdueNudgeMessage
        )

        fun fromJson(obj: JSONObject): WidgetTaskItem = WidgetTaskItem(
            id = obj.optString("id"),
            groupId = obj.optString("groupId"),
            groupName = obj.optString("groupName"),
            assignerId = obj.optString("assignerId"),
            assignerName = obj.optString("assignerName"),
            assigneeId = obj.optString("assigneeId"),
            assigneeName = obj.optString("assigneeName"),
            title = obj.optString("title"),
            importance = obj.optString("importance", TaskImportance.MEDIUM.name),
            cadence = obj.optString("cadence"),
            status = obj.optString("status", TaskStatus.PENDING.name),
            dueAtMillis = obj.optLong("dueAtMillis", 0L),
            allowRefusal = obj.optBoolean("allowRefusal", true),
            persistentOverdueEnabled = obj.optBoolean("persistentOverdueEnabled", false),
            overdueIntervalMinutes = obj.optInt("overdueIntervalMinutes", 15).coerceIn(1, 1440),
            overdueNudgeMessage = obj.optString("overdueNudgeMessage")
        )
    }
}

data class WidgetStateSnapshot(
    val isSignedIn: Boolean = false,
    val activeCount: Int = 0,
    val overdueCount: Int = 0,
    val completedCount: Int = 0,
    val teamsCount: Int = 0,
    val tasks: List<WidgetTaskItem> = emptyList(),
    val updatedAtMillis: Long = 0L
)

/**
 * Thread-safe SharedPreferences cache read synchronously by AppWidget RemoteViews builders
 * and written off the UI thread when Firestore listeners, ViewModel state, or WorkManager sync.
 */
object WidgetSnapshotStore {
    private const val PREFS_NAME = "relaydo_widget_snapshot"
    private const val KEY_JSON = "snapshot_json"
    private const val MAX_WIDGET_TASKS = 6

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun read(context: Context): WidgetStateSnapshot {
        val raw = prefs(context).getString(KEY_JSON, null) ?: return WidgetStateSnapshot()
        return try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("tasks") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val parsed = WidgetTaskItem.fromJson(item)
                    if (parsed.id.isNotBlank()) add(parsed)
                }
            }
            WidgetStateSnapshot(
                isSignedIn = obj.optBoolean("isSignedIn", false),
                activeCount = obj.optInt("activeCount", 0),
                overdueCount = obj.optInt("overdueCount", 0),
                completedCount = obj.optInt("completedCount", 0),
                teamsCount = obj.optInt("teamsCount", 0),
                tasks = list,
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        } catch (_: Exception) {
            WidgetStateSnapshot()
        }
    }

    @Synchronized
    fun write(context: Context, snapshot: WidgetStateSnapshot) {
        val root = JSONObject().apply {
            put("isSignedIn", snapshot.isSignedIn)
            put("activeCount", snapshot.activeCount)
            put("overdueCount", snapshot.overdueCount)
            put("completedCount", snapshot.completedCount)
            put("teamsCount", snapshot.teamsCount)
            put("updatedAtMillis", snapshot.updatedAtMillis)
            put("tasks", JSONArray().apply {
                snapshot.tasks.take(MAX_WIDGET_TASKS).forEach { put(it.toJson()) }
            })
        }
        prefs(context).edit().putString(KEY_JSON, root.toString()).apply()
    }

    @Synchronized
    fun saveFromAssignedTasks(
        context: Context,
        assignedTasks: List<SharedTask>,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        completedCountOverride: Int? = null,
        teamsCount: Int = activeGroupIds.size,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val activeInbox = assignedTasks.filter { task ->
            TaskAccessPolicy.isEligibleForReminder(task, activeGroupIds, groupsLoaded)
        }
        val overdueCount = activeInbox.count { it.isOverdue(nowMillis) }
        val completedCount = completedCountOverride ?: assignedTasks.count {
            !it.deleted && it.statusEnum() == TaskStatus.COMPLETED
        }

        val prioritized = activeInbox
            .sortedWith(
                compareBy<SharedTask> { !it.isOverdue(nowMillis) }
                    .thenBy { it.importanceEnum().ordinal }
                    .thenBy { val d = it.dueMillis(); if (d <= 0L) Long.MAX_VALUE else d }
            )
            .take(MAX_WIDGET_TASKS)
            .map { WidgetTaskItem.fromSharedTask(it) }

        val prev = read(context)
        val next = WidgetStateSnapshot(
            isSignedIn = true,
            activeCount = activeInbox.size,
            overdueCount = overdueCount,
            completedCount = completedCount,
            teamsCount = teamsCount,
            tasks = prioritized,
            updatedAtMillis = nowMillis
        )
        val changed = prev.isSignedIn != next.isSignedIn ||
            prev.activeCount != next.activeCount ||
            prev.overdueCount != next.overdueCount ||
            prev.completedCount != next.completedCount ||
            prev.teamsCount != next.teamsCount ||
            prev.tasks != next.tasks
        // Avoid rewriting SharedPreferences (and bumping updatedAtMillis) when nothing changed.
        if (changed) {
            write(context, next)
        }
        return changed
    }

    @Synchronized
    fun markTaskCompletedOptimistically(
        context: Context,
        taskId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): WidgetTaskItem? {
        val current = read(context)
        val target = current.tasks.firstOrNull { it.id == taskId } ?: return null
        val wasOverdue = target.dueAtMillis in 1L..nowMillis
        val remaining = current.tasks.filterNot { it.id == taskId }
        val updated = current.copy(
            activeCount = (current.activeCount - 1).coerceAtLeast(remaining.size),
            overdueCount = if (wasOverdue) (current.overdueCount - 1).coerceAtLeast(0) else current.overdueCount,
            completedCount = current.completedCount + 1,
            tasks = remaining,
            updatedAtMillis = nowMillis
        )
        write(context, updated)
        return target
    }

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
