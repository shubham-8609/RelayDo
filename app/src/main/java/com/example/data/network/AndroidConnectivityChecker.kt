package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.domain.repository.ConnectivityChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reactive [ConnectivityManager] monitor tracking active internet connectivity across Wi-Fi/cellular
 * and providing immediate synchronous offline detection so UI actions never hang indefinitely.
 */
class AndroidConnectivityChecker(context: Context) : ConnectivityChecker {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isOnline = MutableStateFlow(computeConnected())
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val registered = AtomicBoolean(false)
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _isOnline.value = hasUsableInternet(networkCapabilities)
        }

        override fun onLost(network: Network) {
            _isOnline.value = computeConnected()
        }
    }

    init {
        runCatching {
            val cm = connectivityManager
            if (cm != null && registered.compareAndSet(false, true)) {
                cm.registerDefaultNetworkCallback(networkCallback)
            }
        }.onFailure {
            registered.set(false)
        }
    }

    override fun unregister() {
        if (registered.compareAndSet(true, false)) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        }
    }

    override fun isCurrentlyConnected(): Boolean {
        val connected = computeConnected()
        _isOnline.value = connected
        return connected
    }

    companion object {
        /** One-shot synchronous connectivity check that never registers or leaks a NetworkCallback. */
        fun isConnectedOnce(context: Context): Boolean {
            val cm = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val activeNetwork = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
    }

    private fun computeConnected(): Boolean {
        val cm = connectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return hasUsableInternet(capabilities)
    }

    private fun hasUsableInternet(capabilities: NetworkCapabilities): Boolean {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false
        // Support devices/emulators that don't always report NET_CAPABILITY_VALIDATED
        val hasTransport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) || hasTransport
    }
}
