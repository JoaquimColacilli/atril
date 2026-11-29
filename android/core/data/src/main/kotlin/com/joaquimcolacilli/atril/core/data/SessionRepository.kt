package com.joaquimcolacilli.atril.core.data

import com.joaquimcolacilli.atril.core.model.PROTOCOL_VERSION
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Backoff
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.StreamEvent
import com.joaquimcolacilli.atril.core.network.StreamFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRepository(
    private val hosts: HostStore,
    private val networks: Flow<Any?>,
    private val gateways: (Any?) -> HostGateway,
    private val monotonicMillis: () -> Long,
    private val wallMillis: () -> Long,
    scope: CoroutineScope,
) {
    private val lastSnapshot = AtomicReference<StateSnapshot?>(null)
    private val clock = HostClock()

    val state: StateFlow<SessionState> =
        hosts.host
            .distinctUntilChanged()
            .flatMapLatest { host ->
                when {
                    host == null -> {
                        flowOf(SessionState.Unpaired)
                    }

                    host.revoked -> {
                        flowOf(SessionState.Unauthorized(host, lastFor(host)))
                    }

                    else -> {
                        networks.distinctUntilChanged().flatMapLatest { network ->
                            session(host, gateways(network))
                        }
                    }
                }
            }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SessionState.Starting)

    suspend fun forget() {
        lastSnapshot.set(null)
        hosts.clear()
    }

    private fun lastFor(host: PairedHost): StateSnapshot? = lastSnapshot.get()?.takeIf { it.host.id == host.id }

    private fun session(
        host: PairedHost,
        gateway: HostGateway,
    ): Flow<SessionState> =
        channelFlow {
            val backoff = Backoff()
            val started = monotonicMillis()
            var disconnectedSince = started
            while (true) {
                val last = lastFor(host)
                send(
                    if (last == null) {
                        SessionState.Connecting(host, started)
                    } else {
                        SessionState.Reconnecting(host, last, disconnectedSince, clock.offsetMillis)
                    },
                )
                when (val resolution = resolve(host, gateway)) {
                    Resolution.Reinstalled -> {
                        send(SessionState.HostReinstalled(host))
                        return@channelFlow
                    }

                    is Resolution.Incompatible -> {
                        send(SessionState.Incompatible(host, hostIsOlder = resolution.hostIsOlder))
                        return@channelFlow
                    }

                    Resolution.Unreachable -> {
                        delay(backoff.next())
                    }

                    is Resolution.Found -> {
                        when (val outcome = stream(host, gateway, resolution.endpoint, backoff, this)) {
                            Outcome.Unauthorized -> {
                                hosts.save(host.copy(revoked = true, token = ""))
                                return@channelFlow
                            }

                            Outcome.HostOutdated, Outcome.AppOutdated -> {
                                send(SessionState.Incompatible(host, hostIsOlder = outcome == Outcome.HostOutdated))
                                return@channelFlow
                            }

                            Outcome.Lost, Outcome.Dropped -> {
                                if (outcome == Outcome.Dropped) disconnectedSince = monotonicMillis()
                                delay(backoff.next())
                            }
                        }
                    }
                }
            }
        }

    private suspend fun resolve(
        host: PairedHost,
        gateway: HostGateway,
    ): Resolution {
        var reinstalled = false
        for (ip in host.addresses) {
            val endpoint = Endpoint(ip, host.port)
            val hello = withTimeoutOrNull(HELLO_TIMEOUT_MILLIS) { gateway.hello(endpoint) }
            if (hello is ApiResult.Success) {
                val answer = hello.value
                if (answer.host.id == host.id) {
                    return when {
                        answer.minProtocol > PROTOCOL_VERSION -> Resolution.Incompatible(hostIsOlder = false)
                        answer.protocol < PROTOCOL_VERSION -> Resolution.Incompatible(hostIsOlder = true)
                        else -> Resolution.Found(endpoint)
                    }
                }
                reinstalled = true
            }
        }
        return if (reinstalled) Resolution.Reinstalled else Resolution.Unreachable
    }

    private suspend fun stream(
        host: PairedHost,
        gateway: HostGateway,
        endpoint: Endpoint,
        backoff: Backoff,
        out: ProducerScope<SessionState>,
    ): Outcome {
        var first = true
        var delivered = false
        var lastRevision = Long.MIN_VALUE
        var current: StateSnapshot? = null
        return try {
            gateway.events(endpoint, host.token).collect { event ->
                when (event) {
                    StreamEvent.Opened -> {
                        backoff.reset()
                    }

                    StreamEvent.Ping -> {
                        current?.let {
                            out.send(
                                SessionState.Live(host, endpoint, it, monotonicMillis(), clock.offsetMillis),
                            )
                        }
                    }

                    is StreamEvent.State -> {
                        val snapshot = event.snapshot
                        if (first || snapshot.revision > lastRevision) {
                            hostMillis(snapshot)?.let { clock.record(it, wallMillis(), first) }
                            first = false
                            delivered = true
                            lastRevision = snapshot.revision
                            current = snapshot
                            lastSnapshot.set(snapshot)
                            out.send(SessionState.Live(host, endpoint, snapshot, monotonicMillis(), clock.offsetMillis))
                        }
                    }
                }
            }
            if (delivered) Outcome.Dropped else Outcome.Lost
        } catch (failure: StreamFailure) {
            when {
                failure.status == UNAUTHORIZED -> Outcome.Unauthorized
                failure.status == UPGRADE_REQUIRED -> Outcome.HostOutdated
                failure.problemType == StreamFailure.UNREADABLE_STATE -> Outcome.AppOutdated
                delivered -> Outcome.Dropped
                else -> Outcome.Lost
            }
        }
    }

    private fun hostMillis(snapshot: StateSnapshot): Long? =
        runCatching {
            Instant.parse(snapshot.hostTime).toEpochMilliseconds()
        }.getOrNull()

    private sealed interface Resolution {
        data class Found(
            val endpoint: Endpoint,
        ) : Resolution

        data object Unreachable : Resolution

        data object Reinstalled : Resolution

        data class Incompatible(
            val hostIsOlder: Boolean,
        ) : Resolution
    }

    private enum class Outcome {
        Lost,
        Dropped,
        Unauthorized,
        HostOutdated,
        AppOutdated,
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val HELLO_TIMEOUT_MILLIS = 1_500L
        const val UNAUTHORIZED = 401
        const val UPGRADE_REQUIRED = 426
    }
}
