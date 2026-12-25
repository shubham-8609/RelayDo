package com.example.domain.policy

import androidx.compose.runtime.Immutable
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.TaskTimelineEventType

enum class TaskFilter(val label: String) {
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    COMPLETED("Done"),
    REFUSED("Refused"),
    ALL("All")
}

enum class TaskSortOption(val label: String) {
    DUE_SOONEST("Due soonest"),
    PRIORITY("Priority"),
    NEWEST("Newest"),
    PERSON("Person")
}

@Immutable
data class TaskFilterCriteria(
    val status: TaskFilter = TaskFilter.ACTIVE,
    val category: TaskCategory? = null,
    val importance: TaskImportance? = null,
    val searchQuery: String = "",
    val sortOption: TaskSortOption = TaskSortOption.DUE_SOONEST
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            if (status != TaskFilter.ACTIVE) status else null,
            category,
            importance,
            if (sortOption != TaskSortOption.DUE_SOONEST) sortOption else null
        ).size
}

/**
 * Pure, stateless domain rules governing task access, soft-delete archival locks,
 * left-team restrictions, team assignment eligibility, reminder eligibility, and unified filtering.
 */
object TaskAccessPolicy {

    const val NUDGE_COOLDOWN_MS = 60_000L
    const val MAX_RESCHEDULE_REQUESTS = 2L

    fun remainingNudgeCooldownMs(task: SharedTask, nowMillis: Long): Long {
        val lastMillis = task.lastNudgeAt?.toDate()?.time ?: return 0L
        val elapsed = nowMillis - lastMillis
        // Guard against minor clock skew where device time lags slightly behind serverTimestamp
        if (elapsed < 0L) return NUDGE_COOLDOWN_MS
        if (elapsed >= NUDGE_COOLDOWN_MS) return 0L
        return (NUDGE_COOLDOWN_MS - elapsed).coerceAtLeast(0L)
    }

    fun canNudgeNow(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean,
        nowMillis: Long
    ): Boolean = canNudgeSentTask(task, currentUserId, isLeftTeam) &&
        remainingNudgeCooldownMs(task, nowMillis) == 0L

    fun hasReachedExtensionLimit(
        task: SharedTask,
        declinedCount: Int,
        lastResolvedWasDeclined: Boolean
    ): Boolean {
        if (task.rescheduleCount >= MAX_RESCHEDULE_REQUESTS) return true
        return declinedCount >= MAX_RESCHEDULE_REQUESTS.toInt() && lastResolvedWasDeclined
    }

    fun hasReachedExtensionLimit(
        task: SharedTask,
        timelineEvents: List<TaskTimelineEvent>
    ): Boolean {
        val declinedCount = timelineEvents.count { it.typeEnum() == TaskTimelineEventType.RESCHEDULE_DECLINED }
        val resolvedEvents = timelineEvents.filter {
            it.typeEnum() == TaskTimelineEventType.RESCHEDULE_APPROVED ||
                it.typeEnum() == TaskTimelineEventType.RESCHEDULE_DECLINED
        }
        val lastResolved = resolvedEvents.maxWithOrNull(
            compareBy<TaskTimelineEvent> { it.createdAt?.toDate()?.time ?: 0L }
                .thenBy { resolvedEvents.indexOf(it) }
        )
        return hasReachedExtensionLimit(
            task = task,
            declinedCount = declinedCount,
            lastResolvedWasDeclined = lastResolved?.typeEnum() == TaskTimelineEventType.RESCHEDULE_DECLINED
        )
    }

    fun isTaskFromLeftTeam(
        task: SharedTask,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean
    ): Boolean {
        if (!groupsLoaded) return false
        if (task.groupId.isBlank()) return false
        return task.groupId !in activeGroupIds
    }

    fun canCompleteTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted || isLeftTeam) return false
        if (task.assigneeId != currentUserId) return false
        val status = task.statusEnum()
        return status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED
    }

    fun canRespondToTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted || isLeftTeam) return false
        if (!task.allowRefusal) return false
        if (task.assigneeId != currentUserId) return false
        val status = task.statusEnum()
        return status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED
    }

    fun canManageSentTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted || isLeftTeam) return false
        return task.assignerId == currentUserId
    }

    fun canEditSentTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted || isLeftTeam) return false
        if (task.assignerId != currentUserId) return false
        val status = task.statusEnum()
        return status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED
    }

    fun canNudgeSentTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (!canManageSentTask(task, currentUserId, isLeftTeam)) return false
        val status = task.statusEnum()
        return status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED
    }

    fun canDeleteTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted) return false
        if (task.assignerId == currentUserId) return true
        if (task.assigneeId == currentUserId) {
            if (isLeftTeam) return true
            val status = task.statusEnum()
            return status == TaskStatus.COMPLETED || status == TaskStatus.REFUSED
        }
        return false
    }

    fun isEligibleForReminder(
        task: SharedTask,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean
    ): Boolean {
        if (task.deleted) return false
        if (isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)) return false
        val st = task.statusEnum()
        return st == TaskStatus.PENDING || st == TaskStatus.RESCHEDULE_PROPOSED
    }

    fun canAssignInGroup(group: TaskGroup, currentUserId: String): Boolean {
        return !group.inviteRevoked && group.memberUids.any { it != currentUserId }
    }

    fun assignableMembers(group: TaskGroup, currentUserId: String): List<String> {
        return group.memberUids.filter { it != currentUserId }
    }

    fun filterTasks(
        tasks: List<SharedTask>,
        criteria: TaskFilterCriteria,
        activeGroupIds: Set<String> = emptySet(),
        groupsLoaded: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SharedTask> {
        val q = criteria.searchQuery.trim()
        return tasks.filter { task ->
            if (task.deleted) return@filter false
            val leftTeam = isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)
            val status = task.statusEnum()
            val statusMatches = when (criteria.status) {
                TaskFilter.ACTIVE -> !leftTeam && (status == TaskStatus.PENDING || status == TaskStatus.RESCHEDULE_PROPOSED)
                TaskFilter.OVERDUE -> !leftTeam && task.isOverdue(nowMillis)
                TaskFilter.COMPLETED -> status == TaskStatus.COMPLETED
                TaskFilter.REFUSED -> status == TaskStatus.REFUSED
                TaskFilter.ALL -> true
            }
            val catMatches = criteria.category == null || task.categoryEnum() == criteria.category
            val impMatches = criteria.importance == null || task.importanceEnum() == criteria.importance
            val searchMatches = q.isEmpty() ||
                task.title.contains(q, ignoreCase = true) ||
                task.description.contains(q, ignoreCase = true) ||
                task.groupName.contains(q, ignoreCase = true) ||
                task.assignerName.contains(q, ignoreCase = true) ||
                task.assigneeName.contains(q, ignoreCase = true)
            statusMatches && catMatches && impMatches && searchMatches
        }.let { filtered ->
            sortTasks(filtered, criteria.sortOption)
        }
    }

    fun sortTasks(
        tasks: List<SharedTask>,
        sortOption: TaskSortOption,
        preferAssigneeName: Boolean = false
    ): List<SharedTask> = when (sortOption) {
        TaskSortOption.DUE_SOONEST -> tasks.sortedBy { it.dueMillis().takeIf { d -> d > 0L } ?: Long.MAX_VALUE }
        TaskSortOption.PRIORITY -> tasks.sortedWith(
            compareBy<SharedTask> { it.importanceEnum().ordinal }
                .thenBy { it.dueMillis().takeIf { d -> d > 0L } ?: Long.MAX_VALUE }
        )
        TaskSortOption.NEWEST -> tasks.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        TaskSortOption.PERSON -> tasks.sortedWith(
            compareBy<SharedTask> {
                (if (preferAssigneeName) it.assigneeName else it.assignerName).lowercase()
            }.thenBy { it.dueMillis().takeIf { d -> d > 0L } ?: Long.MAX_VALUE }
        )
    }
}
