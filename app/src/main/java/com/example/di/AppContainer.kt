package com.example.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.RelayDoRepository
import com.example.data.logging.RelayDiagnostics
import com.example.data.network.AndroidConnectivityChecker
import com.example.domain.coroutines.DefaultRelayDispatchers
import com.example.domain.coroutines.RelayDispatchers
import com.example.domain.repository.AppearanceStore
import com.example.domain.repository.BackgroundAlertCoordinator
import com.example.domain.repository.ConnectivityChecker
import com.example.domain.repository.TaskBoardRepository
import com.example.integrations.calendar.CalendarPreferencesStore
import com.example.notifications.AndroidBackgroundAlertCoordinator
import com.example.ui.theme.ThemePreferencesStore
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Application-scoped dependency injection container for RelayDo.
 */
class AppContainer(appContext: Context) {

    private val applicationContext: Context = appContext.applicationContext

    val dispatchers: RelayDispatchers = DefaultRelayDispatchers

    val applicationScope: CoroutineScope by lazy {
        CoroutineScope(
            SupervisorJob() +
                dispatchers.io +
                CoroutineExceptionHandler { _, t ->
                    RelayDiagnostics.recordError("AppContainer", "Unhandled background error", t)
                }
        )
    }

    val firestore: FirebaseFirestore by lazy {
        val dbId = applicationContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId).apply {
            runCatching {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(100L * 1024L * 1024L)
                            .build()
                    )
                    .build()
            }
        }
    }

    val themePreferencesStore: ThemePreferencesStore by lazy {
        ThemePreferencesStore(applicationContext)
    }

    val calendarPreferencesStore: CalendarPreferencesStore by lazy {
        CalendarPreferencesStore(applicationContext)
    }

    val taskBoardRepository: TaskBoardRepository by lazy {
        RelayDoRepository(db = firestore, dispatchers = dispatchers)
    }

    val alertCoordinator: BackgroundAlertCoordinator by lazy {
        AndroidBackgroundAlertCoordinator(
            context = applicationContext,
            dispatchers = dispatchers,
            applicationScope = applicationScope
        )
    }

    val connectivityChecker: ConnectivityChecker by lazy {
        AndroidConnectivityChecker(applicationContext)
    }

    fun provideViewModelFactory(
        userId: String,
        overrideRepository: TaskBoardRepository = taskBoardRepository,
        overrideAppearanceStore: AppearanceStore = themePreferencesStore,
        overrideCoordinator: BackgroundAlertCoordinator = alertCoordinator,
        overrideConnectivityChecker: ConnectivityChecker = connectivityChecker
    ): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RelayDoViewModel(
                repository = overrideRepository,
                appearanceStore = overrideAppearanceStore,
                alertCoordinator = overrideCoordinator,
                currentUserId = userId,
                connectivityChecker = overrideConnectivityChecker,
                dispatchers = dispatchers,
                savedStateHandle = createSavedStateHandle()
            )
        }
    }
}
