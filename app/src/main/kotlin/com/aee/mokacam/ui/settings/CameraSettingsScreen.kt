package com.aee.mokacam.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.data.camera.CameraMode
import com.aee.mokacam.data.camera.CameraProtocol.Keys
import com.aee.mokacam.data.camera.SettingSpec
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.preference.ArrowPreference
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
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding

private enum class MaintenanceAction { FormatSd, FactoryReset }

private fun modeKeys(mode: CameraMode): List<String> = when (mode) {
    CameraMode.Video -> listOf(Keys.VIDEO_RESOLUTION, Keys.VIDEO_QUALITY, Keys.VIDEO_STAMP)
    CameraMode.Photo -> listOf(
        Keys.PHOTO_SIZE,
        Keys.PHOTO_BURST_RATE,
        Keys.PHOTO_SELF_TIMER,
        Keys.PHOTO_STAMP,
    )
}

private fun optionalModeKeys(mode: CameraMode): List<String> = when (mode) {
    CameraMode.Video -> listOf(Keys.VIDEO_FOV)
    CameraMode.Photo -> emptyList()
}

private val generalRequiredKeys = listOf(
    Keys.LOOP_RECORD,
    Keys.BEEP,
    Keys.TV_MODE,
    Keys.LANGUAGE,
)

private val generalOptionalKeys = listOf(Keys.STATUS_LED)

@Composable
fun CameraSettingsScreen(
    onBack: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenFirmware: () -> Unit,
) {
    val camera = LocalAppContainer.current.camera
    val connection by camera.connection.collectAsStateWithLifecycle()
    val connected = connection is CameraConnectionState.Connected
    val mode by camera.cameraMode.collectAsStateWithLifecycle()
    val settings by camera.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val errorResolver = rememberCameraErrorResolver()
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    var specs by remember { mutableStateOf<Map<String, SettingSpec>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var failedRequired by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var savingKey by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var operationBusy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<MaintenanceAction?>(null) }
    var completedAction by remember { mutableStateOf<MaintenanceAction?>(null) }

    val savedMessage = stringResource(R.string.camera_settings_saved)
    val notSettableMessage = stringResource(R.string.camera_settings_not_settable)
    val unknownCurrentMessage = stringResource(R.string.camera_settings_current_unknown)
    val syncSuccessMessage = stringResource(R.string.camera_settings_sync_success)
    val notConnectedTitle = stringResource(R.string.camera_settings_not_connected)
    val notConnectedHint = stringResource(R.string.camera_settings_not_connected_hint)
    val loadingMessage = stringResource(R.string.camera_settings_loading)
    val loadFailedMessage = stringResource(R.string.camera_settings_load_failed)
    val partialFailedMessage = stringResource(R.string.camera_settings_partial_failed)
    val retryLabel = stringResource(R.string.common_retry)
    val cancelLabel = stringResource(R.string.common_cancel)
    val confirmLabel = stringResource(R.string.common_confirm)
    val okLabel = stringResource(R.string.common_ok)
    val backLabel = stringResource(R.string.common_back)
    val savingMessage = stringResource(R.string.camera_settings_saving)
    val formatSuccessTitle = stringResource(R.string.camera_settings_format_success_title)
    val formatSuccessMessage = stringResource(R.string.camera_settings_format_success_message)
    val resetSuccessTitle = stringResource(R.string.camera_settings_reset_success_title)
    val resetSuccessMessage = stringResource(R.string.camera_settings_reset_success_message)

    LaunchedEffect(Unit) {
        runCatching { camera.sendCancel() }
    }

    LaunchedEffect(connected, mode, reloadKey) {
        if (!connected) {
            loading = false
            loadFailed = false
            failedRequired = false
            specs = emptyMap()
            return@LaunchedEffect
        }
        loading = true
        loadFailed = false
        failedRequired = false
        specs = emptyMap()
        try {
            camera.refreshSettings()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
            loading = false
            return@LaunchedEffect
        }
        val required = modeKeys(mode) + generalRequiredKeys
        val optional = optionalModeKeys(mode) + generalOptionalKeys
        val loaded = LinkedHashMap<String, SettingSpec>()
        var missingRequired = false
        for (key in required + optional) {
            try {
                loaded[key] = camera.getSettingSpec(key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (key in required) missingRequired = true
            }
        }
        specs = loaded
        failedRequired = missingRequired
        loading = false
    }

    fun applySetting(key: String, value: String) {
        if (savingKey != null) return
        val spec = specs[key] ?: return
        if (spec.currentValue == value) return
        scope.launch {
            savingKey = key
            try {
                camera.setSetting(key, value)
                specs = specs + (key to spec.copy(currentValue = value))
                val companionKey = when (key) {
                    Keys.PHOTO_BURST_RATE -> Keys.PHOTO_SELF_TIMER
                    Keys.PHOTO_SELF_TIMER -> Keys.PHOTO_BURST_RATE
                    else -> null
                }
                if (companionKey != null && value != "off") {
                    try {
                        camera.setSetting(companionKey, "off")
                        specs[companionKey]?.let { companion ->
                            specs = specs + (companionKey to companion.copy(currentValue = "off"))
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        snackbarHostState.showSnackbar(errorResolver(error))
                    }
                }
                snackbarHostState.showSnackbar(savedMessage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                savingKey = null
            }
        }
    }

    fun syncTime() {
        if (syncing) return
        scope.launch {
            syncing = true
            try {
                camera.syncClock()
                runCatching { camera.refreshSettings() }
                snackbarHostState.showSnackbar(syncSuccessMessage)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                syncing = false
            }
        }
    }

    fun runMaintenance(action: MaintenanceAction) {
        if (operationBusy) return
        scope.launch {
            operationBusy = true
            try {
                when (action) {
                    MaintenanceAction.FormatSd -> camera.formatSd()
                    MaintenanceAction.FactoryReset -> camera.factoryReset()
                }
                completedAction = action
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                operationBusy = false
            }
        }
    }

    BackHandler(enabled = operationBusy || syncing || savingKey != null) { }

    val videoRows = (modeKeys(CameraMode.Video) + optionalModeKeys(CameraMode.Video))
        .mapNotNull { key -> specs[key]?.let { key to it } }
    val photoRows = (modeKeys(CameraMode.Photo) + optionalModeKeys(CameraMode.Photo))
        .mapNotNull { key -> specs[key]?.let { key to it } }
    val generalRows = (generalRequiredKeys + generalOptionalKeys)
        .mapNotNull { key -> specs[key]?.let { key to it } }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.camera_settings_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                backEnabled = !operationBusy && !syncing && savingKey == null,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().glassContentBackdrop(pageBackdrop)) {
                if (!connected) {
                    StateMessage(
                        title = notConnectedTitle,
                        message = notConnectedHint,
                        actionLabel = backLabel,
                        onAction = onBack,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .miuixPageScroll(scrollBehavior),
                        overscrollEffect = null,
                        contentPadding = miuixPageContentPadding(padding, topExtra = 8.dp),
                    ) {
                        when {
                            loading -> item { NoticeCard(message = loadingMessage, showProgress = true) }
                            loadFailed -> item {
                                NoticeCard(
                                    message = loadFailedMessage,
                                    actionLabel = retryLabel,
                                    onAction = { reloadKey++ },
                                )
                            }
                            failedRequired -> item {
                                NoticeCard(
                                    message = partialFailedMessage,
                                    actionLabel = retryLabel,
                                    onAction = { reloadKey++ },
                                )
                            }
                        }
                        item { ModeSummaryCard(mode = mode) }
                        if (mode == CameraMode.Video && videoRows.isNotEmpty()) {
                            item { SmallTitle(text = stringResource(R.string.camera_settings_section_video)) }
                            item {
                                SettingsCard(
                                    rows = videoRows,
                                    savingKey = savingKey,
                                    savingMessage = savingMessage,
                                    notSettableMessage = notSettableMessage,
                                    unknownCurrentMessage = unknownCurrentMessage,
                                    onSelect = ::applySetting,
                                )
                            }
                        }
                        if (mode == CameraMode.Photo && photoRows.isNotEmpty()) {
                            item { SmallTitle(text = stringResource(R.string.camera_settings_section_photo)) }
                            item {
                                SettingsCard(
                                    rows = photoRows,
                                    savingKey = savingKey,
                                    savingMessage = savingMessage,
                                    notSettableMessage = notSettableMessage,
                                    unknownCurrentMessage = unknownCurrentMessage,
                                    onSelect = ::applySetting,
                                )
                            }
                        }
                        if (generalRows.isNotEmpty()) {
                            item { SmallTitle(text = stringResource(R.string.camera_settings_section_general)) }
                            item {
                                SettingsCard(
                                    rows = generalRows,
                                    savingKey = savingKey,
                                    savingMessage = savingMessage,
                                    notSettableMessage = notSettableMessage,
                                    unknownCurrentMessage = unknownCurrentMessage,
                                    onSelect = ::applySetting,
                                )
                            }
                        }
                        item { SmallTitle(text = stringResource(R.string.camera_settings_section_maintenance)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                            ) {
                                ArrowPreference(
                                    title = stringResource(R.string.camera_settings_sync_time),
                                    summary = settings[Keys.CAMERA_CLOCK]
                                        ?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.camera_settings_sync_time_summary),
                                    enabled = !syncing && !operationBusy,
                                    onClick = ::syncTime,
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.camera_settings_format_sd),
                                    summary = stringResource(R.string.camera_settings_format_sd_summary),
                                    enabled = !operationBusy,
                                    onClick = { pendingAction = MaintenanceAction.FormatSd },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.camera_settings_factory_reset),
                                    summary = stringResource(R.string.camera_settings_factory_reset_summary),
                                    enabled = !operationBusy,
                                    onClick = { pendingAction = MaintenanceAction.FactoryReset },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.camera_settings_wifi),
                                    summary = stringResource(R.string.camera_settings_wifi_summary),
                                    enabled = !operationBusy,
                                    onClick = onOpenWifi,
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.camera_settings_firmware),
                                    summary = stringResource(R.string.camera_settings_firmware_summary),
                                    enabled = !operationBusy,
                                    onClick = onOpenFirmware,
                                )
                            }
                        }
                        item { SmallTitle(text = stringResource(R.string.camera_settings_section_device)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.camera_settings_device_version),
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = settings[Keys.SW_VERSION]
                                            ?.takeIf { it.isNotBlank() }
                                            ?: stringResource(R.string.camera_settings_device_version_unknown),
                                        style = MiuixTheme.textStyles.body1,
                                    )
                                }
                            }
                        }
                    }
                }

            }

            val action = pendingAction
            GlassDialog(
                show = action != null,
                backdrop = pageBackdrop,
                title = when (action) {
                    MaintenanceAction.FormatSd -> stringResource(R.string.camera_settings_format_title)
                    MaintenanceAction.FactoryReset -> stringResource(R.string.camera_settings_reset_title)
                    null -> ""
                },
                summary = when (action) {
                    MaintenanceAction.FormatSd -> stringResource(R.string.camera_settings_format_message)
                    MaintenanceAction.FactoryReset -> stringResource(R.string.camera_settings_reset_message)
                    null -> null
                },
                onDismissRequest = { pendingAction = null },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = { pendingAction = null },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = cancelLabel, style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            val current = pendingAction
                            pendingAction = null
                            if (current != null) runMaintenance(current)
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Destructive,
                    ) {
                        Text(text = confirmLabel, style = MiuixTheme.textStyles.button)
                    }
                }
            }

            val done = completedAction
            GlassDialog(
                show = done != null,
                backdrop = pageBackdrop,
                title = when (done) {
                    MaintenanceAction.FormatSd -> formatSuccessTitle
                    MaintenanceAction.FactoryReset -> resetSuccessTitle
                    null -> ""
                },
                summary = when (done) {
                    MaintenanceAction.FormatSd -> formatSuccessMessage
                    MaintenanceAction.FactoryReset -> resetSuccessMessage
                    null -> null
                },
                onDismissRequest = {
                    completedAction = null
                    onBack()
                },
            ) {
                GlassDialogButton(
                    onClick = {
                        completedAction = null
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = okLabel, style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun ModeSummaryCard(mode: CameraMode) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.camera_settings_mode_title),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = if (mode == CameraMode.Video) {
                        stringResource(R.string.camera_settings_mode_video)
                    } else {
                        stringResource(R.string.camera_settings_mode_photo)
                    },
                    style = MiuixTheme.textStyles.headline1,
                )
            }
            Text(
                text = stringResource(R.string.camera_settings_mode_hint),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun NoticeCard(
    message: String,
    showProgress: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (showProgress) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                text = actionLabel,
                onClick = onAction,
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

@Composable
private fun SettingsCard(
    rows: List<Pair<String, SettingSpec>>,
    savingKey: String?,
    savingMessage: String,
    notSettableMessage: String,
    unknownCurrentMessage: String,
    onSelect: (String, String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) {
        rows.forEach { (key, spec) ->
            val selectedIndex = spec.currentValue?.let(spec.options::indexOf) ?: -1
            val summary = when {
                savingKey == key -> savingMessage
                !spec.settable -> notSettableMessage
                spec.currentValue.isNullOrBlank() -> unknownCurrentMessage
                selectedIndex < 0 -> stringResource(
                    R.string.camera_settings_current_value,
                    settingValueLabel(key, spec.currentValue.orEmpty()),
                )
                else -> null
            }
            OverlayDropdownPreference(
                items = spec.options.map { settingValueLabel(key, it) },
                selectedIndex = selectedIndex,
                title = settingTitle(key),
                summary = summary,
                enabled = spec.settable && spec.options.isNotEmpty() && savingKey == null,
                onSelectedIndexChange = { index ->
                    spec.options.getOrNull(index)
                        ?.takeIf { it != spec.currentValue }
                        ?.let { value -> onSelect(key, value) }
                },
            )
        }
    }
}
