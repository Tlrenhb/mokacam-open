package com.aee.mokacam.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A small, original illustration of the cube-shaped action camera used on the home card.
 * No bitmap from the original APK is reused.
 */
@Composable
fun CameraIllustration(modifier: Modifier = Modifier) {
    val glow = MiuixTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bodyW = w * 0.78f
        val bodyH = h * 0.84f
        val left = (w - bodyW) / 2f
        val top = (h - bodyH) / 2f
        val corner = bodyW * 0.16f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.52f, h * 0.52f),
                radius = w * 0.55f,
            ),
            center = Offset(w * 0.52f, h * 0.52f),
            radius = w * 0.55f,
        )

        // Soft shadow under the body.
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(left + bodyW * 0.05f, top + bodyH * 0.91f),
            size = Size(bodyW * 0.92f, bodyH * 0.12f),
            cornerRadius = CornerRadius(corner, corner),
        )

        // Right side face gives the body its cube depth.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF4A4A4D), Color(0xFF242426)),
                startY = top,
                endY = top + bodyH,
            ),
            topLeft = Offset(left + bodyW * 0.80f, top + bodyH * 0.03f),
            size = Size(bodyW * 0.20f, bodyH * 0.92f),
            cornerRadius = CornerRadius(corner * 0.65f, corner * 0.65f),
        )

        // Front face.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF3B3B3E), Color(0xFF1B1B1D)),
                startY = top,
                endY = top + bodyH,
            ),
            topLeft = Offset(left, top),
            size = Size(bodyW * 0.84f, bodyH),
            cornerRadius = CornerRadius(corner, corner),
        )

        // Top edge light.
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(left + bodyW * 0.06f, top + bodyH * 0.025f),
            size = Size(bodyW * 0.68f, bodyH * 0.018f),
            cornerRadius = CornerRadius(bodyH * 0.01f, bodyH * 0.01f),
        )

        // Lens rings.
        val lensCenter = Offset(left + bodyW * 0.42f, top + bodyH * 0.47f)
        val lensRadius = bodyW * 0.25f
        drawCircle(color = Color(0xFF09090A), radius = lensRadius, center = lensCenter)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF353A46), Color(0xFF08090C)),
                center = Offset(lensCenter.x - lensRadius * 0.28f, lensCenter.y - lensRadius * 0.30f),
                radius = lensRadius * 1.1f,
            ),
            radius = lensRadius * 0.80f,
            center = lensCenter,
        )
        drawCircle(
            color = Color(0xFF4A5A8A).copy(alpha = 0.55f),
            radius = lensRadius * 0.52f,
            center = lensCenter + Offset(lensRadius * 0.14f, lensRadius * 0.18f),
            style = Stroke(width = lensRadius * 0.08f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.80f),
            radius = lensRadius * 0.11f,
            center = Offset(lensCenter.x - lensRadius * 0.34f, lensCenter.y - lensRadius * 0.38f),
        )

        // Small shutter / status button.
        val buttonCenter = Offset(left + bodyW * 0.68f, top + bodyH * 0.28f)
        drawCircle(color = Color(0xFF111113), radius = bodyW * 0.10f, center = buttonCenter)
        drawCircle(color = Color(0xFF55565B), radius = bodyW * 0.065f, center = buttonCenter)
        drawCircle(
            color = Color(0xFFFF5E52),
            radius = bodyW * 0.018f,
            center = Offset(left + bodyW * 0.64f, top + bodyH * 0.70f),
        )
    }
}
