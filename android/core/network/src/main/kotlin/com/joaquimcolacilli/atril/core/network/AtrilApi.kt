package com.joaquimcolacilli.atril.core.network

import com.joaquimcolacilli.atril.core.model.AtrilJson
import com.joaquimcolacilli.atril.core.model.HealthResponse
import com.joaquimcolacilli.atril.core.model.HelloResponse
import com.joaquimcolacilli.atril.core.model.PairRequest
import com.joaquimcolacilli.atril.core.model.PairResponse
import com.joaquimcolacilli.atril.core.model.Problem
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resumeWithException

sealed interface ApiResult<out T> {
    data class Success<T>(
        val value: T,
    ) : ApiResult<T>

    data class Failure(
        val status: Int,
        val type: String?,
        val retryAfterSeconds: Int?,
    ) : ApiResult<Nothing>

    data class Unreachable(
        val cause: Throwable,
    ) : ApiResult<Nothing>
}

object ProblemType {
    const val BAD_REQUEST = "urn:atril:problem:bad-request"
    const val INVALID_CODE = "urn:atril:problem:invalid-code"
    const val TOO_MANY_ATTEMPTS = "urn:atril:problem:too-many-attempts"
    const val UNAUTHORIZED = "urn:atril:problem:unauthorized"
    const val FORBIDDEN_NETWORK = "urn:atril:problem:forbidden-network"
    const val INCOMPATIBLE_PROTOCOL = "urn:atril:problem:incompatible-protocol"
    const val NOT_FOUND = "urn:atril:problem:not-found"
}

class AtrilApi(
    private val client: OkHttpClient,
) {
    suspend fun hello(endpoint: Endpoint): ApiResult<HelloResponse> =
        get(endpoint, "/v1/hello", null, HelloResponse.serializer())

    suspend fun health(endpoint: Endpoint): ApiResult<HealthResponse> =
        get(endpoint, "/v1/health", null, HealthResponse.serializer())

    suspend fun state(
        endpoint: Endpoint,
        token: String,
    ): ApiResult<StateSnapshot> = get(endpoint, "/v1/state", token, StateSnapshot.serializer())

    suspend fun pair(
        endpoint: Endpoint,
        request: PairRequest,
    ): ApiResult<PairResponse> {
        val body = AtrilJson.encodeToString(PairRequest.serializer(), request).toRequestBody(JSON)
        return send(
            Request
                .Builder()
                .url(endpoint.url("/v1/pair"))
                .post(body)
                .build(),
            PairResponse.serializer(),
        )
    }

    suspend fun unpair(
        endpoint: Endpoint,
        token: String,
    ): ApiResult<Unit> {
        val request =
            Request
                .Builder()
                .url(endpoint.url("/v1/devices/self"))
                .delete()
                .header(AUTHORIZATION, bearer(token))
                .build()
        return try {
            client.newCall(request).await().use { response ->
                if (response.isSuccessful) ApiResult.Success(Unit) else failure(response)
            }
        } catch (exception: IOException) {
            ApiResult.Unreachable(exception)
        }
    }

    private suspend fun <T> get(
        endpoint: Endpoint,
        path: String,
        token: String?,
        serializer: KSerializer<T>,
    ): ApiResult<T> {
        val builder = Request.Builder().url(endpoint.url(path)).get()
        if (token != null) builder.header(AUTHORIZATION, bearer(token))
        return send(builder.build(), serializer)
    }

    private suspend fun <T> send(
        request: Request,
        serializer: KSerializer<T>,
    ): ApiResult<T> =
        try {
            client.newCall(request).await().use { response ->
                if (response.isSuccessful) {
                    ApiResult.Success(AtrilJson.decodeFromString(serializer, response.body.string()))
                } else {
                    failure(response)
                }
            }
        } catch (exception: IOException) {
            ApiResult.Unreachable(exception)
        } catch (exception: SerializationException) {
            ApiResult.Unreachable(exception)
        }

    private companion object {
        const val AUTHORIZATION = "Authorization"
        val JSON = "application/json; charset=utf-8".toMediaType()

        fun bearer(token: String) = "Bearer $token"
    }
}

internal fun failure(response: Response): ApiResult.Failure {
    val problem = readProblem(response)
    return ApiResult.Failure(response.code, problem?.type, problem?.retryAfterSeconds)
}

internal fun readProblem(response: Response): Problem? {
    val contentType = response.header("Content-Type").orEmpty()
    if (!contentType.contains("json")) return null
    return runCatching { AtrilJson.decodeFromString(Problem.serializer(), response.body.string()) }.getOrNull()
}

internal suspend fun Call.await(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    continuation.resume(response) { _, value, _ -> value.close() }
                }

                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    continuation.resumeWithException(e)
                }
            },
        )
    }
