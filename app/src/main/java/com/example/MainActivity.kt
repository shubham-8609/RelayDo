package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.RelayFormatters
import com.example.di.AppContainer
import com.example.notifications.BackgroundSyncScheduler
import com.example.notifications.RelayDoLiveSyncService
import com.example.notifications.RelayDoNotificationManager
import com.example.notifications.WorkManagerReminderScheduler
import com.example.ui.RelayDoAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AppAppearanceState
import com.example.ui.theme.RelayDoTheme
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)
    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appContainer = AppContainer(applicationContext)
        val themeStore = appContainer.themePreferencesStore
        RelayDoNotificationManager.ensureChannels(this)
        if (Firebase.auth.currentUser != null) {
            val prefs = themeStore.state.value
            if (prefs.liveBackgroundSyncEnabled) {
                RelayDoLiveSyncService.start(applicationContext)
            }
            WorkManagerReminderScheduler.sync(
                context = applicationContext,
                enabled = prefs.workManagerReminderEnabled,
                intervalHours = prefs.workManagerIntervalHours
            )
            BackgroundSyncScheduler.scheduleNext(applicationContext, delayMs = 30_000L)
        }
        handleIncomingIntent(intent)

        setContent {
            val appearance by themeStore.state.collectAsStateWithLifecycle()
            RelayDoTheme(appearance = appearance) {
                RelayDoRoot(
                    appContainer = appContainer,
                    appearance = appearance,
                    onUpdateAppearance = { transform -> themeStore.update(transform) },
                    onToggleUiSystem = { themeStore.toggleUiDesignSystem() },
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = { pendingInviteCode = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Firebase.auth.currentUser != null && appContainer.themePreferencesStore.state.value.liveBackgroundSyncEnabled) {
            RelayDoLiveSyncService.start(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val dataUri = intent?.data ?: return
        val scheme = dataUri.scheme?.lowercase().orEmpty()
        val host = dataUri.host?.lowercase().orEmpty()
        val path = dataUri.path.orEmpty()
        val isCustomRelayLink = scheme == "relaydo" && host == "join"
        val isWebRelayLink = (scheme == "https" || scheme == "http") &&
            host == "relaydo.app" &&
            path.startsWith("/join", ignoreCase = true)

        if (isCustomRelayLink || isWebRelayLink) {
            val code = RelayFormatters.extractInviteCode(dataUri.toString())
            if (code.length in 6..12) {
                pendingInviteCode = code
            }
        }
    }
}

@Composable
private fun RelayDoRoot(
    appContainer: AppContainer,
    appearance: AppAppearanceState,
    onUpdateAppearance: ((AppAppearanceState) -> AppAppearanceState) -> Unit,
    onToggleUiSystem: () -> Unit,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            pendingInviteCode = pendingInviteCode,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val factory = remember(uid, appContainer) {
                appContainer.provideViewModelFactory(uid)
            }
            val vm: RelayDoViewModel = viewModel(key = uid, factory = factory)
            RelayDoAppShell(
                viewModel = vm,
                appearance = appearance,
                onUpdateAppearance = onUpdateAppearance,
                onToggleUiSystem = onToggleUiSystem,
                pendingInviteCode = pendingInviteCode,
                onConsumeInviteCode = onConsumeInviteCode
            )
        }
    }
}
