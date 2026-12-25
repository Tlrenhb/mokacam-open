package com.aee.mokacam.data.camera

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CameraClientTest {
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
    fun connectsGetsTokenAndReadsSettings() = runBlocking {
        var tokenRequests = 0
        val server = FakeCameraServer { request, _ ->
            when (request["msg_id"]!!.jsonPrimitive.int) {
                257 -> {
                    tokenRequests++
                    listOf(response(257, param = "4242", type = "token"))
                }
                3 -> listOf(
                    buildJsonObject {
                        put("msg_id", JsonPrimitive(3))
                        put("rval", JsonPrimitive(0))
                        put(
                            "param",
                            JsonPrimitive("""[{"video_resolution":"1920x1080 30P"},{"photo_mode":"No in photo mode!"}]"""),
                        )
                    }.toString(),
                )
                else -> emptyList()
            }
        }
        val client = CameraClient("127.0.0.1", server.port, defaultRequestTimeoutMs = 1000)
        try {
            client.connect()
            assertEquals(1, tokenRequests)
            assertEquals(4242, (client.state.value as CameraConnectionState.Connected).token)
            val settings = CameraProtocol.parseSettings(
                client.request(CameraCommand(CameraProtocol.Msg.GET_ALL_SETTINGS)).param,
            )
            assertEquals("1920x1080 30P", settings["video_resolution"])
        } finally {
            client.disconnect()
            server.close()
        }
    }

    @Test
    fun refreshesTokenAndRetriesOnceWhenRvalIsMinusFour() = runBlocking {
        var tokenCalls = 0
        var batteryCalls = 0
        val server = FakeCameraServer { request, _ ->
            when (request["msg_id"]!!.jsonPrimitive.int) {
                257 -> {
                    tokenCalls++
                    listOf(response(257, param = if (tokenCalls == 1) "111" else "222", type = "token"))
                }
                13 -> {
                    batteryCalls++
                    if (batteryCalls == 1) listOf(response(13, rval = -4))
                    else listOf(response(13, param = "4", type = "video_bat"))
                }
                else -> emptyList()
            }
        }
        val client = CameraClient("127.0.0.1", server.port, defaultRequestTimeoutMs = 1000)
        try {
            client.connect()
            val response = client.request(
                CameraProtocol.command(CameraProtocol.Msg.BATTERY, type = "video_bat"),
            )
            assertEquals(0, response.rval)
            assertEquals("4", response.paramText)
            assertEquals(2, tokenCalls)
            assertEquals(2, batteryCalls)
            assertEquals(222, (client.state.value as CameraConnectionState.Connected).token)
        } finally {
            client.disconnect()
            server.close()
        }
    }

    @Test
    fun timesOutWhenCameraDoesNotAnswer() {
        runBlocking {
            val server = FakeCameraServer { request, _ ->
                when (request["msg_id"]!!.jsonPrimitive.int) {
                    257 -> listOf(response(257, param = "1", type = "token"))
                    else -> emptyList()
                }
            }
            val client = CameraClient("127.0.0.1", server.port, defaultRequestTimeoutMs = 200)
            try {
                client.connect()
                assertThrows(CameraException::class.java) {
                    runBlocking {
                        client.request(
                            CameraProtocol.command(CameraProtocol.Msg.BATTERY, type = "video_bat"),
                        )
                    }
                }
            } finally {
                client.disconnect()
                server.close()
            }
        }
    }

    @Test
    fun emitsUnsolicitedMessagesAsEvents() = runBlocking {
        val server = FakeCameraServer { request, _ ->
            when (request["msg_id"]!!.jsonPrimitive.int) {
                257 -> listOf(response(257, param = "9", type = "token"))
                1 -> listOf(
                    response(1798, type = "z09"),
                    response(1, param = "idle", type = "app_status"),
                )
                else -> emptyList()
            }
        }
        val client = CameraClient("127.0.0.1", server.port, defaultRequestTimeoutMs = 1000)
        try {
            client.connect()
            val event = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(2000) { client.events.first() }
            }
            val response = client.request(
                CameraProtocol.command(CameraProtocol.Msg.APP_STATUS, type = "app_status"),
            )
            assertEquals("idle", response.paramText)
            assertEquals(1798, event.await().msgId)
        } finally {
            client.disconnect()
            server.close()
        }
    }
}
