package com.aee.mokacam.ui.about

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aee.mokacam.BuildConfig
import com.aee.mokacam.R
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding

private const val GITHUB_URL = "https://github.com/Tlrenhb/mokacam-open"
private const val RELEASES_URL = "https://github.com/Tlrenhb/mokacam-open/releases"
private const val LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
private const val MIUIX_URL = "https://github.com/compose-miuix-ui/miuix"
private const val MEDIA3_URL = "https://github.com/androidx/media"
private const val COIL_URL = "https://github.com/coil-kt/coil"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val backLabel = stringResource(R.string.common_back)
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()
    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.about_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                scrollBehavior = scrollBehavior,
            )
        },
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
                    insideMargin = PaddingValues(20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Camera1),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                                tint = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MiuixTheme.textStyles.title2,
                            )
                            Text(
                                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.about_description),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.about_section_links)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.about_github),
                        summary = GITHUB_URL,
                        onClick = { uriHandler.openUri(GITHUB_URL) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.about_releases),
                        summary = RELEASES_URL,
                        onClick = { uriHandler.openUri(RELEASES_URL) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.about_license),
                        summary = "Apache-2.0",
                        onClick = { uriHandler.openUri(LICENSE_URL) },
                    )
                }
            }
            item { SmallTitle(text = stringResource(R.string.about_section_open_source)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = "Miuix 0.9.5-rc06",
                        summary = stringResource(R.string.about_miuix_summary),
                        onClick = { uriHandler.openUri(MIUIX_URL) },
                    )
                    ArrowPreference(
                        title = "AndroidX Media3",
                        summary = stringResource(R.string.about_media3_summary),
                        onClick = { uriHandler.openUri(MEDIA3_URL) },
                    )
                    ArrowPreference(
                        title = "Coil",
                        summary = stringResource(R.string.about_coil_summary),
                        onClick = { uriHandler.openUri(COIL_URL) },
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.about_footer),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
}
