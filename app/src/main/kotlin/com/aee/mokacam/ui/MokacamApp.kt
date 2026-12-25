package com.aee.mokacam.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import com.aee.mokacam.ui.about.AboutScreen
import com.aee.mokacam.ui.appsettings.AppSettingsScreen
import com.aee.mokacam.ui.diagnostics.DiagnosticsScreen
import com.aee.mokacam.ui.downloads.DownloadsScreen
import com.aee.mokacam.ui.legal.LegalScreen
import com.aee.mokacam.ui.live.LiveScreen
import com.aee.mokacam.ui.navigation.Route
import com.aee.mokacam.ui.settings.CameraSettingsScreen
import com.aee.mokacam.ui.settings.FirmwareScreen
import com.aee.mokacam.ui.settings.WifiSettingsScreen
import com.aee.mokacam.ui.shell.AppShell
import com.aee.mokacam.ui.support.SupportScreen
import com.aee.mokacam.ui.viewer.ViewerScreen
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

@Composable
fun MokacamApp() {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var librarySegment by rememberSaveable { mutableIntStateOf(0) }
    val backStack = rememberNavBackStack<Route>(Route.Shell)

    fun push(route: Route) {
        if (route !in backStack) {
            backStack.add(route)
        }
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
    ) {
        entry<Route.Shell> {
            AppShell(
                selectedTab = selectedTab,
                onSelectedTabChange = { selectedTab = it },
                librarySegment = librarySegment,
                onLibrarySegmentChange = { librarySegment = it },
                isActive = backStack.lastOrNull() == Route.Shell,
                onOpenLive = { push(Route.Live) },
                onOpenCameraSettings = { push(Route.CameraSettings) },
                onOpenDownloads = { push(Route.Downloads) },
                onOpenDiagnostics = { push(Route.Diagnostics) },
                onOpenViewer = { index -> push(Route.Viewer(index)) },
                onOpenAppSettings = { push(Route.AppSettings) },
                onOpenSupport = { push(Route.Support) },
                onOpenLegal = { push(Route.Legal) },
                onOpenAbout = { push(Route.About) },
            )
        }
        entry<Route.Live> {
            LiveScreen(
                onBack = ::pop,
                onOpenSettings = { push(Route.CameraSettings) },
                onOpenGallery = {
                    selectedTab = 1
                    librarySegment = 1
                    while (backStack.size > 1) {
                        backStack.removeLastOrNull()
                    }
                },
            )
        }
        entry<Route.CameraSettings> {
            CameraSettingsScreen(
                onBack = ::pop,
                onOpenWifi = { push(Route.WifiSettings) },
                onOpenFirmware = { push(Route.Firmware) },
            )
        }
        entry<Route.WifiSettings> {
            WifiSettingsScreen(onBack = ::pop)
        }
        entry<Route.Firmware> {
            FirmwareScreen(onBack = ::pop)
        }
        entry<Route.Viewer> { route ->
            ViewerScreen(index = route.index, onBack = ::pop)
        }
        entry<Route.Downloads> {
            DownloadsScreen(
                onBack = ::pop,
                onOpenViewer = { index -> push(Route.Viewer(index)) },
            )
        }
        entry<Route.Diagnostics> {
            DiagnosticsScreen(onBack = ::pop)
        }
        entry<Route.AppSettings> {
            AppSettingsScreen(
                onBack = ::pop,
                onOpenDiagnostics = { push(Route.Diagnostics) },
            )
        }
        entry<Route.Support> {
            SupportScreen(onBack = ::pop)
        }
        entry<Route.Legal> {
            LegalScreen(onBack = ::pop)
        }
        entry<Route.About> {
            AboutScreen(onBack = ::pop)
        }
    }
}
