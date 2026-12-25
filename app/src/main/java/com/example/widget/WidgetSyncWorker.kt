package com.example.widget

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.RelayDoApplication
import com.example.data.firebase.RelayDoRepository
import com.example.domain.model.SharedTask
import com.example.notifications.OverdueReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * WorkManager background worker powering reliable Home Screen Widget interactions:
 * - Commits one-tap widget task completions safely to Firestore even after brief network loss.
 * - Refreshes Inbox & Group snapshots from Firestore without holding persistent widget listeners.
 */
class WidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            val prev = WidgetSnapshotStore.read(applicationContext)
            if (prev.isSignedIn || prev.tasks.isNotEmpty()) {
                WidgetSnapshotStore.clear(applicationContext)
                RelayDoWidgetUpdater.updateAll(applicationContext, force = true)
            }
            return Result.success()
        }

        val appContainer = (applicationContext as? RelayDoApplication)?.appContainer
        val db: FirebaseFirestore = appContainer?.firestore
            ?: FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))

        val mode = inputData.getString(KEY_MODE) ?: MODE_REFRESH
        if (mode == MODE_COMPLETE) {
            val taskJsonRaw = inputData.getString(KEY_TASK_JSON).orEmpty()
            val taskId = inputData.getString(KEY_TASK_ID).orEmpty()
            val task = parseTaskFromWorkerInput(db, taskId, taskJsonRaw)
            if (task != null) {
                val repo = appContainer?.taskBoardRepository ?: RelayDoRepository(db)
                val completeResult = repo.completeTask(task)
                if (completeResult.isFailure) {
                    if (runAttemptCount < 3) {
                        Log.w(TAG, "Widget completion deferred for retry: ${completeResult.exceptionOrNull()?.message}")
                        return Result.retry()
                    }
                    // Do not cancel the overdue reminder when completion permanently fails
                    com.example.data.logging.RelayDiagnostics.recordError(
                        TAG,
                        "Widget completion failed permanently for ${task.id}",
                        completeResult.exceptionOrNull()
                    )
                } else {
                    OverdueReminderScheduler.cancelReminder(applicationContext, task.id)
                }
            }
        }

        return runCatching {
            val groupsSnap = db.collection("groups")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val activeGroupIds = groupsSnap.documents.map { it.id }.toSet()

            val assignedSnap = db.collection("tasks")
                .whereEqualTo("assigneeId", uid)
                .limit(250)
                .get()
                .await()
            val assignedTasks = assignedSnap.documents.mapNotNull { doc ->
                doc.toObject(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.copy(id = doc.id)
            }

            OverdueReminderScheduler.syncAssignedTasks(
                context = applicationContext,
                assignedTasks = assignedTasks,
                activeGroupIds = activeGroupIds,
                groupsLoaded = true
            )
            val changed = WidgetSnapshotStore.saveFromAssignedTasks(
                context = applicationContext,
                assignedTasks = assignedTasks,
                activeGroupIds = activeGroupIds,
                groupsLoaded = true,
                teamsCount = activeGroupIds.size
            )
            // Only rebind launcher RemoteViews when data actually changed or user tapped Refresh/Complete.
            if (changed || mode == MODE_REFRESH_MANUAL || mode == MODE_COMPLETE) {
                RelayDoWidgetUpdater.updateAll(applicationContext, force = mode == MODE_REFRESH_MANUAL)
            }
            Result.success()
        }.getOrElse { err ->
            Log.w(TAG, "Widget refresh error: ${err.message}")
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    private suspend fun parseTaskFromWorkerInput(
        db: FirebaseFirestore,
        taskId: String,
        taskJsonRaw: String
    ): SharedTask? {
        if (taskJsonRaw.isNotBlank()) {
            val parsed = runCatching {
                WidgetTaskItem.fromJson(JSONObject(taskJsonRaw)).toSharedTask()
            }.getOrNull()
            if (parsed != null && parsed.id.isNotBlank()) return parsed
        }
        if (taskId.isBlank()) return null
        return runCatching {
            val doc = db.collection("tasks").document(taskId).get().await()
            doc.toObject(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.copy(id = doc.id)
        }.getOrNull()
    }

    companion object {
        private const val TAG = "WidgetSyncWorker"
        private const val KEY_MODE = "mode"
        private const val KEY_TASK_ID = "task_id"
        private const val KEY_TASK_JSON = "task_json"
        private const val MODE_REFRESH = "refresh"
        private const val MODE_REFRESH_MANUAL = "refresh_manual"
        private const val MODE_COMPLETE = "complete"

        fun enqueueRefresh(context: Context, manual: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val mode = if (manual) MODE_REFRESH_MANUAL else MODE_REFRESH
            val req = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setInputData(Data.Builder().putString(KEY_MODE, mode).build())
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "relaydo_widget_refresh",
                if (manual) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                req
            )
        }

        fun enqueueCompleteTask(context: Context, item: WidgetTaskItem) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val input = Data.Builder()
                .putString(KEY_MODE, MODE_COMPLETE)
                .putString(KEY_TASK_ID, item.id)
                .putString(KEY_TASK_JSON, item.toJson().toString())
                .build()
            val req = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setInputData(input)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "relaydo_widget_complete_${item.id}",
                ExistingWorkPolicy.KEEP,
                req
            )
        }

        fun enqueueCompleteTaskById(context: Context, taskId: String) {
            if (taskId.isBlank()) return
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val input = Data.Builder()
                .putString(KEY_MODE, MODE_COMPLETE)
                .putString(KEY_TASK_ID, taskId)
                .build()
            val req = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setInputData(input)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "relaydo_widget_complete_$taskId",
                ExistingWorkPolicy.KEEP,
                req
            )
        }
    }
}
