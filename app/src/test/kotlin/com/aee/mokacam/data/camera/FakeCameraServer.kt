package com.aee.mokacam.data.camera

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.Closeable
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

internal class FakeCameraServer(
    private val handler: (JsonObject, Int) -> List<String>,
) : Closeable {
    private val serverSocket = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress("127.0.0.1", 0))
    }
    private val sockets = mutableListOf<Socket>()
    val port: Int get() = serverSocket.localPort

    init {
        thread(isDaemon = true, name = "fake-camera-accept") {
            while (!serverSocket.isClosed) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                synchronized(sockets) { sockets += socket }
                thread(isDaemon = true, name = "fake-camera-client") {
                    handle(socket)
                }
            }
        }
    }

    private fun handle(socket: Socket) {
        try {
            socket.use { client ->
                val reader = client.getInputStream().reader(Charsets.UTF_8)
                val writer = client.getOutputStream().writer(Charsets.UTF_8)
                val stream = JsonObjectStream()
                val chars = CharArray(2048)
                var callIndex = 0
                while (true) {
                    val count = reader.read(chars)
                    if (count < 0) break
                    stream.append(chars, 0, count).forEach { text ->
                        val request = runCatching {
                            Json.parseToJsonElement(text).jsonObject
                        }.getOrNull() ?: return@forEach
                        handler(request, callIndex++).forEach { response ->
                            writer.write(response)
                            writer.flush()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Sockets are closed aggressively at test teardown.
        }
    }

    override fun close() {
        runCatching { serverSocket.close() }
        synchronized(sockets) {
            sockets.forEach { runCatching { it.close() } }
            sockets.clear()
        }
    }
}
