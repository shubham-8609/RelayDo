package com.example.domain.model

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

enum class TaskTimelineEventType(val label: String) {
    CREATED("Assigned"),
    OPENED("Opened"),
    NUDGED("Nudged"),
    RESCHEDULE_PROPOSED("New Time Suggested"),
    RESCHEDULE_APPROVED("Reschedule Approved"),
    RESCHEDULE_DECLINED("Original Time Kept"),
    REASSIGNED("Reassigned"),
    EDITED("Edited"),
    COMPLETED("Completed"),
    REFUSED("Refused"),
    SOFT_DELETED("Deleted");

    companion object {
        fun fromRaw(raw: String?): TaskTimelineEventType =
            entries.firstOrNull { it.name == raw } ?: CREATED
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
    TASK_DELETED("Task Deleted"),
    TASK_REASSIGNED("Task Reassigned"),
    TASK_EDITED("Task Updated"),
    GROUP_JOINED("Teammate Joined"),
    MEMBER_LEFT("Teammate Left");

    fun isGroupScoped(): Boolean = this == GROUP_JOINED || this == MEMBER_LEFT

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
    val fcmToken: String? = null,
    val lastActiveAt: Timestamp? = null,
    val totalTasksSent: Long = 0L,
    val totalTasksCompleted: Long = 0L,
    val onTimeCompletedCount: Long = 0L,
    val totalTasksRefused: Long = 0L,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val lastCompletedAt: Timestamp? = null,
    val totalResponseTimeMinutes: Long = 0L,
    val responseCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun onTimeRatePercent(): Int? {
        if (totalTasksCompleted <= 0L) return null
        return ((onTimeCompletedCount.toDouble() / totalTasksCompleted.toDouble()) * 100.0)
            .toInt()
            .coerceIn(0, 100)
    }

    fun averageResponseMinutes(): Long? {
        if (responseCount <= 0L) return null
        return (totalResponseTimeMinutes / responseCount).coerceAtLeast(0L)
    }
}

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
    val memberJoinedAt: Map<String, Timestamp> = emptyMap(),
    val inviteCode: String = "",
    val inviteRevoked: Boolean = false,
    val lastUsedInviteCode: String? = null,
    val accentIndex: Long = 0L,
    val totalTasksAssigned: Long = 0L,
    val totalTasksCompleted: Long = 0L,
    val totalTasksRefused: Long = 0L,
    val totalTasksDeleted: Long = 0L,
    val lastActivityAt: Timestamp? = null,
    val lastActivitySummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun groupType(): GroupType = GroupType.fromRaw(type)
    fun maxMembersInt(): Int = maxMembers.toInt().coerceAtLeast(2)
    fun isFull(): Boolean = memberUids.size >= maxMembersInt()
    fun inviteLink(): String =
        if (inviteRevoked || inviteCode.isBlank()) "" else inviteCode
    fun memberDisplayName(uid: String): String =
        memberNames[uid]?.takeIf { it.isNotBlank() } ?: "Teammate"
    fun memberJoinedTimestamp(uid: String): Timestamp? = memberJoinedAt[uid]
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
    val originalDueAt: Timestamp? = null,
    val dueAt: Timestamp? = null,
    val allowRefusal: Boolean = true,
    val notifyImmediately: Boolean = true,
    val persistentOverdueEnabled: Boolean = false,
    val overdueIntervalMinutes: Long = 15L,
    val overdueNudgeMessage: String = "",
    val status: String = TaskStatus.PENDING.name,
    val firstOpenedAt: Timestamp? = null,
    val refusedAt: Timestamp? = null,
    val refusalReason: String? = null,
    val proposedDueAt: Timestamp? = null,
    val proposedReason: String? = null,
    val lastRescheduleProposedAt: Timestamp? = null,
    val lastRescheduleResolvedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val completionDeltaMinutes: Long? = null,
    val responseTimeMinutes: Long? = null,
    val lastNudgeAt: Timestamp? = null,
    val reassignedAt: Timestamp? = null,
    val nudgeCount: Long = 0L,
    val rescheduleCount: Long = 0L,
    val reassignmentCount: Long = 0L,
    val deleted: Boolean = false,
    val deletedAt: Timestamp? = null,
    val deletedByUid: String? = null,
    val deletedByName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun importanceEnum(): TaskImportance = TaskImportance.fromRaw(importance)
    fun categoryEnum(): TaskCategory = TaskCategory.fromRaw(category)
    fun cadenceEnum(): TaskCadence = TaskCadence.fromRaw(cadence)
    fun statusEnum(): TaskStatus = TaskStatus.fromRaw(status)
    fun intervalMinutesInt(): Int = overdueIntervalMinutes.toInt().coerceIn(1, 1440)
    fun dueMillis(): Long = dueAt?.toDate()?.time ?: 0L
    fun effectiveOriginalDueAt(): Timestamp? = originalDueAt ?: dueAt

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (deleted) return false
        val st = statusEnum()
        val due = dueMillis()
        return (st == TaskStatus.PENDING || st == TaskStatus.RESCHEDULE_PROPOSED) && due > 0L && nowMillis > due
    }

    fun singleTimeBadge(nowMillis: Long = System.currentTimeMillis()): String {
        return when {
            deleted -> "Deleted"
            statusEnum() == TaskStatus.COMPLETED -> "Completed"
            statusEnum() == TaskStatus.REFUSED -> "Refused"
            else -> RelayFormatters.formatDueRelative(dueMillis(), nowMillis)
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class TaskTimelineEvent(
    @DocumentId val id: String = "",
    val taskId: String = "",
    val groupId: String = "",
    val eventType: String = TaskTimelineEventType.CREATED.name,
    val actorUid: String = "",
    val actorName: String = "",
    val summary: String = "",
    val note: String? = null,
    val previousDueAt: Timestamp? = null,
    val newDueAt: Timestamp? = null,
    val targetUid: String? = null,
    val targetName: String? = null,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): TaskTimelineEventType = TaskTimelineEventType.fromRaw(eventType)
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
    val readAt: Timestamp? = null,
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

/**
 * Thread-safe formatters safe across UI, ViewModel coroutines, and background workers.
 */
object RelayFormatters {
    private val dateTimeFmt = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    }
    private val timeOnlyFmt = ThreadLocal.withInitial {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    }
    private val dateOnlyFmt = ThreadLocal.withInitial {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    }
    private val shortDateFmt = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d", Locale.getDefault())
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "No date"
        return dateTimeFmt.get()?.format(date).orEmpty()
    }

    fun formatShortDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return shortDateFmt.get()?.format(date).orEmpty()
    }

    fun formatDateTimeMillis(millis: Long): String =
        dateTimeFmt.get()?.format(Date(millis)).orEmpty()

    fun formatDateOnlyMillis(millis: Long): String =
        dateOnlyFmt.get()?.format(Date(millis)).orEmpty()

    fun formatTimeOnlyMillis(millis: Long): String =
        timeOnlyFmt.get()?.format(Date(millis)).orEmpty()

    fun formatDurationMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        return when {
            safe < 1L -> "<1m"
            safe < 60L -> "${safe}m"
            safe < 1440L -> {
                val h = safe / 60L
                val m = safe % 60L
                if (m == 0L) "${h}h" else "${h}h ${m}m"
            }
            else -> {
                val d = safe / 1440L
                val h = (safe % 1440L) / 60L
                if (h == 0L) "${d}d" else "${d}d ${h}h"
            }
        }
    }

    fun formatDeltaMinutes(deltaMinutes: Long): String {
        return when {
            deltaMinutes > 0L -> "${formatDurationMinutes(deltaMinutes)} early"
            deltaMinutes == 0L -> "On time"
            else -> "${formatDurationMinutes(abs(deltaMinutes))} late"
        }
    }

    fun formatRelativePast(timestamp: Timestamp?, nowMillis: Long = System.currentTimeMillis()): String {
        val time = timestamp?.toDate()?.time ?: return ""
        val diffMin = ((nowMillis - time) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "Just now"
            diffMin < 60L -> "${diffMin}m ago"
            diffMin < 1440L -> "${diffMin / 60L}h ago"
            diffMin < 10_080L -> "${diffMin / 1440L}d ago"
            else -> shortDateFmt.get()?.format(Date(time)).orEmpty()
        }
    }

    fun formatDueRelative(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (dueMillis <= 0L) return "No due time"
        val diff = dueMillis - nowMillis
        val absMinutes = abs(diff) / 60_000L
        val duration = formatDurationMinutes(absMinutes)
        return if (diff >= 0L) "Due in $duration" else "Overdue by $duration"
    }

    fun formatDurationVerboseMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        return when {
            safe < 1L -> "<1min"
            safe < 60L -> "${safe}min"
            safe < 1440L -> {
                val h = safe / 60L
                val m = safe % 60L
                if (m == 0L) "${h}h" else "${h}h ${m}min"
            }
            else -> {
                val d = safe / 1440L
                val h = (safe % 1440L) / 60L
                if (h == 0L) "${d}d" else "${d}d ${h}h"
            }
        }
    }

    fun formatCompletionTiming(completedAt: Timestamp?, dueAt: Timestamp?): String {
        val doneDate = completedAt?.toDate() ?: return "Completed just now"
        val doneStr = dateTimeFmt.get()?.format(doneDate).orEmpty()
        val dueDate = dueAt?.toDate() ?: return "Completed $doneStr"
        val diffMin = (dueDate.time - doneDate.time) / 60_000L
        val delta = formatDeltaMinutes(diffMin).lowercase(Locale.getDefault())
        return "Completed $doneStr ($delta)"
    }

    fun formatCompactCompletionTiming(completedAt: Timestamp?, dueAt: Timestamp?): String {
        val doneDate = completedAt?.toDate() ?: return "completed just now"
        val dueDate = dueAt?.toDate() ?: return "completed"
        val diffMin = (dueDate.time - doneDate.time) / 60_000L
        return when {
            diffMin > 0L -> "completed ${formatDurationVerboseMinutes(diffMin)} early"
            diffMin == 0L -> "completed on time"
            else -> "completed ${formatDurationVerboseMinutes(abs(diffMin))} late"
        }
    }

    fun compactPersonName(fullName: String): String {
        val trimmed = fullName.trim()
        if (trimmed.isEmpty()) return "Teammate"
        if (trimmed.equals("You", ignoreCase = true)) return "You"
        val parts = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.size == 1) {
            return if (parts[0].length > 16) "${parts[0].take(14)}…" else parts[0]
        }
        val first = if (parts[0].length > 13) "${parts[0].take(11)}…" else parts[0]
        val lastInitial = parts.last().first().uppercaseChar()
        return "$first $lastInitial."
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
