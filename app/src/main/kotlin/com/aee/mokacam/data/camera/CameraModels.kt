package com.aee.mokacam.data.camera

import java.util.Locale

enum class CameraMode { Video, Photo }

enum class PhotoModeKind { Single, Burst, SelfTimer }

data class PhotoModeState(
    val kind: PhotoModeKind = PhotoModeKind.Single,
    val burstRate: String = "off",
    val selfTimer: String = "off",
)

data class BatteryState(val level: Int? = null, val charging: Boolean = false)

data class CameraTelemetry(
    val battery: BatteryState? = null,
    val sdFreeRaw: Long? = null,
    val appStatus: String? = null,
)

data class CameraFolder(val name: String, val attrs: String)

data class CameraFile(
    val folder: String,
    val name: String,
    val attrs: String,
) {
    val remotePath: String get() = CameraUrls.remotePath(folder, name)
    val url: String get() = CameraUrls.fileUrl(folder, name)
    val extension: String get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val isImage: Boolean get() = extension in IMAGE_EXTENSIONS
    val isVideo: Boolean get() = !isImage
    val mimeType: String get() = MIME_TYPES[extension] ?: "application/octet-stream"
    val timestamp: String?
        get() = attrs.take(19).takeIf { DATE_PATTERN.matches(it) }

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")
        private val DATE_PATTERN = Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")
        private val MIME_TYPES = mapOf(
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "webp" to "image/webp",
            "bmp" to "image/bmp",
            "mp4" to "video/mp4",
            "mov" to "video/quicktime",
            "avi" to "video/x-msvideo",
            "mkv" to "video/x-matroska",
        )
    }
}

data class SettingSpec(
    val key: String,
    val currentValue: String?,
    val options: List<String>,
    val settable: Boolean,
)

enum class CameraFailureKind {
    NetworkUnavailable,
    LocalNetworkPermission,
    ConnectTimeout,
    ConnectFailed,
    TokenFailed,
    ConnectionClosed,
    RequestTimeout,
    RemoteError,
    Protocol,
    Io,
    Unknown,
}

class CameraException(
    val kind: CameraFailureKind,
    message: String,
    val rval: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

sealed interface CameraConnectionState {
    data object Disconnected : CameraConnectionState
    data object Connecting : CameraConnectionState
    data class Connected(val token: Int) : CameraConnectionState
    data class Failed(val error: CameraException) : CameraConnectionState
}
