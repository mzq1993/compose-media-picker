package io.github.mzq1993.mediapicker

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MediaPickerUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Before
    fun grantMediaPermissions() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val permissions = when {
            Build.VERSION.SDK_INT >= 33 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissions.forEach { permission ->
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                permission,
            )
        }
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(instrumentation.targetContext, it) !=
                PackageManager.PERMISSION_GRANTED
        }
        check(missing.isEmpty()) {
            "Media permissions were not granted: ${missing.joinToString()}"
        }
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun selectedMediaCanBeRemovedReselectedAndConfirmed() {
        val first = mediaItem("content://test/first.jpg", "first.jpg", MediaKind.Image)
        val second = mediaItem("content://test/second.mp4", "second.mp4", MediaKind.Video)
        val session = createSession(
            MediaPickerConfig(
                maxSelection = 2,
                minSelection = 1,
                initialSelection = listOf(first, second),
                autoRequestMediaPermission = false,
            ),
        )
        var result: MediaPickerResult? = null
        session.onResult = { result = it }
        showPicker(session)

        val firstSelection =
            composeRule.onNodeWithTag(
                MediaPickerTestTags.mediaItemSelection(first.id),
                useUnmergedTree = true,
            )
        firstSelection.assertIsOn()
        firstSelection.performClick()
        firstSelection.assertIsOff()
        assertEquals(1, session.selected.size)
        firstSelection.performClick()
        firstSelection.assertIsOn()
        assertEquals(2, session.selected.size)

        composeRule.onNodeWithTag(MediaPickerTestTags.DoneButton)
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(2, result?.items?.size)
        assertEquals(MediaAccessState.Full, result?.accessState)
    }

    @Test
    fun selectionLimitIsEnforcedForDirectToggles() {
        val first = mediaItem("content://test/first.jpg", "first.jpg", MediaKind.Image)
        val second = mediaItem("content://test/second.jpg", "second.jpg", MediaKind.Image)
        val session = createSession(
            MediaPickerConfig(
                maxSelection = 1,
                initialSelection = listOf(first),
                autoRequestMediaPermission = false,
            ),
        )
        showPicker(session)

        session.toggle(second)

        composeRule.waitForIdle()
        assertEquals(1, session.selected.size)
        assertTrue(session.selected.single().id == first.id)
        assertFalse(session.selected.any { it.id == second.id })
    }

    @Test
    fun previewUsesEverySelectedItemInsteadOfOnlyTheCurrentTab() {
        val photo = mediaItem("content://test/photo.jpg", "photo.jpg", MediaKind.Image)
        val video = mediaItem("content://test/video.mp4", "video.mp4", MediaKind.Video)
        val session = createSession(
            MediaPickerConfig(
                maxSelection = 2,
                initialSelection = listOf(photo, video),
                autoRequestMediaPermission = false,
            ),
        )

        session.openSelectedPreview(video)

        assertEquals(listOf(photo.id, video.id), session.previewItems.map { it.id })
        assertEquals(1, session.previewIndex)

        session.showNextPreview()
        assertEquals(0, session.previewIndex)
    }

    @Test
    fun tappingThumbnailChangesSelectionWithoutOpeningPreview() {
        val first = mediaItem("content://test/first.jpg", "first.jpg", MediaKind.Image)
        val second = mediaItem("content://test/second.jpg", "second.jpg", MediaKind.Image)
        val session = createSession(
            MediaPickerConfig(
                maxSelection = 2,
                initialSelection = listOf(first, second),
                autoRequestMediaPermission = false,
            ),
        )
        showPicker(session)
        check(session.accessState == MediaAccessState.Full) {
            "Expected full access before tapping a grid item, got ${session.accessState}"
        }
        check(session.mediaItems.any { it.id == first.id }) {
            "Expected the selected item in the grid, got ${session.mediaItems.map { it.id }}"
        }
        composeRule.onNodeWithTag(
            MediaPickerTestTags.mediaItem(first.id),
            useUnmergedTree = true,
        ).performClick()
        composeRule.waitForIdle()

        assertEquals(1, session.selected.size)
        assertEquals(second.id, session.selected.single().id)
        assertEquals(null, session.previewIndex)
        composeRule.onNodeWithTag(MediaPickerTestTags.PreviewDialog).assertDoesNotExist()

        composeRule.onNodeWithTag(
            MediaPickerTestTags.mediaItem(first.id),
            useUnmergedTree = true,
        ).performClick()
        assertEquals(2, session.selected.size)

        composeRule.onNodeWithTag(MediaPickerTestTags.PreviewSelectedButton).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(MediaPickerTestTags.PreviewDialog).assertExists()
        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPageCount)
            .assertTextEquals("1 / 2")
    }

    @Test
    fun previewOverlaySwipeUsesEverySelectedItem() {
        val firstPhoto = mediaItem("content://test/first.jpg", "first.jpg", MediaKind.Image)
        val secondPhoto = mediaItem("content://test/second.jpg", "second.jpg", MediaKind.Image)
        val video = mediaItem("content://test/third.mp4", "third.mp4", MediaKind.Video)
        val session = createSession(
            MediaPickerConfig(
                maxSelection = 3,
                initialSelection = listOf(firstPhoto, secondPhoto, video),
                autoRequestMediaPermission = false,
            ),
        )
        showPicker(session)
        session.openSelectedPreview(firstPhoto)
        composeRule.waitForIdle()

        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPageCount)
            .assertTextEquals("1 / 3")

        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPager)
            .performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            session.previewIndex == 1
        }
        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPageCount)
            .assertTextEquals("2 / 3")

        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPager)
            .performTouchInput { swipeLeft() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            session.previewIndex == 2
        }
        composeRule
            .onNodeWithTag(MediaPickerTestTags.PreviewPageCount)
            .assertTextEquals("3 / 3")
    }

    private fun showPicker(session: MediaPickerSession) {
        session.open()
        composeRule.setContent {
            MediaPickerTheme {
                MediaPickerDialogContent(session)
            }
        }
        composeRule.waitForIdle()
    }

    private fun createSession(config: MediaPickerConfig): MediaPickerSession {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return MediaPickerSession(config, context, scope).apply {
            actions = MediaPickerActions(
                requestPermissions = {},
                pickImages = {},
                pickVideos = {},
                pickVisualMedia = {},
                openSettings = {},
                launchCapture = { _, _ -> },
            )
        }
    }

    private fun mediaItem(uri: String, name: String, kind: MediaKind): MediaPickerItem {
        return MediaPickerItem(
            id = uri,
            uri = Uri.parse(uri),
            kind = kind,
            displayName = name,
            mimeType = if (kind == MediaKind.Image) "image/jpeg" else "video/mp4",
            sizeBytes = 42L,
            dateAddedMillis = Long.MAX_VALUE,
        )
    }
}
