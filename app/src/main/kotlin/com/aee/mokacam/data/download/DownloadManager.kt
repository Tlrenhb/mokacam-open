package com.aee.mokacam.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.aee.mokacam.data.camera.CameraFile
import com.aee.mokacam.data.media.LocalMediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.net.SocketFactory
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class DownloadStatus { Queued, Running, Completed, Failed, Cancelled }

data class DownloadTask(
    val id: Long,
    val file: CameraFile,
    val status: DownloadStatus,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long? = null,
    val errorMessage: String? = null,
    val localUri: Uri? = null,
) {
    val isActive: Boolean get() = status == DownloadStatus.Queued || status == DownloadStatus.Running
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { total ->
            (bytesDownloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

class DownloadManager(
    context: Context,
    private val scope: CoroutineScope,
    private val localMedia: LocalMediaRepository,
    private val socketFactoryProvider: () -> SocketFactory = { SocketFactory.getDefault() },
) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()
    val activeCount: StateFlow<Int> = _tasks
        .map { tasks -> tasks.count { it.isActive } }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    private val jobs = ConcurrentHashMap<Long, Job>()
    private val permits = Semaphore(1)
    private val nextId = AtomicLong(1L)

    fun enqueue(file: CameraFile) {
        if (_tasks.value.any { it.file == file && it.isActive }) return
        val id = nextId.getAndIncrement()
        _tasks.update { it + DownloadTask(id = id, file = file, status = DownloadStatus.Queued) }
        DownloadService.start(appContext)
        startTask(id)
    }

    fun enqueueAll(files: List<CameraFile>) {
        files.forEach(::enqueue)
    }

    fun cancel(id: Long) {
        jobs[id]?.cancel()
        updateTask(id) { task ->
            if (task.isActive) task.copy(status = DownloadStatus.Cancelled) else task
        }
    }

    fun retry(id: Long) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (task.status != DownloadStatus.Failed && task.status != DownloadStatus.Cancelled) return
        updateTask(id) {
            it.copy(
                status = DownloadStatus.Queued,
                bytesDownloaded = 0,
                errorMessage = null,
                localUri = null,
            )
        }
        DownloadService.start(appContext)
        val previous = jobs[id]
        if (previous != null && previous.isActive) {
            previous.invokeOnCompletion { startTask(id) }
        } else {
            startTask(id)
        }
    }

    fun remove(id: Long) {
        _tasks.update { tasks -> tasks.filterNot { it.id == id && !it.isActive } }
    }

    fun clearInactive() {
        _tasks.update { tasks -> tasks.filter { it.isActive } }
    }

    private fun startTask(id: Long) {
        if (jobs[id]?.isActive == true) return
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                permits.withPermit { runTask(id) }
            } finally {
                jobs.remove(id, coroutineContext[Job])
            }
        }
        jobs[id] = job
        job.start()
    }

    private suspend fun runTask(id: Long) {
        val task = _tasks.value.firstOrNull { it.id == id } ?: return
        if (task.status != DownloadStatus.Queued) return

        val existing = runCatching { localMedia.findByName(task.file.name) }.getOrNull()
        if (existing != null) {
            updateTask(id) {
                it.copy(status = DownloadStatus.Completed, localUri = existing.uri)
            }
            return
        }

        updateTask(id) {
            it.copy(status = DownloadStatus.Running, errorMessage = null, bytesDownloaded = 0)
        }
        try {
            val uri = download(task.file) { downloaded, total ->
                updateTask(id) {
                    if (it.status == DownloadStatus.Running) {
                        it.copy(bytesDownloaded = downloaded, totalBytes = total)
                    } else {
                        it
                    }
                }
            }
            updateTask(id) { it.copy(status = DownloadStatus.Completed, localUri = uri) }
        } catch (cancelled: CancellationException) {
            updateTask(id) {
                if (it.status == DownloadStatus.Cancelled || it.status == DownloadStatus.Queued) {
                    it
                } else {
                    it.copy(status = DownloadStatus.Cancelled)
                }
            }
            throw cancelled
        } catch (error: Exception) {
            updateTask(id) {
                it.copy(
                    status = DownloadStatus.Failed,
                    errorMessage = error.message ?: "download failed",
                )
            }
        }
    }

    private suspend fun download(
        file: CameraFile,
        onProgress: (downloaded: Long, total: Long?) -> Unit,
    ): Uri = suspendCancellableCoroutine { continuation ->
        val client = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .socketFactory(socketFactoryProvider())
            .build()
        val call = client.newCall(Request.Builder().url(file.url).build())
        continuation.invokeOnCancellation { call.cancel() }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!response.isSuccessful) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IOException("HTTP ${response.code}"))
                        }
                        return
                    }
                    val body = response.body
                    if (body == null) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IOException("empty response"))
                        }
                        return
                    }
                    val total = body.contentLength().takeIf { it > 0L }
                    val collection = if (file.isVideo) {
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                        put(MediaStore.MediaColumns.MIME_TYPE, file.mimeType)
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            "${Environment.DIRECTORY_DCIM}/Mokacam",
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = runCatching { resolver.insert(collection, values) }.getOrNull()
                    if (uri == null) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IOException("cannot create media file"))
                        }
                        return
                    }

                    try {
                        var downloaded = 0L
                        var lastReported = 0L
                        val output = resolver.openOutputStream(uri)
                            ?: throw IOException("cannot open media output")
                        output.use { out ->
                            body.byteStream().use { input ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    if (!continuation.isActive) throw IOException("cancelled")
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    out.write(buffer, 0, read)
                                    downloaded += read
                                    if (downloaded - lastReported >= 128 * 1024) {
                                        lastReported = downloaded
                                        onProgress(downloaded, total)
                                    }
                                }
                            }
                        }
                        resolver.update(
                            uri,
                            ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                            null,
                            null,
                        )
                        onProgress(downloaded, total)
                        if (continuation.isActive) {
                            continuation.resume(uri)
                        } else {
                            runCatching { resolver.delete(uri, null, null) }
                        }
                    } catch (error: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        if (continuation.isActive) {
                            continuation.resumeWithException(error)
                        }
                    }
                }
            }
        })
    }

    private fun updateTask(id: Long, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { tasks ->
            tasks.map { task -> if (task.id == id) transform(task) else task }
        }
    }
}
