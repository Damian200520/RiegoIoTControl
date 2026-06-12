package com.example.controladoriotderiegoadistancia

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Represents the current network connectivity status as observed
 * from the Android OS ConnectivityManager subsystem.
 */
enum class NetworkStatus {
    /** Device has an active network connection with internet capability. */
    AVAILABLE,
    /** No network connection is available. */
    UNAVAILABLE,
    /** The current network connection is in the process of being lost. */
    LOSING,
    /** The network connection has been fully lost. */
    LOST
}

/**
 * Observes real-time network connectivity changes using the Android OS
 * ConnectivityManager API (android.net.ConnectivityManager).
 *
 * Architecture bridge: Android OS -> ConnectivityManager -> NetworkCallback -> StateFlow -> ViewModel -> UI.
 *
 * The ConnectivityManager callbacks execute on a system binder thread managed by the OS kernel.
 * We use [MutableStateFlow] for thread-safe, lock-free state propagation to the UI layer,
 * avoiding the need for explicit synchronization primitives.
 *
 * Thermal & efficiency benefit: By monitoring connectivity status, the app avoids dispatching
 * network I/O commands when there is no active connection. This prevents unnecessary wake-ups
 * of the cellular/Wi-Fi radio hardware, reducing SoC power draw and mitigating thermal throttling
 * on sustained usage scenarios.
 */
class ConnectivityObserver(context: Context) {

    // Obtain the system-level ConnectivityManager service from the Android framework.
    // This is the OS-level bridge that communicates with the Linux kernel's netlink subsystem.
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val callbackLock = Any()
    private var isRegistered = false

    // Thread-safe mutable state holder. MutableStateFlow is backed by an atomic compare-and-set
    // operation, making it safe to update from the binder thread without locks.
    private val _networkStatus = MutableStateFlow(currentNetworkStatus())

    /** Publicly exposed read-only flow for collectors (ViewModel/UI layer). */
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    // NetworkCallback receives events from the OS whenever the network state changes.
    // These callbacks are dispatched on a ConnectivityThread managed by the Android framework.
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {

        /** Called when a network satisfying the request becomes available. */
        override fun onAvailable(network: Network) {
            _networkStatus.value = NetworkStatus.AVAILABLE
        }

        /** Called when the network is about to be lost (e.g., switching from Wi-Fi to cellular). */
        override fun onLosing(network: Network, maxMsToLive: Int) {
            _networkStatus.value = NetworkStatus.LOSING
        }

        /** Called when the network has been fully disconnected. */
        override fun onLost(network: Network) {
            _networkStatus.value = NetworkStatus.LOST
        }

        /** Called when no network is available that satisfies the request. */
        override fun onUnavailable() {
            _networkStatus.value = NetworkStatus.UNAVAILABLE
        }
    }

    /**
     * Registers the network callback with the OS. Should be called when the app
     * enters the foreground (onStart/onResume) to begin monitoring connectivity.
     *
     * The [NetworkRequest] specifies NET_CAPABILITY_INTERNET, meaning we only care
     * about networks that can reach the public internet (required for IoT server communication).
     */
    fun start() {
        synchronized(callbackLock) {
            _networkStatus.value = currentNetworkStatus()
            if (isRegistered) return

            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            try {
                connectivityManager.registerNetworkCallback(request, networkCallback)
                isRegistered = true
            } catch (_: SecurityException) {
                // Gracefully handle missing ACCESS_NETWORK_STATE permission.
                _networkStatus.value = NetworkStatus.UNAVAILABLE
            }
        }
    }

    /**
     * Unregisters the network callback from the OS. Should be called when the app
     * enters the background (onStop/onPause) to release system resources and prevent
     * memory leaks from dangling callback references held by the ConnectivityManager.
     *
     * Releasing callbacks in background is critical for OOM prevention:
     * the OS may otherwise keep the app's process alive to deliver callbacks,
     * increasing the likelihood of the OOM Killer targeting our process.
     */
    fun stop() {
        synchronized(callbackLock) {
            if (!isRegistered) return

            try {
                connectivityManager.unregisterNetworkCallback(networkCallback)
            } catch (_: IllegalArgumentException) {
                // Safely ignore if Android already unregistered the callback.
            } finally {
                isRegistered = false
                _networkStatus.value = currentNetworkStatus()
            }
        }
    }

    private fun currentNetworkStatus(): NetworkStatus {
        val activeNetwork = connectivityManager.activeNetwork ?: return NetworkStatus.UNAVAILABLE
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return NetworkStatus.UNAVAILABLE
        return if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            NetworkStatus.AVAILABLE
        } else {
            NetworkStatus.UNAVAILABLE
        }
    }
}
