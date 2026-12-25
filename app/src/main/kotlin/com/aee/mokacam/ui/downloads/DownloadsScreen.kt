package com.aee.mokacam.ui.downloads

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aee.mokacam.R
import com.aee.mokacam.data.download.DownloadStatus
import com.aee.mokacam.data.download.DownloadTask
import com.aee.mokacam.data.media.LocalMediaItem
import com.aee.mokacam.data.media.ViewerItem
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.components.AdaptiveTopAppBar
import com.aee.mokacam.ui.components.StateMessage
import com.aee.mokacam.ui.components.glassContentBackdrop
import com.aee.mokacam.ui.components.miuixPageScroll
import com.aee.mokacam.ui.components.rememberGlassBackdrop
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aee.mokacam.ui.components.miuixPageContentPadding

@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onOpenViewer: (Int) -> Unit,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val tasks by container.downloads.tasks.collectAsStateWithLifecycle()
    val backLabel = stringResource(R.string.common_back)
    val scrollBehavior = MiuixScrollBehavior()
    val pageBackdrop = rememberGlassBackdrop()

    fun openInViewer(task: DownloadTask) {
        val completed = tasks.filter { it.status == DownloadStatus.Completed && it.localUri != null }
        val index = completed.indexOfFirst { it.id == task.id }
        if (index < 0) return
        val items = completed.map { entry ->
            ViewerItem.Local(
                LocalMediaItem(
                    id = 0L,
                    uri = entry.localUri!!,
                    displayName = entry.file.name,
                    mimeType = entry.file.mimeType,
                    sizeBytes = entry.totalBytes ?: entry.bytesDownloaded,
                    dateTakenMs = 0L,
                    isVideo = entry.file.isVideo,
                ),
            )
        }
        container.viewerQueue.set(items, index)
        onOpenViewer(index)
    }

    Scaffold(
        topBar = {
            AdaptiveTopAppBar(
                title = stringResource(R.string.downloads_title),
                backdrop = pageBackdrop,
                onBack = onBack,
                backContentDescription = backLabel,
                scrollBehavior = scrollBehavior,
                actions = {
                    if (tasks.any { !it.isActive }) {
                        TextButton(
                            text = stringResource(R.string.downloads_clear_finished),
                            onClick = { container.downloads.clearInactive() },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassContentBackdrop(pageBackdrop),
        ) {
            if (tasks.isEmpty()) {
                StateMessage(
                    title = stringResource(R.string.downloads_empty_title),
                    message = stringResource(R.string.downloads_empty_message),
                    symbol = MiuixIcons.Symbol.Download,
                    modifier = Modifier.padding(padding),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .miuixPageScroll(scrollBehavior),
                    overscrollEffect = null,
                    contentPadding = miuixPageContentPadding(padding, topExtra = 8.dp),
                ) {
                    items(tasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            context = context,
                            onOpen = { openInViewer(task) },
                            onCancel = { container.downloads.cancel(task.id) },
                            onRetry = { container.downloads.retry(task.id) },
                            onRemove = { container.downloads.remove(task.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    context: android.content.Context,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = task.file.name,
                style = MiuixTheme.textStyles.subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(start = 8.dp))
            Text(
                text = statusLabel(task.status),
                style = MiuixTheme.textStyles.footnote1,
                color = when (task.status) {
                    DownloadStatus.Completed -> MiuixTheme.colorScheme.primary
                    DownloadStatus.Failed -> MiuixTheme.colorScheme.error
                    else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = sizeLabel(task, context),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (task.status == DownloadStatus.Running || task.status == DownloadStatus.Queued) {
            val progress = task.progress
            if (task.status == DownloadStatus.Running && progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
            } else if (task.status == DownloadStatus.Running) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
            }
        }
        if (task.status == DownloadStatus.Failed && !task.errorMessage.isNullOrBlank()) {
            Text(
                text = task.errorMessage,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (task.status) {
                DownloadStatus.Queued, DownloadStatus.Running -> {
                    TextButton(
                        text = stringResource(R.string.downloads_cancel),
                        onClick = onCancel,
                        colors = ButtonDefaults.textButtonColors(),
                    )
                }
                DownloadStatus.Failed, DownloadStatus.Cancelled -> {
                    TextButton(
                        text = stringResource(R.string.downloads_retry),
                        onClick = onRetry,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    TextButton(
                        text = stringResource(R.string.downloads_remove),
                        onClick = onRemove,
                        colors = ButtonDefaults.textButtonColors(),
                    )
                }
                DownloadStatus.Completed -> {
                    TextButton(
                        text = stringResource(R.string.downloads_open),
                        onClick = onOpen,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    TextButton(
                        text = stringResource(R.string.downloads_remove),
                        onClick = onRemove,
                        colors = ButtonDefaults.textButtonColors(),
                    )
                }
            }
        }
    }
}

@Composable
private fun statusLabel(status: DownloadStatus): String = stringResource(
    when (status) {
        DownloadStatus.Queued -> R.string.downloads_status_queued
        DownloadStatus.Running -> R.string.downloads_status_running
        DownloadStatus.Completed -> R.string.downloads_status_completed
        DownloadStatus.Failed -> R.string.downloads_status_failed
        DownloadStatus.Cancelled -> R.string.downloads_status_cancelled
    },
)

@Composable
private fun sizeLabel(task: DownloadTask, context: android.content.Context): String {
    val total = task.totalBytes
    val downloaded = task.bytesDownloaded
    return if (total != null && total > 0L) {
        stringResource(
            R.string.downloads_progress_size,
            Formatter.formatShortFileSize(context, downloaded),
            Formatter.formatShortFileSize(context, total),
        )
    } else if (downloaded > 0L) {
        Formatter.formatShortFileSize(context, downloaded)
    } else {
        stringResource(R.string.downloads_size_unknown)
    }
}
