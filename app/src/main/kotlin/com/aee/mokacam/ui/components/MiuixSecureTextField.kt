package com.aee.mokacam.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aee.mokacam.R
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SecureTextFieldBorderWidth = 2.dp

/**
 * Miuix-styled password input. Passwords use Compose Foundation's BasicSecureTextField as the
 * Miuix docs require; this wrapper only supplies the surrounding Miuix field chrome and the
 * visibility control. Callers own the TextFieldState and must keep it in memory (not saveable).
 */
@Composable
fun MiuixSecureTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var passwordVisible by remember { mutableStateOf(false) }

    val colors = TextFieldDefaults.textFieldColors(
        labelColor = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSecondaryContainer,
        borderColor = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
    )
    val labelColor = when {
        isError -> MiuixTheme.colorScheme.error
        !enabled -> MiuixTheme.colorScheme.disabledOnSurface
        else -> colors.labelColor
    }
    val contentColor = if (enabled) MiuixTheme.colorScheme.onBackground else MiuixTheme.colorScheme.disabledOnSurface
    val floating = state.text.isNotEmpty()
    val borderWidth by animateDpAsState(
        targetValue = if (isError || (focused && enabled)) SecureTextFieldBorderWidth else 0.dp,
        label = "SecureTextFieldBorder",
    )
    val labelFontSize by animateFloatAsState(
        targetValue = if (floating) 10f else 17f,
        label = "SecureTextFieldLabelSize",
    )
    val labelOffset by animateDpAsState(
        targetValue = if (floating) -TextFieldDefaults.InsideMargin.height / 2 else 0.dp,
        label = "SecureTextFieldLabelOffset",
    )
    val contentOffset by animateDpAsState(
        targetValue = if (floating) TextFieldDefaults.InsideMargin.height / 2 else 0.dp,
        label = "SecureTextFieldContentOffset",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .squircleBackground(
                color = colors.backgroundColor,
                cornerRadius = TextFieldDefaults.CornerRadius,
            )
            .squircleBorder(
                width = borderWidth,
                color = colors.borderColor,
                cornerRadius = TextFieldDefaults.CornerRadius,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = TextFieldDefaults.InsideMargin.width,
                        top = TextFieldDefaults.InsideMargin.height,
                        bottom = TextFieldDefaults.InsideMargin.height,
                    ),
            ) {
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.main.copy(
                        fontSize = labelFontSize.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = labelColor,
                    modifier = Modifier
                        .offset { IntOffset(0, labelOffset.roundToPx()) }
                        .semantics { hideFromAccessibility() },
                )
                BasicSecureTextField(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, contentOffset.roundToPx()) }
                        .semantics { hintText = label },
                    enabled = enabled,
                    textStyle = MiuixTheme.textStyles.main.copy(color = contentColor),
                    keyboardOptions = keyboardOptions,
                    interactionSource = interactionSource,
                    cursorBrush = SolidColor(colors.borderColor),
                    textObfuscationMode = if (passwordVisible) {
                        TextObfuscationMode.Visible
                    } else {
                        TextObfuscationMode.Hidden
                    },
                )
            }
            IconButton(
                onClick = { passwordVisible = !passwordVisible },
                enabled = enabled,
                modifier = Modifier.padding(end = 4.dp),
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        if (passwordVisible) MiuixIcons.Symbol.Hide else MiuixIcons.Symbol.Show,
                    ),
                    contentDescription = stringResource(
                        if (passwordVisible) R.string.password_hide else R.string.password_show,
                    ),
                    tint = if (enabled) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MiuixTheme.colorScheme.disabledOnSurface
                    },
                )
            }
        }
    }
}
