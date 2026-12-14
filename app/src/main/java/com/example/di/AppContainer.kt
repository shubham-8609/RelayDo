package com.example.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.RelayDoRepository
import com.example.domain.repository.TaskBoardRepository
import com.example.ui.theme.ThemePreferencesStore
import com.example.ui.viewmodel.RelayDoViewModel

/**
 * Lightweight manual Dependency Injection container for RelayDo.
 *
 * Owns application-scoped collaborators ([themePreferencesStore] and
 * [taskBoardRepository]) and constructs user-scoped [ViewModelProvider.Factory]
 * instances without heavy reflection or codegen frameworks.
 */
class AppContainer(appContext: Context) {

    private val applicationContext: Context = appContext.applicationContext

    val themePreferencesStore: ThemePreferencesStore by lazy {
        ThemePreferencesStore(applicationContext)
    }

    val taskBoardRepository: TaskBoardRepository by lazy {
        RelayDoRepository(applicationContext)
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
