package com.aee.mokacam.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Owns the peer-destination selection for the shell. Three destinations switch directly, while
 * user swipes keep their native pager motion. Selection state is hoisted here so the floating bar,
 * the pager, and the library's segment tabs stay in sync and survive detail-route transitions.
 */
@Stable
class ShellSelectionCoordinator(
    private val pagerState: PagerState,
    private val scope: CoroutineScope,
    private val selectedIndexState: MutableIntState,
    private val librarySegmentState: MutableIntState,
) {
    val selectedIndex: Int
        get() = selectedIndexState.intValue

    val librarySegment: Int
        get() = librarySegmentState.intValue

    var isNavigating: Boolean by mutableStateOf(false)
        private set

    private var navigationJob: Job? = null
    private var generation = 0

    fun select(index: Int) {
        if (index !in 0 until pagerState.pageCount) return
        if (index == selectedIndexState.intValue) return

        val token = ++generation
        navigationJob?.cancel()
        selectedIndexState.intValue = index
        if (pagerState.currentPage == index) {
            isNavigating = false
            navigationJob = null
            return
        }

        isNavigating = true
        navigationJob = scope.launch {
            try {
                // 3 peer destinations use the direct switch policy; swipes keep native physics.
                pagerState.scrollToPage(index)
            } finally {
                if (token == generation) {
                    isNavigating = false
                    selectedIndexState.intValue = pagerState.currentPage
                    navigationJob = null
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && pagerState.currentPage != selectedIndexState.intValue) {
            selectedIndexState.intValue = pagerState.currentPage
        }
    }

    fun selectLibrarySegment(segment: Int) {
        if (segment == 0 || segment == 1) {
            librarySegmentState.intValue = segment
        }
    }

    fun backToFirstPage() {
        select(0)
    }
}

@Composable
fun ShellSelectionBackHandler(
    selection: ShellSelectionCoordinator,
    enabled: Boolean,
) {
    BackHandler(enabled = enabled && selection.selectedIndex != 0) {
        selection.backToFirstPage()
    }
}
