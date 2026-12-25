package com.aee.mokacam.data.camera

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.math.BigInteger
import java.security.MessageDigest

/**
 * Wire format recovered from AEE Mokacam 1.08 (see docs/protocol.md).
 */
object CameraProtocol {
    const val DEFAULT_HOST = "192.168.42.1"
    const val COMMAND_PORT = 7878
    const val FILE_PORT = 8787
    const val RTSP_URL = "rtsp://192.168.42.1/live"
    const val MEDIA_ROOT = "/tmp/SD0/moka/"
    const val MEDIA_BASE_URL = "http://192.168.42.1/SD/moka/"
    const val INITIAL_TOKEN = -1000
    const val DEFAULT_REQUEST_TIMEOUT_MS = 3000L

    object Msg {
        const val APP_STATUS = 1
        const val SET_PARAM = 2
        const val GET_ALL_SETTINGS = 3
        const val FORMAT_SD = 4
        const val SD_FREE = 5
        const val REBOOT = 8
        const val GET_SETTING_SPEC = 9
        const val BATTERY = 13
        const val TOKEN = 257
        const val PHOTO_NONE_FORCE = 259
        const val CANCEL = 260
        const val SEND_FILE_NOTICE = 261
        const val RECORD_START = 513
        const val RECORD_STOP = 514
        const val RECORD_TIME = 515
        const val TAKE_PHOTO = 769
        const val DELETE_FILE = 1281
        const val LIST_DIR = 1282
        const val LIST_SD = 1283
        const val FIRMWARE = 1286
    }

    object Keys {
        const val VIDEO_RESOLUTION = "video_resolution"
        const val VIDEO_QUALITY = "video_quality"
        const val VIDEO_STAMP = "video_stamp"
        const val VIDEO_FOV = "video_fov"
        const val PHOTO_SIZE = "photo_size"
        const val PHOTO_BURST_RATE = "photo_burstRate"
        const val PHOTO_SELF_TIMER = "photo_selfTimer"
        const val PHOTO_STAMP = "photo_stamp"
        const val LOOP_RECORD = "Loop_Record"
        const val BEEP = "Beep"
        const val STATUS_LED = "Status_LED"
        const val TV_MODE = "TV_Mode"
        const val LANGUAGE = "Language"
        const val CAMERA_CLOCK = "camera_clock"
        const val SW_VERSION = "sw_version"
        const val PHOTO_MODE = "photo_mode"
        const val SWITCH_MODE = "Switch_mode"
        const val DEFAULT_SETTING = "default_setting"
        const val WIFI_SSID = "wifi_ssid"
        const val WIFI_PASSWORD = "wifi_password"
    }

    val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    fun command(msgId: Int, param: String? = null, type: String? = null): CameraCommand =
        CameraCommand(
            msgId = msgId,
            param = param?.let(::JsonPrimitive),
            type = type,
        )

    fun parseMessage(text: String): CameraMessage? = runCatching {
        val obj = json.parseToJsonElement(text) as? JsonObject ?: return null
        CameraMessageParser.parse(obj)
    }.getOrNull()

    fun parseMessage(obj: JsonObject): CameraMessage? = CameraMessageParser.parse(obj)

    fun parseSettings(param: JsonElement?): Map<String, String> {
        val root = when (param) {
            null, JsonNull -> return emptyMap()
            is JsonPrimitive -> runCatching { json.parseToJsonElement(param.content) }.getOrNull()
                ?: return emptyMap()
            else -> param
        }
        val result = LinkedHashMap<String, String>()
        when (root) {
            is JsonArray -> root.forEach { element ->
                (element as? JsonObject)?.forEach { (key, value) ->
                    result[key] = value.scalarText().orEmpty()
                }
            }
            is JsonObject -> root.forEach { (key, value) ->
                result[key] = value.scalarText().orEmpty()
            }
            else -> Unit
        }
        return result
    }

    fun parseListing(listing: JsonElement?): List<CameraListingEntry> {
        val root = when (listing) {
            null, JsonNull -> return emptyList()
            is JsonPrimitive -> runCatching { json.parseToJsonElement(listing.content) }.getOrNull()
                ?: return emptyList()
            else -> listing
        }
        val entries = ArrayList<CameraListingEntry>()
        if (root is JsonArray) {
            root.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                obj.forEach { (name, value) ->
                    if (name.endsWith("_thm.mp4") || name.endsWith("_thm.MP4")) return@forEach
                    entries += CameraListingEntry(name = name, attrs = value.scalarText().orEmpty())
                }
            }
        }
        return entries.sortedWith(
            compareByDescending<CameraListingEntry> { it.attrs }.thenBy { it.name },
        )
    }

    fun md5HexNoLeadingZeros(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return BigInteger(1, digest.digest()).toString(16)
    }
}

fun JsonElement?.scalarText(): String? = when (this) {
    null, JsonNull -> null
    is JsonPrimitive -> content
    else -> toString()
}

data class CameraCommand(
    val msgId: Int,
    val param: JsonElement? = null,
    val type: String? = null,
    val extra: JsonObject? = null,
) {
    fun toJsonString(token: Int): String = buildJsonObject {
        put("msg_id", JsonPrimitive(msgId))
        put("token", JsonPrimitive(token))
        param?.let { put("param", it) }
        type?.let { put("type", JsonPrimitive(it)) }
        extra?.forEach { (key, value) -> put(key, value) }
    }.toString()
}

data class CameraMessage(
    val msgId: Int,
    val rval: Int,
    val param: JsonElement?,
    val listing: JsonElement?,
    val type: String?,
    val options: JsonElement?,
    val permission: String?,
    val md5sum: String?,
) {
    val paramText: String? get() = param.scalarText()
    val paramInt: Int? get() = (param as? JsonPrimitive)?.intOrNull
    val ok: Boolean get() = rval == 0

    fun listingEntries(): List<CameraListingEntry> = CameraProtocol.parseListing(listing)

    fun optionValues(): List<String> {
        val element = options ?: return emptyList()
        val array = when (element) {
            is JsonArray -> element
            is JsonPrimitive -> runCatching {
                CameraProtocol.json.parseToJsonElement(element.content) as? JsonArray
            }.getOrNull()
            else -> null
        } ?: return emptyList()
        return array.mapNotNull { it.scalarText() }
    }
}

data class CameraListingEntry(val name: String, val attrs: String)

object CameraMessageParser {
    fun parse(obj: JsonObject): CameraMessage? {
        val msgId = obj["msg_id"]?.jsonPrimitive?.intOrNull
            ?: obj["msg_id"]?.scalarText()?.toIntOrNull()
            ?: return null
        val rval = obj["rval"]?.jsonPrimitive?.intOrNull
            ?: obj["rval"]?.scalarText()?.toIntOrNull()
            ?: 0
        return CameraMessage(
            msgId = msgId,
            rval = rval,
            param = obj["param"],
            listing = obj["listing"],
            type = obj["type"]?.scalarText(),
            options = obj["options"],
            permission = obj["permission"]?.scalarText(),
            md5sum = obj["md5sum"]?.scalarText(),
        )
    }
}

object CameraUrls {
    private val mediaBase: HttpUrl = CameraProtocol.MEDIA_BASE_URL.toHttpUrl()

    fun fileUrl(folder: String, name: String): String = mediaBase.newBuilder()
        .addPathSegment(folder)
        .addPathSegment(name)
        .build()
        .toString()

    fun remotePath(folder: String, name: String): String =
        "${CameraProtocol.MEDIA_ROOT}$folder/$name"

    fun rootParam(): String = CameraProtocol.MEDIA_ROOT

    fun folderParam(folder: String): String = "${CameraProtocol.MEDIA_ROOT}$folder/"
}
