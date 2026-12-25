package com.aee.mokacam.ui.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.io.IOException

private data class FirmwareFile(val file: File, val name: String, val size: Long)

@Composable
fun FirmwareScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val camera = container.camera
    val network = container.network
    val context = LocalContext.current
    val connection by camera.connection.collectAsStateWithLifecycle()
    val connected = connection is CameraConnectionState.Connected
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val errorResolver = rememberCameraErrorResolver()
    val progressFlow = remember { MutableStateFlow(0f) }
    val progress by progressFlow.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf<FirmwareFile?>(null) }
    var copying by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var confirmOpen by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val fileErrorMessage = stringResource(R.string.firmware_file_error)
    val notConnectedTitle = stringResource(R.string.firmware_not_connected)
    val notConnectedHint = stringResource(R.string.firmware_not_connected_hint)
    val backLabel = stringResource(R.string.common_back)
    val cancelLabel = stringResource(R.string.common_cancel)
    val confirmLabel = stringResource(R.string.common_confirm)
    val okLabel = stringResource(R.string.common_ok)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            copying = true
            try {
                selected = withContext(Dispatchers.IO) { copyFirmware(context, uri) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                snackbarHostState.showSnackbar(fileErrorMessage)
            } finally {
                copying = false
            }
        }
    }

    fun startUpload() {
        val firmware = selected ?: return
        if (!connected) {
            scope.launch { snackbarHostState.showSnackbar(notConnectedHint) }
            return
        }
        if (uploading) return
        confirmOpen = false
        scope.launch {
            uploading = true
            progressFlow.value = 0f
            try {
                camera.uploadFirmware(
                    file = firmware.file,
                    phoneIp = network.state.value.wifiIp,
                    onProgress = { value -> progressFlow.value = value.coerceIn(0f, 1f) },
                )
                progressFlow.value = 1f
                finished = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                uploading = false
            }
        }
    }

    BackHandler(enabled = uploading) { }

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.firmware_title),
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uploading) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = backLabel,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!connected) {
                StateMessage(
                    title = notConnectedTitle,
                    message = notConnectedHint,
                    actionLabel = backLabel,
                    onAction = onBack,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                ) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.firmware_note),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            val firmware = selected
                            Text(
                                text = stringResource(R.string.firmware_file_label),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    copying -> stringResource(R.string.firmware_preparing)
                                    firmware != null -> firmware.name
                                    else -> stringResource(R.string.firmware_no_file)
                                },
                                style = MiuixTheme.textStyles.body1,
                            )
                            if (firmware != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = Formatter.formatShortFileSize(context, firmware.size),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { picker.launch(arrayOf("*/*")) },
                                enabled = !copying && !uploading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.firmware_pick))
                            }
                            Button(
                                onClick = { confirmOpen = true },
                                enabled = selected != null && connected && !copying && !uploading,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                            ) {
                                Text(text = stringResource(R.string.firmware_start))
                            }
                        }
                    }
                    if (uploading) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.firmware_uploading,
                                        (progress * 100).toInt(),
                                    ),
                                    style = MiuixTheme.textStyles.body2,
                                )
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                )
                                if (progress >= 1f) {
                                    Text(
                                        text = stringResource(R.string.firmware_waiting_restart),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OverlayDialog(
                show = confirmOpen,
                title = stringResource(R.string.firmware_confirm_title),
                summary = stringResource(R.string.firmware_confirm_message),
                onDismissRequest = { confirmOpen = false },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TextButton(
                        text = cancelLabel,
                        onClick = { confirmOpen = false },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = confirmLabel,
                        onClick = ::startUpload,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            OverlayDialog(
                show = finished,
                title = stringResource(R.string.firmware_done_title),
                summary = stringResource(R.string.firmware_done_message),
                onDismissRequest = {
                    finished = false
                    onBack()
                },
            ) {
                TextButton(
                    text = okLabel,
                    onClick = {
                        finished = false
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun copyFirmware(context: Context, uri: Uri): FirmwareFile {
    val resolver = context.contentResolver
    val name = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment ?: "firmware.bin"
    val file = File(context.cacheDir, "firmware-upload.bin")
    resolver.openInputStream(uri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    } ?: throw IOException("cannot open firmware file")
    return FirmwareFile(file = file, name = name, size = file.length())
}
