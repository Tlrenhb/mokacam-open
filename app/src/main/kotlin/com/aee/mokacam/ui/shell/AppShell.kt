package com.aee.mokacam.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.aee.mokacam.R
import com.aee.mokacam.ui.home.HomeScreen
import com.aee.mokacam.ui.library.LibraryScreen
import com.aee.mokacam.ui.more.MoreScreen
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppShell(
    pagerState: PagerState,
    selection: ShellSelectionCoordinator,
    isActive: Boolean,
    onOpenLive: () -> Unit,
    onOpenCameraSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenViewer: (Int) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenLegal: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val cameraTab = stringResource(R.string.tab_camera)
    val galleryTab = stringResource(R.string.tab_gallery)
    val moreTab = stringResource(R.string.tab_more)

    ShellSelectionBackHandler(selection = selection, enabled = isActive)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            FloatingNavigationBar {
                FloatingNavigationBarItem(
                    selected = selection.selectedIndex == 0,
                    onClick = { selection.select(0) },
                    icon = MiuixIcons.Symbol.Camera1.toImageVector(),
                    label = cameraTab,
                )
                FloatingNavigationBarItem(
                    selected = selection.selectedIndex == 1,
                    onClick = { selection.select(1) },
                    icon = MiuixIcons.Symbol.Photos.toImageVector(),
                    label = galleryTab,
                )
                FloatingNavigationBarItem(
                    selected = selection.selectedIndex == 2,
                    onClick = { selection.select(2) },
                    icon = MiuixIcons.Symbol.More.toImageVector(),
                    label = moreTab,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            HorizontalPager(
                state = pagerState,
                overscrollEffect = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) { page ->
                when (page) {
                    0 -> HomeScreen(
                        onOpenLive = onOpenLive,
                        onOpenCameraSettings = onOpenCameraSettings,
                        onOpenCameraLibrary = {
                            selection.selectLibrarySegment(1)
                            selection.select(1)
                        },
                        onOpenDownloads = onOpenDownloads,
                        onOpenDiagnostics = onOpenDiagnostics,
                    )
                    1 -> LibraryScreen(
                        selectedSegment = selection.librarySegment,
                        onSegmentChange = selection::selectLibrarySegment,
                        active = isActive && selection.selectedIndex == 1,
                        onOpenViewer = onOpenViewer,
                        onOpenDownloads = onOpenDownloads,
                    )
                    else -> MoreScreen(
                        onOpenAppSettings = onOpenAppSettings,
                        onOpenDiagnostics = onOpenDiagnostics,
                        onOpenDownloads = onOpenDownloads,
                        onOpenSupport = onOpenSupport,
                        onOpenLegal = onOpenLegal,
                        onOpenAbout = onOpenAbout,
                    )
                }
            }
        }
    }
}
