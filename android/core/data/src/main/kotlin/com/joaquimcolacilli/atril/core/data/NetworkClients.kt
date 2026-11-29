package com.joaquimcolacilli.atril.core.data

import android.net.Network
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.PairRequest
import com.joaquimcolacilli.atril.core.model.PairResponse
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.AtrilApi
import com.joaquimcolacilli.atril.core.network.AtrilClients
import com.joaquimcolacilli.atril.core.network.AtrilHttp
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.StateStream
import com.joaquimcolacilli.atril.core.network.StreamEvent
import com.joaquimcolacilli.atril.core.network.WifiNetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import okhttp3.Call
import java.util.concurrent.ConcurrentHashMap

class NetworkClients(
    monitor: WifiNetworkMonitor,
    scope: CoroutineScope,
) {
    private val cache = ConcurrentHashMap<Any, AtrilClients>()

    val current: StateFlow<AtrilClients> =
        monitor.network.map(::forNetwork).stateIn(scope, SharingStarted.Eagerly, forNetwork(null))

    val images: Call.Factory = Call.Factory { request -> current.value.images.newCall(request) }

    fun forNetwork(network: Network?): AtrilClients =
        cache.getOrPut(network ?: DEFAULT) {
            AtrilHttp.clients(network?.socketFactory)
        }

    private companion object {
        val DEFAULT = Any()
    }
}

class NetworkHostGateway(
    clients: AtrilClients,
) : HostGateway {
    private val api = AtrilApi(clients.api)
    private val stream = StateStream(clients.stream)

    override suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse> = api.hello(endpoint)

    override fun events(
        endpoint: Endpoint,
        token: String,
    ): Flow<StreamEvent> = stream.events(endpoint, token)
}

class NetworkPairingGateway(
    clients: AtrilClients,
) : PairingGateway {
    private val api = AtrilApi(clients.api)

    override suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse> = api.hello(endpoint)

    override suspend fun pair(
        endpoint: Endpoint,
        request: PairRequest,
    ): ApiResult<PairResponse> = api.pair(endpoint, request)

    override suspend fun unpair(
        endpoint: Endpoint,
        token: String,
    ): ApiResult<Unit> = api.unpair(endpoint, token)
}
