package com.aee.mokacam.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.aee.mokacam.app.AppContainer

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer is not provided")
}
