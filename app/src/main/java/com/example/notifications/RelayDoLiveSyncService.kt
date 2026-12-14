package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.ActivityEvent
import com.example.data.model.SharedTask
import com.example.ui.theme.ThemePreferencesStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Always-connected real-time Firestore background sync service (Telegram/WhatsApp-style direct push).
 * Maintains lightweight Firestore snapshot listeners on the user's incoming /activity alerts and
 * assigned /tasks so new task assignments, completions, refusals, and overdue reminders fire
 * instantaneously — even when the app is swiped away or the phone is locked.
 */
class RelayDoLiveSyncService : Service() {

    private var activityRegistration: ListenerRegistration? = null
    private var tasksRegistration: ListenerRegistration? = null
    private var listeningUid: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appContext = applicationContext
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = RelayDoNotificationManager.buildLiveSyncNotification(appContext)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    RelayDoNotificationManager.LIVE_SYNC_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(RelayDoNotificationManager.LIVE_SYNC_NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // If Android 14+ restricts background foreground service promotion, fall back to Alarm watchdog
            BackgroundSyncScheduler.scheduleNext(appContext, delayMs = 20_000L)
            stopSelf()
            return START_NOT_STICKY
        }

        attachListeners(currentUser.uid)
        BackgroundSyncScheduler.scheduleNext(appContext, delayMs = 60_000L)
        isRunning = true
        return START_STICKY
    }

    private fun attachListeners(uid: String) {
        if (listeningUid == uid && activityRegistration != null && tasksRegistration != null) {
            return
        }
        detachListeners()
        listeningUid = uid

        val dbId = applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)

        // 1. Live sub-second listener for incoming task assignments, nudges, completions, and responses
        activityRegistration = db.collection("activity")
            .whereEqualTo("recipientUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val events = snapshot.toObjects(
                    ActivityEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                // Mark already-read historical alerts as seen; dispatch every unread unseen event immediately
                val readIds = events.filter { it.read && it.id.isNotBlank() }.map { it.id }
                if (readIds.isNotEmpty()) {
                    RelayDoNotificationManager.markSeenIds(applicationContext, readIds)
                }
                events
                    .filter { !it.read && it.id.isNotBlank() && !RelayDoNotificationManager.hasSeenId(applicationContext, it.id) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                    .forEach { event ->
                        RelayDoNotificationManager.dispatchActivityEvent(applicationContext, event)
                    }
            }

        // 2. Live listener for assigned tasks so persistent custom overdue alarms arm immediately
        tasksRegistration = db.collection("tasks")
            .whereEqualTo("assigneeId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val tasks = snapshot.toObjects(
                    SharedTask::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter { !it.deleted }
                OverdueReminderScheduler.syncAssignedTasks(applicationContext, tasks)
                OverdueReminderScheduler.checkAndFireDueNow(applicationContext)
            }
    }

    private fun detachListeners() {
        activityRegistration?.remove()
        activityRegistration = null
        tasksRegistration?.remove()
        tasksRegistration = null
        listeningUid = null
    }

    override fun onDestroy() {
        isRunning = false
        detachListeners()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep watchdog scheduled if OEM swipes the task from recents
        if (Firebase.auth.currentUser != null) {
            BackgroundSyncScheduler.scheduleNext(applicationContext, delayMs = 20_000L)
        }
        super.onTaskRemoved(rootIntent)
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appContext = context.applicationContext
            if (Firebase.auth.currentUser == null) return
            val enabled = ThemePreferencesStore(appContext).state.value.liveBackgroundSyncEnabled
            if (!enabled) return
            val intent = Intent(appContext, RelayDoLiveSyncService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (_: Exception) {
                BackgroundSyncScheduler.scheduleNext(appContext, delayMs = 20_000L)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            isRunning = false
            appContext.stopService(Intent(appContext, RelayDoLiveSyncService::class.java))
        }
    }
}
