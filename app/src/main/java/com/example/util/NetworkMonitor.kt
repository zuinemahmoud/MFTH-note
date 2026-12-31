package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.concurrent.ConcurrentHashMap

/**
 * Observe en temps réel l'état réseau (Wi-Fi, données mobiles, Ethernet, VPN, hotspot/LAN)
 * de manière thread-safe sans bloquer à tort les réseaux locaux ou VPN.
 */
class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun isCurrentlyOnline(): Boolean {
        return runCatching {
            val cm = connectivityManager ?: return true
            val network = cm.activeNetwork ?: return hasAnyConnectedTransport(cm)
            val caps = cm.getNetworkCapabilities(network) ?: return hasAnyConnectedTransport(cm)
            isUsableNetwork(caps) || hasAnyConnectedTransport(cm)
        }.onFailure {
            AppErrorLog.record("NetworkMonitor", "Vérification réseau impossible", it, ErrorSeverity.WARNING)
        }.getOrDefault(true)
    }

    @Suppress("DEPRECATION")
    private fun hasAnyConnectedTransport(cm: ConnectivityManager): Boolean {
        return runCatching {
            cm.allNetworks.any { net ->
                val c = cm.getNetworkCapabilities(net) ?: return@any false
                isUsableNetwork(c)
            }
        }.getOrDefault(false)
    }

    private fun isUsableNetwork(caps: NetworkCapabilities): Boolean {
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_USB)
    }

    val isOnlineFlow: Flow<Boolean> = callbackFlow {
        val cm = connectivityManager
        if (cm == null) {
            trySend(true)
            awaitClose { }
            return@callbackFlow
        }

        val activeNetworks = ConcurrentHashMap.newKeySet<Network>()
        trySend(isCurrentlyOnline())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activeNetworks.add(network)
                trySend(true)
            }

            override fun onLost(network: Network) {
                activeNetworks.remove(network)
                trySend(activeNetworks.isNotEmpty() || isCurrentlyOnline())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (isUsableNetwork(networkCapabilities)) {
                    activeNetworks.add(network)
                } else {
                    activeNetworks.remove(network)
                }
                trySend(activeNetworks.isNotEmpty() || isCurrentlyOnline())
            }
        }

        val request = NetworkRequest.Builder().build()

        runCatching { cm.registerNetworkCallback(request, callback) }
            .onFailure {
                AppErrorLog.record("NetworkMonitor", "Échec enregistrement NetworkCallback", it, ErrorSeverity.WARNING)
                trySend(isCurrentlyOnline())
            }

        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()
}
