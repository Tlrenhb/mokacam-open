package com.aee.mokacam.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Shell : Route

    @Serializable
    data object Live : Route

    @Serializable
    data object CameraSettings : Route

    @Serializable
    data object WifiSettings : Route

    @Serializable
    data object Firmware : Route

    @Serializable
    data class Viewer(val index: Int) : Route

    @Serializable
    data object Downloads : Route

    @Serializable
    data object Diagnostics : Route

    @Serializable
    data object AppSettings : Route

    @Serializable
    data object Support : Route

    @Serializable
    data object Legal : Route

    @Serializable
    data object About : Route
}
