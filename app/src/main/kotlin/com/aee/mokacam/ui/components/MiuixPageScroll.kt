package com.aee.mokacam.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * One list-owned Miuix scroll chain: optional end haptic, elastic overscroll that keeps the top
 * bar's overscroll offset current, and a single app-bar nested-scroll connection. Pair this with
 * `overscrollEffect = null` on the scrollable so the theme's overscroll factory doesn't compete.
 */
@Composable
fun Modifier.miuixPageScroll(scrollBehavior: ScrollBehavior): Modifier {
    val state = scrollBehavior.state
    val onOffsetChanged: (Float) -> Unit = remember(state) {
        { offset -> state.overscrollOffset = offset }
    }
    return this
        .scrollEndHaptic()
        .overScrollVertical(onOffsetChanged = onOffsetChanged)
        .nestedScroll(scrollBehavior.nestedScrollConnection)
}
