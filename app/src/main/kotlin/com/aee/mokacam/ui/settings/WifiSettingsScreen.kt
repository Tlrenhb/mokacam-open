package com.aee.mokacam.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraConnectionState
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.MiuixSecureTextField
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import com.aee.mokacam.ui.components.rememberCameraErrorResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding

@Composable
fun WifiSettingsScreen(onBack: () -> Unit) {
    val camera = LocalAppContainer.current.camera
    val connection by camera.connection.collectAsStateWithLifecycle()
    val connected = connection is CameraConnectionState.Connected
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val errorResolver = rememberCameraErrorResolver()

    val ssidState = rememberTextFieldState()
    val passwordState = remember { TextFieldState() }
    val confirmState = remember { TextFieldState() }
    var ssidError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }

    val ssidEmpty = stringResource(R.string.camera_wifi_ssid_empty)
    val passwordEmpty = stringResource(R.string.camera_wifi_password_empty)
    val confirmEmpty = stringResource(R.string.camera_wifi_confirm_empty)
    val passwordTooShort = stringResource(R.string.camera_wifi_password_too_short)
    val passwordMismatch = stringResource(R.string.camera_wifi_password_mismatch)
    val notConnectedTitle = stringResource(R.string.camera_wifi_not_connected)
    val notConnectedHint = stringResource(R.string.camera_wifi_not_connected_hint)
    val backLabel = stringResource(R.string.common_back)
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    fun saveSsid() {
        ssidError = null
        val name = ssidState.text.toString().trim()
        if (name.isEmpty()) {
            ssidError = ssidEmpty
            return
        }
        if (saving) return
        scope.launch {
            saving = true
            try {
                camera.setWifiSsid(name)
                restarting = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                saving = false
            }
        }
    }

    fun savePassword() {
        passwordError = null
        val password = passwordState.text.toString()
        val confirmation = confirmState.text.toString()
        when {
            password.isEmpty() -> {
                passwordError = passwordEmpty
                return
            }
            password.length < 8 -> {
                passwordError = passwordTooShort
                return
            }
            confirmation.isEmpty() -> {
                passwordError = confirmEmpty
                return
            }
            password != confirmation -> {
                passwordError = passwordMismatch
                return
            }
        }
        if (saving) return
        scope.launch {
            saving = true
            try {
                camera.setWifiPassword(password)
                restarting = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(errorResolver(error))
            } finally {
                saving = false
            }
        }
    }

    BackHandler(enabled = saving) { }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.camera_wifi_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                backEnabled = !saving,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().imePadding()) {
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
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.camera_wifi_note),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        item { SmallTitle(text = stringResource(R.string.camera_wifi_section_ssid)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                TextField(
                                    state = ssidState,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.camera_wifi_ssid_label),
                                    useLabelAsPlaceholder = true,
                                    enabled = connected && !saving,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                    colors = TextFieldDefaults.textFieldColors(
                                        labelColor = if (ssidError != null) {
                                            MiuixTheme.colorScheme.error
                                        } else {
                                            MiuixTheme.colorScheme.onSecondaryContainer
                                        },
                                    ),
                                )
                                if (ssidError != null) {
                                    Text(
                                        text = ssidError.orEmpty(),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.error,
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                                    )
                                }
                                Button(
                                    onClick = ::saveSsid,
                                    enabled = connected && !saving,
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                ) {
                                    Text(text = stringResource(R.string.camera_wifi_save_ssid))
                                }
                            }
                        }
                        item { SmallTitle(text = stringResource(R.string.camera_wifi_section_password)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                MiuixSecureTextField(
                                    state = passwordState,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.camera_wifi_password_label),
                                    enabled = connected && !saving,
                                    isError = passwordError != null,
                                )
                                MiuixSecureTextField(
                                    state = confirmState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    label = stringResource(R.string.camera_wifi_confirm_label),
                                    enabled = connected && !saving,
                                    isError = passwordError != null,
                                )
                                if (passwordError != null) {
                                    Text(
                                        text = passwordError.orEmpty(),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.error,
                                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                                    )
                                }
                                Button(
                                    onClick = ::savePassword,
                                    enabled = connected && !saving,
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                ) {
                                    Text(text = stringResource(R.string.camera_wifi_save_password))
                                }
                            }
                        }
                    }
                }

            }

            GlassDialog(
                show = restarting,
                backdrop = pageBackdrop,
                title = stringResource(R.string.camera_wifi_restart_title),
                summary = stringResource(R.string.camera_wifi_restart_message),
                onDismissRequest = {
                    restarting = false
                    onBack()
                },
            ) {
                GlassDialogButton(
                    onClick = {
                        restarting = false
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(text = stringResource(R.string.common_ok), style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}
