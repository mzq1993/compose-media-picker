package io.github.mzq1993.mediapicker

import io.github.mzq1993.mediapicker.internal.calculateAccessState
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaAccessStateTest {
    @Test
    fun `android 14 reports partial access only when selected visual permission exists`() {
        assertEquals(
            MediaAccessState.Partial,
            calculateAccessState(
                sdkInt = 34,
                needsImages = true,
                needsVideos = true,
                imageGranted = false,
                videoGranted = false,
                selectedVisualGranted = true,
                externalStorageGranted = false,
            ),
        )
        assertEquals(
            MediaAccessState.Denied,
            calculateAccessState(
                sdkInt = 34,
                needsImages = true,
                needsVideos = true,
                imageGranted = false,
                videoGranted = false,
                selectedVisualGranted = false,
                externalStorageGranted = true,
            ),
        )
    }

    @Test
    fun `android 14 full access only requires enabled media kinds`() {
        assertEquals(
            MediaAccessState.Full,
            calculateAccessState(
                sdkInt = 34,
                needsImages = true,
                needsVideos = false,
                imageGranted = true,
                videoGranted = false,
                selectedVisualGranted = false,
                externalStorageGranted = false,
            ),
        )
    }

    @Test
    fun `android 13 ignores selected visual permission`() {
        assertEquals(
            MediaAccessState.Denied,
            calculateAccessState(
                sdkInt = 33,
                needsImages = true,
                needsVideos = true,
                imageGranted = true,
                videoGranted = false,
                selectedVisualGranted = true,
                externalStorageGranted = false,
            ),
        )
        assertEquals(
            MediaAccessState.Full,
            calculateAccessState(
                sdkInt = 33,
                needsImages = true,
                needsVideos = true,
                imageGranted = true,
                videoGranted = true,
                selectedVisualGranted = false,
                externalStorageGranted = false,
            ),
        )
    }

    @Test
    fun `legacy storage permission controls full access`() {
        assertEquals(
            MediaAccessState.Full,
            calculateAccessState(
                sdkInt = 32,
                needsImages = true,
                needsVideos = true,
                imageGranted = false,
                videoGranted = false,
                selectedVisualGranted = false,
                externalStorageGranted = true,
            ),
        )
        assertEquals(
            MediaAccessState.Denied,
            calculateAccessState(
                sdkInt = 32,
                needsImages = true,
                needsVideos = true,
                imageGranted = true,
                videoGranted = true,
                selectedVisualGranted = true,
                externalStorageGranted = false,
            ),
        )
    }

    @Test
    fun `file-only mode does not require media permission`() {
        assertEquals(
            MediaAccessState.NotRequired,
            calculateAccessState(
                sdkInt = 34,
                needsImages = false,
                needsVideos = false,
                imageGranted = false,
                videoGranted = false,
                selectedVisualGranted = false,
                externalStorageGranted = false,
            ),
        )
    }
}
