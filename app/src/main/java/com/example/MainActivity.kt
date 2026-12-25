package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.SavedStateRegistryOwner
import com.example.di.AppContainer
import com.example.domain.model.RelayFormatters
import com.example.integrations.share.ShareDraftStore
import com.example.integrations.share.ShareRelayActivity
import com.example.notifications.RelayDoNotificationManager
import com.example.ui.RelayDoAppShell
import com.example.ui.components.RelaySplashOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.RelayDoTheme
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)
    private var pendingTaskId by mutableStateOf<String?>(null)
    private var pendingTargetTab by mutableStateOf<String?>(null)
    private var pendingOpenAssign by mutableStateOf(false)
    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) {
            pendingInviteCode = savedInstanceState.getString(KEY_PENDING_INVITE)
            pendingTaskId = savedInstanceState.getString(KEY_PENDING_TASK_ID)
            pendingTargetTab = savedInstanceState.getString(KEY_PENDING_TARGET_TAB)
            pendingOpenAssign = savedInstanceState.getBoolean(KEY_PENDING_OPEN_ASSIGN, false)
        }
        appContainer = (applicationContext as? RelayDoApplication)?.appContainer
            ?: AppContainer(applicationContext)
        val themeStore = appContainer.themePreferencesStore
        RelayDoNotificationManager.ensureChannels(this)
        lifecycleScope.launch(Dispatchers.IO) {
            ShareDraftStore.hydrate(applicationContext)
        }
        handleIncomingIntent(intent)

        setContent {
            val appearance by themeStore.state.collectAsStateWithLifecycle()
            RelayDoTheme(appearance = appearance) {
                RelayDoRoot(
                    appContainer = appContainer,
                    appearance = appearance,
                    onUpdateAppearance = { transform -> themeStore.update(transform) },
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = { pendingInviteCode = null },
                    pendingTaskId = pendingTaskId,
                    pendingTargetTab = pendingTargetTab,
                    onConsumeNotificationTarget = {
                        pendingTaskId = null
                        pendingTargetTab = null
                    },
                    pendingOpenAssign = pendingOpenAssign,
                    onConsumeOpenAssign = { pendingOpenAssign = false }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PENDING_INVITE, pendingInviteCode)
        outState.putString(KEY_PENDING_TASK_ID, pendingTaskId)
        outState.putString(KEY_PENDING_TARGET_TAB, pendingTargetTab)
        outState.putBoolean(KEY_PENDING_OPEN_ASSIGN, pendingOpenAssign)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val notifTaskId = intent.getStringExtra(RelayDoNotificationManager.EXTRA_TASK_ID)
        val notifTab = intent.getStringExtra(RelayDoNotificationManager.EXTRA_TARGET_TAB)
        if (!notifTaskId.isNullOrBlank()) {
            pendingTaskId = notifTaskId
        }
        if (!notifTab.isNullOrBlank()) {
            pendingTargetTab = notifTab
        }
        if (intent.getBooleanExtra(RelayDoNotificationManager.EXTRA_OPEN_ASSIGN, false)) {
            pendingOpenAssign = true
        }
        if (intent.getBooleanExtra(ShareRelayActivity.EXTRA_HAS_SHARE_DRAFT, false)) {
            lifecycleScope.launch(Dispatchers.IO) {
                ShareDraftStore.hydrate(applicationContext)
            }
            pendingOpenAssign = true
        }

        val dataUri = intent.data ?: return
        val scheme = dataUri.scheme?.lowercase().orEmpty()
        val host = dataUri.host?.lowercase().orEmpty()
        if (scheme == "relaydo" && host == "join") {
            val code = RelayFormatters.extractInviteCode(dataUri.toString())
            if (code.length in 6..12) {
                pendingInviteCode = code
            }
        }
    }

    companion object {
        private const val KEY_PENDING_INVITE = "pending_invite_code"
        private const val KEY_PENDING_TASK_ID = "pending_task_id"
        private const val KEY_PENDING_TARGET_TAB = "pending_target_tab"
        private const val KEY_PENDING_OPEN_ASSIGN = "pending_open_assign"
    }
}

@Composable
private fun RelayDoRoot(
    appContainer: AppContainer,
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit,
    pendingTaskId: String?,
    pendingTargetTab: String?,
    onConsumeNotificationTarget: () -> Unit,
    pendingOpenAssign: Boolean,
    onConsumeOpenAssign: () -> Unit
) {
    val sessionHolder: RelaySessionViewModelHolder = viewModel()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    DisposableEffect(sessionHolder) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            if (nextUser == null || (sessionHolder.activeUid != null && sessionHolder.activeUid != nextUser.uid)) {
                sessionHolder.clearSession()
            }
            currentUser = nextUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val signedInUser = currentUser
        if (signedInUser == null) {
            AuthScreen(
                pendingInviteCode = pendingInviteCode,
                connectivityChecker = appContainer.connectivityChecker,
                onAuthSuccess = {
                    val user = Firebase.auth.currentUser
                    if (user != null && sessionHolder.activeUid != user.uid) {
                        sessionHolder.clearSession()
                    }
                    currentUser = user
                }
            )
        } else {
            val uid = signedInUser.uid
            val hostOwner = LocalViewModelStoreOwner.current
            val hostExtras = remember(hostOwner) {
                val base = (hostOwner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
                    ?: CreationExtras.Empty
                MutableCreationExtras(base).apply {
                    (hostOwner as? SavedStateRegistryOwner)?.let {
                        set(SAVED_STATE_REGISTRY_OWNER_KEY, it)
                    }
                    if (hostOwner != null) {
                        set(VIEW_MODEL_STORE_OWNER_KEY, hostOwner)
                    }
                }
            }
            val sessionOwner = remember(uid, sessionHolder) {
                sessionHolder.ownerFor(uid)
            }
            val sessionEpoch = sessionHolder.sessionEpoch
            key(uid, sessionEpoch) {
                val factory = remember(uid, appContainer) {
                    appContainer.provideViewModelFactory(uid)
                }
                val vm: RelayDoViewModel = viewModel(
                    viewModelStoreOwner = sessionOwner,
                    key = "${uid}_$sessionEpoch",
                    factory = factory,
                    extras = hostExtras
                )
                RelayDoAppShell(
                    viewModel = vm,
                    appearance = appearance,
                    onUpdateAppearance = { transform -> vm.updateAppearance(transform) },
                    calendarStore = appContainer.calendarPreferencesStore,
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = onConsumeInviteCode,
                    pendingTaskId = pendingTaskId,
                    pendingTargetTab = pendingTargetTab,
                    onConsumeNotificationTarget = onConsumeNotificationTarget,
                    pendingOpenAssign = pendingOpenAssign,
                    onConsumeOpenAssign = onConsumeOpenAssign,
                    onBeforeSignOut = {
                        currentUser = null
                        sessionHolder.clearSession()
                    }
                )
            }
        }

        if (showSplash) {
            RelaySplashOverlay(onFinished = { showSplash = false })
        }
    }
}

/**
 * Retains the signed-in user's ViewModelStore across configuration changes while allowing
 * immediate disposal of [RelayDoViewModel] (and all active Firestore snapshot listeners) on sign-out,
 * without touching AndroidX internal ViewModels hosted by [ComponentActivity].
 */
class RelaySessionViewModelHolder : ViewModel() {
    var activeUid: String? = null
        private set
    var sessionEpoch by mutableStateOf(0)
        private set

    private var sessionStore = ViewModelStore()

    fun ownerFor(uid: String): ViewModelStoreOwner {
        if (activeUid != uid) {
            sessionStore.clear()
            activeUid = uid
        }
        val currentStore = sessionStore
        return object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = currentStore
        }
    }

    fun clearSession() {
        sessionStore.clear()
        activeUid = null
        sessionEpoch += 1
    }

    override fun onCleared() {
        sessionStore.clear()
        super.onCleared()
    }
}
