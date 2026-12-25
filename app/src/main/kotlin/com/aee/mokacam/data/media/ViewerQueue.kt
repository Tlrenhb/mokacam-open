package com.aee.mokacam.data.media

import com.aee.mokacam.data.camera.CameraFile

sealed interface ViewerItem {
    data class Local(val media: LocalMediaItem) : ViewerItem
    data class Remote(val file: CameraFile) : ViewerItem
}

/**
 * In-memory media queue for the viewer. The navigation route only carries the start index.
 */
class ViewerQueue {
    var items: List<ViewerItem> = emptyList()
        private set
    var startIndex: Int = 0
        private set

    fun set(items: List<ViewerItem>, startIndex: Int) {
        this.items = items
        this.startIndex = if (items.isEmpty()) 0 else startIndex.coerceIn(0, items.lastIndex)
    }

    fun replace(items: List<ViewerItem>) {
        this.items = items
        startIndex = if (items.isEmpty()) 0 else startIndex.coerceIn(0, items.lastIndex)
    }
}
