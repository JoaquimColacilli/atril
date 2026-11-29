package com.joaquimcolacilli.atril.core.data

import com.joaquimcolacilli.atril.core.model.DeviceInfo
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.HostAddress
import com.joaquimcolacilli.atril.core.model.HostInfo
import com.joaquimcolacilli.atril.core.model.PairRequest
import com.joaquimcolacilli.atril.core.model.PairResponse
import com.joaquimcolacilli.atril.core.model.PairingInfo
import com.joaquimcolacilli.atril.core.model.PairingLink
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.ProblemType
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class PairingRepositoryTest {
    @Test
    fun qrPairsThroughTheFirstAddressWhereTheSameHostAnswers() =
        runTest {
            val gateway =
                FakePairingGateway(
                    hellos =
                        mapOf(
                            "10.0.0.5" to unreachable(),
                            "192.168.0.40" to hello(OTHER_HOST),
                            "192.168.0.23" to hello(HOST_ID),
                        ),
                )
            val store = MemoryHostStore()
            val link =
                PairingLink(
                    HOST_ID,
                    "Notebook Iglesia",
                    "482913",
                    47900,
                    listOf("10.0.0.5", "192.168.0.40", "192.168.0.23"),
                )

            val result = PairingRepository(store, { DEVICE }, { gateway }).pair(link)

            val expected =
                PairedHost(
                    HOST_ID,
                    "Notebook Iglesia",
                    listOf("192.168.0.23", "10.0.0.5", "192.168.0.40"),
                    47900,
                    "atk_token",
                )
            assertEquals(PairingResult.Paired(expected), result)
            assertEquals(expected, store.saved)
            assertEquals(listOf(Endpoint("192.168.0.23", 47900) to PairRequest("482913", DEVICE)), gateway.pairs)
        }

    @Test
    fun qrWhoseHostDoesNotAnswerAnywhereIsUnreachable() =
        runTest {
            val gateway = FakePairingGateway(hellos = mapOf("192.168.0.23" to hello(OTHER_HOST)))
            val store = MemoryHostStore()
            val link = PairingLink(HOST_ID, "Notebook Iglesia", "482913", 47900, listOf("192.168.0.23"))

            val result = PairingRepository(store, { DEVICE }, { gateway }).pair(link)

            assertEquals(PairingResult.Unreachable, result)
            assertEquals(emptyList<Any>(), gateway.pairs)
            assertNull(store.saved)
        }

    @Test
    fun aHostThatNeverAnswersHelloTimesOut() =
        runTest {
            val gateway = FakePairingGateway(hellos = emptyMap(), hangs = true)

            val result =
                PairingRepository(MemoryHostStore(), {
                    DEVICE
                }, { gateway }).pair(HostAddress("192.168.0.23", 47900), "482913")

            assertEquals(PairingResult.Unreachable, result)
        }

    @Test
    fun manualAddressPairsAndKeepsThePortTyped() =
        runTest {
            val gateway = FakePairingGateway(hellos = mapOf("192.168.0.23" to hello(HOST_ID)))
            val store = MemoryHostStore()

            val result =
                PairingRepository(
                    store,
                    { DEVICE },
                    { gateway },
                ).pair(HostAddress("192.168.0.23", 48000), "482913")

            val expected = PairedHost(HOST_ID, "Notebook Iglesia", listOf("192.168.0.23"), 48000, "atk_token")
            assertEquals(PairingResult.Paired(expected), result)
            assertEquals(expected, store.saved)
        }

    @Test
    fun hostErrorsMapToTheirResultsAndNothingIsSaved() =
        runTest {
            val cases =
                listOf(
                    ApiResult.Failure(401, ProblemType.INVALID_CODE, null) to PairingResult.InvalidCode,
                    ApiResult.Failure(429, ProblemType.TOO_MANY_ATTEMPTS, 125) to PairingResult.TooManyAttempts(125),
                    ApiResult.Failure(429, null, null) to PairingResult.TooManyAttempts(60),
                    ApiResult.Failure(403, ProblemType.FORBIDDEN_NETWORK, null) to PairingResult.ForbiddenNetwork,
                    ApiResult.Failure(426, ProblemType.INCOMPATIBLE_PROTOCOL, null) to PairingResult.Incompatible,
                    ApiResult.Failure(400, ProblemType.BAD_REQUEST, null) to PairingResult.Failed,
                    unreachable() to PairingResult.Unreachable,
                )
            cases.forEach { (response, expected) ->
                val gateway =
                    FakePairingGateway(hellos = mapOf("192.168.0.23" to hello(HOST_ID)), pairResult = response)
                val store = MemoryHostStore()

                val result =
                    PairingRepository(
                        store,
                        { DEVICE },
                        { gateway },
                    ).pair(HostAddress("192.168.0.23", 47900), "482913")

                assertEquals(response.toString(), expected, result)
                assertNull(store.saved)
            }
        }

    @Test
    fun aForbiddenHelloIsReportedAsTheNetwork() =
        runTest {
            val gateway =
                FakePairingGateway(
                    hellos =
                        mapOf("192.168.0.23" to ApiResult.Failure(403, ProblemType.FORBIDDEN_NETWORK, null)),
                )

            val result =
                PairingRepository(MemoryHostStore(), {
                    DEVICE
                }, { gateway }).pair(HostAddress("192.168.0.23", 47900), "482913")

            assertEquals(PairingResult.ForbiddenNetwork, result)
            assertEquals(emptyList<Any>(), gateway.pairs)
        }

    private class FakePairingGateway(
        private val hellos: Map<String, ApiResult<HelloResponse>>,
        private val pairResult: ApiResult<PairResponse> =
            ApiResult.Success(
                PairResponse("atk_token", HostInfo(HOST_ID, "Notebook Iglesia", "0.1.0")),
            ),
        private val hangs: Boolean = false,
    ) : PairingGateway {
        val pairs = mutableListOf<Pair<Endpoint, PairRequest>>()
        val unpairs = mutableListOf<Endpoint>()
        var unreachableUnpair = emptySet<String>()

        override suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse> {
            if (hangs) awaitCancellation()
            return hellos[endpoint.ip] ?: unreachable()
        }

        override suspend fun pair(
            endpoint: Endpoint,
            request: PairRequest,
        ): ApiResult<PairResponse> {
            pairs += endpoint to request
            return pairResult
        }

        override suspend fun unpair(
            endpoint: Endpoint,
            token: String,
        ): ApiResult<Unit> {
            unpairs += endpoint
            return if (endpoint.ip in unreachableUnpair) unreachable() else ApiResult.Success(Unit)
        }
    }

    @Test
    fun unpairTriesEachAddressUntilTheNotebookAnswers() =
        runTest {
            val gateway = FakePairingGateway(hellos = emptyMap()).apply { unreachableUnpair = setOf("10.0.0.5") }
            val host =
                PairedHost(
                    HOST_ID,
                    "Notebook Iglesia",
                    listOf("10.0.0.5", "192.168.0.23", "192.168.0.40"),
                    47900,
                    "atk_token",
                )

            PairingRepository(MemoryHostStore(), { DEVICE }, { gateway }).unpair(host)

            assertEquals(listOf(Endpoint("10.0.0.5", 47900), Endpoint("192.168.0.23", 47900)), gateway.unpairs)
        }

    private class MemoryHostStore : HostStore {
        private val state = MutableStateFlow<PairedHost?>(null)
        val saved: PairedHost? get() = state.value

        override val host: Flow<PairedHost?> = state

        override suspend fun save(host: PairedHost) {
            state.value = host
        }

        override suspend fun clear() {
            state.value = null
        }
    }

    private companion object {
        const val HOST_ID = "h_3c9e1f0a7b2d4e68"
        const val OTHER_HOST = "h_0000000000000001"
        val DEVICE = DeviceInfo("6f1c2d3e-4b5a-4c6d-8e7f-9a0b1c2d3e4f", "Galaxy Tab", "android", "0.1.0")

        fun hello(id: String): ApiResult<HelloResponse> =
            ApiResult.Success(HelloResponse(1, 1, HostInfo(id, "Notebook Iglesia", "0.1.0"), PairingInfo("code")))

        fun unreachable(): ApiResult.Unreachable = ApiResult.Unreachable(IOException("no route"))
    }
}
