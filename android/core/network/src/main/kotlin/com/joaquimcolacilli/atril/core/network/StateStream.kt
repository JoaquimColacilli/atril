package com.joaquimcolacilli.atril.core.network

import com.joaquimcolacilli.atril.core.model.AtrilJson
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

sealed interface StreamEvent {
    data object Opened : StreamEvent

    data object Ping : StreamEvent

    data class State(
        val snapshot: StateSnapshot,
    ) : StreamEvent
}

class StreamFailure(
    val status: Int?,
    val problemType: String?,
    cause: Throwable?,
) : Exception("Event stream ended (status $status, type $problemType)", cause) {
    companion object {
        const val UNREADABLE_STATE = "urn:atril:client:unreadable-state"
    }
}

class StateStream(
    private val client: OkHttpClient,
) {
    fun events(
        endpoint: Endpoint,
        token: String,
    ): Flow<StreamEvent> =
        callbackFlow {
            val request =
                Request
                    .Builder()
                    .url(endpoint.url("/v1/events"))
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "text/event-stream")
                    .build()
            val listener =
                object : EventSourceListener() {
                    override fun onOpen(
                        eventSource: EventSource,
                        response: Response,
                    ) {
                        trySend(StreamEvent.Opened)
                    }

                    override fun onEvent(
                        eventSource: EventSource,
                        id: String?,
                        type: String?,
                        data: String,
                    ) {
                        when (type) {
                            "state" -> {
                                runCatching { AtrilJson.decodeFromString(StateSnapshot.serializer(), data) }
                                    .onSuccess { trySend(StreamEvent.State(it)) }
                                    .onFailure { error ->
                                        eventSource.cancel()
                                        close(StreamFailure(null, StreamFailure.UNREADABLE_STATE, error))
                                    }
                            }

                            "ping" -> {
                                trySend(StreamEvent.Ping)
                            }
                        }
                    }

                    override fun onClosed(eventSource: EventSource) {
                        close(StreamFailure(null, null, null))
                    }

                    override fun onFailure(
                        eventSource: EventSource,
                        t: Throwable?,
                        response: Response?,
                    ) {
                        val problem = response?.let(::readProblem)
                        close(StreamFailure(response?.code, problem?.type, t))
                    }
                }
            val source = EventSources.createFactory(client).newEventSource(request, listener)
            awaitClose { source.cancel() }
        }
}
