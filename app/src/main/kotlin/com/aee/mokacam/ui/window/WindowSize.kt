package com.aee.mokacam.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalIsWideScreen = compositionLocalOf { false }

@Composable
fun rememberIsWideScreen(): Boolean {
    val configuration = LocalConfiguration.current
    return isWideWindow(
        width = configuration.screenWidthDp.dp,
        height = configuration.screenHeightDp.dp,
    )
}

internal fun isWideWindow(width: Dp, height: Dp): Boolean {
    if (width <= 0.dp || height <= 0.dp) return false
    return width >= 840.dp || (width >= 600.dp && height / width < 1.2f)
}
