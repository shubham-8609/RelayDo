package com.example.integrations.calendar

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.widget.WidgetSnapshotStore
import java.util.concurrent.TimeUnit

/**
 * Battery-friendly periodic outbound reconciliation for Google Calendar sync via CalendarContract.
 * Works 100% offline with zero network wakeups.
 */
class CalendarSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = CalendarPreferencesStore(applicationContext)
        val settings = store.settings.value
        if (!settings.enabled || !CalendarSyncEngine.hasCalendarPermission(applicationContext)) {
            return Result.success()
        }
        val snapshot = WidgetSnapshotStore.read(applicationContext)
        if (!snapshot.isSignedIn || snapshot.tasks.isEmpty()) return Result.success()

        // Reconcile cached top inbox tasks against the local calendar while backgrounded
        val cachedTasks = snapshot.tasks.map { it.toSharedTask() }
        val activeUserId = cachedTasks.firstOrNull()?.assigneeId.orEmpty()
        if (activeUserId.isNotBlank()) {
            CalendarSyncEngine.syncTasksOutbound(
                context = applicationContext,
                store = store,
                tasks = cachedTasks,
                currentUserId = activeUserId,
                activeGroupIds = emptySet(),
                groupsLoaded = false
            )
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "relaydo_calendar_sync_periodic"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (enabled) {
                val request = PeriodicWorkRequestBuilder<CalendarSyncWorker>(
                    repeatInterval = 30,
                    repeatIntervalTimeUnit = TimeUnit.MINUTES
                ).build()
                wm.enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } else {
                wm.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
