package com.joaquimcolacilli.atril.core.data

import com.joaquimcolacilli.atril.core.model.DeviceInfo
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.HostAddress
import com.joaquimcolacilli.atril.core.model.PairRequest
import com.joaquimcolacilli.atril.core.model.PairResponse
import com.joaquimcolacilli.atril.core.model.PairingLink
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Endpoint
import kotlinx.coroutines.withTimeoutOrNull

sealed interface PairingResult {
    data class Paired(
        val host: PairedHost,
    ) : PairingResult

    data object InvalidCode : PairingResult

    data class TooManyAttempts(
        val retryAfterSeconds: Int,
    ) : PairingResult

    data object Unreachable : PairingResult

    data object ForbiddenNetwork : PairingResult

    data object Incompatible : PairingResult

    data object Failed : PairingResult
}

interface PairingGateway {
    suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse>

    suspend fun pair(
        endpoint: Endpoint,
        request: PairRequest,
    ): ApiResult<PairResponse>

    suspend fun unpair(
        endpoint: Endpoint,
        token: String,
    ): ApiResult<Unit>
}

class PairingRepository(
    private val store: HostStore,
    private val device: suspend () -> DeviceInfo,
    private val gateway: () -> PairingGateway,
) {
    suspend fun pair(link: PairingLink): PairingResult {
        val api = gateway()
        val reachable =
            link.addresses.firstOrNull { ip ->
                val hello = withTimeoutOrNull(HELLO_TIMEOUT_MILLIS) { api.hello(Endpoint(ip, link.port)) }
                hello is ApiResult.Success && hello.value.host.id == link.hostId
            } ?: return PairingResult.Unreachable
        val addresses = listOf(reachable) + link.addresses.filter { it != reachable }
        return pair(api, Endpoint(reachable, link.port), link.code, addresses)
    }

    suspend fun pair(
        address: HostAddress,
        code: String,
        pickerApproved: Boolean = false,
    ): PairingResult {
        val api = gateway()
        val endpoint = Endpoint(address.ip, address.port)
        return when (val hello = withTimeoutOrNull(HELLO_TIMEOUT_MILLIS) { api.hello(endpoint) }) {
            is ApiResult.Success -> pair(api, endpoint, code, listOf(address.ip), pickerApproved)
            is ApiResult.Failure -> mapFailure(hello)
            else -> PairingResult.Unreachable
        }
    }

    suspend fun unpair(host: PairedHost) {
        val api = gateway()
        for (ip in host.addresses) {
            val result = withTimeoutOrNull(UNPAIR_TIMEOUT_MILLIS) { api.unpair(Endpoint(ip, host.port), host.token) }
            if (result is ApiResult.Success || result is ApiResult.Failure) return
        }
    }

    private suspend fun pair(
        api: PairingGateway,
        endpoint: Endpoint,
        code: String,
        addresses: List<String>,
        pickerApproved: Boolean = false,
    ): PairingResult =
        when (val result = api.pair(endpoint, PairRequest(code, device()))) {
            is ApiResult.Success -> {
                val host =
                    PairedHost(
                        result.value.host.id,
                        result.value.host.name,
                        addresses,
                        endpoint.port,
                        result.value.token,
                        pickerApproved = pickerApproved,
                    )
                store.save(host)
                PairingResult.Paired(host)
            }

            is ApiResult.Failure -> {
                mapFailure(result)
            }

            is ApiResult.Unreachable -> {
                PairingResult.Unreachable
            }
        }

    private fun mapFailure(failure: ApiResult.Failure): PairingResult =
        when (failure.status) {
            401 -> PairingResult.InvalidCode
            429 -> PairingResult.TooManyAttempts(failure.retryAfterSeconds ?: DEFAULT_RETRY_SECONDS)
            403 -> PairingResult.ForbiddenNetwork
            426 -> PairingResult.Incompatible
            else -> PairingResult.Failed
        }

    private companion object {
        const val HELLO_TIMEOUT_MILLIS = 1_500L
        const val UNPAIR_TIMEOUT_MILLIS = 3_000L
        const val DEFAULT_RETRY_SECONDS = 60
    }
}
