package com.aee.mokacam.ui.components

import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.aee.mokacam.data.media.LocalMediaItem
import com.aee.mokacam.data.media.LocalMediaRepository
import kotlinx.coroutines.launch

/**
 * Deletes local media through the system confirmation on Android 11+ and directly on Android 10.
 */
@Composable
fun rememberLocalMediaDeleter(
    localMedia: LocalMediaRepository,
    onFinished: (items: List<LocalMediaItem>, success: Boolean) -> Unit,
): (List<LocalMediaItem>) -> Unit {
    val scope = rememberCoroutineScope()
    val pendingItems = remember { mutableStateOf<List<LocalMediaItem>>(emptyList()) }
    val latestOnFinished by rememberUpdatedState(onFinished)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val items = pendingItems.value
        pendingItems.value = emptyList()
        latestOnFinished(items, result.resultCode == Activity.RESULT_OK)
    }
    return remember(localMedia, scope) {
        { items ->
            if (items.isNotEmpty()) {
                val uris = items.map { it.uri }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pendingItems.value = items
                    val request = localMedia.createDeleteRequest(uris)
                    if (request != null) {
                        launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                    } else {
                        pendingItems.value = emptyList()
                        latestOnFinished(items, false)
                    }
                } else {
                    scope.launch {
                        val deleted = localMedia.delete(uris)
                        latestOnFinished(items, deleted > 0)
                    }
                }
            }
        }
    }
}
