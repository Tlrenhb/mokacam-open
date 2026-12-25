package com.aee.mokacam.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Glass backdrops sample recorded page content. RuntimeShader is only available on Android 13+;
 * older devices keep the same Glass components with `backdrop = null` opaque fallbacks.
 */
@Composable
fun rememberGlassBackdrop(): LayerBackdrop? {
    if (!isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

/**
 * Records the opaque page surface and its content for Glass bars/dialogs. The Glass chrome itself
 * must stay outside this modifier's subtree so it never samples its own output.
 */
@Composable
fun Modifier.glassContentBackdrop(backdrop: LayerBackdrop?): Modifier {
    val layer = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier
    return this.then(layer).background(MiuixTheme.colorScheme.surface)
}
