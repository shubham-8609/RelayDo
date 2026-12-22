package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.RelayDoApplication
import com.example.domain.model.ActivityEvent
import com.example.domain.model.ActivityEventType
import com.example.domain.model.TaskImportance
import com.example.domain.repository.TaskBoardRepository
import com.example.widget.WidgetSyncWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Handles high-priority FCM data payloads so RelayDo delivers importance-badged
 * notifications immediately even when killed or in deep Doze.
 */
class RelayDoFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        saveCachedFcmToken(applicationContext, token)
        if (Firebase.auth.currentUser != null) {
            serviceScope.launch {
                val repo = (applicationContext as? RelayDoApplication)?.appContainer?.taskBoardRepository
                    ?: com.example.data.firebase.RelayDoRepository(applicationContext)
                repo.updateFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        if (data.isEmpty()) {
            val notif = message.notification ?: return
            RelayDoNotificationManager.postNotification(
                context = applicationContext,
                channelId = RelayDoNotificationManager.CHANNEL_ASSIGNED,
                notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
                title = notif.title ?: "RelayDo Update",
                body = notif.body ?: "Open RelayDo to check your tasks.",
                importance = TaskImportance.MEDIUM,
                targetTab = "ACTIVITY"
            )
            return
        }

        val notifyImmediately = data["notifyImmediately"]?.toBooleanStrictOrNull() ?: true
        val eventId = data["eventId"].orEmpty()
        val taskId = data["taskId"].orEmpty()
        val taskTitle = data["taskTitle"].orEmpty().ifBlank { message.notification?.title ?: "Shared Task" }
        val eventType = data["eventType"].orEmpty().ifBlank { ActivityEventType.TASK_ASSIGNED.name }
        val importance = data["importance"].orEmpty().ifBlank { TaskImportance.MEDIUM.name }
        val body = data["message"].orEmpty().ifBlank { message.notification?.body ?: "Tap to view details." }
        val groupName = data["groupName"].orEmpty()
        val groupId = data["groupId"].orEmpty()
        val actorName = data["actorName"].orEmpty()

        val syntheticEvent = ActivityEvent(
            id = eventId.ifBlank { "${eventType}_${taskId}_${message.sentTime}" },
            recipientUid = Firebase.auth.currentUser?.uid.orEmpty(),
            actorName = actorName,
            groupId = groupId,
            groupName = groupName,
            taskId = taskId,
            taskTitle = taskTitle,
            eventType = eventType,
            importance = importance,
            notifyImmediately = notifyImmediately,
            message = body,
            read = false
        )

        RelayDoNotificationManager.dispatchActivityEvent(applicationContext, syntheticEvent)
        WidgetSyncWorker.enqueueRefresh(applicationContext)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val PREFS_FCM = "relaydo_fcm_prefs"
        private const val KEY_TOKEN = "fcm_token"

        fun saveCachedFcmToken(context: Context, token: String) {
            context.applicationContext
                .getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TOKEN, token)
                .apply()
        }

        suspend fun fetchAndSyncToken(context: Context, repository: TaskBoardRepository) {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                if (!token.isNullOrBlank()) {
                    saveCachedFcmToken(context, token)
                    repository.updateFcmToken(token)
                }
            }.onFailure { err ->
                Log.w("RelayDoFCM", "Token sync skipped or unavailable: ${err.message}")
            }
        }
    }
}
