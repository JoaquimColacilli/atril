package com.joaquimcolacilli.atril.core.network

import com.joaquimcolacilli.atril.core.model.HostAddress
import com.joaquimcolacilli.atril.core.model.PROTOCOL_HEADER
import com.joaquimcolacilli.atril.core.model.PROTOCOL_VERSION
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

data class Endpoint(
    val ip: String,
    val port: Int,
) {
    fun url(path: String): HttpUrl =
        HttpUrl
            .Builder()
            .scheme("http")
            .host(ip)
            .port(port)
            .encodedPath(path)
            .build()
}

data class AtrilClients(
    val api: OkHttpClient,
    val stream: OkHttpClient,
    val images: OkHttpClient,
)

object AtrilHttp {
    private const val CONNECT_SECONDS = 3L
    private const val READ_SECONDS = 10L
    private const val STREAM_READ_SECONDS = 35L
    private const val MAX_REQUESTS_PER_HOST = 16

    private val pool = ConnectionPool()
    private val dispatcher = Dispatcher().apply { maxRequestsPerHost = MAX_REQUESTS_PER_HOST }

    fun clients(socketFactory: SocketFactory?): AtrilClients {
        val builder =
            OkHttpClient
                .Builder()
                .connectionPool(pool)
                .dispatcher(dispatcher)
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(LocalOnlyInterceptor)
                .addInterceptor(ProtocolInterceptor)
                .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
        if (socketFactory != null) builder.socketFactory(socketFactory)
        val base = builder.build()
        return AtrilClients(
            api = base.newBuilder().readTimeout(READ_SECONDS, TimeUnit.SECONDS).build(),
            stream = base.newBuilder().readTimeout(STREAM_READ_SECONDS, TimeUnit.SECONDS).build(),
            images = base.newBuilder().readTimeout(READ_SECONDS, TimeUnit.SECONDS).build(),
        )
    }
}

internal object LocalOnlyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (!HostAddress.isPrivate(host)) throw IOException("Refusing non-local destination $host")
        return chain.proceed(chain.request())
    }
}

internal object ProtocolInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(
            chain
                .request()
                .newBuilder()
                .header(PROTOCOL_HEADER, PROTOCOL_VERSION.toString())
                .build(),
        )
}
