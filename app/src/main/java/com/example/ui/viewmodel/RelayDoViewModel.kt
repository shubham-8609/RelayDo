package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.RelayDoRepository
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityEventType
import com.example.data.model.GroupInvite
import com.example.data.model.GroupType
import com.example.data.model.SharedTask
import com.example.data.model.TaskCadence
import com.example.data.model.TaskCategory
import com.example.data.model.TaskGroup
import com.example.data.model.TaskImportance
import com.example.data.model.UiState
import com.example.notifications.BackgroundSyncScheduler
import com.example.notifications.OverdueReminderScheduler
import com.example.notifications.RelayDoNotificationManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RelayDoViewModel(
    private val appContext: Context,
    private val repository: RelayDoRepository,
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

    private var initialActivitySeeded = false

    val groupsState: StateFlow<UiState<List<TaskGroup>>> =
        repository.observeGroups().toUiStateFlow("Failed to load groups")

    val inboxTasksState: StateFlow<UiState<List<SharedTask>>> =
        repository.observeAssignedToMe().toUiStateFlow("Failed to load assigned tasks")

    val sentTasksState: StateFlow<UiState<List<SharedTask>>> =
        repository.observeAssignedByMe().toUiStateFlow("Failed to load sent tasks")

    val activityState: StateFlow<UiState<List<ActivityEvent>>> =
        repository.observeActivity().toUiStateFlow("Failed to load activity")

    init {
        RelayDoNotificationManager.ensureChannels(appContext)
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

        // Sync assigned tasks with custom persistent overdue scheduler
        viewModelScope.launch {
            inboxTasksState.collect { state ->
                if (state is UiState.Success) {
                    OverdueReminderScheduler.syncAssignedTasks(appContext, state.data)
                    OverdueReminderScheduler.checkAndFireDueNow(appContext)
                }
            }
        }

        // Deliver immediate Android notifications on newly arriving real-time activity events
        viewModelScope.launch {
            activityState.collect { state ->
                if (state is UiState.Success) {
                    val events = state.data
                    if (!initialActivitySeeded) {
                        // Seed already-read events; any unread unseen events also dispatch cleanly
                        RelayDoNotificationManager.markSeenIds(
                            appContext,
                            events.filter { it.read }.map { it.id }
                        )
                        events
                            .filter { !it.read && !RelayDoNotificationManager.hasSeenId(appContext, it.id) }
                            .forEach { event ->
                                RelayDoNotificationManager.dispatchActivityEvent(appContext, event)
                            }
                        initialActivitySeeded = true
                    } else {
                        events
                            .filter { it.id.isNotBlank() && !it.read && !RelayDoNotificationManager.hasSeenId(appContext, it.id) }
                            .forEach { event ->
                                RelayDoNotificationManager.dispatchActivityEvent(appContext, event)
                            }
                        RelayDoNotificationManager.markSeenIds(appContext, events.map { it.id })
                    }
                }
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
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
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = UiState.Loading
            )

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
            val result = repository.leaveGroup(group.id)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Left ${group.name}")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not leave group")
            }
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
            val result = repository.deleteTask(task.id)
            _busyAction.value = false
            result.onSuccess {
                emitMessage("Deleted \"${task.title}\"")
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
        BackgroundSyncScheduler.cancel(appContext)
        OverdueReminderScheduler.clearAllReminders(appContext)
        RelayDoNotificationManager.clearSeenIds(appContext)
    }
}
