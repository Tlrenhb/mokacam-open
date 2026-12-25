package com.aee.mokacam.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Horizontal safe area for pages inside the tab shell, whose own Scaffold intentionally ignores
 * top/bottom insets (bars and the shell navigation already own those edges).
 */
@Composable
fun miuixPageHorizontalInsets(): WindowInsets =
    WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

/**
 * Delivers the Scaffold inset at one boundary: horizontal safe areas, the measured top-bar height
 * plus an optional list gap, and the bottom safe area or an outer shell bar plus page breathing
 * room. Content remains full-size so Glass bars can sample what scrolls underneath.
 */
@Composable
fun miuixPageContentPadding(
    innerPadding: PaddingValues,
    topExtra: Dp = 0.dp,
    bottomExtra: Dp = 16.dp,
    shellBottomPadding: Dp = 0.dp,
): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = innerPadding.calculateStartPadding(layoutDirection),
        end = innerPadding.calculateEndPadding(layoutDirection),
        top = innerPadding.calculateTopPadding() + topExtra,
        bottom = innerPadding.calculateBottomPadding() + shellBottomPadding + bottomExtra,
    )
}
