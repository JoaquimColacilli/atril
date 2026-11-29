package com.joaquimcolacilli.atril.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class WifiNetworkMonitor(
    context: Context,
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    val network: Flow<Network?> =
        callbackFlow {
            val available = LinkedHashSet<Network>()
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        available += network
                        trySend(network)
                    }

                    override fun onLost(network: Network) {
                        available -= network
                        trySend(available.lastOrNull())
                    }
                }
            trySend(null)
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            connectivity.registerNetworkCallback(request, callback)
            awaitClose { connectivity.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()
}
