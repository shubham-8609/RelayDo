package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityEvent
import com.example.data.model.GroupInvite
import com.example.data.model.GroupType
import com.example.data.model.SharedTask
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.data.model.TaskStatus
import com.example.data.model.TaskTimelineEvent
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.domain.policy.TaskAccessPolicy
import com.example.domain.repository.TaskBoardRepository
import com.example.notifications.BackgroundSyncScheduler
import com.example.notifications.OverdueReminderScheduler
import com.example.notifications.RelayDoLiveSyncService
import com.example.notifications.RelayDoNotificationManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class RelayWorkspaceSummary(
    val isLoading: Boolean = true,
    val activeInboxCount: Int = 0,
    val overdueInboxCount: Int = 0,
    val activeSentCount: Int = 0,
    val teamsCount: Int = 0,
    val unreadAlertsCount: Int = 0,
    val completedTotalCount: Int = 0,
    val allTasksMap: Map<String, SharedTask> = emptyMap(),
    val allTasksList: List<SharedTask> = emptyList(),
    val statusSubtitle: String = "Syncing your workspace…"
)

class RelayDoViewModel(
    private val appContext: Context,
    private val repository: TaskBoardRepository,
    val currentUserId: String
) : ViewModel() {

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _busyAction = MutableStateFlow(false)
    val busyAction: StateFlow<Boolean> = _busyAction.asStateFlow()

    private val _invitePreview = MutableStateFlow<GroupInvite?>(null)
    val invitePreview: StateFlow<GroupInvite?> = _invitePreview.asStateFlow()

    private val _inviteLookupError = MutableStateFlow<String?>(null)
    val inviteLookupError: StateFlow<String?> = _inviteLookupError.asStateFlow()

    private val _selectedTaskId = MutableStateFlow<String?>(null)

    val currentUserProfile: StateFlow<UserProfile?> =
        repository.observeCurrentUserProfile()
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedTaskTimeline: StateFlow<UiState<List<TaskTimelineEvent>>> =
        _selectedTaskId
            .flatMapLatest { taskId ->
                if (taskId.isNullOrBlank()) {
                    flowOf<UiState<List<TaskTimelineEvent>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeTaskTimeline(taskId)
                        .map<List<TaskTimelineEvent>, UiState<List<TaskTimelineEvent>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load timeline"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    val groupsState: StateFlow<UiState<List<TaskGroup>>> =
        repository.observeGroups().toUiStateFlow("Failed to load groups", eager = true)

    val inboxTasksState: StateFlow<UiState<List<SharedTask>>> =
        repository.observeAssignedToMe().toUiStateFlow("Failed to load assigned tasks", eager = true)

    val sentTasksState: StateFlow<UiState<List<SharedTask>>> =
        repository.observeAssignedByMe().toUiStateFlow("Failed to load sent tasks", eager = true)

    val activityState: StateFlow<UiState<List<ActivityEvent>>> =
        repository.observeActivity().toUiStateFlow("Failed to load activity", eager = true)

    val workspaceSummary: StateFlow<RelayWorkspaceSummary> = combine(
        groupsState,
        inboxTasksState,
        sentTasksState,
        activityState,
        nowMillis
    ) { groupsUi, inboxUi, sentUi, activityUi, now ->
        val loading = inboxUi is UiState.Loading && sentUi is UiState.Loading
        val groupsLoaded = groupsUi is UiState.Success
        val groups = (groupsUi as? UiState.Success)?.data.orEmpty()
        val activeGroupIds = groups.map { it.id }.toSet()
        val inbox = (inboxUi as? UiState.Success)?.data.orEmpty()
        val sent = (sentUi as? UiState.Success)?.data.orEmpty()
        val activity = (activityUi as? UiState.Success)?.data.orEmpty()

        val allMap = LinkedHashMap<String, SharedTask>(inbox.size + sent.size)
        inbox.forEach { allMap[it.id] = it }
        sent.forEach { allMap[it.id] = it }
        val allList = allMap.values.toList()

        val activeInbox = inbox.count { task ->
            !task.deleted &&
                !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
        }
        val overdueInbox = inbox.count { task ->
            !task.deleted &&
                !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                task.isOverdue(now)
        }
        val activeSent = sent.count { task ->
            !task.deleted &&
                !TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded) &&
                (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
        }
        val completedTotal = allList.count { it.statusEnum() == TaskStatus.COMPLETED }
        val unreadAlerts = activity.count { !it.read }

        val subtitle = when {
            loading -> "Syncing your workspace…"
            overdueInbox > 0 -> "$activeInbox active • $overdueInbox overdue"
            activeInbox > 0 && activeSent > 0 -> "$activeInbox active • $activeSent assigned"
            activeInbox > 0 -> "$activeInbox active task${if (activeInbox == 1) "" else "s"}"
            activeSent > 0 -> "All caught up • $activeSent assigned"
            groups.isNotEmpty() -> "All caught up • ${groups.size} team${if (groups.size == 1) "" else "s"}"
            else -> "Ready to relay tasks"
        }

        RelayWorkspaceSummary(
            isLoading = loading,
            activeInboxCount = activeInbox,
            overdueInboxCount = overdueInbox,
            activeSentCount = activeSent,
            teamsCount = groups.size,
            unreadAlertsCount = unreadAlerts,
            completedTotalCount = completedTotal,
            allTasksMap = allMap,
            allTasksList = allList,
            statusSubtitle = subtitle
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RelayWorkspaceSummary()
    )

    init {
        RelayDoNotificationManager.ensureChannels(appContext)
        RelayDoLiveSyncService.start(appContext)
        BackgroundSyncScheduler.scheduleNext(appContext, delayMs = 30_000L)
        viewModelScope.launch {
            repository.syncCurrentUserProfile()
        }

        // Foreground live countdown & overdue persistent reminder ticker
        viewModelScope.launch {
            while (isActive) {
                _nowMillis.value = System.currentTimeMillis()
                OverdueReminderScheduler.checkAndFireDueNow(appContext)
                delay(15_000L)
            }
        }

        // Sync assigned tasks with custom persistent overdue scheduler (excluding left-team tasks)
        viewModelScope.launch {
            combine(inboxTasksState, groupsState) { tasksState, currentGroupsState ->
                tasksState to currentGroupsState
            }.collect { (tasksState, currentGroupsState) ->
                if (tasksState is UiState.Success) {
                    val groupsLoaded = currentGroupsState is UiState.Success
                    val activeGroupIds = (currentGroupsState as? UiState.Success)
                        ?.data
                        ?.map { it.id }
                        ?.toSet()
                        .orEmpty()
                    val activeTeamTasks = tasksState.data.filterNot { task ->
                        task.deleted || TaskAccessPolicy.isTaskFromLeftTeam(task, activeGroupIds, groupsLoaded)
                    }
                    OverdueReminderScheduler.syncAssignedTasks(appContext, activeTeamTasks)
                    OverdueReminderScheduler.checkAndFireDueNow(appContext)
                }
            }
        }

        // Deliver immediate Android notifications on newly arriving real-time activity events
        viewModelScope.launch {
            activityState.collect { state ->
                if (state is UiState.Success) {
                    dispatchUnseenActivityEvents(state.data)
                }
            }
        }
    }

    private fun dispatchUnseenActivityEvents(events: List<ActivityEvent>) {
        // Only mark already-read events as seen without posting; unread events get marked seen
        // strictly inside dispatchActivityEvent AFTER posting succeeds.
        val readIds = events.filter { it.read && it.id.isNotBlank() }.map { it.id }
        if (readIds.isNotEmpty()) {
            RelayDoNotificationManager.markSeenIds(appContext, readIds)
        }
        events
            .filter { it.id.isNotBlank() && !it.read && !RelayDoNotificationManager.hasSeenId(appContext, it.id) }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            .forEach { event ->
                RelayDoNotificationManager.dispatchActivityEvent(appContext, event)
            }
    }

    fun recheckUnreadNotifications() {
        val currentEvents = (activityState.value as? UiState.Success)?.data.orEmpty()
        if (currentEvents.isNotEmpty()) {
            dispatchUnseenActivityEvents(currentEvents)
        }
        RelayDoLiveSyncService.start(appContext)
    }

    private fun <T> Flow<T>.toUiStateFlow(
        fallbackError: String,
        eager: Boolean = false
    ): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = if (eager) SharingStarted.Eagerly else SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

    fun openTaskDetails(task: SharedTask) {
        _selectedTaskId.value = task.id
        if (!task.deleted &&
            task.assigneeId == currentUserId &&
            task.firstOpenedAt == null &&
            (task.statusEnum() == TaskStatus.PENDING || task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED)
        ) {
            viewModelScope.launch {
                repository.markTaskOpened(task)
            }
        }
    }

    fun closeTaskDetails() {
        _selectedTaskId.value = null
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun clearInvitePreview() {
        _invitePreview.value = null
        _inviteLookupError.value = null
    }

    fun lookupInvite(rawCodeOrLink: String) {
        viewModelScope.launch {
            _busyAction.value = true
            _inviteLookupError.value = null
            val result = repository.lookupInvite(rawCodeOrLink)
            _busyAction.value = false
            result.onSuccess { invite ->
                _invitePreview.value = invite
            }.onFailure { err ->
                _invitePreview.value = null
                _inviteLookupError.value = err.localizedMessage ?: "Invite could not be found."
            }
        }
    }

    fun joinPreviewedGroup(onJoined: () -> Unit = {}) {
        val invite = _invitePreview.value ?: return
        val existingGroups = (groupsState.value as? UiState.Success)?.data.orEmpty()
        if (existingGroups.any { it.id == invite.groupId }) {
            emitMessage("You're already in ${invite.groupName}!")
            clearInvitePreview()
            onJoined()
            return
        }
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.joinGroupByInvite(invite)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Joined ${invite.groupName} (${invite.typeEnum().label})!")
                clearInvitePreview()
                onJoined()
            }.onFailure { err ->
                _inviteLookupError.value = err.localizedMessage ?: "Unable to join group."
            }
        }
    }

    fun createGroup(
        name: String,
        type: GroupType,
        accentIndex: Int,
        onCreated: (TaskGroup) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.createGroup(name, type, accentIndex)
            _busyAction.value = false
            result.onSuccess { group ->
                emitMessage("${group.type} \"${group.name}\" created! Share code ${group.inviteCode}.")
                onCreated(group)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to create group")
            }
        }
    }

    fun leaveGroup(group: TaskGroup) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.leaveGroup(group)
            _busyAction.value = false
            result.onSuccess {
                cancelRemindersForGroup(group.id)
                emitMessage("Left ${group.name} — its tasks are now disabled and deletable")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not leave group")
            }
        }
    }

    fun deleteGroup(group: TaskGroup) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.deleteGroup(group)
            _busyAction.value = false
            result.onSuccess {
                cancelRemindersForGroup(group.id)
                emitMessage("Deleted team \"${group.name}\"")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not delete team")
            }
        }
    }

    private fun cancelRemindersForGroup(groupId: String) {
        val assigned = (inboxTasksState.value as? UiState.Success)?.data.orEmpty()
        assigned.filter { it.groupId == groupId }.forEach { task ->
            OverdueReminderScheduler.cancelReminder(appContext, task.id)
        }
    }

    fun revokeInviteLink(group: TaskGroup) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.revokeInviteLink(group)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Revoked invite link for ${group.name}")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not revoke invite link")
            }
        }
    }

    fun regenerateInviteLink(group: TaskGroup) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.regenerateInviteLink(group)
            _busyAction.value = false
            result.onSuccess { newCode ->
                emitMessage("New invite link created: $newCode")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not generate new invite link")
            }
        }
    }

    fun createTask(
        group: TaskGroup,
        assigneeId: String,
        title: String,
        description: String,
        importance: TaskImportance,
        category: TaskCategory,
        cadence: TaskCadence,
        dueAtMillis: Long,
        allowRefusal: Boolean,
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String,
        notifyImmediately: Boolean = true,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.createTask(
                group = group,
                assigneeId = assigneeId,
                title = title,
                description = description,
                importance = importance,
                category = category,
                cadence = cadence,
                dueAtMillis = dueAtMillis,
                allowRefusal = allowRefusal,
                persistentOverdueEnabled = persistentOverdueEnabled,
                overdueIntervalMinutes = overdueIntervalMinutes,
                overdueNudgeMessage = overdueNudgeMessage,
                notifyImmediately = notifyImmediately
            )
            _busyAction.value = false
            result.onSuccess {
                val assigneeName = group.memberDisplayName(assigneeId)
                val suffix = if (notifyImmediately) "" else " (quietly)"
                emitMessage("Assigned \"$title\" to $assigneeName$suffix")
                onCreated()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not assign task")
            }
        }
    }

    fun completeTask(task: SharedTask) {
        viewModelScope.launch {
            _busyAction.value = true
            OverdueReminderScheduler.cancelReminder(appContext, task.id)
            val result = repository.completeTask(task)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Completed \"${task.title}\" — ${task.assignerName} notified!")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to complete task")
            }
        }
    }

    fun refuseTask(task: SharedTask, reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busyAction.value = true
            OverdueReminderScheduler.cancelReminder(appContext, task.id)
            val result = repository.refuseTask(task, reason)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Refused \"${task.title}\" — ${task.assignerName} notified")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to refuse task")
            }
        }
    }

    fun proposeNewDueTime(
        task: SharedTask,
        proposedDueAtMillis: Long,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.proposeNewDueTime(task, proposedDueAtMillis, reason)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Suggested new due time to ${task.assignerName}")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to propose new time")
            }
        }
    }

    fun respondToReschedule(task: SharedTask, approve: Boolean) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.respondToReschedule(task, approve)
            _busyAction.value = false
            result.onSuccess {
                emitMessage(
                    if (approve) "Approved new due time for \"${task.title}\""
                    else "Kept original due time for \"${task.title}\""
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not update schedule")
            }
        }
    }

    fun sendManualNudge(task: SharedTask) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.sendManualNudge(task)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Sent overdue nudge to ${task.assigneeName}!")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to send nudge")
            }
        }
    }

    fun reassignTask(
        task: SharedTask,
        group: TaskGroup,
        newAssigneeId: String,
        newDueAtMillis: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.reassignTask(task, group, newAssigneeId, newDueAtMillis)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Reassigned \"${task.title}\" to ${group.memberDisplayName(newAssigneeId)}")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to reassign task")
            }
        }
    }

    fun queueNextRecurringCycle(task: SharedTask) {
        val groups = (groupsState.value as? UiState.Success)?.data.orEmpty()
        val group = groups.firstOrNull { it.id == task.groupId } ?: run {
            emitMessage("Group not found for recurring task")
            return
        }
        val offsetMillis = when (task.cadenceEnum()) {
            TaskCadence.DAILY -> 24L * 60L * 60L * 1000L
            TaskCadence.WEEKLY -> 7L * 24L * 60L * 60L * 1000L
            TaskCadence.ONCE -> 24L * 60L * 60L * 1000L
        }
        val baseMillis = maxOf(task.dueMillis(), System.currentTimeMillis())
        createTask(
            group = group,
            assigneeId = task.assigneeId,
            title = task.title,
            description = task.description,
            importance = task.importanceEnum(),
            category = task.categoryEnum(),
            cadence = task.cadenceEnum(),
            dueAtMillis = baseMillis + offsetMillis,
            allowRefusal = task.allowRefusal,
            persistentOverdueEnabled = task.persistentOverdueEnabled,
            overdueIntervalMinutes = task.intervalMinutesInt(),
            overdueNudgeMessage = task.overdueNudgeMessage,
            notifyImmediately = task.notifyImmediately
        )
    }

    fun deleteTask(task: SharedTask, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _busyAction.value = true
            OverdueReminderScheduler.cancelReminder(appContext, task.id)
            val result = repository.deleteTask(task)
            _busyAction.value = false
            result.onSuccess {
                val notifiedSuffix = if (currentUserId == task.assignerId && task.assigneeId != currentUserId) {
                    " — ${task.assigneeName} notified"
                } else {
                    ""
                }
                emitMessage("Deleted \"${task.title}\"$notifiedSuffix")
                onDeleted()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to delete task")
            }
        }
    }

    fun markActivityRead(event: ActivityEvent) {
        if (event.read || event.id.isBlank()) return
        viewModelScope.launch {
            repository.markActivityRead(event.id)
        }
    }

    fun markAllActivityRead(events: List<ActivityEvent>) {
        viewModelScope.launch {
            repository.markAllActivityRead(events)
        }
    }

    fun deleteActivityEvent(event: ActivityEvent) {
        if (event.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteActivityEvent(event.id)
            result.onSuccess {
                emitMessage("Notification deleted")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not delete notification")
            }
        }
    }

    fun clearAllActivity(events: List<ActivityEvent>) {
        if (events.isEmpty()) return
        viewModelScope.launch {
            _busyAction.value = true
            val result = repository.clearAllActivity(events)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Cleared all notifications")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not clear notifications")
            }
        }
    }

    fun clearLocalRemindersOnSignOut() {
        RelayDoLiveSyncService.stop(appContext)
        BackgroundSyncScheduler.cancel(appContext)
        OverdueReminderScheduler.clearAllReminders(appContext)
        RelayDoNotificationManager.clearSeenIds(appContext)
    }
}
