package com.example.domain.policy

import com.example.data.model.SharedTask
import com.example.data.model.TaskGroup
import com.example.data.model.TaskStatus

/**
 * Filter options shared across Inbox and Sent task lists.
 */
enum class TaskFilter(val label: String) {
    ACTIVE("Active"),
    OVERDUE("Overdue"),
    COMPLETED("Done"),
    ALL("All")
}

/**
 * Pure, stateless domain rules governing task access, soft-delete archival locks,
 * left-team restrictions, team assignment eligibility, and list filtering.
 *
 * Centralizing these rules here guarantees that UI screens, task cards,
 * detail sheets, ViewModels, and reminder schedulers all enforce identical
 * business invariants without duplicating conditional logic.
 */
object TaskAccessPolicy {

    /**
     * Returns true when a task belongs to a team the current user has left
     * or that has been deleted.
     *
     * Guards against false positives while [groupsLoaded] is still false
     * (initial Firestore snapshot loading).
     */
    fun isTaskFromLeftTeam(
        task: SharedTask,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean
    ): Boolean {
        if (!groupsLoaded) return false
        if (task.groupId.isBlank()) return false
        return task.groupId !in activeGroupIds
    }

    /**
     * Returns true when the user can mark [task] as completed.
     * Disabled when the task is soft-deleted or the user has left its team.
     */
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

    /**
     * Returns true when the assignee can refuse or propose a new due time.
     * Disabled when the task is soft-deleted, refusal is locked, or user left the team.
     */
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

    /**
     * Returns true when the assigner can nudge, approve/decline reschedules,
     * reassign, or queue the next recurring cycle on [task].
     */
    fun canManageSentTask(
        task: SharedTask,
        currentUserId: String,
        isLeftTeam: Boolean
    ): Boolean {
        if (task.deleted || isLeftTeam) return false
        return task.assignerId == currentUserId
    }

    /**
     * Returns true when the current user is allowed to soft-delete [task].
     *
     * Matches Firestore Security Rules:
     * - Soft-deleted tasks are terminally locked and cannot be deleted again.
     * - Assigner can always soft-delete their own non-deleted tasks.
     * - Assignee can soft-delete COMPLETED or REFUSED tasks, OR any task belonging
     *   to a team they have left (or that was deleted).
     */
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

    /**
     * Returns true when a team is eligible for new task assignment:
     * - The invite link is not revoked, AND
     * - At least one other teammate besides [currentUserId] is in the team.
     */
    fun canAssignInGroup(group: TaskGroup, currentUserId: String): Boolean {
        return !group.inviteRevoked && group.memberUids.any { it != currentUserId }
    }

    /**
     * Filters active (non-deleted) tasks for the Inbox screen by [statusFilter] and optional [categoryName].
     */
    fun filterInboxTasks(
        tasks: List<SharedTask>,
        statusFilter: TaskFilter,
        categoryName: String?,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        nowMillis: Long
    ): List<SharedTask> {
        return tasks.filter { task ->
            if (task.deleted) return@filter false
            val leftTeam = isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)
            val statusMatches = when (statusFilter) {
                TaskFilter.ACTIVE -> task.statusEnum() == TaskStatus.PENDING ||
                    task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                TaskFilter.OVERDUE -> !leftTeam && task.isOverdue(nowMillis)
                TaskFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                TaskFilter.ALL -> true
            }
            val catMatches = categoryName == null || task.category == categoryName
            statusMatches && catMatches
        }
    }

    /**
     * Filters active (non-deleted) tasks for the Sent screen by [statusFilter].
     */
    fun filterSentTasks(
        tasks: List<SharedTask>,
        statusFilter: TaskFilter,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        nowMillis: Long
    ): List<SharedTask> {
        return tasks.filter { task ->
            if (task.deleted) return@filter false
            val leftTeam = isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)
            when (statusFilter) {
                TaskFilter.ACTIVE -> task.statusEnum() == TaskStatus.PENDING ||
                    task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                TaskFilter.OVERDUE -> !leftTeam && task.isOverdue(nowMillis)
                TaskFilter.COMPLETED -> task.statusEnum() == TaskStatus.COMPLETED
                TaskFilter.ALL -> true
            }
        }
    }
}
