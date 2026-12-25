package com.aee.mokacam.data.camera

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.SocketFactory
import kotlin.coroutines.coroutineContext

class CameraClient(
    private val host: String = CameraProtocol.DEFAULT_HOST,
    private val port: Int = CameraProtocol.COMMAND_PORT,
    private val defaultRequestTimeoutMs: Long = CameraProtocol.DEFAULT_REQUEST_TIMEOUT_MS,
    private val connectTimeoutMs: Int = 5000,
    private val socketFactoryProvider: () -> SocketFactory = { SocketFactory.getDefault() },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<CameraConnectionState>(CameraConnectionState.Disconnected)
    val state: StateFlow<CameraConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<CameraMessage>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<CameraMessage> = _events.asSharedFlow()

    private val connectMutex = Mutex()
    private val requestMutex = Mutex()
    private val pendingLock = Any()
    private var pending: PendingRequest? = null
    private var socket: Socket? = null
    private var readerJob: Job? = null
    private var generation = 0
    private var token = CameraProtocol.INITIAL_TOKEN

    private data class PendingRequest(
        val msgId: Int,
        val deferred: CompletableDeferred<CameraMessage>,
    )

    suspend fun connect() {
        connectMutex.withLock {
            if (_state.value is CameraConnectionState.Connected) return
            closeResources(CameraException(CameraFailureKind.ConnectionClosed, "reconnecting"))
            _state.value = CameraConnectionState.Connecting
            val newSocket = try {
                socketFactoryProvider().createSocket()
            } catch (error: Exception) {
                val mapped = mapConnectError(error)
                _state.value = CameraConnectionState.Failed(mapped)
                throw mapped
            }
            try {
                withContext(Dispatchers.IO) {
                    newSocket.connect(InetSocketAddress(host, port), connectTimeoutMs)
                    newSocket.keepAlive = true
                    newSocket.tcpNoDelay = true
                }
                val newGeneration = ++generation
                socket = newSocket
                token = CameraProtocol.INITIAL_TOKEN
                readerJob = scope.launch(Dispatchers.IO) { readLoop(newSocket, newGeneration) }
                val newToken = requestMutex.withLock { fetchTokenLocked() }
                token = newToken
                _state.value = CameraConnectionState.Connected(newToken)
            } catch (error: CancellationException) {
                closeResources(CameraException(CameraFailureKind.ConnectionClosed, "cancelled", cause = error))
                _state.value = CameraConnectionState.Disconnected
                throw error
            } catch (error: Exception) {
                val mapped = mapConnectError(error)
                closeResources(mapped)
                _state.value = CameraConnectionState.Failed(mapped)
                throw mapped
            }
        }
    }

    suspend fun disconnect() {
        connectMutex.withLock {
            closeResources(CameraException(CameraFailureKind.ConnectionClosed, "disconnected"))
            token = CameraProtocol.INITIAL_TOKEN
            _state.value = CameraConnectionState.Disconnected
        }
    }

    suspend fun request(
        command: CameraCommand,
        timeoutMs: Long = defaultRequestTimeoutMs,
    ): CameraMessage {
        if (_state.value !is CameraConnectionState.Connected) {
            throw CameraException(CameraFailureKind.ConnectionClosed, "camera is not connected")
        }
        return requestMutex.withLock {
            val first = sendOnceLocked(command, timeoutMs)
            if (first.rval != -4 || command.msgId == CameraProtocol.Msg.TOKEN) {
                return@withLock first
            }
            val refreshed = fetchTokenLocked()
            token = refreshed
            _state.value = CameraConnectionState.Connected(refreshed)
            sendOnceLocked(command, timeoutMs)
        }
    }

    private suspend fun fetchTokenLocked(): Int {
        var lastError: CameraException? = null
        repeat(2) { attempt ->
            try {
                val response = sendOnceLocked(
                    CameraCommand(CameraProtocol.Msg.TOKEN),
                    timeoutMs = 2500L + attempt * 500L,
                )
                if (response.rval >= 0) {
                    val newToken = response.paramInt
                        ?: response.paramText?.trim()?.toIntOrNull()
                    if (newToken != null) return newToken
                    lastError = CameraException(
                        CameraFailureKind.TokenFailed,
                        "camera returned an invalid token",
                    )
                } else {
                    lastError = CameraException(
                        CameraFailureKind.TokenFailed,
                        "camera rejected the session token",
                        rval = response.rval,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: CameraException) {
                lastError = if (error.kind == CameraFailureKind.RequestTimeout) {
                    CameraException(CameraFailureKind.TokenFailed, "token handshake timed out", cause = error)
                } else {
                    error
                }
            } catch (error: Exception) {
                lastError = CameraException(CameraFailureKind.TokenFailed, "token handshake failed", cause = error)
            }
            if (attempt == 0) delay(800)
        }
        throw lastError ?: CameraException(CameraFailureKind.TokenFailed, "token handshake failed")
    }

    private suspend fun sendOnceLocked(command: CameraCommand, timeoutMs: Long): CameraMessage {
        val currentSocket = socket ?: throw CameraException(
            CameraFailureKind.ConnectionClosed,
            "camera socket is missing",
        )
        if (currentSocket.isClosed || !currentSocket.isConnected) {
            throw CameraException(CameraFailureKind.ConnectionClosed, "camera socket is closed")
        }
        val deferred = CompletableDeferred<CameraMessage>()
        synchronized(pendingLock) {
            if (pending != null) {
                throw CameraException(CameraFailureKind.Protocol, "a camera response is already pending")
            }
            pending = PendingRequest(command.msgId, deferred)
        }
        try {
            val payload = command.toJsonString(token).toByteArray(Charsets.UTF_8)
            withContext(Dispatchers.IO) {
                currentSocket.getOutputStream().write(payload)
                currentSocket.getOutputStream().flush()
            }
            return try {
                withTimeout(timeoutMs) { deferred.await() }
            } catch (error: TimeoutCancellationException) {
                throw CameraException(
                    CameraFailureKind.RequestTimeout,
                    "request ${command.msgId} timed out",
                    cause = error,
                )
            }
        } finally {
            synchronized(pendingLock) {
                if (pending?.deferred === deferred) pending = null
            }
        }
    }

    private suspend fun readLoop(readSocket: Socket, readGeneration: Int) {
        var failure: Throwable? = null
        try {
            val reader = readSocket.getInputStream().reader(Charsets.UTF_8)
            val chars = CharArray(4096)
            val stream = JsonObjectStream()
            while (coroutineContext.isActive) {
                val count = reader.read(chars)
                if (count < 0) break
                stream.append(chars, 0, count).forEach { text ->
                    CameraProtocol.parseMessage(text)?.let(::dispatch)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            failure = error
        } finally {
            if (readGeneration == generation) {
                onConnectionLost(failure)
            }
        }
    }

    private fun dispatch(message: CameraMessage) {
        val request = synchronized(pendingLock) {
            val current = pending
            if (current != null && current.msgId == message.msgId) {
                pending = null
                current
            } else {
                null
            }
        }
        if (request != null) {
            request.deferred.complete(message)
        } else {
            _events.tryEmit(message)
        }
    }

    private fun onConnectionLost(failure: Throwable?) {
        generation++
        val error = CameraException(
            CameraFailureKind.ConnectionClosed,
            failure?.message ?: "camera connection closed",
            cause = failure,
        )
        runCatching { socket?.close() }
        socket = null
        synchronized(pendingLock) {
            pending?.deferred?.completeExceptionally(error)
            pending = null
        }
        _state.value = CameraConnectionState.Failed(error)
    }

    private fun closeResources(error: CameraException) {
        generation++
        readerJob?.cancel()
        readerJob = null
        synchronized(pendingLock) {
            pending?.deferred?.completeExceptionally(error)
            pending = null
        }
        runCatching { socket?.close() }
        socket = null
    }

    private fun mapConnectError(error: Throwable): CameraException {
        if (error is CameraException) return error
        return when (error) {
            is SocketTimeoutException -> CameraException(
                CameraFailureKind.ConnectTimeout,
                "TCP connection timed out",
                cause = error,
            )
            is ConnectException, is NoRouteToHostException, is UnknownHostException -> CameraException(
                CameraFailureKind.ConnectFailed,
                "TCP connection refused or unreachable",
                cause = error,
            )
            is IOException -> CameraException(
                CameraFailureKind.Io,
                error.message ?: "socket error",
                cause = error,
            )
            else -> CameraException(
                CameraFailureKind.Unknown,
                error.message ?: "connection failed",
                cause = error,
            )
        }
    }
}
