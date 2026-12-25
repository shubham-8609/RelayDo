package com.example.domain.repository

import com.example.domain.model.ActivityEvent
import com.example.domain.model.SharedTask
import com.example.ui.theme.AppAppearanceState

interface BackgroundAlertCoordinator {
    fun initialize(appearance: AppAppearanceState)
    suspend fun syncFcmTokenAndProfile(repository: TaskBoardRepository)
    fun onAppearanceChanged(previous: AppAppearanceState, current: AppAppearanceState)
    fun syncAssignedOverdueAlarms(
        tasks: List<SharedTask>,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean
    )
    fun checkAndFireDueOverdueAlarms()
    fun cancelTaskReminder(taskId: String)
    fun seedInitialActivityIfFirstLaunch(userId: String, events: List<ActivityEvent>): Boolean
    fun markActivityEventSeen(eventId: String): Boolean
    fun markActivityEventsSeen(eventIds: Collection<String>) {
        eventIds.forEach { markActivityEventSeen(it) }
    }
    fun dispatchActivityAlert(event: ActivityEvent)
    fun syncWidgets(
        assignedTasks: List<SharedTask>,
        activeGroupIds: Set<String>,
        groupsLoaded: Boolean,
        completedTotal: Int,
        teamsCount: Int
    ) {}
    fun clearAllOnSignOut()
    suspend fun awaitClearAllOnSignOut() {
        clearAllOnSignOut()
    }
}
