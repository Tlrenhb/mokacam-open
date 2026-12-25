package com.aee.mokacam.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private object VideoThumbnailCache {
    private const val MAX_EDGE = 360
    private const val MAX_FRAMES = 64
    private val frames = LruCache<String, Bitmap>(MAX_FRAMES)
    private val failures = LruCache<String, Boolean>(256)
    private val gate = Semaphore(2)

    suspend fun load(context: Context, key: String, model: Any): ImageBitmap? =
        withContext(Dispatchers.IO) {
            frames[key]?.let { return@withContext it.asImageBitmap() }
            if (failures[key] != null) return@withContext null
            gate.withPermit {
                frames[key]?.let { return@withPermit it.asImageBitmap() }
                val retriever = MediaMetadataRetriever()
                val frame = try {
                    when (model) {
                        is Uri -> retriever.setDataSource(context, model)
                        is String -> retriever.setDataSource(model, emptyMap())
                    }
                    retriever.getFrameAtTime(
                        1_000_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
                if (frame == null) {
                    failures.put(key, true)
                    return@withPermit null
                }
                val scaled = scaleDown(frame)
                frames.put(key, scaled)
                scaled.asImageBitmap()
            }
        }

    private fun scaleDown(frame: Bitmap): Bitmap {
        val maxEdge = maxOf(frame.width, frame.height)
        if (maxEdge <= MAX_EDGE) return frame
        val ratio = MAX_EDGE.toFloat() / maxEdge.toFloat()
        val width = (frame.width * ratio).toInt().coerceAtLeast(1)
        val height = (frame.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(frame, width, height, true)
        if (scaled !== frame) frame.recycle()
        return scaled
    }
}

@Composable
fun rememberVideoThumbnail(model: Any?): ImageBitmap? {
    if (model == null) return null
    val context = LocalContext.current
    val key = model.toString()
    var result by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(key) {
        result = VideoThumbnailCache.load(context, key, model)
    }
    return result
}
