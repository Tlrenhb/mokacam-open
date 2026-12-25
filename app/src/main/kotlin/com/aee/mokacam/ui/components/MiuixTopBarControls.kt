package com.aee.mokacam.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Icon action for a GlassTopAppBar. GlassIconButton has no `enabled`, so disabled actions use the
 * ordinary IconButton to keep their semantics while disabling pointer input.
 */
@Composable
fun MiuixTopBarIconButton(
    onClick: () -> Unit,
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tint = if (enabled) {
        MiuixTheme.colorScheme.onSurface
    } else {
        MiuixTheme.colorScheme.disabledOnSurface
    }
    val content: @Composable () -> Unit = {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            modifier = Modifier.size(28.dp),
            tint = tint,
        )
    }
    if (enabled) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier.size(44.dp),
            content = content,
        )
    } else {
        IconButton(
            onClick = onClick,
            enabled = false,
            modifier = modifier.size(44.dp),
            content = content,
        )
    }
}
