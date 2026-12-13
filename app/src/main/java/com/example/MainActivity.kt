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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.RelayDoRepository
import com.example.data.model.RelayFormatters
import com.example.notifications.RelayDoNotificationManager
import com.example.ui.RelayDoAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RelayDoTheme
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RelayDoNotificationManager.ensureChannels(this)
        handleIncomingIntent(intent)

        setContent {
            RelayDoTheme(dynamicColor = true) {
                RelayDoRoot(
                    pendingInviteCode = pendingInviteCode,
                    onConsumeInviteCode = { pendingInviteCode = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val dataUri = intent?.data ?: return
        if (dataUri.scheme.equals("relaydo", ignoreCase = true) &&
            dataUri.host.equals("join", ignoreCase = true)
        ) {
            val code = RelayFormatters.extractInviteCode(dataUri.toString())
            if (code.length in 6..12) {
                pendingInviteCode = code
            }
        }
    }
}

@Composable
private fun RelayDoRoot(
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
        val appContext = LocalContext.current.applicationContext
        key(uid) {
            val factory = remember(uid) {
                viewModelFactory {
                    initializer {
                        val repo = RelayDoRepository(appContext)
                        RelayDoViewModel(
                            appContext = appContext,
                            repository = repo,
                            currentUserId = uid
                        )
                    }
                }
            }
            val vm: RelayDoViewModel = viewModel(key = uid, factory = factory)
            RelayDoAppShell(
                viewModel = vm,
                pendingInviteCode = pendingInviteCode,
                onConsumeInviteCode = onConsumeInviteCode
            )
        }
    }
}
