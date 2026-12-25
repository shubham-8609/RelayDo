package com.example.domain.repository

import com.example.domain.model.ActivityEvent
import com.example.domain.model.GroupInvite
import com.example.domain.model.GroupType
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

/**
 * Domain repository contract for RelayDo teams, invites, shared tasks, per-task timelines,
 * personal user analytics, and activity events.
 */
interface TaskBoardRepository {

    // --- Real-Time Reactive Streams ---

    fun observeCurrentUserProfile(): Flow<UserProfile?>
    fun observeGroups(): Flow<List<TaskGroup>>
    fun observeAssignedToMe(): Flow<List<SharedTask>>
    fun observeAssignedByMe(): Flow<List<SharedTask>>
    fun observeTaskTimeline(taskId: String): Flow<List<TaskTimelineEvent>>
    fun observeActivity(): Flow<List<ActivityEvent>>

    // --- User Profile & Push Token ---

    suspend fun syncCurrentUserProfile(): Result<Unit>
    suspend fun updateFcmToken(token: String): Result<Unit> = Result.success(Unit)
    suspend fun updateNotificationPrefs(
        quietHoursEnabled: Boolean,
        quietHoursStartHour: Int,
        quietHoursEndHour: Int,
        utcOffsetMinutes: Int
    ): Result<Unit> = Result.success(Unit)
    suspend fun deleteCurrentUserAccount(): Result<Unit> = Result.success(Unit)

    // --- Teams & Invites ---

    suspend fun createGroup(
        name: String,
        type: GroupType
    ): Result<TaskGroup>

    suspend fun updateGroupDetails(
        group: TaskGroup,
        newName: String,
        newAccentIndex: Int
    ): Result<Unit> = Result.success(Unit)

    suspend fun revokeInviteLink(group: TaskGroup): Result<Unit>
    suspend fun regenerateInviteLink(group: TaskGroup): Result<String>
    suspend fun lookupInvite(rawCodeOrLink: String): Result<GroupInvite>
    suspend fun joinGroupByInvite(invite: GroupInvite): Result<Unit>
    suspend fun leaveGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean = false): Result<Unit>
    suspend fun removeMemberFromGroup(group: TaskGroup, memberUid: String): Result<Unit> = Result.success(Unit)
    suspend fun deleteGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean = false): Result<Unit>

    // --- Shared Tasks ---

    suspend fun createTask(
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        notifyImmediately: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String
    ): Result<String>

    suspend fun editTask(
        task: SharedTask,
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        notifyImmediately: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String
    ): Result<Unit> = Result.success(Unit)

    suspend fun markTaskOpened(task: SharedTask): Result<Unit>
    suspend fun completeTask(task: SharedTask): Result<Unit>
    suspend fun refuseTask(task: SharedTask, reason: String): Result<Unit>
    suspend fun proposeNewDueTime(
        task: SharedTask,
        proposedDueAtMillis: Long,
        reason: String
    ): Result<Unit>

    suspend fun respondToReschedule(task: SharedTask, approve: Boolean): Result<Unit>
    suspend fun sendManualNudge(task: SharedTask): Result<Unit>
    suspend fun reassignTask(
        task: SharedTask,
        group: TaskGroup,
        newAssigneeId: String,
        newDueAtMillis: Long
    ): Result<Unit>

    suspend fun deleteTask(task: SharedTask): Result<Unit>

    // --- Activity & Notifications ---

    suspend fun markActivityRead(eventId: String): Result<Unit>
    suspend fun markAllActivityRead(events: List<ActivityEvent>): Result<Unit>
    suspend fun deleteActivityEvent(eventId: String): Result<Unit>
    suspend fun clearAllActivity(events: List<ActivityEvent>): Result<Unit>

    // --- One-Shot Background Snapshots ---

    suspend fun fetchUnreadActivitySnapshot(): Result<List<ActivityEvent>>
    suspend fun fetchAssignedTasksSnapshot(): Result<List<SharedTask>>
}
