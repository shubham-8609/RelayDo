package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.network.AndroidConnectivityChecker
import com.example.domain.repository.ConnectivityChecker
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val AUTH_SLOW_THRESHOLD_MS = 3_500L
private const val AUTH_TIMEOUT_MS = 20_000L
private const val AUTH_OFFLINE_MSG = "No internet connection. Connect to Wi-Fi or mobile data and try again."
private const val AUTH_TIMEOUT_MSG = "Connection is too slow or timed out. Check your internet and try again."

private suspend fun runAuthWithNetworkGuard(
    context: Context?,
    connectivityChecker: ConnectivityChecker?,
    scope: CoroutineScope,
    onSlowConnection: () -> Unit,
    onAuthError: (String) -> Unit,
    onCancelled: () -> Unit = {},
    defaultErrorMsg: String,
    block: suspend () -> Unit
) {
    val online = when {
        connectivityChecker != null -> connectivityChecker.isCurrentlyConnected()
        context != null -> AndroidConnectivityChecker.isConnectedOnce(context)
        else -> true
    }
    if (!online) {
        onAuthError(AUTH_OFFLINE_MSG)
        return
    }

    val slowJob = scope.launch {
        delay(AUTH_SLOW_THRESHOLD_MS)
        onSlowConnection()
    }
    try {
        withTimeout(AUTH_TIMEOUT_MS) {
            block()
        }
    } catch (_: TimeoutCancellationException) {
        onAuthError(AUTH_TIMEOUT_MSG)
    } catch (_: NoCredentialException) {
        onAuthError("No Google account found on this device. Add one in Android Settings and try again.")
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Sign-in cancelled/dismissed: ${e.message}")
        onCancelled()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", defaultErrorMsg, e)
        onAuthError(e.localizedMessage ?: defaultErrorMsg)
    } finally {
        slowJob.cancel()
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    connectivityChecker: ConnectivityChecker? = null
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val online = connectivityChecker?.isCurrentlyConnected()
        ?: AndroidConnectivityChecker.isConnectedOnce(context)
    if (!online) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            withTimeout(8_000L) {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                onUnauthenticated()
            } else {
                throw e
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    onSlowConnection: () -> Unit = {},
    connectivityChecker: ConnectivityChecker? = null
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        runAuthWithNetworkGuard(
            context = context,
            connectivityChecker = connectivityChecker,
            scope = scope,
            onSlowConnection = onSlowConnection,
            onAuthError = onAuthError,
            onCancelled = onAuthCancelled,
            defaultErrorMsg = "Sign in failed"
        ) {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned")
            }
        }
    }
}

fun performSignOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    beforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
