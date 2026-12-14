package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.model.SharedTask
import com.example.data.model.TaskImportance
import com.example.data.model.TaskStatus
import com.example.domain.policy.TaskAccessPolicy
import com.example.ui.theme.ThemePreferencesStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that checks if the user still has uncompleted tasks
 * after the user-configured interval (e.g., 6 hours or 10 hours) and posts a gentle,
 * importance-badged reminder notification.
 * Only scheduled when the user explicitly enables it in Settings.
 */
class PendingTaskReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = ThemePreferencesStore(applicationContext).state.value
        if (!prefs.workManagerReminderEnabled) {
            WorkManagerReminderScheduler.cancel(applicationContext)
            return Result.success()
        }

        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        RelayDoNotificationManager.ensureChannels(applicationContext)

        // First try live Firestore check; fall back cleanly to our synced local task snapshot if offline
        var pendingTasks: List<SharedTask> = emptyList()
        try {
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            val groupsSnap = db.collection("groups")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val activeGroupIds = groupsSnap.documents.map { it.id }.toSet()

            val snap = db.collection("tasks")
                .whereEqualTo("assigneeId", uid)
                .get()
                .await()
            pendingTasks = snap.documents.mapNotNull { doc ->
                doc.toObject(SharedTask::class.java)?.copy(id = doc.id)
            }.filter { task ->
                val isLeftTeam = TaskAccessPolicy.isTaskFromLeftTeam(
                    task = task,
                    activeGroupIds = activeGroupIds,
                    groupsLoaded = true
                )
                !task.deleted && !isLeftTeam && (
                    task.statusEnum() == TaskStatus.PENDING ||
                        task.statusEnum() == TaskStatus.RESCHEDULE_PROPOSED
                    )
            }
            OverdueReminderScheduler.savePendingSnapshot(applicationContext, pendingTasks)
        } catch (e: Exception) {
            Log.w(TAG, "Offline or Firestore read skipped in PendingTaskReminderWorker; using cached snapshot", e)
        }

        val count: Int
        val topTitle: String
        val topImportance: TaskImportance
        if (pendingTasks.isNotEmpty()) {
            count = pendingTasks.size
            val mostImportant = pendingTasks.minByOrNull { it.importanceEnum().ordinal } ?: pendingTasks.first()
            topTitle = mostImportant.title
            topImportance = mostImportant.importanceEnum()
        } else {
            val cached = OverdueReminderScheduler.readPendingSnapshot(applicationContext)
            count = cached.count
            topTitle = cached.topTitle
            topImportance = cached.topImportance
        }

        if (count > 0) {
            val hours = prefs.workManagerIntervalHours
            val title = if (count == 1) {
                "Reminder: \"$topTitle\" is still waiting"
            } else {
                "$count tasks still incomplete after ${hours}h"
            }
            val body = if (count == 1) {
                "Open RelayDo to finish this task or suggest a new time."
            } else {
                "Top priority: \"$topTitle\" (+${count - 1} more). Open RelayDo to check them off."
            }
            RelayDoNotificationManager.postNotification(
                context = applicationContext,
                channelId = RelayDoNotificationManager.CHANNEL_OVERDUE,
                notificationId = WORKMANAGER_NOTIFICATION_ID,
                title = title,
                body = body,
                importance = topImportance,
                ongoing = false
            )
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "PendingTaskWorker"
        private const val WORKMANAGER_NOTIFICATION_ID = 77_402
    }
}

object WorkManagerReminderScheduler {
    private const val UNIQUE_WORK_NAME = "relaydo_periodic_pending_task_reminder"

    fun sync(context: Context, enabled: Boolean, intervalHours: Int) {
        val appContext = context.applicationContext
        if (!enabled) {
            cancel(appContext)
            return
        }
        val safeHours = intervalHours.coerceIn(1, 24).toLong()
        val request = PeriodicWorkRequestBuilder<PendingTaskReminderWorker>(
            repeatInterval = safeHours,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setInitialDelay(safeHours, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
