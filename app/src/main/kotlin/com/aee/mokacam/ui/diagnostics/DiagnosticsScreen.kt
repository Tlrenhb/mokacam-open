package com.aee.mokacam.ui.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.data.network.ActiveTransport
import com.aee.mokacam.data.network.ConnectionDiagnostics
import com.aee.mokacam.data.network.DiagnosticCheck
import com.aee.mokacam.data.network.DiagnosticId
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.MiuixTopBarIconButton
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
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding

@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifi by container.network.state.collectAsStateWithLifecycle()
    val connection by container.camera.connection.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var reloadKey by remember { mutableIntStateOf(0) }
    var checks by remember { mutableStateOf<List<DiagnosticCheck>?>(null) }
    var running by remember { mutableStateOf(false) }
    val connected = connection is CameraConnectionState.Connected
    val localNetworkPermission = LocalLocalNetworkPermission.current
    val permissionMissing = localNetworkPermission.required && !localNetworkPermission.granted

    val backLabel = stringResource(R.string.common_back)
    val copiedMessage = stringResource(R.string.diagnostics_copied)
    val refreshLabel = stringResource(R.string.diagnostics_refresh)
    val connectedHint = stringResource(R.string.diagnostics_handshake_skipped)
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    LaunchedEffect(reloadKey, connected, localNetworkPermission.granted) {
        running = true
        checks = null
        try {
            checks = container.diagnostics.run(includeHandshake = !connected)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            checks = emptyList()
        } finally {
            running = false
        }
    }

    fun diagnosticText(): String = buildString {
        appendLine("Mokacam connection diagnostics")
        appendLine("androidSdk=${Build.VERSION.SDK_INT}")
        appendLine("androidRelease=${Build.VERSION.RELEASE}")
        appendLine("wifiEnabled=${wifi.wifiEnabled}")
        appendLine("wifiIp=${wifi.wifiIp}")
        appendLine("cameraSubnet=${wifi.cameraSubnet}")
        appendLine("cameraNetworkAvailable=${wifi.cameraNetworkAvailable}")
        appendLine("activeTransport=${wifi.activeTransport}")
        appendLine("connection=$connection")
        appendLine("localNetworkPermissionRequired=${localNetworkPermission.required}")
        appendLine("localNetworkPermissionGranted=${localNetworkPermission.granted}")
        checks?.forEach { check ->
            appendLine("${check.id}: ok=${check.ok} elapsedMs=${check.elapsedMs} detail=${check.detail}")
        }
    }

    fun copyDiagnostics() {
        val manager = context.getSystemService(ClipboardManager::class.java)
        manager?.setPrimaryClip(ClipData.newPlainText("Mokacam diagnostics", diagnosticText()))
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.diagnostics_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                scrollBehavior = scrollBehavior,
                actions = {
                    MiuixTopBarIconButton(
                        onClick = { reloadKey++ },
                        symbol = MiuixIcons.Symbol.Refresh,
                        contentDescription = refreshLabel,
                        enabled = !running,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .miuixPageScroll(scrollBehavior)
                .glassContentBackdrop(pageBackdrop),
            overscrollEffect = null,
            contentPadding = miuixPageContentPadding(padding, topExtra = 8.dp),
        ) {
            if (permissionMissing) {
                item { SmallTitle(text = stringResource(R.string.permission_local_network_title)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.permission_local_network_message),
                            style = MiuixTheme.textStyles.body1,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.permission_local_network_hint),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Button(
                            onClick = localNetworkPermission.request,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                        ) {
                            Text(text = stringResource(R.string.permission_local_network_grant))
                        }
                        TextButton(
                            text = stringResource(R.string.permission_local_network_settings),
                            onClick = localNetworkPermission.openSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        )
                    }
                }
            }
            item { SmallTitle(text = stringResource(R.string.diagnostics_section_network)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    InfoRow(
                        label = stringResource(R.string.diagnostics_wifi),
                        value = stringResource(
                            if (wifi.wifiEnabled) R.string.diagnostics_wifi_on
                            else R.string.diagnostics_wifi_off,
                        ),
                    )
                    InfoRow(
                        label = stringResource(R.string.diagnostics_ip),
                        value = wifi.wifiIp ?: stringResource(R.string.diagnostics_unknown),
                    )
                    InfoRow(
                        label = stringResource(R.string.diagnostics_camera_subnet),
                        value = stringResource(
                            if (wifi.cameraSubnet) R.string.diagnostics_camera_subnet_ok
                            else R.string.diagnostics_camera_subnet_no,
                        ),
                    )
                    InfoRow(
                        label = stringResource(R.string.diagnostics_network_object),
                        value = stringResource(
                            if (wifi.cameraNetworkAvailable) R.string.diagnostics_network_object_ok
                            else R.string.diagnostics_network_object_no,
                        ),
                    )
                    InfoRow(
                        label = stringResource(R.string.diagnostics_default_network),
                        value = transportLabel(wifi.activeTransport),
                    )
                    InfoRow(
                        label = stringResource(R.string.diagnostics_connection),
                        value = when (val state = connection) {
                            is CameraConnectionState.Connected ->
                                stringResource(R.string.diagnostics_connection_connected)
                            CameraConnectionState.Connecting ->
                                stringResource(R.string.diagnostics_connection_connecting)
                            CameraConnectionState.Disconnected ->
                                stringResource(R.string.diagnostics_connection_disconnected)
                            is CameraConnectionState.Failed -> cameraErrorText(state.error)
                        },
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.diagnostics_section_tests)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    if (running) {
                        Text(
                            text = stringResource(R.string.diagnostics_running),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                        )
                    } else {
                        val list = checks
                        if (list == null) {
                            Text(
                                text = stringResource(R.string.diagnostics_running),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        } else {
                            list.forEach { check -> CheckRow(check) }
                            if (connected && list.none { it.id == DiagnosticId.Handshake }) {
                                Text(
                                    text = connectedHint,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                        TextButton(
                            text = stringResource(R.string.diagnostics_run_again),
                            onClick = { reloadKey++ },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            item { SmallTitle(text = stringResource(R.string.diagnostics_section_tips)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.diagnostics_tips),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    TextButton(
                        text = stringResource(R.string.diagnostics_copy),
                        onClick = ::copyDiagnostics,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1.3f),
        )
    }
}

@Composable
private fun CheckRow(check: DiagnosticCheck) {
    val color = if (check.ok) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.error
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = diagnosticLabel(check.id),
                    style = MiuixTheme.textStyles.body1,
                    modifier = Modifier.weight(1f),
                )
                val elapsed = check.elapsedMs
                if (check.ok && elapsed != null) {
                    Text(
                        text = stringResource(R.string.diagnostics_elapsed, elapsed),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (!check.ok) {
                Text(
                    text = check.detail,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun diagnosticLabel(id: DiagnosticId): String = when (id) {
    DiagnosticId.LocalNetworkPermission -> stringResource(R.string.diagnostics_test_local_network)
    DiagnosticId.CommandPort -> stringResource(R.string.diagnostics_test_command_port)
    DiagnosticId.FilePort -> stringResource(R.string.diagnostics_test_file_port)
    DiagnosticId.RtspPort -> stringResource(R.string.diagnostics_test_rtsp_port)
    DiagnosticId.Http -> stringResource(R.string.diagnostics_test_http)
    DiagnosticId.Handshake -> stringResource(R.string.diagnostics_test_handshake)
}

@Composable
private fun transportLabel(transport: ActiveTransport): String = stringResource(
    when (transport) {
        ActiveTransport.Wifi -> R.string.diagnostics_transport_wifi
        ActiveTransport.Cellular -> R.string.diagnostics_transport_cellular
        ActiveTransport.Vpn -> R.string.diagnostics_transport_vpn
        ActiveTransport.Other -> R.string.diagnostics_transport_other
        ActiveTransport.None -> R.string.diagnostics_transport_none
    },
)
