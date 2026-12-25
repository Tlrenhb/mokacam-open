package com.aee.mokacam.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.aee.mokacam.data.media.LocalMediaItem

fun shareLocalMedia(context: Context, items: List<LocalMediaItem>): Boolean {
    if (items.isEmpty()) return false
    val intent = if (items.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items[0].mimeType.ifEmpty { "*/*" }
            putExtra(Intent.EXTRA_STREAM, items[0].uri)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            val types = items.map { it.mimeType.ifEmpty { "*/*" } }.distinct()
            type = if (types.size == 1) types[0] else "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        context.startActivity(Intent.createChooser(intent, null))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
