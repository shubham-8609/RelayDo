package com.example.domain.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Platform-agnostic network reachability contract for blocking hanging writes
 * when offline and observing connectivity state across UI & ViewModels.
 */
interface ConnectivityChecker {
    val isOnline: StateFlow<Boolean>
    fun isCurrentlyConnected(): Boolean
    fun unregister() {}
}

class AlwaysOnlineConnectivityChecker : ConnectivityChecker {
    override val isOnline: StateFlow<Boolean> = MutableStateFlow(true)
    override fun isCurrentlyConnected(): Boolean = true
}
