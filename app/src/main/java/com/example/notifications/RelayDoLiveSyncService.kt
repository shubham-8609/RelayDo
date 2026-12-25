package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.RelayDoApplication
import com.example.data.logging.RelayDiagnostics
import com.example.domain.model.ActivityEvent
import com.example.domain.model.SharedTask
import com.example.ui.theme.ThemePreferencesStore
import com.example.widget.RelayDoWidgetUpdater
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Optional Always-On real-time Firestore listener service (`remoteMessaging` type).
 * Processes snapshot deserialization, alarm syncing, notification batching, and home-screen
 * widget updates on a supervised IO coroutine scope so Main thread never stalls.
 */
class RelayDoLiveSyncService : Service() {

    private var activityRegistration: ListenerRegistration? = null
    private var groupsRegistration: ListenerRegistration? = null
    private var tasksRegistration: ListenerRegistration? = null
    private var listeningUid: String? = null

    private val stateLock = Any()
    @Volatile private var groupsLoaded = false
    @Volatile private var activeGroupIds: Set<String> = emptySet()
    @Volatile private var latestAssignedTasks: List<SharedTask> = emptyList()

    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
            RelayDiagnostics.recordError("RelayDoLiveSyncService", "Unhandled sync error", t)
        }
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appContext = applicationContext
        val currentUser = Firebase.auth.currentUser
        val appearance = (appContext as? RelayDoApplication)
            ?.appContainer
            ?.themePreferencesStore
            ?.state
            ?.value
            ?: ThemePreferencesStore(appContext).state.value
        if (currentUser == null || !appearance.liveBackgroundSyncEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = RelayDoNotificationManager.buildLiveSyncNotification(appContext)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    RelayDoNotificationManager.LIVE_SYNC_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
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
            stopSelf()
            return START_NOT_STICKY
        }

        attachListeners(currentUser.uid)
        isRunning = true
        return START_STICKY
    }

    override fun onTimeout(startId: Int) {
        isRunning = false
        detachListeners()
        stopSelf()
    }

    private fun resolveFirestore(): FirebaseFirestore {
        val app = applicationContext as? RelayDoApplication
        return app?.appContainer?.firestore
            ?: FirebaseFirestore.getInstance(applicationContext.getString(com.example.R.string.firestore_database_id))
    }

    private fun attachListeners(uid: String) {
        if (listeningUid == uid && activityRegistration != null && tasksRegistration != null && groupsRegistration != null) {
            return
        }
        detachListeners()
        listeningUid = uid

        val db = resolveFirestore()

        // 1. Live team membership listener so left-team tasks never re-arm overdue alarms
        groupsRegistration = db.collection("groups")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                serviceScope.launch {
                    val nextGroupIds = snapshot.documents.map { it.id }.toSet()
                    val currentTasks: List<SharedTask>
                    synchronized(stateLock) {
                        activeGroupIds = nextGroupIds
                        groupsLoaded = true
                        currentTasks = latestAssignedTasks
                    }
                    syncAlarmsAndWidgetsLocked(currentTasks, nextGroupIds, loaded = true)
                }
            }

        // 2. Live listener for incoming activity alerts (bounded to cap RAM/cost)
        activityRegistration = db.collection("activity")
            .whereEqualTo("recipientUid", uid)
            .limit(150)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                serviceScope.launch {
                    val events = snapshot.toObjects(
                        ActivityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    RelayDoNotificationManager.seedInitialHistoryIfFirstLaunch(applicationContext, uid, events)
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
            }

        // 3. Live listener for assigned tasks + automatic widget synchronization (bounded to cap RAM/cost)
        tasksRegistration = db.collection("tasks")
            .whereEqualTo("assigneeId", uid)
            .limit(250)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                serviceScope.launch {
                    val tasks = snapshot.toObjects(
                        SharedTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { !it.deleted }
                    val groupIdsSnap: Set<String>
                    val loadedSnap: Boolean
                    synchronized(stateLock) {
                        latestAssignedTasks = tasks
                        groupIdsSnap = activeGroupIds
                        loadedSnap = groupsLoaded
                    }
                    syncAlarmsAndWidgetsLocked(tasks, groupIdsSnap, loadedSnap)
                }
            }
    }

    @Synchronized
    private fun syncAlarmsAndWidgetsLocked(
        tasks: List<SharedTask>,
        groupIds: Set<String>,
        loaded: Boolean
    ) {
        // Wait until team membership loads so left-team tasks never trigger overdue alarms or flicker widgets
        if (!loaded) return
        OverdueReminderScheduler.syncAssignedTasks(
            context = applicationContext,
            assignedTasks = tasks,
            activeGroupIds = groupIds,
            groupsLoaded = true
        )
        OverdueReminderScheduler.checkAndFireDueNow(applicationContext)
        val changed = WidgetSnapshotStore.saveFromAssignedTasks(
            context = applicationContext,
            assignedTasks = tasks,
            activeGroupIds = groupIds,
            groupsLoaded = true,
            teamsCount = groupIds.size
        )
        if (changed) {
            RelayDoWidgetUpdater.updateAll(applicationContext, force = false)
        }
    }

    private fun detachListeners() {
        activityRegistration?.remove()
        activityRegistration = null
        groupsRegistration?.remove()
        groupsRegistration = null
        tasksRegistration?.remove()
        tasksRegistration = null
        groupsLoaded = false
        activeGroupIds = emptySet()
        latestAssignedTasks = emptyList()
        listeningUid = null
    }

    override fun onDestroy() {
        isRunning = false
        detachListeners()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appContext = context.applicationContext
            if (Firebase.auth.currentUser == null) return
            val enabled = (appContext as? RelayDoApplication)
                ?.appContainer
                ?.themePreferencesStore
                ?.state
                ?.value
                ?.liveBackgroundSyncEnabled
                ?: ThemePreferencesStore(appContext).state.value.liveBackgroundSyncEnabled
            if (!enabled) return
            val intent = Intent(appContext, RelayDoLiveSyncService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            isRunning = false
            appContext.stopService(Intent(appContext, RelayDoLiveSyncService::class.java))
        }
    }
}
