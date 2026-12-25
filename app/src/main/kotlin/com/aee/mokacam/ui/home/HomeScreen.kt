package com.aee.mokacam.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.data.camera.CameraTelemetry
import com.aee.mokacam.data.camera.BatteryState
import com.aee.mokacam.data.network.ActiveTransport
import com.aee.mokacam.data.network.WifiState
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.CameraIllustration
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.cameraErrorText
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import com.aee.mokacam.ui.permission.LocalLocalNetworkPermission
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AllSdCardData
import top.yukonga.miuix.kmp.icon.symbol.Battery
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Videography
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.aee.mokacam.ui.components.miuixPageContentPadding
import com.aee.mokacam.ui.components.miuixPageHorizontalInsets

@Composable
fun HomeScreen(
    bottomPadding: Dp,
    onOpenLive: () -> Unit,
    onOpenCameraSettings: () -> Unit,
    onOpenCameraLibrary: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connection by container.camera.connection.collectAsStateWithLifecycle()
    val settings by container.camera.settings.collectAsStateWithLifecycle()
    val telemetry by container.camera.telemetry.collectAsStateWithLifecycle()
    val wifi by container.network.state.collectAsStateWithLifecycle()
    val activeDownloads by container.downloads.activeCount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()
    val localNetworkPermission = LocalLocalNetworkPermission.current
    var connecting by remember { mutableStateOf(false) }

    val connected = connection is CameraConnectionState.Connected
    val busy = connecting || connection is CameraConnectionState.Connecting
    val permissionMissing = localNetworkPermission.required && !localNetworkPermission.granted
    val wifiSettingsFailedText = stringResource(R.string.home_wifi_settings_failed)

    val openWifiSettings: () -> Unit = {
        val launched = runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        if (launched.isFailure) {
            scope.launch { snackbarHostState.showSnackbar(wifiSettingsFailedText) }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = miuixPageHorizontalInsets(),
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.home_subtitle),
                backdrop = pageBackdrop,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .miuixPageScroll(scrollBehavior)
                .glassContentBackdrop(pageBackdrop),
            overscrollEffect = null,
            contentPadding = miuixPageContentPadding(innerPadding, shellBottomPadding = bottomPadding),
        ) {
            item {
                HomeHeroCard(
                    connection = connection,
                    wifi = wifi,
                    busy = busy,
                    permissionMissing = permissionMissing,
                    onConnect = {
                        if (!busy) {
                            connecting = true
                            scope.launch {
                                try {
                                    container.camera.connect()
                                    onOpenLive()
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    // The connection state flow already exposes the error.
                                } finally {
                                    connecting = false
                                }
                            }
                        }
                    },
                    onDisconnect = {
                        scope.launch {
                            runCatching { container.camera.disconnect() }
                        }
                    },
                    onOpenLive = onOpenLive,
                    onOpenWifiSettings = openWifiSettings,
                    onOpenDiagnostics = onOpenDiagnostics,
                    onRequestPermission = localNetworkPermission.request,
                    onOpenAppSettings = localNetworkPermission.openSettings,
                )
            }
            if (connection is CameraConnectionState.Connected) {
                item { SmallTitle(text = stringResource(R.string.home_device_section)) }
                item {
                    HomeDeviceCard(
                        telemetry = telemetry,
                        settings = settings,
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.home_quick_section)) }
            item {
                QuickActionGrid(
                    connected = connected,
                    activeDownloads = activeDownloads,
                    onOpenLive = onOpenLive,
                    onOpenCameraLibrary = onOpenCameraLibrary,
                    onOpenCameraSettings = onOpenCameraSettings,
                    onOpenDownloads = onOpenDownloads,
                )
            }
        }
    }
}

@Composable
private fun HomeHeroCard(
    connection: CameraConnectionState,
    wifi: WifiState,
    busy: Boolean,
    permissionMissing: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val connected = connection is CameraConnectionState.Connected
    val failure = (connection as? CameraConnectionState.Failed)?.error
    val status = when {
        permissionMissing -> stringResource(R.string.home_hero_permission)
        connected -> stringResource(R.string.home_hero_connected)
        busy -> stringResource(R.string.home_hero_connecting)
        failure != null -> stringResource(R.string.home_hero_failed)
        wifi.cameraSubnet -> stringResource(R.string.home_hero_ready)
        wifi.wifiEnabled -> stringResource(R.string.home_hero_wrong_wifi)
        else -> stringResource(R.string.home_hero_wifi_off)
    }
    val hint = when {
        permissionMissing -> stringResource(R.string.permission_local_network_message)
        connected -> stringResource(
            R.string.home_hero_connected_hint,
            wifi.cameraIp ?: wifi.wifiIp ?: "192.168.42.1",
        )
        busy -> stringResource(R.string.home_hero_connecting_hint)
        failure != null -> cameraErrorText(failure)
        wifi.cameraSubnet -> stringResource(R.string.home_hero_ready_hint)
        wifi.wifiEnabled -> stringResource(R.string.home_hero_wrong_wifi_hint)
        else -> stringResource(R.string.home_hero_wifi_off_hint)
    }
    val statusColor = when {
        permissionMissing -> MiuixTheme.colorScheme.error
        connected -> MiuixTheme.colorScheme.primary
        failure != null -> MiuixTheme.colorScheme.error
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_hero_brand),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = status,
                        style = MiuixTheme.textStyles.title3,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = hint,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(14.dp))
                HomeHeroActions(
                    connected = connected,
                    busy = busy,
                    cameraSubnet = wifi.cameraSubnet,
                    failure = failure != null,
                    permissionMissing = permissionMissing,
                    onConnect = onConnect,
                    onDisconnect = onDisconnect,
                    onOpenLive = onOpenLive,
                    onOpenWifiSettings = onOpenWifiSettings,
                    onOpenDiagnostics = onOpenDiagnostics,
                    onRequestPermission = onRequestPermission,
                    onOpenAppSettings = onOpenAppSettings,
                )
            }
            Spacer(Modifier.width(6.dp))
            CameraIllustration(modifier = Modifier.size(width = 104.dp, height = 132.dp))
        }
    }
}

@Composable
private fun HomeHeroActions(
    connected: Boolean,
    busy: Boolean,
    cameraSubnet: Boolean,
    failure: Boolean,
    permissionMissing: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    when {
        permissionMissing -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.permission_local_network_grant),
                        style = MiuixTheme.textStyles.button,
                    )
                }
                TextButton(
                    text = stringResource(R.string.permission_local_network_settings),
                    onClick = onOpenAppSettings,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        connected -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(
                    onClick = onOpenLive,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_action_enter),
                        style = MiuixTheme.textStyles.button,
                    )
                }
                TextButton(
                    text = stringResource(R.string.home_action_disconnect),
                    onClick = onDisconnect,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        busy -> {
            Button(
                onClick = {},
                enabled = false,
                minHeight = 40.dp,
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_action_connecting),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
        !cameraSubnet -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(
                    onClick = onOpenWifiSettings,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_action_wifi_settings),
                        style = MiuixTheme.textStyles.button,
                    )
                }
                TextButton(
                    text = stringResource(R.string.home_action_diagnostics),
                    onClick = onOpenDiagnostics,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(
                    onClick = onConnect,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 40.dp,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (failure) {
                            stringResource(R.string.home_action_retry)
                        } else {
                            stringResource(R.string.home_action_connect)
                        },
                        style = MiuixTheme.textStyles.button,
                    )
                }
                TextButton(
                    text = stringResource(R.string.home_action_diagnostics),
                    onClick = onOpenDiagnostics,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeDeviceCard(
    telemetry: CameraTelemetry,
    settings: Map<String, String>,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        TelemetryRow(
            symbol = MiuixIcons.Symbol.Battery,
            label = stringResource(R.string.home_telemetry_battery),
            value = batteryText(telemetry.battery),
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            color = MiuixTheme.colorScheme.dividerLine,
        )
        TelemetryRow(
            symbol = MiuixIcons.Symbol.AllSdCardData,
            label = stringResource(R.string.home_telemetry_storage),
            value = storageText(telemetry.sdFreeRaw),
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            color = MiuixTheme.colorScheme.dividerLine,
        )
        TelemetryRow(
            symbol = MiuixIcons.Symbol.Videography,
            label = stringResource(R.string.home_telemetry_status),
            value = cameraStatusText(telemetry.appStatus),
        )
        val firmware = settings["sw_version"]
        if (!firmware.isNullOrBlank()) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MiuixTheme.colorScheme.dividerLine,
            )
            TelemetryRow(
                symbol = MiuixIcons.Symbol.Info,
                label = stringResource(R.string.home_telemetry_firmware),
                value = firmware,
            )
        }
    }
}

@Composable
private fun TelemetryRow(
    symbol: VariableSymbol,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun batteryText(battery: BatteryState?): String {
    val level = battery?.level
    return when {
        battery == null || level == null -> stringResource(R.string.home_telemetry_unknown)
        battery.charging -> stringResource(R.string.home_battery_charging, level * 20)
        else -> stringResource(R.string.home_battery_level, level * 20)
    }
}

@Composable
private fun storageText(sdFreeRaw: Long?): String = when {
    sdFreeRaw == null -> stringResource(R.string.home_telemetry_unknown)
    sdFreeRaw <= 0L -> stringResource(R.string.home_sd_full)
    else -> stringResource(R.string.home_sd_available)
}

@Composable
private fun cameraStatusText(status: String?): String = when (status) {
    "record" -> stringResource(R.string.home_camera_recording)
    "vf" -> stringResource(R.string.home_camera_previewing)
    "idle" -> stringResource(R.string.home_camera_idle)
    else -> stringResource(R.string.home_telemetry_unknown)
}

@Composable
private fun QuickActionGrid(
    connected: Boolean,
    activeDownloads: Int,
    onOpenLive: () -> Unit,
    onOpenCameraLibrary: () -> Unit,
    onOpenCameraSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val requiresConnection = stringResource(R.string.home_quick_requires_connection)
    val downloadsSummary = if (activeDownloads > 0) {
        stringResource(R.string.home_quick_downloads_active, activeDownloads)
    } else {
        stringResource(R.string.home_quick_downloads_summary)
    }
    Column(
        modifier = Modifier.padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(
                modifier = Modifier.weight(1f),
                symbol = MiuixIcons.Symbol.Videography,
                title = stringResource(R.string.home_quick_live),
                summary = if (connected) {
                    stringResource(R.string.home_quick_live_summary)
                } else {
                    requiresConnection
                },
                enabled = connected,
                onClick = onOpenLive,
            )
            QuickActionTile(
                modifier = Modifier.weight(1f),
                symbol = MiuixIcons.Symbol.Photos,
                title = stringResource(R.string.home_quick_gallery),
                summary = if (connected) {
                    stringResource(R.string.home_quick_gallery_summary)
                } else {
                    requiresConnection
                },
                enabled = connected,
                onClick = onOpenCameraLibrary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionTile(
                modifier = Modifier.weight(1f),
                symbol = MiuixIcons.Symbol.Settings,
                title = stringResource(R.string.home_quick_settings),
                summary = if (connected) {
                    stringResource(R.string.home_quick_settings_summary)
                } else {
                    requiresConnection
                },
                enabled = connected,
                onClick = onOpenCameraSettings,
            )
            QuickActionTile(
                modifier = Modifier.weight(1f),
                symbol = MiuixIcons.Symbol.Download,
                title = stringResource(R.string.home_quick_downloads),
                summary = downloadsSummary,
                enabled = true,
                onClick = onOpenDownloads,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    symbol: VariableSymbol,
    title: String,
    summary: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceContainer
    } else {
        MiuixTheme.colorScheme.disabledOnSurface
    }
    val summaryColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MiuixTheme.colorScheme.disabledOnSurface
    }
    val iconTint = if (enabled) {
        MiuixTheme.colorScheme.onSecondaryContainer
    } else {
        MiuixTheme.colorScheme.disabledOnSurface
    }
    Card(
        modifier = modifier
            .height(148.dp),
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = if (enabled) onClick else null,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(symbol),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = iconTint,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            color = titleColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = summary,
            style = MiuixTheme.textStyles.footnote1,
            color = summaryColor,
            maxLines = 2,
        )
    }
}
