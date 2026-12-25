package com.aee.mokacam.data.camera

import com.aee.mokacam.data.network.ActiveTransport
import com.aee.mokacam.data.network.CameraNetworkController
import com.aee.mokacam.data.network.WifiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import javax.net.SocketFactory

private class FakeCameraNetwork : CameraNetworkController {
    val mutableState = MutableStateFlow(
        WifiState(
            wifiEnabled = true,
            wifiIp = "192.168.42.2",
            cameraIp = "192.168.42.1",
            cameraSubnet = true,
            cameraNetworkAvailable = true,
            activeTransport = ActiveTransport.Wifi,
        ),
    )
    override val state: StateFlow<WifiState> = mutableState
    var bindCount = 0
    var unbindCount = 0
    var localNetworkAccess = true

    override fun refresh() = Unit
    override fun cameraSocketFactory(): SocketFactory = SocketFactory.getDefault()
    override fun bindProcessToCameraNetwork(): Boolean {
        bindCount++
        return true
    }

    override fun unbindProcess() {
        unbindCount++
    }

    override fun hasLocalNetworkAccess(): Boolean = localNetworkAccess
}

class CameraRepositoryTest {
    private fun response(
        msgId: Int,
        rval: Int = 0,
        param: String? = null,
        type: String? = null,
    ): String = buildJsonObject {
        put("msg_id", JsonPrimitive(msgId))
        put("rval", JsonPrimitive(rval))
        if (param != null) put("param", JsonPrimitive(param))
        if (type != null) put("type", JsonPrimitive(type))
    }.toString()

    @Test
    fun connectSettingsPhotoModeAndGalleryWork() {
        var photoMode = "No in photo mode!"
        var burstRate = "off"
        var selfTimer = "off"
        var beep = "on"

        val server = FakeCameraServer { request, _ ->
            val msgId = request["msg_id"]!!.jsonPrimitive.int
            val param = request["param"]?.jsonPrimitive?.content
            val type = request["type"]?.jsonPrimitive?.content
            when (msgId) {
                257 -> listOf(response(257, param = "3456", type = "token"))
                3 -> {
                    val settings = buildJsonObject {
                        put("video_resolution", JsonPrimitive("1920x1080 30P"))
                        put("photo_size", JsonPrimitive("16.0M(4608×3456)"))
                        put("photo_mode", JsonPrimitive(photoMode))
                        put("photo_burstRate", JsonPrimitive(burstRate))
                        put("photo_selfTimer", JsonPrimitive(selfTimer))
                        put("Beep", JsonPrimitive(beep))
                        put("sw_version", JsonPrimitive("1.0.0"))
                    }
                    listOf(
                        buildJsonObject {
                            put("msg_id", JsonPrimitive(3))
                            put("rval", JsonPrimitive(0))
                            put("param", JsonPrimitive(settings.toString()))
                        }.toString(),
                    )
                }
                13 -> listOf(response(13, param = "4", type = "video_bat"))
                5 -> listOf(response(5, param = "1024", type = "free"))
                1 -> listOf(response(1, param = "idle", type = "app_status"))
                2 -> {
                    when (type) {
                        "photo_burstRate" -> burstRate = param.orEmpty()
                        "photo_selfTimer" -> selfTimer = param.orEmpty()
                        "Beep" -> beep = param.orEmpty()
                        "Switch_mode" -> photoMode =
                            if (photoMode == "No in photo mode!") "photo" else "No in photo mode!"
                    }
                    listOf(response(2))
                }
                9 -> {
                    val options = when (param) {
                        "photo_burstRate" -> """["off","3p","5p","10p"]"""
                        "photo_selfTimer" -> """["off","2s","3s","5s"]"""
                        "Beep" -> """["off","on"]"""
                        else -> "[]"
                    }
                    listOf(
                        buildJsonObject {
                            put("msg_id", JsonPrimitive(9))
                            put("rval", JsonPrimitive(0))
                            put("param", JsonPrimitive(param.orEmpty()))
                            put("options", JsonPrimitive(options))
                            put("permission", JsonPrimitive("settable"))
                        }.toString(),
                    )
                }
                769 -> listOf(response(769))
                513, 514 -> listOf(response(msgId))
                515 -> listOf(response(515, param = "12", type = "video_time"))
                1282 -> {
                    val listing = when (param) {
                        "/tmp/SD0/moka/" -> buildJsonArray {
                            add(buildJsonObject { put("100MEDIA/", JsonPrimitive("2019-01-01 10:00:00")) })
                        }
                        "/tmp/SD0/moka/100MEDIA/" -> buildJsonArray {
                            add(buildJsonObject { put("IMG_2.JPG", JsonPrimitive("2019-01-02 10:00:00")) })
                            add(buildJsonObject { put("VID_1.MP4", JsonPrimitive("2019-01-01 10:00:00")) })
                        }
                        else -> buildJsonArray { }
                    }
                    listOf(
                        buildJsonObject {
                            put("msg_id", JsonPrimitive(1282))
                            put("rval", JsonPrimitive(0))
                            put("listing", listing)
                        }.toString(),
                    )
                }
                1281 -> listOf(response(1281))
                4 -> listOf(response(4))
                else -> emptyList()
            }
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val network = FakeCameraNetwork()
        val client = CameraClient("127.0.0.1", server.port, defaultRequestTimeoutMs = 1000)
        val repository = CameraRepository(client, network, scope, pollIntervalMs = 60_000)
        try {
            runBlocking {
                repository.connect()
                assertTrue(network.bindCount > 0)
                assertEquals("1920x1080 30P", repository.settings.value["video_resolution"])
                assertEquals(CameraMode.Video, repository.cameraMode.value)
                assertEquals(4, repository.telemetry.value.battery?.level)
                assertEquals(1024L, repository.telemetry.value.sdFreeRaw)
                assertEquals("idle", repository.telemetry.value.appStatus)

                val spec = repository.getSettingSpec("photo_burstRate")
                assertEquals(listOf("off", "3p", "5p", "10p"), spec.options)
                assertTrue(spec.settable)

                repository.setSetting("photo_burstRate", "3p")
                val photoModeState = withTimeout(2000) {
                    repository.photoMode.first { it.kind == PhotoModeKind.Burst }
                }
                assertEquals("3p", photoModeState.burstRate)

                repository.switchMode()
                assertEquals(CameraMode.Photo, repository.cameraMode.value)

                repository.takePhoto()
                repository.startRecording()
                assertEquals(12, repository.recordingSeconds())
                repository.stopRecording()

                val folders = repository.listFolders()
                assertEquals(listOf("100MEDIA"), folders.map { it.name })
                val files = repository.listFiles("100MEDIA")
                assertEquals(listOf("IMG_2.JPG", "VID_1.MP4"), files.map { it.name })
                assertTrue(files[0].isImage)
                assertTrue(files[1].isVideo)
                repository.deleteFile(files[1])

                repository.formatSd()
                assertTrue(repository.connection.value is CameraConnectionState.Disconnected)
                assertTrue(network.unbindCount > 0)
            }
        } finally {
            runBlocking { client.disconnect() }
            scope.cancel()
            server.close()
        }
    }

    @Test
    fun connectFailsWithoutCameraSubnet() {
        val network = FakeCameraNetwork()
        network.mutableState.value = WifiState(
            wifiEnabled = true,
            wifiIp = "192.168.1.20",
            cameraSubnet = false,
            cameraNetworkAvailable = false,
            activeTransport = ActiveTransport.Cellular,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = CameraClient("127.0.0.1", 1, defaultRequestTimeoutMs = 100)
        val repository = CameraRepository(client, network, scope, pollIntervalMs = 60_000)
        try {
            runBlocking {
                try {
                    repository.connect()
                    fail("connect should fail without a camera network")
                } catch (error: CameraException) {
                    assertEquals(CameraFailureKind.NetworkUnavailable, error.kind)
                }
                assertEquals(0, network.bindCount)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun connectFailsWithoutLocalNetworkPermission() {
        val network = FakeCameraNetwork()
        network.localNetworkAccess = false
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = CameraClient("127.0.0.1", 1, defaultRequestTimeoutMs = 100)
        val repository = CameraRepository(client, network, scope, pollIntervalMs = 60_000)
        try {
            runBlocking {
                try {
                    repository.connect()
                    fail("connect should fail without local network permission")
                } catch (error: CameraException) {
                    assertEquals(CameraFailureKind.LocalNetworkPermission, error.kind)
                }
                assertEquals(0, network.bindCount)
            }
        } finally {
            scope.cancel()
        }
    }
}
