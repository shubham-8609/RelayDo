package com.example.notifications

import android.content.Context
import com.example.domain.coroutines.DefaultRelayDispatchers
import com.example.domain.coroutines.RelayDispatchers
import com.example.domain.model.ActivityEvent
import com.example.domain.model.SharedTask
import com.example.domain.repository.BackgroundAlertCoordinator
import com.example.domain.repository.TaskBoardRepository
import com.example.ui.theme.AppAppearanceState
import com.example.widget.RelayDoWidgetUpdater
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates alarms, WorkManager jobs, seen-notification persistence, and home-screen widgets
 * safely off the Main thread via supervised [applicationScope].
 */
class AndroidBackgroundAlertCoordinator(
    private val context: Context,
    private val dispatchers: RelayDispatchers = DefaultRelayDispatchers,
    private val applicationScope: CoroutineScope = CoroutineScope(
        SupervisorJob() + dispatchers.io + CoroutineExceptionHandler { _, _ -> }
    )
) : BackgroundAlertCoordinator {

    private val appContext = context.applicationContext

    override fun initialize(appearance: AppAppearanceState) {
        applicationScope.launch {
            RelayDoNotificationManager.ensureChannels(appContext)
            if (appearance.liveBackgroundSyncEnabled) {
                RelayDoLiveSyncService.start(appContext)
            } else {
                RelayDoLiveSyncService.stop(appContext)
            }
            WorkManagerReminderScheduler.sync(
                context = appContext,
                enabled = appearance.workManagerReminderEnabled,
                intervalHours = appearance.workManagerIntervalHours
            )
            RelayDoWidgetUpdater.updateAll(appContext, force = false)
        }
    }

    override suspend fun syncFcmTokenAndProfile(repository: TaskBoardRepository) {
        withContext(dispatchers.io) {
            repository.syncCurrentUserProfile()
            RelayDoFirebaseMessagingService.fetchAndSyncToken(appContext, repository)
        }
    }

    override fun onAppearanceChanged(previous: AppAppearanceState, current: AppAppearanceState) {
        applicationScope.launch {
            if (previous.liveBackgroundSyncEnabled != current.liveBackgroundSyncEnabled) {
                if (current.liveBackgroundSyncEnabled) {
                    RelayDoLiveSyncService.start(appContext)
                } else {
                    RelayDoLiveSyncService.stop(appContext)
                }
            }
            if (previous.workManagerReminderEnabled != current.workManagerReminderEnabled ||
                previous.workManagerIntervalHours != current.workManagerIntervalHours
            ) {
                WorkManagerReminderScheduler.sync(
                    context = appContext,
                    enabled = current.workManagerReminderEnabled,
                    intervalHours = current.workManagerIntervalHours
                )
            }
        }
    }

    override fun syncAssignedOverdueAlarms(
        tasks: List<SharedTask>,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean
    ) {
        applicationScope.launch {
            OverdueReminderScheduler.syncAssignedTasks(
                context = appContext,
                assignedTasks = tasks,
                activeGroupIds = activeGroupIds,
                groupsLoaded = groupsLoaded
            )
            OverdueReminderScheduler.checkAndFireDueNow(appContext)
        }
    }

    override fun checkAndFireDueOverdueAlarms() {
        applicationScope.launch {
            OverdueReminderScheduler.checkAndFireDueNow(appContext)
        }
    }

    override fun cancelTaskReminder(taskId: String) {
        applicationScope.launch {
            OverdueReminderScheduler.cancelReminder(appContext, taskId)
        }
    }

    override fun seedInitialActivityIfFirstLaunch(userId: String, events: List<ActivityEvent>): Boolean {
        return RelayDoNotificationManager.seedInitialHistoryIfFirstLaunch(appContext, userId, events)
    }

    override fun markActivityEventSeen(eventId: String): Boolean {
        return RelayDoNotificationManager.markEventAsSeenIfNew(appContext, eventId)
    }

    override fun markActivityEventsSeen(eventIds: Collection<String>) {
        if (eventIds.isEmpty()) return
        applicationScope.launch {
            RelayDoNotificationManager.markSeenIds(appContext, eventIds)
        }
    }

    override fun dispatchActivityAlert(event: ActivityEvent) {
        applicationScope.launch {
            RelayDoNotificationManager.dispatchActivityEvent(appContext, event)
        }
    }

    override fun syncWidgets(
        assignedTasks: List<SharedTask>,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        completedTotal: Int,
        teamsCount: Int
    ) {
        applicationScope.launch {
            val changed = WidgetSnapshotStore.saveFromAssignedTasks(
                context = appContext,
                assignedTasks = assignedTasks,
                activeGroupIds = activeGroupIds,
                groupsLoaded = groupsLoaded,
                completedCountOverride = completedTotal,
                teamsCount = teamsCount
            )
            if (changed) {
                RelayDoWidgetUpdater.updateAll(appContext, force = false)
            }
        }
    }

    override fun clearAllOnSignOut() {
        applicationScope.launch {
            RelayDoLiveSyncService.stop(appContext)
            OverdueReminderScheduler.clearAllReminders(appContext)
            RelayDoNotificationManager.clearSeenIds(appContext)
            WidgetSnapshotStore.clear(appContext)
            RelayDoWidgetUpdater.updateAll(appContext, force = true)
        }
    }
}
