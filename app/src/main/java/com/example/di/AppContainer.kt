package com.example.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.RelayDoRepository
import com.example.domain.repository.TaskBoardRepository
import com.example.ui.theme.ThemePreferencesStore
import com.example.ui.viewmodel.RelayDoViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

/**
 * Lightweight manual Dependency Injection container for RelayDo.
 *
 * Configures the dedicated named Cloud Firestore instance once with a 100 MB
 * persistent offline disk cache and constructs user-scoped ViewModel factories.
 */
class AppContainer(appContext: Context) {

    private val applicationContext: Context = appContext.applicationContext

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

    val taskBoardRepository: TaskBoardRepository by lazy {
        RelayDoRepository(firestore)
    }

    fun provideViewModelFactory(userId: String): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RelayDoViewModel(
                appContext = applicationContext,
                repository = taskBoardRepository,
                currentUserId = userId
            )
        }
    }
}
