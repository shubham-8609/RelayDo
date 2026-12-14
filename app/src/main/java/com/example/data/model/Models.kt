package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class GroupType(val label: String, val maxMembers: Int) {
    DUO("Duo", 2),
    SQUAD("Squad", 20);

    companion object {
        fun fromRaw(raw: String?): GroupType =
            entries.firstOrNull { it.name == raw } ?: SQUAD
    }
}

enum class TaskImportance(val label: String, val sortWeight: Int) {
    URGENT("Urgent", 0),
    HIGH("High", 1),
    MEDIUM("Medium", 2),
    LOW("Low", 3);

    companion object {
        fun fromRaw(raw: String?): TaskImportance =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    CHORES("Chores"),
    ERRANDS("Errands"),
    FITNESS("Fitness"),
    STUDY("Study"),
    PERSONAL("Personal");

    companion object {
        fun fromRaw(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: PRODUCTIVITY
    }
}

enum class TaskCadence(val label: String) {
    ONCE("Once"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String?): TaskCadence =
            entries.firstOrNull { it.name == raw } ?: ONCE
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Active"),
    RESCHEDULE_PROPOSED("New Time Proposed"),
    COMPLETED("Completed"),
    REFUSED("Refused");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ActivityEventType(val label: String) {
    TASK_ASSIGNED("Task Assigned"),
    TASK_COMPLETED("Task Completed"),
    TASK_REFUSED("Task Refused"),
    RESCHEDULE_PROPOSED("New Time Proposed"),
    RESCHEDULE_APPROVED("New Time Approved"),
    RESCHEDULE_DECLINED("Original Time Kept"),
    MANUAL_NUDGE("Overdue Nudge"),
    TASK_DELETED("Task Deleted");

    companion object {
        fun fromRaw(raw: String?): ActivityEventType =
            entries.firstOrNull { it.name == raw } ?: TASK_ASSIGNED
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class TaskGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = GroupType.DUO.name,
    val maxMembers: Long = 2L,
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val inviteCode: String = "",
    val inviteRevoked: Boolean = false,
    val lastUsedInviteCode: String? = null,
    val accentIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun groupType(): GroupType = GroupType.fromRaw(type)
    fun maxMembersInt(): Int = maxMembers.toInt().coerceAtLeast(2)
    fun isFull(): Boolean = memberUids.size >= maxMembersInt()
    fun inviteLink(): String = "https://relaydo.app/join/$inviteCode"
    fun memberDisplayName(uid: String): String =
        memberNames[uid]?.takeIf { it.isNotBlank() } ?: "Teammate"
}

@Keep
@Immutable
@IgnoreExtraProperties
data class GroupInvite(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupType: String = GroupType.DUO.name,
    val maxMembers: Long = 2L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): GroupType = GroupType.fromRaw(groupType)
}

@Keep
@Immutable
@IgnoreExtraProperties
data class SharedTask(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val assignerId: String = "",
    val assignerName: String = "",
    val assigneeId: String = "",
    val assigneeName: String = "",
    val title: String = "",
    val description: String = "",
    val importance: String = TaskImportance.MEDIUM.name,
    val category: String = TaskCategory.PRODUCTIVITY.name,
    val cadence: String = TaskCadence.ONCE.name,
    val dueAt: Timestamp? = null,
    val allowRefusal: Boolean = true,
    val notifyImmediately: Boolean = true,
    val persistentOverdueEnabled: Boolean = false,
    val overdueIntervalMinutes: Long = 15L,
    val overdueNudgeMessage: String = "",
    val status: String = TaskStatus.PENDING.name,
    val refusalReason: String? = null,
    val proposedDueAt: Timestamp? = null,
    val proposedReason: String? = null,
    val completedAt: Timestamp? = null,
    val lastNudgeAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun importanceEnum(): TaskImportance = TaskImportance.fromRaw(importance)
    fun categoryEnum(): TaskCategory = TaskCategory.fromRaw(category)
    fun cadenceEnum(): TaskCadence = TaskCadence.fromRaw(cadence)
    fun statusEnum(): TaskStatus = TaskStatus.fromRaw(status)
    fun intervalMinutesInt(): Int = overdueIntervalMinutes.toInt().coerceIn(1, 1440)
    fun dueMillis(): Long = dueAt?.toDate()?.time ?: 0L
    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val st = statusEnum()
        val due = dueMillis()
        return (st == TaskStatus.PENDING || st == TaskStatus.RESCHEDULE_PROPOSED) && due > 0L && nowMillis > due
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class ActivityEvent(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val taskId: String = "",
    val taskTitle: String = "",
    val importance: String = TaskImportance.MEDIUM.name,
    val notifyImmediately: Boolean = true,
    val eventType: String = ActivityEventType.TASK_ASSIGNED.name,
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): ActivityEventType = ActivityEventType.fromRaw(eventType)
    fun importanceEnum(): TaskImportance = TaskImportance.fromRaw(importance)
}

@Immutable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    @Immutable data class Success<T>(val data: T) : UiState<T>
    @Immutable data class Error(val message: String) : UiState<Nothing>
}

object RelayFormatters {
    private val dateTimeFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    private val timeOnlyFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateOnlyFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "No due date"
        return dateTimeFmt.format(date)
    }

    fun formatDateTimeMillis(millis: Long): String = dateTimeFmt.format(Date(millis))
    fun formatDateOnlyMillis(millis: Long): String = dateOnlyFmt.format(Date(millis))
    fun formatTimeOnlyMillis(millis: Long): String = timeOnlyFmt.format(Date(millis))

    fun formatDueRelative(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (dueMillis <= 0L) return "No due time"
        val diff = dueMillis - nowMillis
        val absMinutes = abs(diff) / 60_000L
        val duration = when {
            absMinutes < 1L -> "<1m"
            absMinutes < 60L -> "${absMinutes}m"
            absMinutes < 1440L -> {
                val h = absMinutes / 60L
                val m = absMinutes % 60L
                if (m == 0L) "${h}h" else "${h}h ${m}m"
            }
            else -> {
                val d = absMinutes / 1440L
                val h = (absMinutes % 1440L) / 60L
                if (h == 0L) "${d}d" else "${d}d ${h}h"
            }
        }
        return if (diff >= 0L) "Due in $duration" else "Overdue by $duration"
    }

    fun formatCompletionTiming(completedAt: Timestamp?, dueAt: Timestamp?): String {
        val doneDate = completedAt?.toDate() ?: return "Completed just now"
        val doneStr = dateTimeFmt.format(doneDate)
        val dueDate = dueAt?.toDate() ?: return "Completed $doneStr"
        val diffMin = (dueDate.time - doneDate.time) / 60_000L
        val delta = when {
            diffMin > 60L -> "${diffMin / 60L}h ${diffMin % 60L}m early"
            diffMin >= 1L -> "${diffMin}m early"
            diffMin == 0L -> "right on time"
            diffMin > -60L -> "${abs(diffMin)}m late"
            else -> "${abs(diffMin) / 60L}h ${abs(diffMin) % 60L}m late"
        }
        return "Completed $doneStr ($delta)"
    }

    fun extractInviteCode(rawInput: String): String {
        val trimmed = rawInput.trim()
        val fromWebLink = Regex("""https?://(?:www\.)?relaydo\.app/join/([A-Za-z0-9]{6,12})""", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)
        if (!fromWebLink.isNullOrBlank()) return fromWebLink.uppercase(Locale.US)

        val fromDeepLink = Regex("""relaydo://join/([A-Za-z0-9]{6,12})""", RegexOption.IGNORE_CASE)
            .find(trimmed)?.groupValues?.getOrNull(1)
        if (!fromDeepLink.isNullOrBlank()) return fromDeepLink.uppercase(Locale.US)

        val fromPath = trimmed.substringAfterLast("/", trimmed)
            .substringBefore("?")
            .substringBefore("#")
            .replace(Regex("[^A-Za-z0-9]"), "")
        return fromPath.uppercase(Locale.US)
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.getDefault())
        }
    }
}
