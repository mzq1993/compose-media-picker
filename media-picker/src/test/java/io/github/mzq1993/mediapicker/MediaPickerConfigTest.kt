package io.github.mzq1993.mediapicker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPickerConfigTest {
    @Test
    fun `available tabs follow enabled media kinds`() {
        assertEquals(
            listOf(MediaPickerTab.All, MediaPickerTab.Photos),
            MediaPickerConfig(allowedKinds = setOf(MediaKind.Image)).availableTabs(),
        )
        assertEquals(
            listOf(MediaPickerTab.All, MediaPickerTab.Videos),
            MediaPickerConfig(allowedKinds = setOf(MediaKind.Video)).availableTabs(),
        )
        assertEquals(
            listOf(
                MediaPickerTab.All,
                MediaPickerTab.Photos,
                MediaPickerTab.Videos,
            ),
            MediaPickerConfig().availableTabs(),
        )
    }

    @Test
    fun `source flags accurately reflect capture and picker capabilities`() {
        val config = MediaPickerConfig(
            allowedKinds = setOf(MediaKind.Image),
            allowCamera = false,
        )
        assertFalse(config.canCapturePhotos)
        assertFalse(config.canCaptureVideos)
        assertTrue(config.canPickImages)
        assertFalse(config.canPickVideos)
        assertTrue(config.showsSourceTile)
    }

    @Test
    fun `selection capacity never becomes negative`() {
        assertEquals(9, io.github.mzq1993.mediapicker.internal.remainingSelectionSlots(0, 9))
        assertEquals(1, io.github.mzq1993.mediapicker.internal.remainingSelectionSlots(8, 9))
        assertEquals(0, io.github.mzq1993.mediapicker.internal.remainingSelectionSlots(9, 9))
        assertEquals(0, io.github.mzq1993.mediapicker.internal.remainingSelectionSlots(12, 9))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `initial tab must be enabled`() {
        MediaPickerConfig(
            allowedKinds = setOf(MediaKind.Image),
            initialTab = MediaPickerTab.Videos,
        )
    }

}
