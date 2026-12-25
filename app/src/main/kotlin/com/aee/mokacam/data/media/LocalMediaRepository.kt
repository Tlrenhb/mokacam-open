package com.aee.mokacam.data.media

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalMediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateTakenMs: Long,
    val isVideo: Boolean,
)

class LocalMediaRepository(private val context: Context) {
    private val resolver = context.contentResolver

    suspend fun queryAll(): List<LocalMediaItem> = withContext(Dispatchers.IO) {
        val images = queryCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, isVideo = false)
        val videos = queryCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, isVideo = true)
        (images + videos).sortedByDescending { it.dateTakenMs }
    }

    suspend fun findByName(displayName: String): LocalMediaItem? = withContext(Dispatchers.IO) {
        queryByName(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            displayName = displayName,
        ).firstOrNull() ?: queryByName(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            displayName = displayName,
        ).firstOrNull()
    }

    suspend fun delete(uris: Collection<Uri>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        uris.forEach { uri ->
            deleted += resolver.delete(uri, null, null)
        }
        deleted
    }

    /**
     * On Android 11+ deleting media created by another installation requires system confirmation.
     */
    fun createDeleteRequest(uris: Collection<Uri>): PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || uris.isEmpty()) return null
        return MediaStore.createDeleteRequest(resolver, uris)
    }

    private fun queryCollection(collection: Uri, isVideo: Boolean): List<LocalMediaItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("${Environment.DIRECTORY_DCIM}/Mokacam%")
        return resolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor -> readItems(cursor, collection, isVideo) } ?: emptyList()
    }

    private fun queryByName(
        collection: Uri,
        isVideo: Boolean,
        displayName: String,
    ): List<LocalMediaItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        val selectionArgs = arrayOf("${Environment.DIRECTORY_DCIM}/Mokacam%", displayName)
        return resolver.query(collection, projection, selection, selectionArgs, null)
            ?.use { cursor -> readItems(cursor, collection, isVideo) } ?: emptyList()
    }

    private fun readItems(
        cursor: android.database.Cursor,
        collection: Uri,
        isVideo: Boolean,
    ): List<LocalMediaItem> {
        val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val takenIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
        val addedIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        return buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val taken = cursor.getLong(takenIndex)
                val added = cursor.getLong(addedIndex)
                add(
                    LocalMediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        displayName = cursor.getString(nameIndex).orEmpty(),
                        mimeType = cursor.getString(mimeIndex).orEmpty(),
                        sizeBytes = cursor.getLong(sizeIndex),
                        dateTakenMs = if (taken > 0) taken else added * 1000,
                        isVideo = isVideo,
                    ),
                )
            }
        }
    }
}
