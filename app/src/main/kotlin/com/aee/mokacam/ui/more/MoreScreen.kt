package com.aee.mokacam.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.BuildConfig
import com.aee.mokacam.R
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.SignalStrength
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding
import com.aee.mokacam.ui.components.miuixPageHorizontalInsets

@Composable
fun MoreScreen(
    bottomPadding: Dp,
    onOpenAppSettings: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenLegal: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val container = LocalAppContainer.current
    val activeDownloads by container.downloads.activeCount.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()
    val version = stringResource(R.string.more_version, BuildConfig.VERSION_NAME)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = miuixPageHorizontalInsets(),
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.more_title),
                subtitle = version,
                backdrop = pageBackdrop,
                scrollBehavior = scrollBehavior,
            )
        },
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
                MoreBrandCard()
            }
            item { SmallTitle(text = stringResource(R.string.more_section_camera)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.more_downloads),
                        summary = if (activeDownloads > 0) {
                            stringResource(R.string.more_downloads_active, activeDownloads)
                        } else {
                            stringResource(R.string.more_downloads_summary)
                        },
                        startAction = { MoreIcon(MiuixIcons.Symbol.Download) },
                        onClick = onOpenDownloads,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.more_diagnostics),
                        summary = stringResource(R.string.more_diagnostics_summary),
                        startAction = { MoreIcon(MiuixIcons.Symbol.SignalStrength) },
                        onClick = onOpenDiagnostics,
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.more_section_app)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.more_app_settings),
                        summary = stringResource(R.string.more_app_settings_summary),
                        startAction = { MoreIcon(MiuixIcons.Symbol.Settings) },
                        onClick = onOpenAppSettings,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.more_support),
                        summary = stringResource(R.string.more_support_summary),
                        startAction = { MoreIcon(MiuixIcons.Symbol.Help) },
                        onClick = onOpenSupport,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.more_legal),
                        summary = stringResource(R.string.more_legal_summary),
                        startAction = { MoreIcon(MiuixIcons.Symbol.Document) },
                        onClick = onOpenLegal,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.more_about),
                        summary = stringResource(R.string.more_about_summary),
                        startAction = { MoreIcon(MiuixIcons.Symbol.Info) },
                        onClick = onOpenAbout,
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.more_footer),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun MoreBrandCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Camera1),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(R.string.more_brand_name),
                    style = MiuixTheme.textStyles.headline1,
                )
                Text(
                    text = stringResource(R.string.more_brand_subtitle, BuildConfig.VERSION_NAME),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun MoreIcon(symbol: VariableSymbol) {
    Icon(
        painter = rememberSymbolPainter(symbol),
        contentDescription = null,
        modifier = Modifier
            .padding(end = 16.dp)
            .size(22.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
