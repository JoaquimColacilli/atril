package com.joaquimcolacilli.atril.core.data

import app.cash.turbine.test
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.HostInfo
import com.joaquimcolacilli.atril.core.model.PairingInfo
import com.joaquimcolacilli.atril.core.model.PowerPointStatus
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.StreamEvent
import com.joaquimcolacilli.atril.core.network.StreamFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRepositoryTest {
    @Test
    fun withoutAPairedHostIsUnpaired() =
        runTest {
            val fixture = Fixture(this, host = null)

            fixture.repository.state.test {
                assertEquals(SessionState.Unpaired, awaitState())
            }
        }

    @Test
    fun firstStateIsLiveAndDuplicatesAreIgnored() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                assertTrue(awaitState() is SessionState.Connecting)
                val stream = fixture.gateway.connections.receive()
                stream.send(StreamEvent.Opened)
                stream.send(StreamEvent.State(snapshot(revision = 42)))
                assertEquals(42L, (awaitItem() as SessionState.Live).snapshot.revision)
                stream.send(StreamEvent.State(snapshot(revision = 42)))
                stream.send(StreamEvent.State(snapshot(revision = 43)))
                assertEquals(43L, (awaitItem() as SessionState.Live).snapshot.revision)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun lostStreamReconnectsWithTheLastSlideAndAcceptsALowerRevision() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                val first = fixture.gateway.connections.receive()
                first.send(StreamEvent.State(snapshot(revision = 42)))
                awaitState()
                first.close(StreamFailure(null, null, IOException("wifi")))
                val reconnecting = awaitItem() as SessionState.Reconnecting
                assertEquals(42L, reconnecting.last.revision)
                val second = fixture.gateway.connections.receive()
                second.send(StreamEvent.State(snapshot(revision = 3)))
                assertEquals(3L, (awaitItem() as SessionState.Live).snapshot.revision)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun unauthorizedForgetsTheToken() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                fixture.gateway.connections
                    .receive()
                    .close(StreamFailure(401, "urn:atril:problem:unauthorized", null))
                assertTrue(awaitState() is SessionState.Unauthorized)
                assertTrue(
                    fixture.store.host.value!!
                        .revoked,
                )
                assertEquals(
                    "",
                    fixture.store.host.value!!
                        .token,
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun incompatibleProtocolStopsReconnecting() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                fixture.gateway.connections.receive().close(
                    StreamFailure(426, "urn:atril:problem:incompatible-protocol", null),
                )
                assertTrue(awaitState() is SessionState.Incompatible)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anotherHostAtTheSavedAddressMeansAtrilWasReinstalled() =
        runTest {
            val fixture = Fixture(this, helloId = "h_ffffffffffffffff")

            fixture.repository.state.test {
                awaitState()
                assertTrue(awaitState() is SessionState.HostReinstalled)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aNewWifiNetworkReconnectsAtOnce() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                val first = fixture.gateway.connections.receive()
                first.send(StreamEvent.State(snapshot(revision = 7)))
                awaitState()
                fixture.network.value = "wifi-2"
                val reconnected = fixture.gateway.connections.receive()
                assertEquals("wifi-2", fixture.gateway.lastNetwork)
                reconnected.send(StreamEvent.State(snapshot(revision = 8)))
                assertEquals(8L, expectMostRecentLive().snapshot.revision)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anEqualHostEmittedAgainDoesNotReconnect() =
        runTest {
            val store = ReplayingHostStore(PAIRED)
            val fixture = Fixture(this, hosts = store)

            fixture.repository.state.test {
                awaitState()
                val first = fixture.gateway.connections.receive()
                first.send(StreamEvent.State(snapshot(revision = 1)))
                awaitState()
                store.emit(PAIRED.copy())
                testScheduler.advanceTimeBy(5_000)
                assertTrue(
                    fixture.gateway.connections
                        .tryReceive()
                        .isFailure,
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun aHostThatNeedsANewerAppAsksToUpdateTheApp() =
        runTest {
            val fixture = Fixture(this, minProtocol = 2)

            fixture.repository.state.test {
                assertTrue(awaitState() is SessionState.Connecting)
                assertEquals(SessionState.Incompatible(PAIRED, hostIsOlder = false), awaitState())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun failedRetriesKeepTheTimeTheConnectionWasLost() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                val first = fixture.gateway.connections.receive()
                first.send(StreamEvent.State(snapshot(revision = 1)))
                awaitState()
                testScheduler.advanceTimeBy(10_000)
                first.close(StreamFailure(null, null, IOException("lost")))
                assertTrue(awaitItem() is SessionState.Reconnecting)
                val second = fixture.gateway.connections.receive()
                second.close(StreamFailure(503, null, null))
                testScheduler.advanceTimeBy(1_100)
                fixture.gateway.connections.receive()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun anUnreadableStateAsksToUpdateTheApp() =
        runTest {
            val fixture = Fixture(this)

            fixture.repository.state.test {
                awaitState()
                fixture.gateway.connections
                    .receive()
                    .close(StreamFailure(null, StreamFailure.UNREADABLE_STATE, null))
                assertEquals(SessionState.Incompatible(PAIRED, hostIsOlder = false), awaitState())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun hostClockUsesTheMedianAndSkipsTheFirstStateOfEachConnection() {
        val clock = HostClock()

        clock.record(hostTimeMillis = 10_000, receivedAtMillis = 0, firstOfConnection = true)
        clock.record(hostTimeMillis = 1_100, receivedAtMillis = 1_000, firstOfConnection = false)
        clock.record(hostTimeMillis = 2_300, receivedAtMillis = 2_000, firstOfConnection = false)
        clock.record(hostTimeMillis = 2_800, receivedAtMillis = 3_000, firstOfConnection = false)

        assertEquals(100L, clock.offsetMillis)
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<SessionState>.awaitState(): SessionState {
        var item = awaitItem()
        while (item is SessionState.Starting) item = awaitItem()
        return item
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<SessionState>.expectMostRecentLive(): SessionState.Live {
        var item = awaitItem()
        while (item !is SessionState.Live) item = awaitItem()
        return item
    }

    private class Fixture(
        scope: TestScope,
        host: PairedHost? = PAIRED,
        helloId: String = PAIRED.id,
        minProtocol: Int = 1,
        hosts: HostStore? = null,
    ) {
        val store = FakeHostStore(host)
        val network = MutableStateFlow<String?>("wifi-1")
        val gateway = FakeGateway(helloId, minProtocol)
        val repository =
            SessionRepository(
                hosts = hosts ?: store,
                networks = network,
                gateways = { key -> gateway.also { it.lastNetwork = key as String? } },
                monotonicMillis = { scope.testScheduler.currentTime },
                wallMillis = { scope.testScheduler.currentTime },
                scope = scope.backgroundScope,
            )
    }

    private class FakeHostStore(
        initial: PairedHost?,
    ) : HostStore {
        override val host = MutableStateFlow(initial)

        override suspend fun save(host: PairedHost) {
            this.host.value = host
        }

        override suspend fun clear() {
            host.value = null
        }
    }

    private class ReplayingHostStore(
        initial: PairedHost,
    ) : HostStore {
        private val flow = MutableSharedFlow<PairedHost?>(replay = 1).also { it.tryEmit(initial) }
        override val host: Flow<PairedHost?> = flow

        fun emit(host: PairedHost) {
            flow.tryEmit(host)
        }

        override suspend fun save(host: PairedHost) {
            flow.emit(host)
        }

        override suspend fun clear() {
            flow.emit(null)
        }
    }

    private class FakeGateway(
        private val helloId: String,
        private val minProtocol: Int,
    ) : HostGateway {
        val connections = Channel<Channel<StreamEvent>>(Channel.UNLIMITED)
        var lastNetwork: String? = null

        override suspend fun hello(endpoint: Endpoint) =
            ApiResult.Success(
                HelloResponse(1, minProtocol, HostInfo(helloId, "Notebook", "0.1.0"), PairingInfo("code")),
            )

        override fun events(
            endpoint: Endpoint,
            token: String,
        ): Flow<StreamEvent> {
            val channel = Channel<StreamEvent>(Channel.UNLIMITED)
            connections.trySend(channel)
            return channel.receiveAsFlow()
        }
    }

    private companion object {
        val PAIRED = PairedHost("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", listOf("192.168.0.23"), 47900, "atk_token")

        fun snapshot(revision: Long) =
            StateSnapshot(
                1,
                revision,
                "2026-11-29T18:30:12.345Z",
                HostInfo(PAIRED.id, PAIRED.name, "0.1.0"),
                PowerPointStatus.NOT_RUNNING,
                null,
                null,
            )
    }
}
