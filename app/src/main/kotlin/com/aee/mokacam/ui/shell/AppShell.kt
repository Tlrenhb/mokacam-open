package com.aee.mokacam.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aee.mokacam.R
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import com.aee.mokacam.ui.home.HomeScreen
import com.aee.mokacam.ui.library.LibraryScreen
import com.aee.mokacam.ui.more.MoreScreen
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.symbol.toImageVector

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
    val shellBackdrop = rememberGlassBackdrop()
    val navItems = remember(cameraTab, galleryTab, moreTab) {
        listOf(
            GlassNavigationItem(
                icon = MiuixIcons.Symbol.Camera1.toImageVector(),
                label = cameraTab,
            ),
            GlassNavigationItem(
                icon = MiuixIcons.Symbol.Photos.toImageVector(),
                label = galleryTab,
            ),
            GlassNavigationItem(
                icon = MiuixIcons.Symbol.More.toImageVector(),
                label = moreTab,
            ),
        )
    }

    ShellSelectionBackHandler(selection = selection, enabled = isActive)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = selection.selectedIndex,
                onSelect = selection::select,
                backdrop = shellBackdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )
        },
    ) { innerPadding ->
        val bottomPadding = innerPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassContentBackdrop(shellBackdrop),
        ) {
            HorizontalPager(
                state = pagerState,
                overscrollEffect = null,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> HomeScreen(
                        bottomPadding = bottomPadding,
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
                        bottomPadding = bottomPadding,
                        selectedSegment = selection.librarySegment,
                        onSegmentChange = selection::selectLibrarySegment,
                        active = isActive && selection.selectedIndex == 1,
                        onOpenViewer = onOpenViewer,
                        onOpenDownloads = onOpenDownloads,
                    )
                    else -> MoreScreen(
                        bottomPadding = bottomPadding,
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
