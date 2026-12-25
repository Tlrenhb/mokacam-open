package com.aee.mokacam.ui.window

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSizeTest {
    @Test
    fun compactPhonesStayCompact() {
        assertFalse(isWideWindow(width = 360.dp, height = 800.dp))
        assertFalse(isWideWindow(width = 600.dp, height = 800.dp))
    }

    @Test
    fun wideWindowsUseSharedThresholds() {
        assertTrue(isWideWindow(width = 840.dp, height = 1000.dp))
        assertTrue(isWideWindow(width = 600.dp, height = 700.dp))
    }

    @Test
    fun invalidBoundsAreNotWide() {
        assertFalse(isWideWindow(width = 0.dp, height = 0.dp))
        assertFalse(isWideWindow(width = -1.dp, height = 800.dp))
    }
}
