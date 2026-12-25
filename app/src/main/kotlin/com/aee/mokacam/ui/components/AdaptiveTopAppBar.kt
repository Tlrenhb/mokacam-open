package com.aee.mokacam.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aee.mokacam.ui.window.LocalIsWideScreen
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward

/**
 * Adaptive large-title top bar using Miuix Glass chrome. Compact windows collapse the large title
 * while wide windows keep the compact title fixed. Pass the page's recorded content backdrop so
 * the Glass band can sample content scrolling underneath; below API 33 the same component falls
 * back to opaque materials when the backdrop is null.
 */
@Composable
fun AdaptiveTopAppBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    backContentDescription: String? = null,
    backEnabled: Boolean = true,
    expandable: Boolean? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val isWideScreen = LocalIsWideScreen.current
    GlassTopAppBar(
        title = title,
        modifier = modifier,
        expandable = expandable ?: !isWideScreen,
        progressiveBlur = backdrop != null,
        backdrop = backdrop,
        subtitle = subtitle,
        scrollBehavior = scrollBehavior,
        navigationIcon = {
            if (onBack != null) {
                MiuixTopBarIconButton(
                    onClick = onBack,
                    symbol = MiuixIcons.Symbol.ChevronBackward,
                    contentDescription = backContentDescription,
                    enabled = backEnabled,
                )
            } else {
                navigationIcon()
            }
        },
        actions = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        },
        bottomContent = bottomContent,
    )
}
