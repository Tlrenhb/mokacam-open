package com.aee.mokacam.ui.live

import com.aee.mokacam.data.camera.PhotoModeKind
import com.aee.mokacam.data.camera.PhotoModeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveFormattersTest {
    @Test
    fun formatsCommonVideoResolutions() {
        assertEquals("4K/30", formatVideoResolution("3840x2160 30P"))
        assertEquals("1080P/30", formatVideoResolution("1920x1080 30P"))
        assertEquals("720P/25", formatVideoResolution("1280x720  25P SuperView"))
        assertEquals("720P/30", formatVideoResolution("1280x720  30P SuperView"))
        assertEquals("raw value", formatVideoResolution("raw value"))
        assertNull(formatVideoResolution(null))
        assertNull(formatVideoResolution(" "))
    }

    @Test
    fun formatsPhotoSizeAndElapsedTime() {
        assertEquals("16.0M", formatPhotoSize("16.0M(4608×3456)"))
        assertEquals("raw", formatPhotoSize("raw"))
        assertNull(formatPhotoSize(null))
        assertEquals("00:00:00", formatElapsed(0))
        assertEquals("00:01:05", formatElapsed(65))
        assertEquals("01:01:01", formatElapsed(3661))
        assertEquals("00:00:00", formatElapsed(-5))
    }

    @Test
    fun computesPhotoModeWait() {
        assertEquals(2800L, photoWaitMs(PhotoModeState(PhotoModeKind.Single)))
        assertEquals(7000L, photoWaitMs(PhotoModeState(PhotoModeKind.Burst, burstRate = "3p")))
        assertEquals(
            5000L,
            photoWaitMs(PhotoModeState(PhotoModeKind.SelfTimer, selfTimer = "5s")),
        )
    }
}
