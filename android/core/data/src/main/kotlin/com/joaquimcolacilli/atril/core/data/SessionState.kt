package com.joaquimcolacilli.atril.core.data

import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.StreamEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
data class PairedHost(
    val id: String,
    val name: String,
    val addresses: List<String>,
    val port: Int,
    val token: String,
    val revoked: Boolean = false,
    val pickerApproved: Boolean = false,
)

sealed interface SessionState {
    data object Starting : SessionState

    data object Unpaired : SessionState

    data class Connecting(
        val host: PairedHost,
        val sinceMillis: Long,
    ) : SessionState

    data class Live(
        val host: PairedHost,
        val endpoint: Endpoint,
        val snapshot: StateSnapshot,
        val lastEventMillis: Long,
        val clockOffsetMillis: Long,
    ) : SessionState

    data class Reconnecting(
        val host: PairedHost,
        val last: StateSnapshot,
        val sinceMillis: Long,
        val clockOffsetMillis: Long,
    ) : SessionState

    data class HostReinstalled(
        val host: PairedHost,
    ) : SessionState

    data class Unauthorized(
        val host: PairedHost,
        val last: StateSnapshot?,
    ) : SessionState

    data class Incompatible(
        val host: PairedHost,
        val hostIsOlder: Boolean,
    ) : SessionState
}

interface HostStore {
    val host: Flow<PairedHost?>

    suspend fun save(host: PairedHost)

    suspend fun clear()
}

interface HostGateway {
    suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse>

    fun events(
        endpoint: Endpoint,
        token: String,
    ): Flow<StreamEvent>
}
