package com.aee.mokacam.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.aee.mokacam.R
import com.aee.mokacam.ui.home.HomeScreen
import com.aee.mokacam.ui.library.LibraryScreen
import com.aee.mokacam.ui.more.MoreScreen
import kotlinx.coroutines.flow.collect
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
    selectedTab: Int,
    onSelectedTabChange: (Int) -> Unit,
    librarySegment: Int,
    onLibrarySegmentChange: (Int) -> Unit,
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
    val pagerState = rememberPagerState(initialPage = selectedTab, pageCount = { 3 })
    val cameraTab = stringResource(R.string.tab_camera)
    val galleryTab = stringResource(R.string.tab_gallery)
    val moreTab = stringResource(R.string.tab_more)

    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab) {
            pagerState.animateScrollToPage(selectedTab)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
            .collect { (page, scrolling) ->
                if (!scrolling && pagerState.currentPage == page) {
                    onSelectedTabChange(page)
                }
            }
    }
    BackHandler(enabled = isActive && selectedTab != 0) {
        onSelectedTabChange(0)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            FloatingNavigationBar {
                FloatingNavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onSelectedTabChange(0) },
                    icon = MiuixIcons.Symbol.Camera1.toImageVector(),
                    label = cameraTab,
                )
                FloatingNavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onSelectedTabChange(1) },
                    icon = MiuixIcons.Symbol.Photos.toImageVector(),
                    label = galleryTab,
                )
                FloatingNavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { onSelectedTabChange(2) },
                    icon = MiuixIcons.Symbol.More.toImageVector(),
                    label = moreTab,
                )
            }
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { page ->
            when (page) {
                0 -> HomeScreen(
                    onOpenLive = onOpenLive,
                    onOpenCameraSettings = onOpenCameraSettings,
                    onOpenCameraLibrary = {
                        onLibrarySegmentChange(1)
                        onSelectedTabChange(1)
                    },
                    onOpenDownloads = onOpenDownloads,
                    onOpenDiagnostics = onOpenDiagnostics,
                )
                1 -> LibraryScreen(
                    selectedSegment = librarySegment,
                    onSegmentChange = onLibrarySegmentChange,
                    active = isActive && selectedTab == 1,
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
