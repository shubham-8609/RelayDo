package com.example.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.coroutines.DefaultRelayDispatchers
import com.example.domain.coroutines.RelayDispatchers
import com.example.domain.model.ActivityEvent
import com.example.domain.model.GroupInvite
import com.example.domain.model.GroupType
import com.example.domain.model.SharedTask
import com.example.domain.model.TaskCadence
import com.example.domain.model.TaskCategory
import com.example.domain.model.TaskGroup
import com.example.domain.model.TaskImportance
import com.example.domain.model.TaskStatus
import com.example.domain.model.TaskTimelineEvent
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.domain.policy.TaskAccessPolicy
import com.example.domain.policy.TaskFilter
import com.example.domain.policy.TaskFilterCriteria
import com.example.domain.repository.AlwaysOnlineConnectivityChecker
import com.example.domain.repository.AppearanceStore
import com.example.domain.repository.BackgroundAlertCoordinator
import com.example.domain.repository.ConnectivityChecker
import com.example.domain.repository.TaskBoardRepository
import com.example.ui.theme.AppAppearanceState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Immutable
data class RelayWorkspaceSummary(
    val isLoading: Boolean = true,
    val activeInboxCount: Int = 0,
    val overdueInboxCount: Int = 0,
    val activeSentCount: Int = 0,
    val teamsCount: Int = 0,
    val assignableTeamsCount: Int = 0,
    val unreadAlertsCount: Int = 0,
    val completedTotalCount: Int = 0,
    val allTasksMap: Map<String, SharedTask> = emptyMap(),
    val allTasksList: List<SharedTask> = emptyList(),
    val statusSubtitle: String = "Syncing live…"
) {
    fun subtitleForTab(isInboxOrSent: Boolean): String = when {
        isLoading -> "Syncing live…"
        overdueInboxCount > 0 -> "$overdueInboxCount overdue • $activeInboxCount active"
        isInboxOrSent -> "$activeInboxCount active • $completedTotalCount done"
        else -> "$teamsCount team${if (teamsCount == 1) "" else "s"} • $unreadAlertsCount unread"
    }
}

@OptIn(FlowPreview::class)
class RelayDoViewModel(
    private val repository: TaskBoardRepository,
    private val appearanceStore: AppearanceStore,
    private val alertCoordinator: BackgroundAlertCoordinator,
    val currentUserId: String,
    enableClockTicker: Boolean = true,
    private val connectivityChecker: ConnectivityChecker = AlwaysOnlineConnectivityChecker(),
    private val dispatchers: RelayDispatchers = DefaultRelayDispatchers,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = connectivityChecker.isOnline

    private val _slowNetworkMessage = MutableStateFlow<String?>(null)
    val slowNetworkMessage: StateFlow<String?> = _slowNetworkMessage.asStateFlow()

    private val _isForeground = MutableStateFlow(true)

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val _activeMutationCount = MutableStateFlow(0)
    val busyAction: StateFlow<Boolean> = _activeMutationCount
        .map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _invitePreview = MutableStateFlow<GroupInvite?>(null)
    val invitePreview: StateFlow<GroupInvite?> = _invitePreview.asStateFlow()

    private val _inviteLookupError = MutableStateFlow<String?>(null)
    val inviteLookupError: StateFlow<String?> = _inviteLookupError.asStateFlow()

    private val _inboxFilter = MutableStateFlow(
        restoreFilterCriteria(savedStateHandle, KEY_INBOX_PREFIX, TaskFilter.ACTIVE)
    )
    val inboxFilter: StateFlow<TaskFilterCriteria> = _inboxFilter.asStateFlow()

    private val _sentFilter = MutableStateFlow(
        restoreFilterCriteria(savedStateHandle, KEY_SENT_PREFIX, TaskFilter.ALL)
    )
    val sentFilter: StateFlow<TaskFilterCriteria> = _sentFilter.asStateFlow()

    private val _selectedTaskId = MutableStateFlow<String?>(savedStateHandle[KEY_SELECTED_TASK_ID])
    val selectedTaskId: StateFlow<String?> = _selectedTaskId.asStateFlow()

    private val _retryTrigger = MutableStateFlow(0)

    val appearanceState: StateFlow<AppAppearanceState> = appearanceStore.state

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
                        .catch { emit(UiState.Error(it.localizedMessage ?: "Could not load task timeline")) }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val groupsState: StateFlow<UiState<List<TaskGroup>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeGroups()
                    .map<List<TaskGroup>, UiState<List<TaskGroup>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load groups")) }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val inboxTasksState: StateFlow<UiState<List<SharedTask>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeAssignedToMe()
                    .map<List<SharedTask>, UiState<List<SharedTask>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load assigned tasks")) }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val sentTasksState: StateFlow<UiState<List<SharedTask>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeAssignedByMe()
                    .map<List<SharedTask>, UiState<List<SharedTask>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load sent tasks")) }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activityState: StateFlow<UiState<List<ActivityEvent>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeActivity()
                    .map<List<ActivityEvent>, UiState<List<ActivityEvent>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load activity feed")) }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = UiState.Loading
            )

    val workspaceSummary: StateFlow<RelayWorkspaceSummary> = combine(
        groupsState,
        inboxTasksState,
        sentTasksState,
        activityState,
        nowMillis
    ) { gState, iState, sState, aState, now ->
        val loading = gState is UiState.Loading && iState is UiState.Loading
        val groups = (gState as? UiState.Success)?.data.orEmpty()
        val groupsLoaded = gState is UiState.Success
        val activeGroupIds = groups.map { it.id }.toSet()
        val assignableTeams = groups.count { TaskAccessPolicy.canAssignInGroup(it, currentUserId) }

        val inbox = (iState as? UiState.Success)?.data.orEmpty()
        val sent = (sState as? UiState.Success)?.data.orEmpty()
        val activity = (aState as? UiState.Success)?.data.orEmpty()

        val activeInboxList = inbox.filter { task ->
            TaskAccessPolicy.isEligibleForReminder(task, activeGroupIds, groupsLoaded)
        }
        val activeInbox = activeInboxList.size
        val overdueInbox = activeInboxList.count { it.isOverdue(now) }

        val activeSent = sent.count { task ->
            TaskAccessPolicy.isEligibleForReminder(task, activeGroupIds, groupsLoaded)
        }

        val allMap = buildMap<String, SharedTask> {
            inbox.forEach { if (it.id.isNotBlank()) put(it.id, it) }
            sent.forEach { if (it.id.isNotBlank()) put(it.id, it) }
        }
        val allList = allMap.values.sortedByDescending {
            it.updatedAt?.toDate()?.time
                ?: it.createdAt?.toDate()?.time
                ?: 0L
        }

        val completedTotal = allList.count { !it.deleted && it.statusEnum() == TaskStatus.COMPLETED }
        val unreadAlerts = activity.count { !it.read }

        val subtitle = when {
            loading -> "Syncing live…"
            overdueInbox > 0 -> "$overdueInbox overdue • $activeInbox active"
            else -> "$activeInbox active • $completedTotal done"
        }

        RelayWorkspaceSummary(
            isLoading = loading,
            activeInboxCount = activeInbox,
            overdueInboxCount = overdueInbox,
            activeSentCount = activeSent,
            teamsCount = groups.size,
            assignableTeamsCount = assignableTeams,
            unreadAlertsCount = unreadAlerts,
            completedTotalCount = completedTotal,
            allTasksMap = allMap,
            allTasksList = allList,
            statusSubtitle = subtitle
        )
    }
        .flowOn(dispatchers.default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = RelayWorkspaceSummary()
        )

    init {
        alertCoordinator.initialize(appearanceStore.state.value)
        viewModelScope.launch {
            alertCoordinator.syncFcmTokenAndProfile(repository)
        }

        if (enableClockTicker) {
            viewModelScope.launch {
                _isForeground.collectLatest { foreground ->
                    if (foreground) {
                        while (isActive) {
                            _nowMillis.value = System.currentTimeMillis()
                            alertCoordinator.checkAndFireDueOverdueAlarms()
                            delay(60_000L)
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(inboxTasksState, groupsState) { tasksState, currentGroupsState ->
                tasksState to currentGroupsState
            }.collect { (tasksState, currentGroupsState) ->
                // Wait until both tasks & team membership load so left-team tasks never fire alarms
                if (tasksState is UiState.Success && currentGroupsState is UiState.Success) {
                    val activeGroupIds = currentGroupsState.data.map { it.id }.toSet()
                    alertCoordinator.syncAssignedOverdueAlarms(
                        tasks = tasksState.data,
                        activeGroupIds = activeGroupIds,
                        groupsLoaded = true
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                inboxTasksState,
                groupsState,
                workspaceSummary
                    .map { Triple(it.overdueInboxCount, it.completedTotalCount, it.teamsCount) }
                    .distinctUntilChanged()
            ) { tasksState, currentGroupsState, counts ->
                Triple(tasksState, currentGroupsState, counts)
            }
                .debounce(350L)
                .collect { (tasksState, currentGroupsState, counts) ->
                    if (tasksState is UiState.Success && currentGroupsState is UiState.Success) {
                        val activeGroupIds = currentGroupsState.data.map { it.id }.toSet()
                        val inboxCompleted = tasksState.data.count {
                            !it.deleted && it.statusEnum() == TaskStatus.COMPLETED
                        }
                        alertCoordinator.syncWidgets(
                            assignedTasks = tasksState.data,
                            activeGroupIds = activeGroupIds,
                            groupsLoaded = true,
                            completedTotal = inboxCompleted,
                            teamsCount = counts.third
                        )
                    }
                }
        }

        viewModelScope.launch {
            activityState.collect { state ->
                if (state is UiState.Success) {
                    dispatchUnseenActivityEvents(state.data)
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        if (_isForeground.value == active) return
        _isForeground.value = active
        if (active) {
            _nowMillis.value = System.currentTimeMillis()
            alertCoordinator.checkAndFireDueOverdueAlarms()
        }
    }

    private suspend fun <T> withBusyMutation(
        notifyIfOffline: Boolean = true,
        block: suspend () -> Result<T>
    ): Result<T> {
        if (!connectivityChecker.isCurrentlyConnected()) {
            val offlineMsg = "No internet connection — connect to Wi-Fi or mobile data and try again."
            if (notifyIfOffline) {
                emitMessage(offlineMsg)
            }
            return Result.failure(IllegalStateException(offlineMsg))
        }

        _activeMutationCount.value += 1
        return try {
            coroutineScope {
                val slowJob = launch {
                    delay(3_500L)
                    _slowNetworkMessage.value = "Slow internet connection — taking longer than usual…"
                }
                try {
                    withTimeout(18_000L) {
                        block()
                    }
                } catch (_: TimeoutCancellationException) {
                    val timeoutMsg = "Still syncing on a slow connection — check before retrying to avoid duplicates."
                    Result.failure(IllegalStateException(timeoutMsg))
                } finally {
                    slowJob.cancel()
                }
            }
        } finally {
            _activeMutationCount.value = (_activeMutationCount.value - 1).coerceAtLeast(0)
            if (_activeMutationCount.value == 0) {
                _slowNetworkMessage.value = null
            }
        }
    }

    private fun dispatchUnseenActivityEvents(events: List<ActivityEvent>) {
        alertCoordinator.seedInitialActivityIfFirstLaunch(currentUserId, events)
        val seenIds = events.mapNotNull { event ->
            event.id.takeIf { event.read && it.isNotBlank() }
        }
        if (seenIds.isNotEmpty()) {
            alertCoordinator.markActivityEventsSeen(seenIds)
        }
        events
            .filter { it.id.isNotBlank() && !it.read }
            .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            .forEach { event ->
                alertCoordinator.dispatchActivityAlert(event)
            }
    }

    fun updateInboxFilter(criteria: TaskFilterCriteria) {
        _inboxFilter.value = criteria
        persistFilterCriteria(savedStateHandle, KEY_INBOX_PREFIX, criteria)
    }

    fun updateSentFilter(criteria: TaskFilterCriteria) {
        _sentFilter.value = criteria
        persistFilterCriteria(savedStateHandle, KEY_SENT_PREFIX, criteria)
    }

    fun updateAppearance(transform: (AppAppearanceState) -> AppAppearanceState) {
        val previous = appearanceStore.state.value
        appearanceStore.update(transform)
        val current = appearanceStore.state.value
        alertCoordinator.onAppearanceChanged(previous, current)
        if (previous.quietHoursEnabled != current.quietHoursEnabled ||
            previous.quietHoursStartHour != current.quietHoursStartHour ||
            previous.quietHoursEndHour != current.quietHoursEndHour
        ) {
            val offsetMinutes = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000
            viewModelScope.launch {
                repository.updateNotificationPrefs(
                    quietHoursEnabled = current.quietHoursEnabled,
                    quietHoursStartHour = current.quietHoursStartHour,
                    quietHoursEndHour = current.quietHoursEndHour,
                    utcOffsetMinutes = offsetMinutes
                )
            }
        }
    }

    fun updateGroupDetails(
        group: TaskGroup,
        newName: String,
        newAccentIndex: Int,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.updateGroupDetails(group, newName.trim(), newAccentIndex)
            }
            result.onSuccess {
                emitMessage("Updated \"${newName.trim()}\"")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to update team")
            }
        }
    }

    fun deleteAccount(
        onDeleted: suspend () -> Unit,
        onFailure: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.deleteCurrentUserAccount()
            }
            result.onSuccess {
                alertCoordinator.awaitClearAllOnSignOut()
                onDeleted()
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not delete account."
                emitMessage(msg)
                onFailure(msg)
            }
        }
    }

    fun recheckUnreadNotifications() {
        val currentEvents = (activityState.value as? UiState.Success)?.data.orEmpty()
        if (currentEvents.isNotEmpty()) {
            dispatchUnseenActivityEvents(currentEvents)
        }
    }

    fun retryStreams() {
        _retryTrigger.value += 1
        refreshProfileSync()
    }

    fun observeTaskTimeline(taskId: String): kotlinx.coroutines.flow.Flow<List<TaskTimelineEvent>> =
        repository.observeTaskTimeline(taskId)

    fun refreshProfileSync() {
        viewModelScope.launch {
            withBusyMutation {
                repository.syncCurrentUserProfile()
            }
        }
    }

    fun emitMessage(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    fun openTaskDetails(task: SharedTask) {
        _selectedTaskId.value = task.id
        savedStateHandle[KEY_SELECTED_TASK_ID] = task.id
        if (task.assigneeId == currentUserId && !task.deleted && task.firstOpenedAt == null) {
            viewModelScope.launch {
                repository.markTaskOpened(task)
            }
        }
    }

    fun closeTaskDetails() {
        _selectedTaskId.value = null
        savedStateHandle[KEY_SELECTED_TASK_ID] = null
    }

    fun clearInvitePreview() {
        _invitePreview.value = null
        _inviteLookupError.value = null
    }

    fun lookupInvite(rawCodeOrLink: String) {
        viewModelScope.launch {
            _inviteLookupError.value = null
            val result = withBusyMutation {
                repository.lookupInvite(rawCodeOrLink)
            }
            result.onSuccess {
                _invitePreview.value = it
            }.onFailure { err ->
                _invitePreview.value = null
                _inviteLookupError.value = err.localizedMessage ?: "Invalid invite code"
            }
        }
    }

    fun joinPreviewedInvite(onJoined: () -> Unit = {}) {
        val invite = _invitePreview.value ?: return
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.joinGroupByInvite(invite)
            }
            result.onSuccess {
                _invitePreview.value = null
                _inviteLookupError.value = null
                emitMessage("Joined ${invite.groupName}!")
                onJoined()
            }.onFailure { err ->
                _inviteLookupError.value = err.localizedMessage ?: "Failed to join team"
            }
        }
    }

    fun joinByLinkDirectly(rawCodeOrLink: String, onJoined: () -> Unit = {}) {
        viewModelScope.launch {
            _inviteLookupError.value = null
            val lookupResult = withBusyMutation { repository.lookupInvite(rawCodeOrLink) }
            lookupResult.onSuccess { invite ->
                _invitePreview.value = invite
                val joinRes = withBusyMutation { repository.joinGroupByInvite(invite) }
                joinRes.onSuccess {
                    _invitePreview.value = null
                    emitMessage("Joined ${invite.groupName}!")
                    onJoined()
                }.onFailure { err ->
                    _inviteLookupError.value = err.localizedMessage ?: "Could not join team"
                }
            }.onFailure { err ->
                _inviteLookupError.value = err.localizedMessage ?: "Invalid invite code"
            }
        }
    }

    fun createGroup(
        name: String,
        type: GroupType,
        onCreated: (TaskGroup) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.createGroup(name, type) }
            result.onSuccess { group ->
                emitMessage("Created ${group.groupType().label} \"${group.name}\"")
                onCreated(group)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to create team")
            }
        }
    }

    fun revokeInviteLink(group: TaskGroup) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.revokeInviteLink(group) }
            result.onSuccess {
                emitMessage("Revoked invite code for ${group.name}")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not revoke code")
            }
        }
    }

    fun regenerateInviteLink(group: TaskGroup) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.regenerateInviteLink(group) }
            result.onSuccess { newCode ->
                emitMessage("New invite code: $newCode")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not generate new code")
            }
        }
    }

    fun leaveGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean = true) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.leaveGroup(group, deleteMyTasksInGroup)
            }
            result.onSuccess {
                emitMessage(
                    if (deleteMyTasksInGroup) "Left ${group.name} & archived your tasks"
                    else "Left ${group.name}"
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to leave team")
            }
        }
    }

    fun removeMemberFromGroup(group: TaskGroup, memberUid: String) {
        val targetName = group.memberDisplayName(memberUid)
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.removeMemberFromGroup(group, memberUid)
            }
            result.onSuccess {
                emitMessage("Removed $targetName from \"${group.name}\"")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to remove member")
            }
        }
    }

    fun deleteGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean = true) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.deleteGroup(group, deleteMyTasksInGroup)
            }
            result.onSuccess {
                emitMessage("Deleted team \"${group.name}\"")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to delete team")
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
        notifyImmediately: Boolean,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.createTask(
                    group = group,
                    assigneeId = assigneeId,
                    title = title,
                    description = description,
                    importance = importance,
                    category = category,
                    cadence = cadence,
                    dueAtMillis = dueAtMillis,
                    allowRefusal = allowRefusal,
                    notifyImmediately = notifyImmediately,
                    persistentOverdueEnabled = persistentOverdueEnabled,
                    overdueIntervalMinutes = overdueIntervalMinutes,
                    overdueNudgeMessage = overdueNudgeMessage
                )
            }
            result.onSuccess {
                val targetName = group.memberDisplayName(assigneeId)
                val msg = if (notifyImmediately) {
                    "Assigned to $targetName (${importance.label})"
                } else {
                    "Added quietly to $targetName's list"
                }
                emitMessage(msg)
                onCreated()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to assign task")
            }
        }
    }

    fun editTask(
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
        persistentOverdueEnabled: Boolean,
        overdueIntervalMinutes: Int,
        overdueNudgeMessage: String,
        notifyImmediately: Boolean,
        onUpdated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.editTask(
                    task = task,
                    group = group,
                    assigneeId = assigneeId,
                    title = title,
                    description = description,
                    importance = importance,
                    category = category,
                    cadence = cadence,
                    dueAtMillis = dueAtMillis,
                    allowRefusal = allowRefusal,
                    notifyImmediately = notifyImmediately,
                    persistentOverdueEnabled = persistentOverdueEnabled,
                    overdueIntervalMinutes = overdueIntervalMinutes,
                    overdueNudgeMessage = overdueNudgeMessage
                )
            }
            result.onSuccess {
                emitMessage("Updated \"$title\"")
                onUpdated()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to update task")
            }
        }
    }

    fun completeTask(task: SharedTask) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.completeTask(task) }
            result.onSuccess {
                alertCoordinator.cancelTaskReminder(task.id)
                emitMessage("Completed \"${task.title}\" — ${task.assignerName} notified!")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to complete task")
            }
        }
    }

    fun refuseTask(task: SharedTask, reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.refuseTask(task, reason) }
            result.onSuccess {
                alertCoordinator.cancelTaskReminder(task.id)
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
            val result = withBusyMutation {
                repository.proposeNewDueTime(task, proposedDueAtMillis, reason)
            }
            result.onSuccess {
                emitMessage("Suggested new due time to ${task.assignerName}")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to suggest new time")
            }
        }
    }

    fun respondToReschedule(task: SharedTask, approve: Boolean) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.respondToReschedule(task, approve) }
            result.onSuccess {
                emitMessage(
                    if (approve) "Approved new due time for \"${task.title}\""
                    else "Kept original deadline for \"${task.title}\""
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not respond to reschedule")
            }
        }
    }

    fun sendManualNudge(task: SharedTask) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.sendManualNudge(task) }
            result.onSuccess {
                emitMessage("Sent live nudge to ${task.assigneeName}!")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to send nudge")
            }
        }
    }

    fun reassignTask(
        task: SharedTask,
        newAssigneeId: String,
        newDueAtMillis: Long,
        onDone: () -> Unit = {}
    ) {
        val groups = (groupsState.value as? UiState.Success)?.data.orEmpty()
        val group = groups.firstOrNull { it.id == task.groupId } ?: run {
            emitMessage("Group not found for reassignment")
            return
        }
        viewModelScope.launch {
            val result = withBusyMutation {
                repository.reassignTask(task, group, newAssigneeId, newDueAtMillis)
            }
            result.onSuccess {
                val targetName = group.memberDisplayName(newAssigneeId)
                emitMessage("Reassigned \"${task.title}\" to $targetName")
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
        val baseMillis = maxOf(task.dueMillis(), System.currentTimeMillis())
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = baseMillis
            when (task.cadenceEnum()) {
                TaskCadence.DAILY -> add(java.util.Calendar.DAY_OF_YEAR, 1)
                TaskCadence.WEEKLY -> add(java.util.Calendar.DAY_OF_YEAR, 7)
                TaskCadence.ONCE -> add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
        createTask(
            group = group,
            assigneeId = task.assigneeId,
            title = task.title,
            description = task.description,
            importance = task.importanceEnum(),
            category = task.categoryEnum(),
            cadence = task.cadenceEnum(),
            dueAtMillis = cal.timeInMillis,
            allowRefusal = task.allowRefusal,
            persistentOverdueEnabled = task.persistentOverdueEnabled,
            overdueIntervalMinutes = task.intervalMinutesInt(),
            overdueNudgeMessage = task.overdueNudgeMessage,
            notifyImmediately = task.notifyImmediately
        )
    }

    fun deleteTask(task: SharedTask, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val result = withBusyMutation { repository.deleteTask(task) }
            result.onSuccess {
                alertCoordinator.cancelTaskReminder(task.id)
                val notifiedSuffix = if (currentUserId == task.assignerId && task.assigneeId != currentUserId) {
                    " — ${task.assigneeName} notified"
                } else {
                    ""
                }
                emitMessage("Archived & deleted \"${task.title}\"$notifiedSuffix")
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
            val result = withBusyMutation { repository.clearAllActivity(events) }
            result.onSuccess {
                emitMessage("Cleared all notifications")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not clear notifications")
            }
        }
    }

    fun clearLocalRemindersOnSignOut() {
        alertCoordinator.clearAllOnSignOut()
    }

    suspend fun awaitClearLocalRemindersOnSignOut() {
        alertCoordinator.awaitClearAllOnSignOut()
    }

    companion object {
        private const val KEY_INBOX_PREFIX = "inbox_filter"
        private const val KEY_SENT_PREFIX = "sent_filter"
        private const val KEY_SELECTED_TASK_ID = "selected_task_id"

        private fun restoreFilterCriteria(
            handle: SavedStateHandle,
            prefix: String,
            defaultStatus: TaskFilter
        ): TaskFilterCriteria {
            val statusName = handle.get<String>("${prefix}_status")
            val categoryName = handle.get<String>("${prefix}_category")
            val importanceName = handle.get<String>("${prefix}_importance")
            val sortName = handle.get<String>("${prefix}_sort")
            val searchQuery = handle.get<String>("${prefix}_query").orEmpty()
            return TaskFilterCriteria(
                status = TaskFilter.entries.firstOrNull { it.name == statusName } ?: defaultStatus,
                category = TaskCategory.entries.firstOrNull { it.name == categoryName },
                importance = TaskImportance.entries.firstOrNull { it.name == importanceName },
                searchQuery = searchQuery,
                sortOption = com.example.domain.policy.TaskSortOption.entries.firstOrNull { it.name == sortName }
                    ?: com.example.domain.policy.TaskSortOption.DUE_SOONEST
            )
        }

        private fun persistFilterCriteria(
            handle: SavedStateHandle,
            prefix: String,
            criteria: TaskFilterCriteria
        ) {
            handle["${prefix}_status"] = criteria.status.name
            handle["${prefix}_category"] = criteria.category?.name
            handle["${prefix}_importance"] = criteria.importance?.name
            handle["${prefix}_sort"] = criteria.sortOption.name
            handle["${prefix}_query"] = criteria.searchQuery
        }
    }
}
