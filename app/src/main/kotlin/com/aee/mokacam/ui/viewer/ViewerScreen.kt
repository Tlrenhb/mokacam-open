@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.aee.mokacam.ui.viewer

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.aee.mokacam.R
import com.aee.mokacam.ui.theme.MediaOverlayColors
import com.aee.mokacam.data.camera.CameraFile
import com.aee.mokacam.data.media.LocalMediaItem
import com.aee.mokacam.data.media.ViewerItem
import com.aee.mokacam.data.media.ViewerQueue
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import com.aee.mokacam.ui.components.rememberDownloadNotificationPermission
import com.aee.mokacam.ui.components.rememberLocalMediaDeleter
import com.aee.mokacam.ui.components.shareLocalMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ViewerBarColor = MediaOverlayColors.ViewerBar

@Composable
fun ViewerScreen(
    index: Int,
    onBack: () -> Unit,
) {
    val container = LocalAppContainer.current
    val queue: ViewerQueue = container.viewerQueue
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorResolver = rememberCameraErrorResolver()
    val ensureNotificationPermission = rememberDownloadNotificationPermission()
    var items by remember { mutableStateOf(queue.items) }
    var pendingDelete by remember { mutableStateOf<ViewerItem?>(null) }
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null) {
                if (previousStatus != null) {
                    controller.isAppearanceLightStatusBars = previousStatus
                }
                if (previousNavigation != null) {
                    controller.isAppearanceLightNavigationBars = previousNavigation
                }
            }
        }
    }

    val backLabel = stringResource(R.string.common_back)
    val downloadLabel = stringResource(R.string.viewer_download)
    val shareLabel = stringResource(R.string.viewer_share)
    val deleteLabel = stringResource(R.string.viewer_delete)
    val deleteSuccess = stringResource(R.string.viewer_delete_success)
    val downloadAdded = stringResource(R.string.viewer_download_added)
    val shareFailed = stringResource(R.string.viewer_share_failed)
    val cancelLabel = stringResource(R.string.common_cancel)
    val confirmLabel = stringResource(R.string.common_confirm)

    if (items.isEmpty()) {
        Scaffold(
            containerColor = MediaOverlayColors.Background,
            topBar = {
                ViewerTopBar(
                    title = stringResource(R.string.viewer_title),
                    subtitle = null,
                    onBack = onBack,
                    backLabel = backLabel,
                )
            },
        ) { padding ->
            StateMessage(
                title = stringResource(R.string.viewer_empty_title),
                message = stringResource(R.string.viewer_empty_message),
                modifier = Modifier.padding(padding),
                actionLabel = backLabel,
                onAction = onBack,
            )
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = index.coerceIn(0, items.lastIndex),
        pageCount = { items.size },
    )

    fun removeItem(item: ViewerItem) {
        val position = items.indexOf(item)
        if (position < 0) return
        val updated = items.toMutableList().apply { removeAt(position) }
        items = updated
        queue.replace(updated)
        if (updated.isEmpty()) {
            onBack()
            return
        }
        scope.launch {
            pagerState.scrollToPage(position.coerceAtMost(updated.lastIndex))
        }
    }

    val deleter = rememberLocalMediaDeleter(container.localMedia) { removed, success ->
        if (success) {
            removed.firstOrNull()?.let { media ->
                val local = items.firstOrNull { it is ViewerItem.Local && it.media.uri == media.uri }
                if (local != null) removeItem(local)
            }
            scope.launch { snackbarHostState.showSnackbar(deleteSuccess) }
        }
    }

    fun deleteRemote(item: ViewerItem.Remote) {
        scope.launch {
            try {
                container.camera.deleteFile(item.file)
                removeItem(item)
                snackbarHostState.showSnackbar(deleteSuccess)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            }
        }
    }

    val currentItem = items.getOrNull(pagerState.currentPage)

    Scaffold(
        containerColor = MediaOverlayColors.Background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                state = snackbarHostState,
                modifier = Modifier.padding(bottom = 78.dp),
            )
        },
        topBar = {
            ViewerTopBar(
                title = when (val item = currentItem) {
                    is ViewerItem.Local -> item.media.displayName
                    is ViewerItem.Remote -> item.file.name
                    null -> stringResource(R.string.viewer_title)
                },
                subtitle = stringResource(
                    R.string.viewer_page_indicator,
                    pagerState.currentPage + 1,
                    items.size,
                ),
                onBack = onBack,
                backLabel = backLabel,
            )
        },
        bottomBar = {
            ViewerBottomBar(
                item = currentItem,
                downloadLabel = downloadLabel,
                shareLabel = shareLabel,
                deleteLabel = deleteLabel,
                onDownload = {
                    val item = currentItem as? ViewerItem.Remote ?: return@ViewerBottomBar
                    ensureNotificationPermission()
                    container.downloads.enqueue(item.file)
                    scope.launch { snackbarHostState.showSnackbar(downloadAdded) }
                },
                onShare = {
                    val item = currentItem as? ViewerItem.Local ?: return@ViewerBottomBar
                    if (!shareLocalMedia(context, listOf(item.media))) {
                        scope.launch { snackbarHostState.showSnackbar(shareFailed) }
                    }
                },
                onDelete = { pendingDelete = currentItem },
            )
        },
    ) { padding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            when (item) {
                is ViewerItem.Local -> {
                    if (item.media.isVideo) {
                        VideoPage(
                            uri = item.media.uri.toString(),
                            isCurrent = pagerState.currentPage == page,
                            contentDescription = item.media.displayName,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ZoomableImage(
                            model = item.media.uri,
                            contentDescription = item.media.displayName,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                is ViewerItem.Remote -> {
                    if (item.file.isVideo) {
                        VideoPage(
                            uri = item.file.url,
                            isCurrent = pagerState.currentPage == page,
                            contentDescription = item.file.name,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ZoomableImage(
                            model = item.file.url,
                            contentDescription = item.file.name,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

    val deleting = pendingDelete
    OverlayDialog(
        show = deleting != null,
        title = stringResource(R.string.viewer_delete_title),
        summary = when (deleting) {
            is ViewerItem.Local -> stringResource(R.string.viewer_delete_local_message)
            is ViewerItem.Remote -> stringResource(R.string.viewer_delete_remote_message)
            null -> null
        },
        onDismissRequest = { pendingDelete = null },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TextButton(
                text = cancelLabel,
                onClick = { pendingDelete = null },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = confirmLabel,
                onClick = {
                    val target = pendingDelete
                    pendingDelete = null
                    when (target) {
                        is ViewerItem.Local -> deleter(listOf(target.media))
                        is ViewerItem.Remote -> deleteRemote(target)
                        null -> Unit
                    }
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }
    }

}

@Composable
private fun ViewerTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    backLabel: String,
) {
    SmallTopAppBar(
        title = title,
        subtitle = subtitle.orEmpty(),
        color = ViewerBarColor,
        titleColor = MediaOverlayColors.Content,
        subtitleColor = MediaOverlayColors.ViewerContentMuted,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                    contentDescription = backLabel,
                    tint = MediaOverlayColors.Content,
                )
            }
        },
    )
}

@Composable
private fun ViewerBottomBar(
    item: ViewerItem?,
    downloadLabel: String,
    shareLabel: String,
    deleteLabel: String,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ViewerBarColor)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            when (item) {
                is ViewerItem.Remote -> {
                    ViewerAction(
                        symbol = MiuixIcons.Symbol.Download,
                        label = downloadLabel,
                        onClick = onDownload,
                    )
                    ViewerAction(
                        symbol = MiuixIcons.Symbol.Delete,
                        label = deleteLabel,
                        onClick = onDelete,
                    )
                }
                is ViewerItem.Local -> {
                    ViewerAction(
                        symbol = MiuixIcons.Symbol.Share,
                        label = shareLabel,
                        onClick = onShare,
                    )
                    ViewerAction(
                        symbol = MiuixIcons.Symbol.Delete,
                        label = deleteLabel,
                        onClick = onDelete,
                    )
                }
                null -> Unit
            }
        }
    }
}

@Composable
private fun ViewerAction(
    symbol: VariableSymbol,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(
                painter = rememberSymbolPainter(symbol),
                contentDescription = label,
                tint = MediaOverlayColors.Content,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = MediaOverlayColors.ContentSecondary,
        )
    }
}

@Composable
private fun ZoomableImage(
    model: Any,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    var scale by remember(model) { mutableFloatStateOf(1f) }
    var offset by remember(model) { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .pointerInput(model) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2f
                        }
                    },
                )
            }
            .pointerInput(model) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    if (newScale == 1f) {
                        offset = Offset.Zero
                    } else {
                        offset += pan
                    }
                    scale = newScale
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

@Composable
private fun VideoPage(
    uri: String,
    isCurrent: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    if (!isCurrent) {
        Box(
            modifier = modifier.background(MediaOverlayColors.Background),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Play),
                contentDescription = contentDescription,
                tint = MediaOverlayColors.ContentSecondary,
                modifier = Modifier.size(42.dp),
            )
            Text(
                text = stringResource(R.string.viewer_video_placeholder),
                style = MiuixTheme.textStyles.footnote1,
                color = MediaOverlayColors.ViewerContentMuted,
                modifier = Modifier.padding(top = 76.dp),
            )
        }
        return
    }
    val context = LocalContext.current
    val player = remember(uri) { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    LaunchedEffect(player, uri) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = true
                setShutterBackgroundColor(MediaOverlayColors.Background.toArgb())
                setPlayer(player)
            }
        },
        update = { it.player = player },
        modifier = modifier,
    )
}
