package com.aee.mokacam.data.camera

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CameraProtocolTest {
    @Test
    fun parsesSettingsFromStringAndArray() {
        val text = """[{"video_resolution":"1920x1080 30P"},{"Beep":"on"}]"""
        val asString = buildJsonObject {
            put("msg_id", JsonPrimitive(3))
            put("rval", JsonPrimitive(0))
            put("param", JsonPrimitive(text))
        }.toString()
        val message = CameraProtocol.parseMessage(asString)
        assertEquals(3, message?.msgId)
        assertEquals(
            mapOf("video_resolution" to "1920x1080 30P", "Beep" to "on"),
            CameraProtocol.parseSettings(message?.param),
        )

        val asArray = buildJsonObject {
            put("msg_id", JsonPrimitive(3))
            put("rval", JsonPrimitive(0))
            put(
                "param",
                buildJsonArray {
                    add(buildJsonObject { put("photo_size", JsonPrimitive("16M")) })
                },
            )
        }
        assertEquals(mapOf("photo_size" to "16M"), CameraProtocol.parseSettings(asArray["param"]))
    }

    @Test
    fun parsesListingAndDropsThumbnailCompanions() {
        val message = buildJsonObject {
            put("msg_id", JsonPrimitive(1282))
            put("rval", JsonPrimitive(0))
            put(
                "listing",
                buildJsonArray {
                    add(buildJsonObject { put("100MEDIA/", JsonPrimitive("2019-01-01 10:00:00")) })
                    add(buildJsonObject { put("IMG_0002.JPG", JsonPrimitive("2019-01-02 10:00:00")) })
                    add(buildJsonObject { put("VID_0001_thm.mp4", JsonPrimitive("2019-01-03 10:00:00")) })
                },
            )
        }
        val parsed = CameraProtocol.parseMessage(message)!!
        assertEquals(
            listOf("IMG_0002.JPG", "100MEDIA/"),
            parsed.listingEntries().map { it.name },
        )
    }

    @Test
    fun parsesOptionsEncodedAsJsonString() {
        val message = CameraProtocol.parseMessage(
            buildJsonObject {
                put("msg_id", JsonPrimitive(9))
                put("rval", JsonPrimitive(0))
                put("param", JsonPrimitive("photo_burstRate"))
                put("options", JsonPrimitive("""["off","3p","10p"]"""))
                put("permission", JsonPrimitive("settable"))
            }.toString(),
        )!!
        assertEquals(listOf("off", "3p", "10p"), message.optionValues())
        assertEquals("photo_burstRate", message.paramText)
        assertEquals("settable", message.permission)
    }

    @Test
    fun encodesCommandsWithGlobalTokenAndOptionalFields() {
        val json = CameraCommand(
            msgId = 9,
            param = JsonPrimitive("video_resolution"),
        ).toJsonString(token = 42)
        val obj = CameraProtocol.json.parseToJsonElement(json).jsonObject
        assertEquals(9, obj["msg_id"]!!.jsonPrimitive.content.toInt())
        assertEquals(42, obj["token"]!!.jsonPrimitive.content.toInt())
        assertEquals("video_resolution", obj["param"]!!.jsonPrimitive.content)
        assertNull(obj["type"])

        val firmware = CameraCommand(
            msgId = 1286,
            param = JsonPrimitive("firmware.bin"),
            extra = buildJsonObject {
                put("offset", JsonPrimitive(0))
                put("size", JsonPrimitive(1024))
                put("md5sum", JsonPrimitive("abc"))
            },
        ).toJsonString(token = 7)
        assertEquals(7, CameraProtocol.json.parseToJsonElement(firmware).jsonObject["token"]!!.jsonPrimitive.content.toInt())
        assertEquals("abc", CameraProtocol.json.parseToJsonElement(firmware).jsonObject["md5sum"]!!.jsonPrimitive.content)
    }

    @Test
    fun buildsEncodedMediaUrl() {
        assertEquals(
            "http://192.168.42.1/SD/moka/100MEDIA/IMG%201.JPG",
            CameraUrls.fileUrl("100MEDIA", "IMG 1.JPG"),
        )
        assertEquals(
            "/tmp/SD0/moka/100MEDIA/IMG_0001.JPG",
            CameraUrls.remotePath("100MEDIA", "IMG_0001.JPG"),
        )
        assertEquals("/tmp/SD0/moka/100MEDIA/", CameraUrls.folderParam("100MEDIA"))
    }

    @Test
    fun computesLegacyMd5WithoutLeadingZeros() {
        val file = File.createTempFile("mokacam-md5", ".bin")
        try {
            file.writeText("abc")
            assertEquals(
                "900150983cd24fb0d6963f7d28e17f72",
                CameraProtocol.md5HexNoLeadingZeros(file),
            )
        } finally {
            file.delete()
        }
    }

    @Test
    fun recognizesFileTypesAndTimestamps() {
        val image = CameraFile("100MEDIA", "IMG_0001.JPG", "2020-09-01 12:00:00")
        assertTrue(image.isImage)
        assertEquals("image/jpeg", image.mimeType)
        assertEquals("2020-09-01 12:00:00", image.timestamp)
        val video = CameraFile("100MEDIA", "VID_0001.MP4", "2020-09-01 12:00:01")
        assertTrue(video.isVideo)
        assertEquals("video/mp4", video.mimeType)
        assertNull(CameraFile("100MEDIA", "X.JPG", "unknown").timestamp)
    }
}
