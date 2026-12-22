package com.example.domain.repository

import com.example.ui.theme.AppAppearanceState
import kotlinx.coroutines.flow.StateFlow

interface AppearanceStore {
    val state: StateFlow<AppAppearanceState>
    fun update(transform: (AppAppearanceState) -> AppAppearanceState)
}
