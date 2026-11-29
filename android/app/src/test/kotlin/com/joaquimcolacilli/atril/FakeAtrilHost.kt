package com.joaquimcolacilli.atril

import com.joaquimcolacilli.atril.core.model.AtrilJson
import com.joaquimcolacilli.atril.core.model.StateSnapshot
import com.joaquimcolacilli.atril.core.testing.Fixtures
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class FakeAtrilHost : Closeable {
    private val server = ServerSocket(0, BACKLOG, InetAddress.getByName(LOOPBACK))
    private val streams = CopyOnWriteArrayList<OutputStream>()
    private val base = Fixtures.state("state-running.json")
    private var revision = base.revision

    @Volatile
    private var current: StateSnapshot = base

    @Volatile
    var refuseStreams = false

    val unpaired = AtomicBoolean(false)
    val port: Int get() = server.localPort
    val link: String get() = "atril://pair?v=1&id=$HOST_ID&name=Notebook%20Iglesia&code=$CODE&port=$port&ip=$LOOPBACK"

    init {
        thread(isDaemon = true, name = "fake-atril-host") {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { handle(socket) } }
            }
        }
    }

    fun showSlide(index: Int) {
        revision += 1
        val show = requireNotNull(base.show)
        current =
            base.copy(
                revision = revision,
                show = show.copy(position = index, current = show.current.copy(index = index, image = null)),
            )
        val event = event(current)
        streams.forEach { stream -> runCatching { stream.write(event) } }
    }

    fun dropStreams() {
        streams.forEach { stream -> runCatching { stream.close() } }
        streams.clear()
    }

    override fun close() {
        dropStreams()
        server.close()
    }

    private fun handle(socket: Socket) {
        val input = BufferedInputStream(socket.getInputStream())
        val output = socket.getOutputStream()
        val requestLine = readLine(input)
        val headers = generateSequence { readLine(input).takeIf { it.isNotEmpty() } }.toList()
        val length =
            headers
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toInt() ?: 0
        val body = String(input.readNBytes(length), Charsets.UTF_8)
        val authorized = headers.any { it.equals("Authorization: Bearer $TOKEN", ignoreCase = true) }
        when {
            requestLine.startsWith("GET /v1/hello") -> {
                respond(output, 200, Fixtures.text("hello.json"))
            }

            requestLine.startsWith("POST /v1/pair") -> {
                if (body.contains("\"code\":\"$CODE\"")) {
                    respond(output, 200, Fixtures.text("pair-response.json"))
                } else {
                    respond(output, 401, Fixtures.text("problem-invalid-code.json"), "application/problem+json")
                }
            }

            requestLine.startsWith("GET /v1/events") && authorized && !refuseStreams -> {
                val head =
                    "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n" +
                        "Cache-Control: no-store\r\n\r\nretry: 2000\n\n"
                output.write(head.toByteArray())
                output.write(event(current))
                output.flush()
                streams += output
                return
            }

            requestLine.startsWith("GET /v1/events") -> {
                respond(output, 503, "{}")
            }

            requestLine.startsWith("DELETE /v1/devices/self") && authorized -> {
                unpaired.set(true)
                respond(output, 204, "")
            }

            else -> {
                respond(output, 404, "{}")
            }
        }
        socket.close()
    }

    private fun event(snapshot: StateSnapshot): ByteArray {
        val json = AtrilJson.encodeToString(StateSnapshot.serializer(), snapshot)
        return "id: ${snapshot.revision}\nevent: state\ndata: $json\n\n".toByteArray()
    }

    private fun respond(
        output: OutputStream,
        status: Int,
        body: String,
        type: String = "application/json",
    ) {
        val bytes = body.toByteArray()
        val head =
            "HTTP/1.1 $status X\r\nContent-Type: $type\r\n" +
                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(head.toByteArray())
        output.write(bytes)
        output.flush()
    }

    private fun readLine(input: InputStream): String {
        val line = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte < 0 || byte == '\n'.code) break
            if (byte != '\r'.code) line.write(byte)
        }
        return line.toString(Charsets.ISO_8859_1.name())
    }

    companion object {
        const val HOST_ID = "h_3c9e1f0a7b2d4e68"
        const val CODE = "482913"
        const val TOKEN = "atk_Zm9vYmFyYmF6cXV4cXV1eHF1dXhxdXV4cXV1eHF1dXg"
        private const val LOOPBACK = "127.0.0.1"
        private const val BACKLOG = 16
    }
}
