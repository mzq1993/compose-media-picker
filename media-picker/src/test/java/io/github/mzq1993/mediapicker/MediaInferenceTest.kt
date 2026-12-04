package io.github.mzq1993.mediapicker

import io.github.mzq1993.mediapicker.internal.inferKind
import io.github.mzq1993.mediapicker.internal.inferMimeType
import io.github.mzq1993.mediapicker.internal.matchesTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaInferenceTest {
    @Test
    fun `mime type is used before file extension`() {
        assertEquals(MediaKind.Image, inferKind("image/heic", "scan.bin"))
        assertEquals(MediaKind.Video, inferKind("video/mp4", "clip.bin"))
        assertNull(inferKind("application/pdf", "report"))
    }

    @Test
    fun `file extension is used when mime type is generic`() {
        assertEquals(
            MediaKind.Image,
            inferKind("application/octet-stream", "IMG_0001.HEIC"),
        )
        assertEquals(
            MediaKind.Video,
            inferKind("application/octet-stream", "clip.MOV"),
        )
    }

    @Test
    fun `mime type inference covers images and videos`() {
        assertEquals("image/jpeg", inferMimeType("photo.JPG"))
        assertEquals("video/quicktime", inferMimeType("clip.MOV"))
    }

    @Test
    fun `tab filtering excludes incompatible kinds`() {
        assertTrue(MediaKind.Image.matchesTab(MediaPickerTab.All))
        assertTrue(MediaKind.Image.matchesTab(MediaPickerTab.Photos))
        assertFalse(MediaKind.Image.matchesTab(MediaPickerTab.Videos))
        assertTrue(MediaKind.Video.matchesTab(MediaPickerTab.Videos))
        assertFalse(MediaKind.Video.matchesTab(MediaPickerTab.Photos))
    }
}
