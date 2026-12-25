package com.aee.mokacam.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Dark chrome that intentionally sits on top of live video or full-screen images. These controls
 * cannot inherit page surface colors without losing contrast, so this app-owned token set pins the
 * only media palette. Everything outside the camera, live player, and viewer continues to use
 * MiuixTheme color roles.
 */
object MediaOverlayColors {
    val Background = Color.Black
    val Content = Color.White
    val ContentMuted = Color.White.copy(alpha = 0.75f)
    val ContentSecondary = Color.White.copy(alpha = 0.8f)
    val ContentDisabled = Color.White.copy(alpha = 0.5f)

    val TopScrim = Color.Black.copy(alpha = 0.58f)
    val BottomScrim = Color.Black.copy(alpha = 0.80f)
    val ButtonBackground = Color.Black.copy(alpha = 0.38f)
    val ButtonBackgroundDisabled = Color.Black.copy(alpha = 0.25f)
    val ChipBackground = Color.Black.copy(alpha = 0.42f)
    val ChipBackgroundDisabled = Color.Black.copy(alpha = 0.25f)

    val ModeSelectedBackground = Color.White
    val ModeSelectedBackgroundDisabled = Color.White.copy(alpha = 0.45f)
    val ModeSelectedContent = Color.Black
    val ModeSelectedContentDisabled = Color.Black.copy(alpha = 0.5f)

    val Warning = Color(0xFFFF7A6E)
    val Recording = Color(0xFFE53935)
    val RecordingDot = Color(0xFFFF5A4F)
    val BadgeBackground = Color.Black.copy(alpha = 0.48f)
    val ViewerBar = Color(0xFF121214)
    val ViewerContentMuted = Color.White.copy(alpha = 0.65f)
}
