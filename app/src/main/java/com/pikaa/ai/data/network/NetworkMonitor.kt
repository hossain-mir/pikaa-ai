package com.pikaa.ai.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn

/**
 * Observes real device network availability via Android's [ConnectivityManager].
 *
 * Uses a single shared upstream [callbackFlow] with [SharingStarted.WhileSubscribed]
 * so multiple ViewModels observing [isOnlineFlow] share ONE OS NetworkCallback instead
 * of registering redundant callbacks (preventing TooManyRequestsException and leaks).
 */
class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun isCurrentlyOnline(): Boolean {
        val cm = connectivityManager ?: return true
        return runCatching {
            val activeNetwork = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }

    val isOnlineFlow: Flow<Boolean> = callbackFlow {
        val cm = connectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        val validatedNetworks = mutableSetOf<Network>()
        val lock = Any()

        fun isValidated(capabilities: NetworkCapabilities?): Boolean =
            capabilities != null &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val online = synchronized(lock) {
                    val caps = runCatching { cm.getNetworkCapabilities(network) }.getOrNull()
                    if (isValidated(caps)) {
                        validatedNetworks.add(network)
                    }
                    validatedNetworks.isNotEmpty() || isCurrentlyOnline()
                }
                trySend(online)
            }

            override fun onLost(network: Network) {
                val online = synchronized(lock) {
                    validatedNetworks.remove(network)
                    if (validatedNetworks.isNotEmpty()) {
                        true
                    } else {
                        val active = runCatching { cm.activeNetwork }.getOrNull()
                        active != null && active != network && isValidated(
                            runCatching { cm.getNetworkCapabilities(active) }.getOrNull()
                        )
                    }
                }
                trySend(online)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val online = synchronized(lock) {
                    if (isValidated(networkCapabilities)) {
                        validatedNetworks.add(network)
                    } else {
                        validatedNetworks.remove(network)
                    }
                    validatedNetworks.isNotEmpty() || isCurrentlyOnline()
                }
                trySend(online)
            }
        }

        runCatching {
            val active = cm.activeNetwork
            if (active != null && isValidated(cm.getNetworkCapabilities(active))) {
                synchronized(lock) { validatedNetworks.add(active) }
            }
        }
        trySend(isCurrentlyOnline())

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        var registered = false
        runCatching {
            cm.registerNetworkCallback(request, callback)
            registered = true
        }.onFailure {
            trySend(true)
        }

        awaitClose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
        .distinctUntilChanged()
        .shareIn(
            scope = monitorScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            replay = 1
        )
}
