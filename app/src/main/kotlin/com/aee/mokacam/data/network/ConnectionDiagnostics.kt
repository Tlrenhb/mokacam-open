package com.aee.mokacam.data.network

import com.aee.mokacam.data.camera.CameraClient
import com.aee.mokacam.data.camera.CameraProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

enum class DiagnosticId { LocalNetworkPermission, CommandPort, FilePort, RtspPort, Http, Handshake }

data class DiagnosticCheck(
    val id: DiagnosticId,
    val ok: Boolean,
    val detail: String,
    val elapsedMs: Long? = null,
)

/**
 * Reachability checks for the camera AP. They use the same camera-network socket factory as the
 * real client so the result reflects what the app will experience.
 */
class ConnectionDiagnostics(
    private val network: CameraNetworkController,
) {
    suspend fun run(includeHandshake: Boolean): List<DiagnosticCheck> {
        network.refresh()
        val permissionOk = network.hasLocalNetworkAccess()
        val permissionCheck = DiagnosticCheck(
            id = DiagnosticId.LocalNetworkPermission,
            ok = permissionOk,
            detail = if (permissionOk) "granted" else "not granted",
        )
        if (!permissionOk) return listOf(permissionCheck)
        val factory = network.cameraSocketFactory()
        val checks = coroutineScope {
            listOf(
                async { tcpCheck(DiagnosticId.CommandPort, CameraProtocol.DEFAULT_HOST, CameraProtocol.COMMAND_PORT, factory) },
                async { tcpCheck(DiagnosticId.FilePort, CameraProtocol.DEFAULT_HOST, CameraProtocol.FILE_PORT, factory) },
                async { tcpCheck(DiagnosticId.RtspPort, CameraProtocol.DEFAULT_HOST, 554, factory) },
                async { httpCheck(factory) },
            ).awaitAll()
        }.toMutableList().apply { add(0, permissionCheck) }
        if (includeHandshake) {
            checks += handshakeCheck(factory)
        }
        return checks
    }

    private suspend fun tcpCheck(
        id: DiagnosticId,
        host: String,
        port: Int,
        factory: SocketFactory,
    ): DiagnosticCheck = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        try {
            val socket = factory.createSocket()
            socket.use {
                it.connect(InetSocketAddress(host, port), 3000)
            }
            DiagnosticCheck(
                id = id,
                ok = true,
                detail = "connected",
                elapsedMs = elapsedMillis(started),
            )
        } catch (error: Exception) {
            DiagnosticCheck(
                id = id,
                ok = false,
                detail = error.javaClass.simpleName + ": " + (error.message ?: "failed"),
                elapsedMs = elapsedMillis(started),
            )
        }
    }

    private suspend fun httpCheck(factory: SocketFactory): DiagnosticCheck = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        val client = OkHttpClient.Builder()
            .socketFactory(factory)
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
        try {
            val response = client.newCall(
                Request.Builder().url("http://${CameraProtocol.DEFAULT_HOST}/").get().build(),
            ).execute()
            response.use {
                DiagnosticCheck(
                    id = DiagnosticId.Http,
                    ok = true,
                    detail = "HTTP ${it.code}",
                    elapsedMs = elapsedMillis(started),
                )
            }
        } catch (error: Exception) {
            DiagnosticCheck(
                id = DiagnosticId.Http,
                ok = false,
                detail = error.javaClass.simpleName + ": " + (error.message ?: "failed"),
                elapsedMs = elapsedMillis(started),
            )
        }
    }

    private suspend fun handshakeCheck(factory: SocketFactory): DiagnosticCheck {
        val started = System.nanoTime()
        val client = CameraClient(
            host = CameraProtocol.DEFAULT_HOST,
            port = CameraProtocol.COMMAND_PORT,
            defaultRequestTimeoutMs = 2500,
            connectTimeoutMs = 3000,
            socketFactoryProvider = { factory },
        )
        return try {
            client.connect()
            DiagnosticCheck(
                id = DiagnosticId.Handshake,
                ok = true,
                detail = "session token received",
                elapsedMs = elapsedMillis(started),
            )
        } catch (error: Exception) {
            DiagnosticCheck(
                id = DiagnosticId.Handshake,
                ok = false,
                detail = error.javaClass.simpleName + ": " + (error.message ?: "failed"),
                elapsedMs = elapsedMillis(started),
            )
        } finally {
            runCatching { client.disconnect() }
        }
    }

    private fun elapsedMillis(startedNanos: Long): Long =
        ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(0)
}
