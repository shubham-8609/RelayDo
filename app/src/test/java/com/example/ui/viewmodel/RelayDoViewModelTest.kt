package com.example.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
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
import com.example.domain.model.UserProfile
import com.example.domain.policy.TaskFilter
import com.example.domain.policy.TaskFilterCriteria
import com.example.domain.repository.AppearanceStore
import com.example.domain.repository.BackgroundAlertCoordinator
import com.example.domain.repository.ConnectivityChecker
import com.example.domain.repository.TaskBoardRepository
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.CardCornerStyle
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class RelayDoViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatchers = object : RelayDispatchers {
        override val main = testDispatcher
        override val default = testDispatcher
        override val io = testDispatcher
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `workspaceSummary excludes left-team tasks and tracks unread alerts`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository().apply {
            groupsFlow.value = listOf(
                TaskGroup(
                    id = "g1",
                    name = "Home Duo",
                    type = GroupType.DUO.name,
                    ownerId = "u1",
                    memberUids = listOf("u1", "u2")
                )
            )
            inboxFlow.value = listOf(
                SharedTask(
                    id = "t1",
                    groupId = "g1",
                    assignerId = "u2",
                    assigneeId = "u1",
                    title = "Active Task",
                    status = TaskStatus.PENDING.name,
                    dueAt = Timestamp(Date(System.currentTimeMillis() + 600_000L))
                ),
                SharedTask(
                    id = "t_left",
                    groupId = "g_old",
                    assignerId = "u2",
                    assigneeId = "u1",
                    title = "Left Team Task",
                    status = TaskStatus.PENDING.name,
                    dueAt = Timestamp(Date(System.currentTimeMillis() - 60_000L))
                )
            )
            activityFlow.value = listOf(
                ActivityEvent(id = "a1", read = false),
                ActivityEvent(id = "a2", read = true)
            )
        }
        val coordinator = FakeBackgroundAlertCoordinator()

        val vm = RelayDoViewModel(
            repository = fakeRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = coordinator,
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        advanceUntilIdle()

        val summary = vm.workspaceSummary.value
        assertEquals(1, summary.activeInboxCount)
        assertEquals(0, summary.overdueInboxCount)
        assertEquals(1, summary.assignableTeamsCount)
        assertEquals(1, summary.unreadAlertsCount)
        assertEquals("1 active • 0 done", summary.subtitleForTab(isInboxOrSent = true))
        assertTrue(coordinator.syncedAlarmCount >= 1)
        assertTrue(coordinator.syncedWidgetCount >= 1)
    }

    @Test
    fun `updateAppearance and filter criteria update state and coordinator`() = runTest(testDispatcher) {
        val coordinator = FakeBackgroundAlertCoordinator()
        val vm = RelayDoViewModel(
            repository = FakeTaskBoardRepository(),
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = coordinator,
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )

        vm.updateAppearance {
            it.copy(
                cardCornerStyle = CardCornerStyle.ROUNDED,
                workManagerReminderEnabled = true,
                workManagerIntervalHours = 10,
                compactTaskCards = true
            )
        }
        assertEquals(CardCornerStyle.ROUNDED, vm.appearanceState.value.cardCornerStyle)
        assertEquals(10, vm.appearanceState.value.workManagerIntervalHours)
        assertTrue(vm.appearanceState.value.compactTaskCards)
        assertEquals(1, coordinator.appearanceUpdates)

        val nextFilter = TaskFilterCriteria(
            status = TaskFilter.REFUSED,
            category = TaskCategory.STUDY,
            importance = TaskImportance.HIGH,
            searchQuery = "notes"
        )
        vm.updateInboxFilter(nextFilter)
        vm.updateSentFilter(nextFilter)
        assertEquals(nextFilter, vm.inboxFilter.value)
        assertEquals(nextFilter, vm.sentFilter.value)
    }

    @Test
    fun `completeTask cancels alarm on success and keeps alarm on failure`() = runTest(testDispatcher) {
        val failingRepo = FakeTaskBoardRepository().apply {
            failComplete = true
        }
        val coordinator = FakeBackgroundAlertCoordinator()
        val vmFail = RelayDoViewModel(
            repository = failingRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = coordinator,
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        val task = SharedTask(id = "t_comp", assignerId = "u2", assigneeId = "u1", title = "Submit PR")

        vmFail.completeTask(task)
        advanceUntilIdle()
        assertTrue(coordinator.cancelledIds.isEmpty())

        failingRepo.failComplete = false
        vmFail.completeTask(task)
        advanceUntilIdle()
        assertEquals(listOf("t_comp"), coordinator.cancelledIds)
    }

    @Test
    fun `editTask and leaveGroup delegate arguments cleanly`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository()
        val coordinator = FakeBackgroundAlertCoordinator()
        val vm = RelayDoViewModel(
            repository = fakeRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = coordinator,
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        val group = TaskGroup(
            id = "g1",
            name = "Squad",
            type = GroupType.SQUAD.name,
            ownerId = "u1",
            memberUids = listOf("u1", "u2")
        )
        val task = SharedTask(
            id = "t_edit",
            groupId = "g1",
            assignerId = "u1",
            assigneeId = "u2",
            title = "Old Title"
        )

        var updatedCalled = false
        vm.editTask(
            task = task,
            group = group,
            assigneeId = "u2",
            title = "New Title",
            description = "Updated details",
            importance = TaskImportance.URGENT,
            category = TaskCategory.PRODUCTIVITY,
            cadence = TaskCadence.WEEKLY,
            dueAtMillis = 1_800_000_000_000L,
            allowRefusal = false,
            persistentOverdueEnabled = true,
            overdueIntervalMinutes = 10,
            overdueNudgeMessage = "Please check",
            notifyImmediately = true
        ) {
            updatedCalled = true
        }
        vm.leaveGroup(group, deleteMyTasksInGroup = true)
        advanceUntilIdle()

        assertTrue(updatedCalled)
        assertEquals("New Title", fakeRepo.lastEditedTitle)
        assertEquals("g1" to true, fakeRepo.lastLeftGroup)
    }

    @Test
    fun `offline connectivity immediately blocks mutations and surfaces alert without hanging`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository()
        val offlineChecker = object : ConnectivityChecker {
            private val _online = MutableStateFlow(false)
            override val isOnline = _online.asStateFlow()
            override fun isCurrentlyConnected() = false
        }
        val vm = RelayDoViewModel(
            repository = fakeRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            connectivityChecker = offlineChecker,
            dispatchers = testDispatchers
        )

        val msgDeferred = async { vm.snackbarMessages.first() }
        vm.lookupInvite("ABC123")
        advanceUntilIdle()

        assertFalse(vm.busyAction.value)
        assertFalse(vm.isOnline.value)
        assertEquals(0, fakeRepo.lookupCallCount)
        assertTrue(vm.inviteLookupError.value?.contains("No internet", ignoreCase = true) == true)

        vm.deleteTask(SharedTask(id = "t1", assignerId = "u1", assigneeId = "u2"))
        advanceUntilIdle()
        val emitted = msgDeferred.await()
        assertTrue(emitted.contains("No internet", ignoreCase = true))
        assertTrue(fakeRepo.deletedTaskIds.isEmpty())
    }

    @Test
    fun `new appearance settings defaults and textScale range work as configured`() = runTest(testDispatcher) {
        val vm = RelayDoViewModel(
            repository = FakeTaskBoardRepository(),
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )

        val defaults = vm.appearanceState.value
        assertTrue(defaults.showTopBarHistoryButton)
        assertFalse(defaults.useSystemFonts)
        assertTrue(defaults.swipeTabsEnabled)

        vm.updateAppearance {
            it.copy(
                showTopBarHistoryButton = false,
                useSystemFonts = true,
                swipeTabsEnabled = false,
                textScale = 1.20f,
                interfaceScale = 1.05f
            )
        }
        val updated = vm.appearanceState.value
        assertFalse(updated.showTopBarHistoryButton)
        assertTrue(updated.useSystemFonts)
        assertFalse(updated.swipeTabsEnabled)
        assertEquals(1.20f, updated.textScale, 0.001f)
        assertEquals(1.05f, updated.interfaceScale, 0.001f)
    }

    @Test
    fun `initial filter defaults keep sent unfiltered and inbox active`() = runTest(testDispatcher) {
        val vm = RelayDoViewModel(
            repository = FakeTaskBoardRepository(),
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )

        assertEquals(TaskFilterCriteria(status = TaskFilter.ALL), vm.sentFilter.value)
        assertEquals(TaskFilterCriteria(status = TaskFilter.ACTIVE), vm.inboxFilter.value)
        assertFalse(SharedTask(id = "t_default", assignerId = "u1", assigneeId = "u2").persistentOverdueEnabled)
    }

    @Test
    fun `savedStateHandle preserves filters and selectedTaskId across recreation`() = runTest(testDispatcher) {
        val savedHandle = SavedStateHandle()
        val firstVm = RelayDoViewModel(
            repository = FakeTaskBoardRepository(),
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers,
            savedStateHandle = savedHandle
        )

        val customInboxFilter = TaskFilterCriteria(
            status = TaskFilter.OVERDUE,
            category = TaskCategory.ERRANDS,
            importance = TaskImportance.URGENT,
            searchQuery = "groceries"
        )
        val customSentFilter = TaskFilterCriteria(
            status = TaskFilter.COMPLETED,
            category = TaskCategory.STUDY,
            importance = TaskImportance.HIGH,
            searchQuery = "notes"
        )
        firstVm.updateInboxFilter(customInboxFilter)
        firstVm.updateSentFilter(customSentFilter)
        firstVm.openTaskDetails(SharedTask(id = "task_saved_99", assignerId = "u2", assigneeId = "u1"))
        advanceUntilIdle()

        val recreatedVm = RelayDoViewModel(
            repository = FakeTaskBoardRepository(),
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers,
            savedStateHandle = savedHandle
        )

        assertEquals(customInboxFilter, recreatedVm.inboxFilter.value)
        assertEquals(customSentFilter, recreatedVm.sentFilter.value)
        assertEquals("task_saved_99", recreatedVm.selectedTaskId.value)
    }

    @Test
    fun `retryStreams resubscribes cleanly after transient snapshot error`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository().apply {
            failGroupsOnce = true
            groupsFlow.value = listOf(TaskGroup(id = "g_ok", name = "Recovered Team"))
        }
        val vm = RelayDoViewModel(
            repository = fakeRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        advanceUntilIdle()
        assertTrue(vm.groupsState.value is com.example.domain.model.UiState.Error)

        vm.retryStreams()
        advanceUntilIdle()
        val recovered = vm.groupsState.value as? com.example.domain.model.UiState.Success
        assertEquals(listOf("g_ok"), recovered?.data?.map { it.id })
    }

    @Test
    fun `removeMemberFromGroup delegates to repository and emits confirmation`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository()
        val group = TaskGroup(
            id = "g_squad",
            name = "Launch Squad",
            type = GroupType.SQUAD.name,
            ownerId = "u1",
            memberUids = listOf("u1", "u2"),
            memberNames = mapOf("u1" to "Shubham", "u2" to "Alex")
        )
        val vm = RelayDoViewModel(
            repository = fakeRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = FakeBackgroundAlertCoordinator(),
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        val snackbarDeferred = async { vm.snackbarMessages.first() }
        vm.removeMemberFromGroup(group, "u2")
        advanceUntilIdle()

        assertEquals("g_squad" to "u2", fakeRepo.lastRemovedMember)
        assertEquals("Removed Alex from \"Launch Squad\"", snackbarDeferred.await())
    }

    @Test
    fun `overdue alarms wait until groups finish loading`() = runTest(testDispatcher) {
        val fakeRepo = FakeTaskBoardRepository().apply {
            inboxFlow.value = listOf(
                SharedTask(id = "t1", groupId = "g_old", assignerId = "u2", assigneeId = "u1", title = "Left Team")
            )
        }
        val coordinator = FakeBackgroundAlertCoordinator()
        // Override groups to never emit yet
        val pendingGroupsRepo = object : TaskBoardRepository by fakeRepo {
            override fun observeGroups(): Flow<List<TaskGroup>> = kotlinx.coroutines.flow.emptyFlow()
        }
        val vm = RelayDoViewModel(
            repository = pendingGroupsRepo,
            appearanceStore = FakeAppearanceStore(),
            alertCoordinator = coordinator,
            currentUserId = "u1",
            enableClockTicker = false,
            dispatchers = testDispatchers
        )
        advanceUntilIdle()
        assertEquals(0, coordinator.syncedAlarmCount)
        assertEquals(0, coordinator.syncedWidgetCount)
    }

    private class FakeAppearanceStore : AppearanceStore {
        private val _state = MutableStateFlow(AppAppearanceState())
        override val state = _state.asStateFlow()
        override fun update(transform: (AppAppearanceState) -> AppAppearanceState) {
            _state.value = transform(_state.value)
        }
    }

    private class FakeBackgroundAlertCoordinator : BackgroundAlertCoordinator {
        var syncedAlarmCount = 0
        var syncedWidgetCount = 0
        var appearanceUpdates = 0
        val cancelledIds = mutableListOf<String>()

        override fun initialize(appearance: AppAppearanceState) {}
        override suspend fun syncFcmTokenAndProfile(repository: TaskBoardRepository) {
            repository.syncCurrentUserProfile()
        }
        override fun onAppearanceChanged(previous: AppAppearanceState, current: AppAppearanceState) {
            appearanceUpdates++
        }
        override fun syncAssignedOverdueAlarms(tasks: List<SharedTask>, activeGroupIds: Set<String>, groupsLoaded: Boolean) {
            syncedAlarmCount++
        }
        override fun syncWidgets(
            assignedTasks: List<SharedTask>,
            activeGroupIds: Set<String>,
            groupsLoaded: Boolean,
            completedTotal: Int,
            teamsCount: Int
        ) {
            syncedWidgetCount++
        }
        override fun checkAndFireDueOverdueAlarms() {}
        override fun cancelTaskReminder(taskId: String) {
            cancelledIds.add(taskId)
        }
        override fun seedInitialActivityIfFirstLaunch(userId: String, events: List<ActivityEvent>) = false
        override fun markActivityEventSeen(eventId: String) = true
        override fun dispatchActivityAlert(event: ActivityEvent) {}
        override fun clearAllOnSignOut() {}
    }

    private class FakeTaskBoardRepository : TaskBoardRepository {
        val groupsFlow = MutableStateFlow<List<TaskGroup>>(emptyList())
        val inboxFlow = MutableStateFlow<List<SharedTask>>(emptyList())
        val sentFlow = MutableStateFlow<List<SharedTask>>(emptyList())
        val activityFlow = MutableStateFlow<List<ActivityEvent>>(emptyList())
        val deletedTaskIds = mutableListOf<String>()
        var failComplete = false
        var failGroupsOnce = false
        var lastEditedTitle: String? = null
        var lastLeftGroup: Pair<String, Boolean>? = null
        var lastRemovedMember: Pair<String, String>? = null
        var lookupCallCount = 0

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = MutableStateFlow(null)
        override fun observeGroups(): Flow<List<TaskGroup>> = kotlinx.coroutines.flow.flow {
            if (failGroupsOnce) {
                failGroupsOnce = false
                throw IllegalStateException("Error getting Query snapshot")
            }
            emitAll(groupsFlow)
        }
        override fun observeAssignedToMe(): Flow<List<SharedTask>> = inboxFlow
        override fun observeAssignedByMe(): Flow<List<SharedTask>> = sentFlow
        override fun observeTaskTimeline(taskId: String): Flow<List<TaskTimelineEvent>> = MutableStateFlow(emptyList())
        override fun observeActivity(): Flow<List<ActivityEvent>> = activityFlow

        override suspend fun syncCurrentUserProfile() = Result.success(Unit)
        override suspend fun updateFcmToken(token: String) = Result.success(Unit)
        override suspend fun createGroup(name: String, type: GroupType) =
            Result.success(TaskGroup(id = "g_new", name = name, type = type.name))
        override suspend fun revokeInviteLink(group: TaskGroup) = Result.success(Unit)
        override suspend fun regenerateInviteLink(group: TaskGroup) = Result.success("NEW123")
        override suspend fun lookupInvite(rawCodeOrLink: String): Result<GroupInvite> {
            lookupCallCount++
            return Result.success(GroupInvite())
        }
        override suspend fun joinGroupByInvite(invite: GroupInvite) = Result.success(Unit)
        override suspend fun leaveGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean): Result<Unit> {
            lastLeftGroup = group.id to deleteMyTasksInGroup
            return Result.success(Unit)
        }
        override suspend fun removeMemberFromGroup(group: TaskGroup, memberUid: String): Result<Unit> {
            lastRemovedMember = group.id to memberUid
            return Result.success(Unit)
        }
        override suspend fun deleteGroup(group: TaskGroup, deleteMyTasksInGroup: Boolean) = Result.success(Unit)
        override suspend fun createTask(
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
        ) = Result.success("t_created")

        override suspend fun editTask(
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
        ): Result<Unit> {
            lastEditedTitle = title
            return Result.success(Unit)
        }

        override suspend fun markTaskOpened(task: SharedTask) = Result.success(Unit)
        override suspend fun completeTask(task: SharedTask): Result<Unit> =
            if (failComplete) Result.failure(IllegalStateException("Network error"))
            else Result.success(Unit)

        override suspend fun refuseTask(task: SharedTask, reason: String) = Result.success(Unit)
        override suspend fun proposeNewDueTime(task: SharedTask, proposedDueAtMillis: Long, reason: String) = Result.success(Unit)
        override suspend fun respondToReschedule(task: SharedTask, approve: Boolean) = Result.success(Unit)
        override suspend fun sendManualNudge(task: SharedTask) = Result.success(Unit)
        override suspend fun reassignTask(task: SharedTask, group: TaskGroup, newAssigneeId: String, newDueAtMillis: Long) = Result.success(Unit)
        override suspend fun deleteTask(task: SharedTask): Result<Unit> {
            deletedTaskIds.add(task.id)
            return Result.success(Unit)
        }
        override suspend fun markActivityRead(eventId: String) = Result.success(Unit)
        override suspend fun markAllActivityRead(events: List<ActivityEvent>) = Result.success(Unit)
        override suspend fun deleteActivityEvent(eventId: String) = Result.success(Unit)
        override suspend fun clearAllActivity(events: List<ActivityEvent>) = Result.success(Unit)
        override suspend fun fetchUnreadActivitySnapshot() = Result.success(emptyList<ActivityEvent>())
        override suspend fun fetchAssignedTasksSnapshot() = Result.success(emptyList<SharedTask>())
    }
}
