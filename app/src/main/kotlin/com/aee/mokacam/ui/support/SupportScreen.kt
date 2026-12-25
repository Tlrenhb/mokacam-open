package com.aee.mokacam.ui.support

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aee.mokacam.R
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Phone
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.aee.mokacam.ui.components.miuixPageContentPadding

private data class Faq(val question: Int, val answer: Int)

private val faqs = listOf(
    Faq(R.string.faq_q1, R.string.faq_a1),
    Faq(R.string.faq_q2, R.string.faq_a2),
    Faq(R.string.faq_q3, R.string.faq_a3),
    Faq(R.string.faq_q4, R.string.faq_a4),
    Faq(R.string.faq_q5, R.string.faq_a5),
)

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dialFailed = stringResource(R.string.support_dial_failed)
    val backLabel = stringResource(R.string.common_back)
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    fun dial(number: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        } catch (_: ActivityNotFoundException) {
            scope.launch { snackbarHostState.showSnackbar(dialFailed) }
        }
    }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.support_title),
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
            item { SmallTitle(text = stringResource(R.string.support_faq_title)) }
            items(faqs) { faq ->
                FaqCard(faq)
            }
            item { SmallTitle(text = stringResource(R.string.support_contact_title)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.support_contact_china),
                        summary = stringResource(R.string.support_phone_china),
                        startAction = { PhoneIcon() },
                        onClick = { dial("+4000538880") },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.support_contact_usa),
                        summary = stringResource(R.string.support_phone_usa),
                        startAction = { PhoneIcon() },
                        onClick = { dial("+18774147993") },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.support_contact_europe),
                        summary = stringResource(R.string.support_phone_europe),
                        startAction = { PhoneIcon() },
                        onClick = { dial("+4915161601591") },
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.support_contact_hint),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun FaqCard(faq: Faq) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .animateContentSize(),
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = { expanded = !expanded },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(faq.question),
                style = MiuixTheme.textStyles.subtitle,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(8.dp))
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(if (expanded) 90f else 0f),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = stringResource(faq.answer),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun PhoneIcon() {
    Icon(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.Phone),
        contentDescription = null,
        modifier = Modifier
            .padding(end = 16.dp)
            .size(20.dp),
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
