@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.aee.mokacam.ui.live

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.BatteryState
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.data.camera.CameraMode
import com.aee.mokacam.data.camera.CameraProtocol
import com.aee.mokacam.data.camera.PhotoModeKind
import com.aee.mokacam.data.camera.PhotoModeState
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.theme.MediaOverlayColors
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AllSdCardData
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew100Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew100Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew20Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew20Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew40Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew40Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew60Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew60Normal
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew80Charging
import top.yukonga.miuix.kmp.icon.symbol.BatteryNew80Normal
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Wifi73Bars
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val BurstRates = listOf("3p", "5p", "10p")
private val SelfTimers = listOf("2s", "3s", "5s", "10s", "30s", "60s")

@Composable
fun LiveScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    val container = LocalAppContainer.current
    val camera = container.camera
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorResolver = rememberCameraErrorResolver()
    val connection by camera.connection.collectAsStateWithLifecycle()
    val settings by camera.settings.collectAsStateWithLifecycle()
    val telemetry by camera.telemetry.collectAsStateWithLifecycle()
    val mode by camera.cameraMode.collectAsStateWithLifecycle()
    val photoMode by camera.photoMode.collectAsStateWithLifecycle()
    val wifi by container.network.state.collectAsStateWithLifecycle()

    var forceTcp by remember { mutableStateOf(false) }
    var retryKey by remember { mutableIntStateOf(0) }
    var streamError by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var recording by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var operationBusy by remember { mutableStateOf(false) }
    var showPhotoSheet by remember { mutableStateOf(false) }
    var sheetBusy by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }

    val backLabel = stringResource(R.string.common_back)
    val stopRecordingFirst = stringResource(R.string.live_stop_recording_first)
    val busyMessage = stringResource(R.string.live_busy)
    val photoSuccess = stringResource(R.string.live_photo_success)
    val photoBusyMessage = stringResource(R.string.live_photo_busy)
    val streamErrorTitle = stringResource(R.string.live_stream_error_title)
    val streamErrorMessage = stringResource(R.string.live_stream_error_message)
    val retryLabel = stringResource(R.string.live_retry)
    val wifiLostMessage = stringResource(R.string.live_exit_wifi_lost)
    val connectionLostMessage = stringResource(R.string.live_exit_connection_lost)
    val resolutionFallback = stringResource(R.string.live_resolution_unknown)
    val batteryDescription = stringResource(R.string.live_battery)
    val wifiDescription = stringResource(R.string.live_wifi)
    val sdFullDescription = stringResource(R.string.live_sd_full)
    val galleryLabel = stringResource(R.string.live_gallery)
    val settingsLabel = stringResource(R.string.live_settings)
    val shutterPhotoLabel = stringResource(R.string.live_shutter_photo)
    val shutterRecordStartLabel = stringResource(R.string.live_shutter_record_start)
    val shutterRecordStopLabel = stringResource(R.string.live_shutter_record_stop)
    val photoModeTitle = stringResource(R.string.live_photo_mode_title)
    val photoModeSingle = stringResource(R.string.live_photo_mode_single)
    val photoModeBurstSection = stringResource(R.string.live_photo_burst_section)
    val photoModeTimerSection = stringResource(R.string.live_photo_timer_section)
    val modeVideo = stringResource(R.string.live_mode_video)
    val modePhoto = stringResource(R.string.live_mode_photo)

    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val player = remember(forceTcp, retryKey) {
        ExoPlayer.Builder(context).build()
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    streamError = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!forceTcp) {
                    forceTcp = true
                    buffering = true
                } else {
                    streamError = true
                    buffering = false
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    // Send none_force before preparing RTSP, as the original app did on resume. The player is
    // prepared once and then paused/resumed rather than recreated while this entry is covered.
    LifecycleResumeEffect(player) {
        val resumeJob = scope.launch {
            try {
                camera.sendNoneForce()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // RTSP can still be attempted; the player error path reports failures.
            }
            if (!isActive) return@launch
            try {
                if (player.playbackState == Player.STATE_IDLE) {
                    val source = RtspMediaSource.Factory()
                        .setForceUseRtpTcp(forceTcp)
                        .setSocketFactory(container.network.cameraSocketFactory())
                        .createMediaSource(MediaItem.fromUri(CameraProtocol.RTSP_URL))
                    player.setMediaSource(source)
                    player.prepare()
                }
                player.play()
            } catch (_: Exception) {
                streamError = true
                buffering = false
            }
        }
        onPauseOrDispose {
            resumeJob.cancel()
            player.pause()
        }
    }

    // Landscape, immersive, keep screen on, and reset camera preview mode on every resume.
    LifecycleResumeEffect(activity) {
        if (activity == null) {
            onPauseOrDispose { }
        } else {
            val window = activity.window
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            onPauseOrDispose {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { camera.refreshSettings() }
        runCatching { camera.refreshTelemetry() }
    }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        delay(300)
        combine(container.network.state, camera.connection) { wifiState, connectionState ->
            wifiState to connectionState
        }.collect { (networkState, connectionState) ->
            if (!networkState.cameraSubnet || connectionState !is CameraConnectionState.Connected) {
                if (!exiting) {
                    exiting = true
                    val message = if (!networkState.cameraSubnet) wifiLostMessage else connectionLostMessage
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Custom(durationMillis = 2000L),
                    )
                    onBack()
                }
            }
        }
    }

    LaunchedEffect(telemetry.appStatus, operationBusy) {
        if (!operationBusy) {
            when (telemetry.appStatus) {
                "record" -> recording = true
                "vf", "idle" -> recording = false
            }
        }
    }

    val loopRecord = settings[CameraProtocol.Keys.LOOP_RECORD].orEmpty()
    val loopActive = loopRecord.isNotEmpty() && loopRecord != "off"
    LaunchedEffect(recording, loopActive) {
        if (!recording) {
            elapsedSeconds = 0
            return@LaunchedEffect
        }
        var calibrated = false
        while (true) {
            if (loopActive || !calibrated) {
                calibrated = true
                runCatching { elapsedSeconds = camera.recordingSeconds() }
            } else {
                elapsedSeconds += 1
            }
            delay(if (loopActive) 920L else 1000L)
        }
    }

    fun guarded(action: () -> Unit) {
        when {
            recording -> scope.launch { snackbarHostState.showSnackbar(stopRecordingFirst) }
            operationBusy -> scope.launch { snackbarHostState.showSnackbar(busyMessage) }
            else -> action()
        }
    }

    fun toggleRecording() {
        if (operationBusy) return
        scope.launch {
            operationBusy = true
            try {
                if (recording) {
                    camera.stopRecording()
                    recording = false
                } else {
                    camera.startRecording()
                    recording = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                operationBusy = false
            }
        }
    }

    fun takePhoto() {
        if (operationBusy) return
        val waitMs = photoWaitMs(photoMode)
        scope.launch {
            operationBusy = true
            try {
                camera.takePhoto()
                delay(waitMs)
                snackbarHostState.showSnackbar(photoSuccess)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                operationBusy = false
            }
        }
    }

    fun switchMode(target: CameraMode) {
        if (mode == target || recording || operationBusy) return
        scope.launch {
            operationBusy = true
            try {
                camera.switchMode()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                operationBusy = false
            }
        }
    }

    fun selectPhotoMode(kind: PhotoModeKind, value: String) {
        if (sheetBusy) return
        scope.launch {
            sheetBusy = true
            var failed: Exception? = null
            try {
                val burst = if (kind == PhotoModeKind.Burst) value else "off"
                val timer = if (kind == PhotoModeKind.SelfTimer) value else "off"
                if (photoMode.burstRate != burst) {
                    camera.setSetting(CameraProtocol.Keys.PHOTO_BURST_RATE, burst)
                }
                if (photoMode.selfTimer != timer) {
                    camera.setSetting(CameraProtocol.Keys.PHOTO_SELF_TIMER, timer)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failed = error
            } finally {
                sheetBusy = false
            }
            if (failed == null) {
                showPhotoSheet = false
            } else {
                snackbarHostState.showSnackbar(errorResolver(failed))
            }
        }
    }

    val handleBack: () -> Unit = {
        if (!exiting) {
            if (operationBusy) {
                scope.launch { snackbarHostState.showSnackbar(busyMessage) }
            } else if (recording) {
                exiting = true
                scope.launch {
                    runCatching { camera.stopRecording() }
                    onBack()
                }
            } else {
                exiting = true
                onBack()
            }
        }
    }
    BackHandler(enabled = isResumed && !exiting, onBack = handleBack)

    val openSettings: () -> Unit = {
        guarded {
            onOpenSettings()
        }
    }
    val openGallery: () -> Unit = {
        guarded {
            exiting = true
            onOpenGallery()
        }
    }
    val onShutter: () -> Unit = {
        when {
            operationBusy -> Unit
            mode == CameraMode.Video -> toggleRecording()
            else -> takePhoto()
        }
    }

    val resolutionText = when (mode) {
        CameraMode.Video -> formatVideoResolution(settings[CameraProtocol.Keys.VIDEO_RESOLUTION])
        CameraMode.Photo -> formatPhotoSize(settings[CameraProtocol.Keys.PHOTO_SIZE])
    } ?: resolutionFallback

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MediaOverlayColors.Background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                state = snackbarHostState,
                modifier = Modifier.padding(bottom = 126.dp),
            )
        },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShutterBackgroundColor(MediaOverlayColors.Background.toArgb())
                        setPlayer(player)
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(MediaOverlayColors.TopScrim, Color.Transparent),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MediaOverlayColors.BottomScrim),
                        ),
                    ),
            )

            if (streamError) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = streamErrorTitle,
                        style = MiuixTheme.textStyles.title3,
                        color = MediaOverlayColors.Content,
                    )
                    Text(
                        text = streamErrorMessage,
                        style = MiuixTheme.textStyles.body2,
                        color = MediaOverlayColors.ContentMuted,
                    )
                    Button(
                        onClick = {
                            streamError = false
                            buffering = true
                            forceTcp = false
                            retryKey++
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(text = retryLabel)
                    }
                }
            } else if (buffering) {
                InfiniteProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MediaOverlayColors.Content,
                    size = 38.dp,
                    strokeWidth = 3.dp,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                // Top controls.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = handleBack, enabled = !exiting) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = backLabel,
                            tint = MediaOverlayColors.Content,
                        )
                    }
                    Text(
                        text = resolutionText,
                        style = MiuixTheme.textStyles.subtitle,
                        color = MediaOverlayColors.Content,
                    )
                    Spacer(Modifier.weight(1f))
                    if (recording) {
                        RecordingTimer(elapsedSeconds)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (telemetry.sdFreeRaw != null && telemetry.sdFreeRaw!! <= 0L) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.AllSdCardData),
                            contentDescription = sdFullDescription,
                            tint = MediaOverlayColors.Warning,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    BatteryIndicator(telemetry.battery, batteryDescription)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Wifi73Bars),
                        contentDescription = wifiDescription,
                        tint = if (wifi.cameraSubnet) MediaOverlayColors.Content else MediaOverlayColors.Warning,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Bottom controls.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModeSegmentedControl(
                            mode = mode,
                            enabled = !operationBusy && !recording,
                            videoLabel = modeVideo,
                            photoLabel = modePhoto,
                            onSelectVideo = { switchMode(CameraMode.Video) },
                            onSelectPhoto = { switchMode(CameraMode.Photo) },
                        )
                        if (mode == CameraMode.Photo) {
                            PhotoModeChip(
                                photoMode = photoMode,
                                enabled = !operationBusy && !sheetBusy,
                                onClick = { showPhotoSheet = true },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OverlayRoundButton(
                            symbol = MiuixIcons.Symbol.Photos,
                            contentDescription = galleryLabel,
                            onClick = openGallery,
                            enabled = !operationBusy && !recording,
                        )
                        ShutterButton(
                            mode = mode,
                            recording = recording,
                            busy = operationBusy,
                            contentDescription = when {
                                operationBusy -> photoBusyMessage
                                mode == CameraMode.Video && recording -> shutterRecordStopLabel
                                mode == CameraMode.Video -> shutterRecordStartLabel
                                else -> shutterPhotoLabel
                            },
                            onClick = onShutter,
                        )
                        OverlayRoundButton(
                            symbol = MiuixIcons.Symbol.Settings,
                            contentDescription = settingsLabel,
                            onClick = openSettings,
                            enabled = !operationBusy && !recording,
                        )
                    }
                }
            }
        }

    OverlayBottomSheet(
        show = showPhotoSheet,
        title = photoModeTitle,
        onDismissRequest = {
            if (!sheetBusy) showPhotoSheet = false
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                PhotoModeRow(
                    label = photoModeSingle,
                    selected = photoMode.kind == PhotoModeKind.Single,
                    enabled = !sheetBusy,
                    onClick = { selectPhotoMode(PhotoModeKind.Single, "off") },
                )
            }
            SmallTitle(text = photoModeBurstSection)
            Card(modifier = Modifier.fillMaxWidth()) {
                BurstRates.forEach { rate ->
                    val number = rate.removeSuffix("p").toIntOrNull() ?: 0
                    PhotoModeRow(
                        label = stringResource(R.string.live_photo_burst_rate, number),
                        selected = photoMode.kind == PhotoModeKind.Burst && photoMode.burstRate == rate,
                        enabled = !sheetBusy,
                        onClick = { selectPhotoMode(PhotoModeKind.Burst, rate) },
                    )
                }
            }
            SmallTitle(text = photoModeTimerSection)
            Card(modifier = Modifier.fillMaxWidth()) {
                SelfTimers.forEach { timer ->
                    val number = timer.removeSuffix("s").toIntOrNull() ?: 0
                    PhotoModeRow(
                        label = stringResource(R.string.live_photo_timer_seconds, number),
                        selected = photoMode.kind == PhotoModeKind.SelfTimer && photoMode.selfTimer == timer,
                        enabled = !sheetBusy,
                        onClick = { selectPhotoMode(PhotoModeKind.SelfTimer, timer) },
                    )
                }
            }
        }
    }
    }

}

@Composable
private fun ModeSegmentedControl(
    mode: CameraMode,
    enabled: Boolean,
    videoLabel: String,
    photoLabel: String,
    onSelectVideo: () -> Unit,
    onSelectPhoto: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeButton(
            label = videoLabel,
            selected = mode == CameraMode.Video,
            enabled = enabled,
            onClick = onSelectVideo,
        )
        ModeButton(
            label = photoLabel,
            selected = mode == CameraMode.Photo,
            enabled = enabled,
            onClick = onSelectPhoto,
        )
    }
}

@Composable
private fun ModeButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        cornerRadius = 50.dp,
        minWidth = 0.dp,
        minHeight = 34.dp,
        colors = ButtonDefaults.buttonColors(
            color = if (selected) MediaOverlayColors.ModeSelectedBackground else MediaOverlayColors.ChipBackground,
            disabledColor = if (selected) {
                MediaOverlayColors.ModeSelectedBackgroundDisabled
            } else {
                MediaOverlayColors.ButtonBackgroundDisabled
            },
            contentColor = if (selected) MediaOverlayColors.ModeSelectedContent else MediaOverlayColors.Content,
            disabledContentColor = if (selected) {
                MediaOverlayColors.ModeSelectedContentDisabled
            } else {
                MediaOverlayColors.ContentDisabled
            },
        ),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.button,
        )
    }
}

@Composable
private fun PhotoModeChip(
    photoMode: PhotoModeState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = when (photoMode.kind) {
        PhotoModeKind.Single -> stringResource(R.string.live_photo_mode_single)
        PhotoModeKind.Burst -> {
            val fps = photoMode.burstRate.removeSuffix("p").toIntOrNull() ?: 0
            stringResource(R.string.live_photo_mode_burst_chip, fps)
        }
        PhotoModeKind.SelfTimer -> {
            val seconds = photoMode.selfTimer.removeSuffix("s").toIntOrNull() ?: 0
            stringResource(R.string.live_photo_mode_timer_chip, seconds)
        }
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            color = MediaOverlayColors.ChipBackground,
            disabledColor = MediaOverlayColors.ButtonBackgroundDisabled,
            contentColor = MediaOverlayColors.Content,
            disabledContentColor = MediaOverlayColors.ContentDisabled,
        ),
        minHeight = 36.dp,
        minWidth = 0.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = label, style = MiuixTheme.textStyles.button)
        Spacer(Modifier.width(4.dp))
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
            contentDescription = null,
            tint = MediaOverlayColors.Content,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun OverlayRoundButton(
    symbol: VariableSymbol,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        backgroundColor = if (enabled) {
            MediaOverlayColors.ButtonBackground
        } else {
            MediaOverlayColors.ButtonBackgroundDisabled
        },
        cornerRadius = 24.dp,
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            tint = if (enabled) MediaOverlayColors.Content else MediaOverlayColors.ContentDisabled,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ShutterButton(
    mode: CameraMode,
    recording: Boolean,
    busy: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(86.dp)
            .clip(CircleShape)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(4.dp, MediaOverlayColors.Content, CircleShape),
        )
        when {
            busy -> InfiniteProgressIndicator(
                color = MediaOverlayColors.Content,
                size = 30.dp,
                strokeWidth = 2.5.dp,
            )
            mode == CameraMode.Video && recording -> Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MediaOverlayColors.Recording),
            )
            mode == CameraMode.Video -> Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MediaOverlayColors.Recording),
            )
            else -> Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MediaOverlayColors.Content),
            )
        }
    }
}

@Composable
private fun RecordingTimer(seconds: Int) {
    val label = formatElapsed(seconds)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MediaOverlayColors.ChipBackground)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MediaOverlayColors.RecordingDot),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MediaOverlayColors.Content,
        )
    }
}

@Composable
private fun BatteryIndicator(battery: BatteryState?, contentDescription: String) {
    val symbol = batterySymbol(battery?.level, battery?.charging == true)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            tint = MediaOverlayColors.Content,
            modifier = Modifier.size(22.dp),
        )
        val level = battery?.level
        if (level != null) {
            Spacer(Modifier.width(3.dp))
            Text(
                text = stringResource(R.string.live_battery_percent, level * 20),
                style = MiuixTheme.textStyles.footnote2,
                color = MediaOverlayColors.Content,
            )
        }
    }
}

@Composable
private fun PhotoModeRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = label,
        enabled = enabled,
        endActions = {
            if (selected) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
        onClick = onClick,
    )
}

private fun batterySymbol(level: Int?, charging: Boolean): VariableSymbol {
    val safeLevel = when {
        level == null -> 5
        else -> level.coerceIn(1, 5)
    }
    return when (safeLevel) {
        1 -> if (charging) MiuixIcons.Symbol.BatteryNew20Charging else MiuixIcons.Symbol.BatteryNew20Normal
        2 -> if (charging) MiuixIcons.Symbol.BatteryNew40Charging else MiuixIcons.Symbol.BatteryNew40Normal
        3 -> if (charging) MiuixIcons.Symbol.BatteryNew60Charging else MiuixIcons.Symbol.BatteryNew60Normal
        4 -> if (charging) MiuixIcons.Symbol.BatteryNew80Charging else MiuixIcons.Symbol.BatteryNew80Normal
        else -> if (charging) MiuixIcons.Symbol.BatteryNew100Charging else MiuixIcons.Symbol.BatteryNew100Normal
    }
}
