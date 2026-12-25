package com.aee.mokacam.ui.appsettings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aee.mokacam.BuildConfig
import com.aee.mokacam.R
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import com.aee.mokacam.ui.components.miuixPageContentPadding

private const val PROJECT_URL = "https://github.com/Tlrenhb/mokacam-open"
private const val RELEASES_URL = "https://github.com/Tlrenhb/mokacam-open/releases"
private const val LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

@Composable
fun AppSettingsScreen(
    onBack: () -> Unit,
    onOpenDiagnostics: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var cacheSize by remember { mutableStateOf<Long?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    val clearedText = stringResource(R.string.app_settings_cache_cleared)
    val clearFailedText = stringResource(R.string.app_settings_cache_clear_failed)
    val backLabel = stringResource(R.string.common_back)

    LaunchedEffect(Unit) {
        cacheSize = withContext(Dispatchers.IO) { cacheBytes(context) }
    }

    fun clearCache() {
        if (clearing) return
        scope.launch {
            clearing = true
            try {
                val success = withContext(Dispatchers.IO) {
                    clearDirectory(context.cacheDir) && runCatching {
                        context.externalCacheDir?.let(::clearDirectory) ?: true
                    }.getOrDefault(false)
                }
                cacheSize = withContext(Dispatchers.IO) { cacheBytes(context) }
                snackbarHostState.showSnackbar(if (success) clearedText else clearFailedText)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                snackbarHostState.showSnackbar(clearFailedText)
            } finally {
                clearing = false
            }
        }
    }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.app_settings_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                scrollBehavior = scrollBehavior,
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
            item {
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
                                text = stringResource(R.string.app_settings_version),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = stringResource(
                                    R.string.app_settings_version_value,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.VERSION_CODE,
                                ),
                                style = MiuixTheme.textStyles.headline1,
                            )
                        }
                    }
                }
            }
            item { SmallTitle(text = stringResource(R.string.app_settings_section_storage)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.app_settings_cache_used),
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = cacheSize?.let { Formatter.formatShortFileSize(context, it) }
                                ?: stringResource(R.string.app_settings_cache_unknown),
                            style = MiuixTheme.textStyles.body1,
                        )
                    }
                    TextButton(
                        text = if (clearing) {
                            stringResource(R.string.app_settings_clearing)
                        } else {
                            stringResource(R.string.app_settings_clear_cache)
                        },
                        onClick = ::clearCache,
                        enabled = !clearing,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.app_settings_section_links)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.app_settings_diagnostics),
                        summary = stringResource(R.string.app_settings_diagnostics_summary),
                        onClick = onOpenDiagnostics,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.app_settings_github),
                        summary = PROJECT_URL,
                        onClick = { uriHandler.openUri(PROJECT_URL) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.app_settings_releases),
                        summary = RELEASES_URL,
                        onClick = { uriHandler.openUri(RELEASES_URL) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.app_settings_license),
                        summary = stringResource(R.string.app_settings_license_summary),
                        onClick = { uriHandler.openUri(LICENSE_URL) },
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.app_settings_footer),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
}

private fun cacheBytes(context: android.content.Context): Long {
    return directoryBytes(context.cacheDir) + (context.externalCacheDir?.let(::directoryBytes) ?: 0L)
}

private fun directoryBytes(directory: File): Long {
    if (!directory.exists()) return 0L
    return runCatching {
        directory.walkBottomUp()
            .filter { it.isFile }
            .sumOf { it.length() }
    }.getOrDefault(0L)
}

private fun clearDirectory(directory: File): Boolean {
    if (!directory.exists()) return true
    val children = directory.listFiles() ?: return false
    var success = true
    children.forEach { child ->
        val deleted = runCatching { child.deleteRecursively() }.getOrDefault(false)
        if (!deleted) success = false
    }
    return success
}
