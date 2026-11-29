package com.joaquimcolacilli.atril.feature.connect

import com.joaquimcolacilli.atril.core.data.HostStore
import com.joaquimcolacilli.atril.core.data.PairedHost
import com.joaquimcolacilli.atril.core.data.PairingGateway
import com.joaquimcolacilli.atril.core.data.PairingRepository
import com.joaquimcolacilli.atril.core.model.DeviceInfo
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.HostInfo
import com.joaquimcolacilli.atril.core.model.PairRequest
import com.joaquimcolacilli.atril.core.model.PairResponse
import com.joaquimcolacilli.atril.core.model.PairingInfo
import com.joaquimcolacilli.atril.core.network.ApiResult
import com.joaquimcolacilli.atril.core.network.Endpoint
import com.joaquimcolacilli.atril.core.network.ProblemType
import com.joaquimcolacilli.atril.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun invalidAddressFailsWithoutCallingTheNotebook() =
        runTest(main.dispatcher) {
            val gateway = FakeGateway()
            val viewModel = viewModel(gateway)

            viewModel.pair("192.168.0", "482913")
            advanceUntilIdle()

            assertEquals(PairingUiState.Failed(PairingError.InvalidAddress), viewModel.state.value)
            assertTrue(gateway.hellos.isEmpty())
        }

    @Test
    fun qrPairingShowsTheNotebookNameUntilItIsPaired() =
        runTest(main.dispatcher) {
            val answer = CompletableDeferred<ApiResult<PairResponse>>()
            val viewModel = viewModel(FakeGateway(pairAnswer = answer))

            viewModel.scanned(LINK)
            advanceUntilIdle()
            assertEquals(PairingUiState.Pairing("Notebook Iglesia"), viewModel.state.value)

            answer.complete(ApiResult.Success(PairResponse("atk_token", HOST_INFO)))
            advanceUntilIdle()
            assertEquals(PairingUiState.Paired("Notebook Iglesia"), viewModel.state.value)
        }

    @Test
    fun aQrThatIsNotFromAtrilIsRejected() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(FakeGateway())

            viewModel.scanned("https://example.com/pair?code=123456")

            assertEquals(PairingUiState.Failed(PairingError.ForeignQr), viewModel.state.value)
        }

    @Test
    fun hostAnswersBecomeTheirErrors() =
        runTest(main.dispatcher) {
            val cases =
                listOf(
                    ApiResult.Failure(401, ProblemType.INVALID_CODE, null) to
                        PairingUiState.Failed(PairingError.InvalidCode),
                    ApiResult.Failure(429, ProblemType.TOO_MANY_ATTEMPTS, 90) to
                        PairingUiState.Failed(PairingError.TooManyAttempts, 90),
                    ApiResult.Failure(403, ProblemType.FORBIDDEN_NETWORK, null) to
                        PairingUiState.Failed(PairingError.ForbiddenNetwork),
                    ApiResult.Failure(426, ProblemType.INCOMPATIBLE_PROTOCOL, null) to
                        PairingUiState.Failed(PairingError.Incompatible),
                    ApiResult.Failure(500, null, null) to PairingUiState.Failed(PairingError.Failed),
                )
            cases.forEach { (answer, expected) ->
                val viewModel = viewModel(FakeGateway(pairAnswer = CompletableDeferred(answer)))

                viewModel.pair("192.168.0.23", "482913")
                advanceUntilIdle()

                assertEquals(answer.toString(), expected, viewModel.state.value)
            }
        }

    @Test
    fun dismissingAnErrorGoesBackToIdle() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(FakeGateway())
            viewModel.scanned("nope")

            viewModel.dismiss()

            assertEquals(PairingUiState.Idle, viewModel.state.value)
        }

    private fun viewModel(gateway: FakeGateway): ConnectViewModel =
        ConnectViewModel(
            PairingRepository(MemoryHostStore(), {
                DEVICE
            }, { gateway }),
        )

    private class FakeGateway(
        private val pairAnswer: CompletableDeferred<ApiResult<PairResponse>> =
            CompletableDeferred(ApiResult.Success(PairResponse("atk_token", HOST_INFO))),
    ) : PairingGateway {
        val hellos = mutableListOf<Endpoint>()

        override suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse> {
            hellos += endpoint
            return ApiResult.Success(HelloResponse(1, 1, HOST_INFO, PairingInfo("code")))
        }

        override suspend fun pair(
            endpoint: Endpoint,
            request: PairRequest,
        ): ApiResult<PairResponse> = pairAnswer.await()

        override suspend fun unpair(
            endpoint: Endpoint,
            token: String,
        ): ApiResult<Unit> = ApiResult.Success(Unit)
    }

    private class MemoryHostStore : HostStore {
        private val state = MutableStateFlow<PairedHost?>(null)
        override val host: Flow<PairedHost?> = state

        override suspend fun save(host: PairedHost) {
            state.value = host
        }

        override suspend fun clear() {
            state.value = null
        }
    }

    private companion object {
        const val LINK =
            "atril://pair?v=1&id=h_3c9e1f0a7b2d4e68&name=Notebook%20Iglesia" +
                "&code=482913&port=47900&ip=192.168.0.23"
        val HOST_INFO = HostInfo("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", "0.1.0")
        val DEVICE = DeviceInfo("6f1c2d3e-4b5a-4c6d-8e7f-9a0b1c2d3e4f", "Galaxy Tab", "android", "0.1.0")
    }
}
