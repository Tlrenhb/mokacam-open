package com.aee.mokacam.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.data.camera.CameraException
import com.aee.mokacam.data.camera.CameraFailureKind
import com.aee.mokacam.data.camera.CameraFile
import com.aee.mokacam.data.camera.CameraFolder
import com.aee.mokacam.data.media.LocalMediaItem
import com.aee.mokacam.data.media.ViewerItem
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.MiuixTopBarIconButton
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageHorizontalInsets
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import com.aee.mokacam.ui.components.rememberDownloadNotificationPermission
import com.aee.mokacam.ui.components.rememberLocalMediaDeleter
import com.aee.mokacam.ui.components.shareLocalMedia
import com.aee.mokacam.ui.permission.LocalLocalNetworkPermission
import com.aee.mokacam.ui.theme.MediaOverlayColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private const val SEGMENT_LOCAL = 0
private const val SEGMENT_CAMERA = 1

@Composable
fun LibraryScreen(
    bottomPadding: Dp,
    selectedSegment: Int,
    onSegmentChange: (Int) -> Unit,
    active: Boolean,
    onOpenViewer: (Int) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorResolver = rememberCameraErrorResolver()
    val ensureNotificationPermission = rememberDownloadNotificationPermission()
    val camera = container.camera
    val connection by camera.connection.collectAsStateWithLifecycle()
    val connected = connection is CameraConnectionState.Connected
    val localNetworkPermission = LocalLocalNetworkPermission.current
    val permissionMissing = localNetworkPermission.required && !localNetworkPermission.granted
    val activeDownloads by container.downloads.activeCount.collectAsStateWithLifecycle()

    val permissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    fun hasGalleryAccess(): Boolean {
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val full = granted(Manifest.permission.READ_MEDIA_IMAGES) &&
            granted(Manifest.permission.READ_MEDIA_VIDEO)
        val selected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        return full || selected
    }
    var hasPermission by remember { mutableStateOf(hasGalleryAccess()) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasPermission = hasGalleryAccess()
    }

    var localItems by remember { mutableStateOf<List<LocalMediaItem>?>(null) }
    var localLoading by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var folders by remember { mutableStateOf<List<CameraFolder>?>(null) }
    var files by remember { mutableStateOf<List<CameraFile>?>(null) }
    var cameraLoading by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedLocalUris by remember { mutableStateOf(setOf<String>()) }
    var selectedCameraPaths by remember { mutableStateOf(setOf<String>()) }
    var pendingDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteDone by remember { mutableIntStateOf(0) }
    var deleteTotal by remember { mutableIntStateOf(0) }
    var connecting by remember { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()
    val contentUnderTopBar by remember(scrollBehavior) {
        derivedStateOf {
            scrollBehavior.state.contentOffset < -1f || scrollBehavior.state.overscrollOffset < -1f
        }
    }

    fun exitSelection() {
        selectionMode = false
        selectedLocalUris = emptySet()
        selectedCameraPaths = emptySet()
    }

    LaunchedEffect(selectedSegment, cameraFolder) {
        scrollBehavior.state.heightOffset = 0f
        scrollBehavior.state.contentOffset = 0f
        scrollBehavior.state.overscrollOffset = 0f
    }

    val localLoadFailed = stringResource(R.string.library_local_error_title)
    val cameraLoadFailed = stringResource(R.string.library_camera_error_title)
    val deleteSuccess = stringResource(R.string.library_delete_success)
    val deleteResultFormat = stringResource(R.string.library_delete_result)
    val downloadAddedFormat = stringResource(R.string.library_download_added)
    val shareFailed = stringResource(R.string.library_share_failed)

    val deleter = rememberLocalMediaDeleter(container.localMedia) { _, success ->
        if (success) {
            scope.launch { snackbarHostState.showSnackbar(deleteSuccess) }
            exitSelection()
            reloadKey++
        }
    }

    LaunchedEffect(active, selectedSegment) {
        if (active && selectedSegment == SEGMENT_LOCAL && !hasPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(permissions)
        }
    }

    LaunchedEffect(active, selectedSegment, hasPermission, reloadKey) {
        if (!active || selectedSegment != SEGMENT_LOCAL) return@LaunchedEffect
        if (!hasPermission) {
            localItems = null
            localLoading = false
            localError = null
            return@LaunchedEffect
        }
        localLoading = true
        localError = null
        try {
            localItems = container.localMedia.queryAll()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            localItems = null
            localError = localLoadFailed
        } finally {
            localLoading = false
        }
    }

    LaunchedEffect(active, selectedSegment, connected, cameraFolder, reloadKey) {
        if (!active || selectedSegment != SEGMENT_CAMERA) return@LaunchedEffect
        if (!connected) {
            folders = null
            files = null
            cameraLoading = false
            cameraError = null
            return@LaunchedEffect
        }
        cameraLoading = true
        cameraError = null
        try {
            if (cameraFolder == null) {
                folders = camera.listFolders()
                files = null
            } else {
                files = camera.listFiles(cameraFolder.orEmpty())
                folders = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (cameraFolder == null) folders = null else files = null
            cameraError = if (error is CameraException) {
                errorResolver(error)
            } else {
                cameraLoadFailed
            }
        } finally {
            cameraLoading = false
        }
    }

    LaunchedEffect(selectedSegment, cameraFolder) {
        exitSelection()
    }

    LaunchedEffect(active) {
        if (!active) exitSelection()
    }

    LaunchedEffect(connected) {
        if (!connected && selectedSegment == SEGMENT_CAMERA) {
            exitSelection()
        }
    }

    val selectedLocalItems = localItems.orEmpty().filter { it.uri.toString() in selectedLocalUris }
    val selectedCameraFiles = files.orEmpty().filter { it.remotePath in selectedCameraPaths }
    val selectedCount = if (selectedSegment == SEGMENT_LOCAL) {
        selectedLocalItems.size
    } else {
        selectedCameraFiles.size
    }
    val selectableItems = if (selectedSegment == SEGMENT_LOCAL) {
        !localItems.isNullOrEmpty()
    } else {
        connected && cameraFolder != null && !files.isNullOrEmpty()
    }

    fun connectCamera() {
        if (connecting || connection is CameraConnectionState.Connecting) return
        scope.launch {
            connecting = true
            try {
                camera.connect()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                connecting = false
            }
        }
    }

    fun shareSelected() {
        if (selectedLocalItems.isNotEmpty() && !shareLocalMedia(context, selectedLocalItems)) {
            scope.launch { snackbarHostState.showSnackbar(shareFailed) }
        }
    }

    fun downloadSelected() {
        val targets = selectedCameraFiles
        if (targets.isEmpty()) return
        ensureNotificationPermission()
        container.downloads.enqueueAll(targets)
        exitSelection()
        scope.launch {
            snackbarHostState.showSnackbar(downloadAddedFormat.format(targets.size))
        }
    }

    fun deleteSelectedCamera() {
        val targets = selectedCameraFiles
        if (targets.isEmpty() || deleting) return
        deleting = true
        deleteDone = 0
        deleteTotal = targets.size
        scope.launch {
            var failed = 0
            targets.forEachIndexed { index, file ->
                try {
                    camera.deleteFile(file)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed++
                }
                deleteDone = index + 1
                if (index < targets.lastIndex) delay(300)
            }
            deleting = false
            exitSelection()
            reloadKey++
            snackbarHostState.showSnackbar(
                deleteResultFormat.format(targets.size - failed, failed),
            )
        }
    }

    fun openLocalViewer(item: LocalMediaItem) {
        val list = localItems.orEmpty()
        val position = list.indexOf(item)
        if (position < 0) return
        container.viewerQueue.set(list.map { ViewerItem.Local(it) }, position)
        onOpenViewer(position)
    }

    fun openCameraViewer(file: CameraFile) {
        val list = files.orEmpty()
        val position = list.indexOf(file)
        if (position < 0) return
        container.viewerQueue.set(list.map { ViewerItem.Remote(it) }, position)
        onOpenViewer(position)
    }

    fun toggleLocal(item: LocalMediaItem) {
        val key = item.uri.toString()
        selectedLocalUris = if (key in selectedLocalUris) {
            selectedLocalUris - key
        } else {
            selectedLocalUris + key
        }
    }

    fun toggleCamera(file: CameraFile) {
        selectedCameraPaths = if (file.remotePath in selectedCameraPaths) {
            selectedCameraPaths - file.remotePath
        } else {
            selectedCameraPaths + file.remotePath
        }
    }

    val localTab = stringResource(R.string.library_tab_local)
    val cameraTab = stringResource(R.string.library_tab_camera)
    val selectLabel = stringResource(R.string.library_select)
    val refreshLabel = stringResource(R.string.library_refresh)
    val downloadsLabel = stringResource(R.string.library_downloads)
    val backLabel = stringResource(R.string.common_back)
    val cancelLabel = stringResource(R.string.common_cancel)
    val confirmLabel = stringResource(R.string.common_confirm)
    val localTitle = stringResource(R.string.library_title)
    val cameraTitle = stringResource(R.string.library_camera_title)
    val selectCountLabel = stringResource(R.string.library_selected_count, selectedCount)
    val localPermissionTitle = stringResource(R.string.library_permission_title)
    val localPermissionMessage = stringResource(R.string.library_permission_message)
    val localPermissionAction = stringResource(R.string.library_permission_action)
    val localEmptyTitle = stringResource(R.string.library_local_empty_title)
    val localEmptyMessage = stringResource(R.string.library_local_empty_message)
    val localErrorRetry = stringResource(R.string.common_retry)
    val cameraOffTitle = stringResource(R.string.library_camera_off_title)
    val cameraOffMessage = stringResource(R.string.library_camera_off_message)
    val permissionTitle = stringResource(R.string.permission_local_network_title)
    val permissionMessage = stringResource(R.string.permission_local_network_message)
    val permissionHint = stringResource(R.string.permission_local_network_hint)
    val permissionGrant = stringResource(R.string.permission_local_network_grant)
    val cameraConnect = stringResource(R.string.library_camera_connect)
    val cameraConnecting = stringResource(R.string.library_camera_connecting)
    val cameraEmptyFoldersTitle = stringResource(R.string.library_camera_empty_folders_title)
    val cameraEmptyFilesTitle = stringResource(R.string.library_camera_empty_files_title)
    val cameraEmptyMessage = stringResource(R.string.library_camera_empty_message)
    val cameraRetry = stringResource(R.string.common_retry)
    val deleteDialogTitle = stringResource(R.string.library_delete_title)
    val deleteLocalMessage = stringResource(R.string.library_delete_local_message, selectedCount)
    val deleteCameraMessage = stringResource(R.string.library_delete_camera_message, selectedCount)
    val deleteProgressFormat = stringResource(R.string.library_delete_progress)
    val notConnectedMessage = when (val state = connection) {
        is CameraConnectionState.Failed -> errorResolver(state.error)
        CameraConnectionState.Connecting -> cameraConnecting
        else -> cameraOffMessage
    }

    BackHandler(
        enabled = active &&
            (selectionMode || (selectedSegment == SEGMENT_CAMERA && cameraFolder != null)),
    ) {
        when {
            selectionMode -> exitSelection()
            selectedSegment == SEGMENT_CAMERA && cameraFolder != null -> {
                cameraFolder = null
                exitSelection()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = miuixPageHorizontalInsets(),
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            AdaptiveTopAppBar(
                title = when {
                    selectionMode -> selectCountLabel
                    selectedSegment == SEGMENT_CAMERA && cameraFolder != null -> cameraFolder.orEmpty()
                    selectedSegment == SEGMENT_CAMERA -> cameraTitle
                    else -> localTitle
                },
                backdrop = pageBackdrop,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (selectionMode) {
                        MiuixTopBarIconButton(
                            onClick = ::exitSelection,
                            symbol = MiuixIcons.Symbol.Close1,
                            contentDescription = stringResource(R.string.library_exit_selection),
                        )
                    } else if (selectedSegment == SEGMENT_CAMERA && cameraFolder != null) {
                        MiuixTopBarIconButton(
                            onClick = {
                                cameraFolder = null
                                exitSelection()
                            },
                            symbol = MiuixIcons.Symbol.ChevronBackward,
                            contentDescription = backLabel,
                        )
                    }
                },
                actions = {
                    if (selectionMode) {
                        if (selectedCount > 0 && !deleting) {
                            if (selectedSegment == SEGMENT_LOCAL) {
                                MiuixTopBarIconButton(
                                    onClick = ::shareSelected,
                                    symbol = MiuixIcons.Symbol.Share,
                                    contentDescription = stringResource(R.string.library_share),
                                )
                            } else {
                                MiuixTopBarIconButton(
                                    onClick = ::downloadSelected,
                                    symbol = MiuixIcons.Symbol.Download,
                                    contentDescription = stringResource(R.string.library_download),
                                )
                            }
                            MiuixTopBarIconButton(
                                onClick = { pendingDelete = true },
                                symbol = MiuixIcons.Symbol.Delete,
                                contentDescription = stringResource(R.string.library_delete),
                            )
                        }
                    } else {
                        if (selectableItems) {
                            TextButton(
                                text = selectLabel,
                                onClick = { selectionMode = true },
                                colors = ButtonDefaults.textButtonColors(),
                            )
                        }
                        MiuixTopBarIconButton(
                            onClick = { reloadKey++ },
                            symbol = MiuixIcons.Symbol.Refresh,
                            contentDescription = refreshLabel,
                        )
                        DownloadActionButton(
                            activeCount = activeDownloads,
                            onClick = onOpenDownloads,
                            contentDescription = downloadsLabel,
                        )
                    }
                },
                bottomContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(top = 6.dp)
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassTabRow(
                            tabs = listOf(localTab, cameraTab),
                            selectedIndex = selectedSegment,
                            onSelect = { index ->
                                if (index != selectedSegment) {
                                    exitSelection()
                                    onSegmentChange(index)
                                }
                            },
                            backdrop = pageBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                            surfaceAlpha = if (contentUnderTopBar) 1f else 0f,
                        )
                    }
                },
            )
        },
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        val topInset = padding.calculateTopPadding()
        val pageStart = padding.calculateStartPadding(layoutDirection)
        val pageEnd = padding.calculateEndPadding(layoutDirection)
        val contentStart = pageStart + 12.dp
        val contentEnd = pageEnd + 12.dp
        val bottomInset = padding.calculateBottomPadding() + bottomPadding + 16.dp
        val cameraTopInset = (if (deleting) 0.dp else topInset) + 4.dp
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassContentBackdrop(pageBackdrop),
            ) {
                if (selectedSegment == SEGMENT_LOCAL) {
                    when {
                        !hasPermission -> StateMessage(
                            title = localPermissionTitle,
                            message = localPermissionMessage,
                            actionLabel = localPermissionAction,
                            onAction = { permissionLauncher.launch(permissions) },
                        )
                        localLoading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) { InfiniteProgressIndicator() }
                        localError != null -> StateMessage(
                            title = localError.orEmpty(),
                            actionLabel = localErrorRetry,
                            onAction = { reloadKey++ },
                        )
                        localItems.isNullOrEmpty() -> StateMessage(
                            title = localEmptyTitle,
                            message = localEmptyMessage,
                        )
                        else -> LocalMediaGrid(
                            items = localItems.orEmpty(),
                            modifier = Modifier.miuixPageScroll(scrollBehavior),
                            contentPadding = PaddingValues(
                                start = contentStart,
                                end = contentEnd,
                                top = topInset + 4.dp,
                                bottom = bottomInset,
                            ),
                            selectionMode = selectionMode,
                            selectedUris = selectedLocalUris,
                            onClick = { item ->
                                if (selectionMode) toggleLocal(item) else openLocalViewer(item)
                            },
                            onLongClick = { item ->
                                if (!selectionMode) {
                                    selectionMode = true
                                    selectedLocalUris = selectedLocalUris + item.uri.toString()
                                } else {
                                    toggleLocal(item)
                                }
                            },
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (deleting) {
                            DeleteProgress(
                                done = deleteDone,
                                total = deleteTotal,
                                label = deleteProgressFormat,
                                modifier = Modifier.padding(
                                    start = pageStart,
                                    end = pageEnd,
                                    top = topInset,
                                ),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            when {
                                permissionMissing -> StateMessage(
                                    title = permissionTitle,
                                    message = permissionMessage + "\n\n" + permissionHint,
                                    actionLabel = permissionGrant,
                                    onAction = localNetworkPermission.request,
                                )
                                !connected -> StateMessage(
                                    title = cameraOffTitle,
                                    message = notConnectedMessage,
                                    actionLabel = if (connecting || connection is CameraConnectionState.Connecting) {
                                        cameraConnecting
                                    } else {
                                        cameraConnect
                                    },
                                    onAction = ::connectCamera,
                                )
                                cameraLoading -> Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) { InfiniteProgressIndicator() }
                                cameraError != null -> StateMessage(
                                    title = cameraLoadFailed,
                                    message = cameraError,
                                    actionLabel = cameraRetry,
                                    onAction = { reloadKey++ },
                                )
                                cameraFolder == null -> {
                                    val list = folders.orEmpty()
                                    if (list.isEmpty()) {
                                        StateMessage(
                                            title = cameraEmptyFoldersTitle,
                                            message = cameraEmptyMessage,
                                        )
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .miuixPageScroll(scrollBehavior),
                                            overscrollEffect = null,
                                            contentPadding = PaddingValues(
                                                start = contentStart,
                                                end = contentEnd,
                                                top = cameraTopInset,
                                                bottom = bottomInset,
                                            ),
                                        ) {
                                            item {
                                                Card(modifier = Modifier.fillMaxWidth()) {
                                                    list.forEach { folder ->
                                                        ArrowPreference(
                                                            title = folder.name,
                                                            startAction = {
                                                                Icon(
                                                                    painter = rememberSymbolPainter(
                                                                        MiuixIcons.Symbol.Folder,
                                                                    ),
                                                                    contentDescription = null,
                                                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                                    modifier = Modifier.size(22.dp),
                                                                )
                                                            },
                                                            onClick = {
                                                                cameraFolder = folder.name
                                                                exitSelection()
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                files.isNullOrEmpty() -> StateMessage(
                                    title = cameraEmptyFilesTitle,
                                    message = cameraEmptyMessage,
                                )
                                else -> CameraMediaGrid(
                                    items = files.orEmpty(),
                                    modifier = Modifier.miuixPageScroll(scrollBehavior),
                                    contentPadding = PaddingValues(
                                        start = contentStart,
                                        end = contentEnd,
                                        top = cameraTopInset,
                                        bottom = bottomInset,
                                    ),
                                    selectionMode = selectionMode,
                                    selectedPaths = selectedCameraPaths,
                                    onClick = { file ->
                                        if (selectionMode) toggleCamera(file) else openCameraViewer(file)
                                    },
                                    onLongClick = { file ->
                                        if (!selectionMode) {
                                            selectionMode = true
                                            selectedCameraPaths = selectedCameraPaths + file.remotePath
                                        } else {
                                            toggleCamera(file)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            GlassDialog(
                show = pendingDelete,
                backdrop = pageBackdrop,
                title = deleteDialogTitle,
                summary = if (selectedSegment == SEGMENT_LOCAL) deleteLocalMessage else deleteCameraMessage,
                onDismissRequest = { pendingDelete = false },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = { pendingDelete = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = cancelLabel, style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            pendingDelete = false
                            if (selectedSegment == SEGMENT_LOCAL) {
                                deleter(selectedLocalItems)
                            } else {
                                deleteSelectedCamera()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive,
                    ) {
                        Text(text = confirmLabel, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadActionButton(
    activeCount: Int,
    onClick: () -> Unit,
    contentDescription: String,
) {
    BadgedBox(
        badge = {
            if (activeCount > 0) {
                Badge {
                    Text(
                        text = if (activeCount > 99) "99+" else activeCount.toString(),
                    )
                }
            }
        },
    ) {
        MiuixTopBarIconButton(
            onClick = onClick,
            symbol = MiuixIcons.Symbol.Download,
            contentDescription = contentDescription,
        )
    }
}

@Composable
private fun DeleteProgress(
    done: Int,
    total: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            text = label.format(done, total),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        LinearProgressIndicator(
            progress = { if (total > 0) done.toFloat() / total else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}

@Composable
private fun LocalMediaGrid(
    items: List<LocalMediaItem>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    selectionMode: Boolean,
    selectedUris: Set<String>,
    onClick: (LocalMediaItem) -> Unit,
    onLongClick: (LocalMediaItem) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        modifier = modifier.fillMaxSize(),
        overscrollEffect = null,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items, key = { _, item -> item.uri.toString() }) { _, item ->
            val selected = item.uri.toString() in selectedUris
            MediaTile(
                selectionMode = selectionMode,
                selected = selected,
                isVideo = item.isVideo,
                model = item.uri,
                contentDescription = item.displayName,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
            )
        }
    }
}

@Composable
private fun CameraMediaGrid(
    items: List<CameraFile>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    selectionMode: Boolean,
    selectedPaths: Set<String>,
    onClick: (CameraFile) -> Unit,
    onLongClick: (CameraFile) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(112.dp),
        modifier = modifier.fillMaxSize(),
        overscrollEffect = null,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items, key = { _, item -> item.remotePath }) { _, item ->
            val selected = item.remotePath in selectedPaths
            MediaTile(
                selectionMode = selectionMode,
                selected = selected,
                isVideo = item.isVideo,
                model = item.url,
                contentDescription = item.name,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
            )
        }
    }
}

@Composable
private fun MediaTile(
    selectionMode: Boolean,
    selected: Boolean,
    isVideo: Boolean,
    model: Any,
    contentDescription: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
        onLongPress = onLongClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .squircleClip(cornerRadius = 18.dp)
                .background(MiuixTheme.colorScheme.secondaryContainer),
        ) {
            if (isVideo) {
                val frame = rememberVideoThumbnail(model)
                if (frame != null) {
                    androidx.compose.foundation.Image(
                        bitmap = frame,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Play),
                        contentDescription = contentDescription,
                        tint = MiuixTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MediaOverlayColors.BadgeBackground)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Play),
                        contentDescription = null,
                        tint = MediaOverlayColors.Content,
                        modifier = Modifier.size(12.dp),
                    )
                }
            } else {
                AsyncImage(
                    model = model,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (selectionMode) {
                Checkbox(
                    state = ToggleableState(selected),
                    onClick = onClick,
                    colors = CheckboxDefaults.checkboxColors(
                        checkedForegroundColor = MiuixTheme.colorScheme.onPrimary,
                        checkedBackgroundColor = MiuixTheme.colorScheme.primary,
                        uncheckedForegroundColor = MiuixTheme.colorScheme.onPrimary,
                        uncheckedBackgroundColor = MiuixTheme.colorScheme.windowDimming,
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                )
            }
        }
    }
}
