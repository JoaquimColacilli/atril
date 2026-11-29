package com.joaquimcolacilli.atril.core.network

import app.cash.turbine.test
import com.joaquimcolacilli.atril.core.model.DeviceInfo
import com.joaquimcolacilli.atril.core.model.PairRequest
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class NetworkTest {
    private val server = MockWebServer()
    private val clients = AtrilHttp.clients(socketFactory = null)

    private val endpoint get() = Endpoint("127.0.0.1", server.port)

    @Before
    fun start() = server.start(InetAddress.getByName("127.0.0.1"), 0)

    @After
    fun stop() = server.close()

    @Test
    fun helloDecodesTheHost() =
        runTest {
            server.enqueue(json(200, HELLO))

            val result = AtrilApi(clients.api).hello(endpoint)

            assertEquals("h_3c9e1f0a7b2d4e68", (result as ApiResult.Success).value.host.id)
            assertEquals("1", server.takeRequest().headers[PROTOCOL_HEADER_NAME])
        }

    @Test
    fun pairingProblemsKeepTheirTypeAndRetryAfter() =
        runTest {
            server.enqueue(problem(401, """{"type":"urn:atril:problem:invalid-code","title":"x","status":401}"""))
            server.enqueue(
                problem(
                    429,
                    """{"type":"urn:atril:problem:too-many-attempts","title":"x","status":429,"retryAfterSeconds":60}""",
                ),
            )
            val api = AtrilApi(clients.api)

            val invalid = api.pair(endpoint, REQUEST)
            val throttled = api.pair(endpoint, REQUEST)

            assertEquals(ApiResult.Failure(401, ProblemType.INVALID_CODE, null), invalid)
            assertEquals(ApiResult.Failure(429, ProblemType.TOO_MANY_ATTEMPTS, 60), throttled)
        }

    @Test
    fun unreachableHostIsReported() =
        runTest {
            val closed = Endpoint("127.0.0.1", server.port)
            server.close()

            val result = AtrilApi(clients.api).hello(closed)

            assertTrue(result is ApiResult.Unreachable)
        }

    @Test
    fun streamParsesStateAndPingAndIgnoresUnknownEvents() =
        runTest {
            server.enqueue(
                MockResponse
                    .Builder()
                    .code(200)
                    .addHeader("Content-Type", "text/event-stream")
                    .body(
                        "retry: 2000\nid: 1\nevent: state\ndata: $STATE\n\nevent: ping\ndata: {}\n\nevent: novedad\ndata: x\n\n",
                    ).build(),
            )

            StateStream(clients.stream).events(endpoint, TOKEN).test {
                assertEquals(StreamEvent.Opened, awaitItem())
                assertEquals(1L, (awaitItem() as StreamEvent.State).snapshot.revision)
                assertEquals(StreamEvent.Ping, awaitItem())
                val failure = awaitError() as StreamFailure
                assertEquals(null, failure.status)
            }
            assertEquals("Bearer $TOKEN", server.takeRequest().headers["Authorization"])
        }

    @Test
    fun unauthorizedStreamEndsWithItsProblemType() =
        runTest {
            server.enqueue(problem(401, """{"type":"urn:atril:problem:unauthorized","title":"x","status":401}"""))

            StateStream(clients.stream).events(endpoint, TOKEN).test {
                val failure = awaitError() as StreamFailure
                assertEquals(401, failure.status)
                assertEquals(ProblemType.UNAUTHORIZED, failure.problemType)
            }
        }

    @Test
    fun streamClientGivesUpAfter35SecondsWithoutBytes() {
        assertEquals(35_000, clients.stream.readTimeoutMillis)
        assertEquals(10_000, clients.api.readTimeoutMillis)
        assertEquals(3_000, clients.api.connectTimeoutMillis)
    }

    @Test
    fun publicDestinationsAreRefused() =
        runTest {
            val result = AtrilApi(clients.api).hello(Endpoint("8.8.8.8", 47900))

            assertTrue(result is ApiResult.Unreachable)
        }

    @Test
    fun backoffGrowsToFiveSecondsWithBoundedJitter() {
        val backoff = Backoff(Random(7))
        val expected = listOf(500.milliseconds, 1.seconds, 2.seconds, 4.seconds, 5.seconds, 5.seconds)

        expected.forEach { base ->
            val delay = backoff.next()
            assertTrue("$delay for $base", delay >= base / 2 && delay <= base)
        }
        backoff.reset()
        assertTrue(backoff.next() <= 500.milliseconds)
    }

    private fun json(
        code: Int,
        body: String,
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private fun problem(
        code: Int,
        body: String,
    ) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/problem+json")
        .body(body)
        .build()

    private companion object {
        const val PROTOCOL_HEADER_NAME = "X-Atril-Protocol"
        const val TOKEN = "atk_Zm9vYmFyYmF6cXV4cXV1eHF1dXhxdXV4cXV1eHF1dXg"
        val REQUEST =
            PairRequest("482913", DeviceInfo("9b2f7c1e-4a3d-4e8b-9f10-2c6d5e7a8b90", "Galaxy", "android", "0.1.0"))
        const val HELLO =
            """{"protocol":1,"minProtocol":1,"host":{"id":"h_3c9e1f0a7b2d4e68","name":"Notebook Iglesia","version":"0.1.0"},"pairing":{"method":"code"}}"""
        const val STATE =
            """{"protocol":1,"revision":1,"hostTime":"2026-11-29T18:30:12.345Z","host":{"id":"h_3c9e1f0a7b2d4e68","name":"N","version":"0.1.0"},"powerPoint":"notRunning","presentation":null,"show":null}"""
    }
}
