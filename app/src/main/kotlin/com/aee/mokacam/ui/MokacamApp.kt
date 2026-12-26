package com.aee.mokacam.ui

import androidx.compose.foundation.pager.rememberPagerState
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import com.aee.mokacam.ui.about.AboutScreen
import com.aee.mokacam.ui.appsettings.AppSettingsScreen
import com.aee.mokacam.ui.diagnostics.DiagnosticsScreen
import com.aee.mokacam.ui.downloads.DownloadsScreen
import com.aee.mokacam.ui.legal.LegalScreen
import com.aee.mokacam.ui.live.LiveScreen
import com.aee.mokacam.ui.navigation.Route
import com.aee.mokacam.ui.permission.LocalLocalNetworkPermission
import com.aee.mokacam.ui.permission.rememberLocalNetworkPermissionAccess
import com.aee.mokacam.ui.settings.CameraSettingsScreen
import com.aee.mokacam.ui.settings.FirmwareScreen
import com.aee.mokacam.ui.settings.WifiSettingsScreen
import com.aee.mokacam.ui.shell.AppShell
import com.aee.mokacam.ui.shell.ShellSelectionCoordinator
import com.aee.mokacam.ui.support.SupportScreen
import com.aee.mokacam.ui.viewer.ViewerScreen
import com.aee.mokacam.ui.window.LocalIsWideScreen
import com.aee.mokacam.ui.window.rememberIsWideScreen
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.flow.collect

@Composable
fun MokacamApp() {
    val selectedIndexState = rememberSaveable { mutableIntStateOf(0) }
    val librarySegmentState = rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(
        initialPage = selectedIndexState.intValue.coerceIn(0, 2),
        pageCount = { 3 },
    )
    val shellScope = rememberCoroutineScope()
    val shellSelection = remember(pagerState, shellScope) {
        ShellSelectionCoordinator(
            pagerState = pagerState,
            scope = shellScope,
            selectedIndexState = selectedIndexState,
            librarySegmentState = librarySegmentState,
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val localNetworkPermission = rememberLocalNetworkPermissionAccess()
    val isWideScreen = rememberIsWideScreen()
    val activity = LocalActivity.current
    val systemCornerRadius = rememberNavSystemCornerRadius()
    val navCornerRadius = if (activity?.isInMultiWindowMode == true) 0.dp else systemCornerRadius
    val backStack = rememberNavBackStack<Route>(Route.Shell)

    LaunchedEffect(pagerState, shellSelection) {
        snapshotFlow { pagerState.currentPage }.collect { shellSelection.syncPage() }
    }

    LaunchedEffect(localNetworkPermission.required, localNetworkPermission.granted) {
        if (localNetworkPermission.required && !localNetworkPermission.granted && !permissionRequested) {
            permissionRequested = true
            localNetworkPermission.request()
        }
    }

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

    CompositionLocalProvider(
        LocalLocalNetworkPermission provides localNetworkPermission,
        LocalIsWideScreen provides isWideScreen,
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            // Miuix's effects default to a 0.dp radius; the device corner radius opts the
            // transitioning top route into the system-shaped leading corner clip.
            effects = NavDisplayEffects(
                cornerClipRadius = navCornerRadius,
                backdropColor = MiuixTheme.colorScheme.surface,
            ),
        ) {
        entry<Route.Shell> {
            AppShell(
                pagerState = pagerState,
                selection = shellSelection,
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
                    shellSelection.selectLibrarySegment(1)
                    shellSelection.select(1)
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
}
