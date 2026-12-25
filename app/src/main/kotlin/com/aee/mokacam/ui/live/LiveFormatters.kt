package com.aee.mokacam.ui.live

import com.aee.mokacam.data.camera.PhotoModeKind
import com.aee.mokacam.data.camera.PhotoModeState

internal fun photoWaitMs(photoMode: PhotoModeState): Long = when (photoMode.kind) {
    PhotoModeKind.Single -> 2800L
    PhotoModeKind.Burst -> 7000L
    PhotoModeKind.SelfTimer -> (photoMode.selfTimer.removeSuffix("s").toIntOrNull() ?: 0) * 1000L
}

internal fun formatElapsed(seconds: Int): String {
    val total = seconds.coerceAtLeast(0)
    return "%02d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

internal fun formatVideoResolution(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val fps = raw.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
        .getOrNull(1)?.removeSuffix("P")?.removeSuffix("p")
    return when {
        raw.contains("3840") -> if (!fps.isNullOrEmpty()) "4K/$fps" else raw
        raw == "1280x720  25P SuperView" -> "720P/25"
        raw == "1280x720  30P SuperView" -> "720P/30"
        raw.contains("x") -> {
            val height = raw.substringAfter("x").substringBefore(" ").trim()
            if (height.isNotEmpty() && !fps.isNullOrEmpty()) "${height}P/$fps" else raw
        }
        else -> raw
    }
}

internal fun formatPhotoSize(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return raw.substringBefore("(").trim().ifEmpty { raw }
}
