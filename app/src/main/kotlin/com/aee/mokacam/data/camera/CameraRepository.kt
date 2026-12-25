package com.aee.mokacam.data.camera

import com.aee.mokacam.data.network.CameraNetworkController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Camera state and operations. Connection/network ownership lives here so screens only consume
 * flows and call suspend commands.
 */
class CameraRepository(
    private val client: CameraClient,
    private val network: CameraNetworkController,
    private val appScope: CoroutineScope,
    private val pollIntervalMs: Long = 4000L,
) {
    val connection: StateFlow<CameraConnectionState> = client.state

    private val _settings = MutableStateFlow<Map<String, String>>(emptyMap())
    val settings: StateFlow<Map<String, String>> = _settings.asStateFlow()

    private val _telemetry = MutableStateFlow(CameraTelemetry())
    val telemetry: StateFlow<CameraTelemetry> = _telemetry.asStateFlow()

    private val _cameraMode = MutableStateFlow(CameraMode.Video)
    val cameraMode: StateFlow<CameraMode> = _cameraMode.asStateFlow()

    val photoMode: StateFlow<PhotoModeState> = _settings
        .map(::derivePhotoMode)
        .stateIn(appScope, SharingStarted.Eagerly, PhotoModeState())

    private var pollJob: Job? = null

    init {
        appScope.launch {
            combine(network.state, client.state) { wifi, connection -> wifi to connection }
                .collect { (wifi, connection) ->
                    if (!wifi.cameraSubnet && connection !is CameraConnectionState.Disconnected) {
                        disconnect()
                    }
                }
        }
        appScope.launch {
            client.state.collect { state ->
                if (state !is CameraConnectionState.Connected) {
                    pollJob?.cancel()
                    pollJob = null
                }
                if (state is CameraConnectionState.Failed || state is CameraConnectionState.Disconnected) {
                    network.unbindProcess()
                }
            }
        }
    }

    suspend fun connect() {
        if (!network.hasLocalNetworkAccess()) {
            throw CameraException(
                CameraFailureKind.LocalNetworkPermission,
                "local network permission is not granted",
            )
        }
        network.refresh()
        if (!network.state.value.cameraSubnet) {
            throw CameraException(
                CameraFailureKind.NetworkUnavailable,
                "not connected to the camera Wi-Fi network",
            )
        }
        clearLocalState()
        network.bindProcessToCameraNetwork()
        try {
            client.connect()
        } catch (error: CancellationException) {
            network.unbindProcess()
            throw error
        } catch (error: Exception) {
            network.unbindProcess()
            throw error
        }
        startPolling()
        bestEffort { refreshSettings() }
        bestEffort { refreshTelemetry() }
    }

    suspend fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        try {
            client.disconnect()
        } finally {
            network.unbindProcess()
            clearLocalState()
        }
    }

    private fun clearLocalState() {
        _settings.value = emptyMap()
        _telemetry.value = CameraTelemetry()
        _cameraMode.value = CameraMode.Video
    }

    suspend fun refreshSettings() {
        val response = client.request(CameraCommand(CameraProtocol.Msg.GET_ALL_SETTINGS))
        requireSuccess(response, "read settings")
        applySettings(CameraProtocol.parseSettings(response.param))
    }

    private fun applySettings(settings: Map<String, String>) {
        _settings.value = settings
        val photoMode = settings[CameraProtocol.Keys.PHOTO_MODE].orEmpty()
        _cameraMode.value = if (photoMode.isEmpty() || photoMode == "No in photo mode!") {
            CameraMode.Video
        } else {
            CameraMode.Photo
        }
    }

    private fun derivePhotoMode(settings: Map<String, String>): PhotoModeState {
        val burst = settings[CameraProtocol.Keys.PHOTO_BURST_RATE].orEmpty()
        val selfTimer = settings[CameraProtocol.Keys.PHOTO_SELF_TIMER].orEmpty()
        val hasBurst = burst.isNotEmpty() && burst != "off"
        val hasSelfTimer = selfTimer.isNotEmpty() && selfTimer != "off"
        val kind = when {
            hasBurst -> PhotoModeKind.Burst
            hasSelfTimer -> PhotoModeKind.SelfTimer
            else -> PhotoModeKind.Single
        }
        return PhotoModeState(
            kind = kind,
            burstRate = burst.ifEmpty { "off" },
            selfTimer = selfTimer.ifEmpty { "off" },
        )
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = appScope.launch {
            while (isActive) {
                delay(pollIntervalMs)
                if (client.state.value !is CameraConnectionState.Connected) break
                refreshTelemetry()
            }
        }
    }

    suspend fun refreshTelemetry() {
        if (client.state.value !is CameraConnectionState.Connected) return
        bestEffort { refreshBattery() }
        bestEffort { refreshSdFree() }
        delay(200)
        bestEffort { refreshAppStatus() }
    }

    private suspend fun refreshBattery() {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.BATTERY, type = "video_bat"),
        )
        if (response.rval < 0) return
        val level = response.paramText?.trim()?.toIntOrNull()?.takeIf { it in 1..5 }
        val charging = response.type == "adapter"
        _telemetry.update { it.copy(battery = BatteryState(level = level, charging = charging)) }
    }

    private suspend fun refreshSdFree() {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.SD_FREE, type = "free"),
        )
        if (response.rval < 0) return
        val value = response.paramInt?.toLong() ?: response.paramText?.trim()?.toLongOrNull()
        if (value != null) {
            _telemetry.update { it.copy(sdFreeRaw = value) }
        }
    }

    private suspend fun refreshAppStatus() {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.APP_STATUS, type = "app_status"),
        )
        if (response.rval < 0) return
        val status = response.paramText?.trim()
        if (!status.isNullOrEmpty()) {
            _telemetry.update { it.copy(appStatus = status) }
        }
    }

    suspend fun getSettingSpec(key: String): SettingSpec {
        if (key == CameraProtocol.Keys.TV_MODE) {
            return SettingSpec(
                key = key,
                currentValue = _settings.value[key],
                options = listOf("NTSC", "PAL"),
                settable = true,
            )
        }
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.GET_SETTING_SPEC,
                param = JsonPrimitive(key),
            ),
        )
        if (response.rval < 0) {
            throw CameraException(
                CameraFailureKind.RemoteError,
                "read setting spec failed",
                rval = response.rval,
            )
        }
        return SettingSpec(
            key = key,
            currentValue = _settings.value[key],
            options = response.optionValues(),
            settable = response.permission == "settable",
        )
    }

    suspend fun setSetting(key: String, value: String) {
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive(value),
                type = key,
            ),
        )
        requireSuccess(response, "save setting $key")
        _settings.update { it + (key to value) }
    }

    suspend fun switchMode() {
        val expected = if (_cameraMode.value == CameraMode.Video) CameraMode.Photo else CameraMode.Video
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive("nil"),
                type = CameraProtocol.Keys.SWITCH_MODE,
            ),
        )
        requireSuccess(response, "switch mode")
        _cameraMode.value = expected
        bestEffort { refreshSettings() }
        if (CameraProtocol.Keys.PHOTO_MODE !in _settings.value) {
            _cameraMode.value = expected
        }
    }

    suspend fun syncClock() {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive(now),
                type = CameraProtocol.Keys.CAMERA_CLOCK,
            ),
        )
        requireSuccess(response, "sync clock")
        _settings.update { it + (CameraProtocol.Keys.CAMERA_CLOCK to now) }
    }

    suspend fun formatSd() {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.FORMAT_SD, param = "C"),
        )
        requireSuccess(response, "format SD card")
        withContext(NonCancellable) {
            delay(1000)
            disconnect()
        }
    }

    suspend fun factoryReset() {
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive("on"),
                type = CameraProtocol.Keys.DEFAULT_SETTING,
            ),
        )
        if (response.rval < 0) {
            throw CameraException(
                CameraFailureKind.RemoteError,
                "factory reset failed",
                rval = response.rval,
            )
        }
        withContext(NonCancellable) {
            delay(1000)
            disconnect()
        }
    }

    suspend fun setWifiSsid(ssid: String) {
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive(ssid),
                type = CameraProtocol.Keys.WIFI_SSID,
            ),
        )
        requireSuccess(response, "set Wi-Fi name")
        withContext(NonCancellable) {
            delay(500)
            disconnect()
        }
    }

    suspend fun setWifiPassword(password: String) {
        val response = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.SET_PARAM,
                param = JsonPrimitive(password),
                type = CameraProtocol.Keys.WIFI_PASSWORD,
            ),
        )
        requireSuccess(response, "set Wi-Fi password")
        withContext(NonCancellable) {
            delay(500)
            disconnect()
        }
    }

    suspend fun sendNoneForce() {
        client.request(
            CameraProtocol.command(CameraProtocol.Msg.PHOTO_NONE_FORCE, param = "none_force"),
        )
    }

    suspend fun sendCancel() {
        client.request(CameraCommand(CameraProtocol.Msg.CANCEL))
    }

    suspend fun startRecording() {
        val response = client.request(CameraCommand(CameraProtocol.Msg.RECORD_START))
        requireSuccess(response, "start recording")
        _telemetry.update { it.copy(appStatus = "record") }
    }

    suspend fun stopRecording() {
        val response = client.request(CameraCommand(CameraProtocol.Msg.RECORD_STOP))
        requireSuccess(response, "stop recording")
        _telemetry.update { it.copy(appStatus = "idle") }
    }

    suspend fun recordingSeconds(): Int {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.RECORD_TIME, type = "video_time"),
        )
        if (response.rval < 0) {
            throw CameraException(
                CameraFailureKind.RemoteError,
                "read recording time failed",
                rval = response.rval,
            )
        }
        return response.paramText?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    suspend fun takePhoto() {
        val response = client.request(CameraCommand(CameraProtocol.Msg.TAKE_PHOTO))
        requireSuccess(response, "take photo")
    }

    suspend fun listFolders(): List<CameraFolder> {
        val response = client.request(
            CameraProtocol.command(
                CameraProtocol.Msg.LIST_DIR,
                param = CameraUrls.rootParam(),
            ),
        )
        requireSuccess(response, "list camera folders")
        return response.listingEntries()
            .filter { it.name.endsWith("/") }
            .map { CameraFolder(name = it.name.trimEnd('/'), attrs = it.attrs) }
    }

    suspend fun listFiles(folder: String): List<CameraFile> {
        val response = client.request(
            CameraProtocol.command(
                CameraProtocol.Msg.LIST_DIR,
                param = CameraUrls.folderParam(folder),
            ),
        )
        requireSuccess(response, "list camera files")
        return response.listingEntries()
            .filterNot { it.name.endsWith("/") }
            .map { CameraFile(folder = folder, name = it.name, attrs = it.attrs) }
    }

    suspend fun deleteFile(file: CameraFile) {
        val response = client.request(
            CameraProtocol.command(CameraProtocol.Msg.DELETE_FILE, param = file.remotePath),
        )
        requireSuccess(response, "delete camera file")
    }

    suspend fun uploadFirmware(
        file: File,
        phoneIp: String?,
        onProgress: (Float) -> Unit = {},
    ) {
        if (!file.isFile) throw IOException("firmware file does not exist")
        bestEffort {
            client.request(CameraProtocol.command(CameraProtocol.Msg.LIST_SD, param = "/tmp/SD0"))
        }
        delay(200)
        if (!phoneIp.isNullOrBlank()) {
            bestEffort {
                client.request(
                    CameraProtocol.command(
                        CameraProtocol.Msg.SEND_FILE_NOTICE,
                        param = phoneIp,
                        type = "TCP",
                    ),
                )
            }
            delay(280)
        }
        delay(220)
        val extra = buildJsonObject {
            put("offset", JsonPrimitive(0))
            put("size", JsonPrimitive(file.length()))
            put("md5sum", JsonPrimitive(CameraProtocol.md5HexNoLeadingZeros(file)))
        }
        val declaration = client.request(
            CameraCommand(
                msgId = CameraProtocol.Msg.FIRMWARE,
                param = JsonPrimitive("firmware.bin"),
                extra = extra,
            ),
        )
        if (declaration.rval < 0) {
            throw CameraException(
                CameraFailureKind.RemoteError,
                "camera rejected firmware upload",
                rval = declaration.rval,
            )
        }
        delay(880)
        uploadFirmwareFile(file, onProgress)
        delay(5800)
        bestEffort {
            client.request(CameraCommand(CameraProtocol.Msg.REBOOT), timeoutMs = 5000)
        }
        disconnect()
    }

    private suspend fun uploadFirmwareFile(file: File, onProgress: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val uploadSocket: Socket = network.cameraSocketFactory().createSocket()
            try {
                uploadSocket.connect(
                    InetSocketAddress(CameraProtocol.DEFAULT_HOST, CameraProtocol.FILE_PORT),
                    5000,
                )
                val output = uploadSocket.getOutputStream()
                Thread.sleep(200)
                val total = file.length().coerceAtLeast(1L)
                var copied = 0L
                val buffer = ByteArray(64 * 1024)
                file.inputStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        runCatching { onProgress((copied.toFloat() / total).coerceIn(0f, 1f)) }
                    }
                }
                output.flush()
            } finally {
                runCatching { uploadSocket.close() }
            }
        }
    }

    private fun requireSuccess(message: CameraMessage, action: String) {
        if (message.rval != 0) {
            throw CameraException(
                CameraFailureKind.RemoteError,
                "$action failed with rval ${message.rval}",
                rval = message.rval,
            )
        }
    }

    private suspend fun bestEffort(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Best-effort operation; connection state is reported separately.
        }
    }
}
