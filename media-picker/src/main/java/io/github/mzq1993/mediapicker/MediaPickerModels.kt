package io.github.mzq1993.mediapicker

import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * The kind of content represented by a [MediaPickerItem].
 */
enum class MediaKind {
    Image,
    Video,
}

/**
 * The current level of access to the device photo library.
 */
enum class MediaAccessState {
    /** The app can read every requested media collection. */
    Full,

    /** Android 14+ only allows access to user-selected photos and videos. */
    Partial,

    /** Gallery access is denied. The system photo picker can still be used. */
    Denied,

    /** No gallery permission is required for the configured picker. */
    NotRequired,
}

/**
 * A pickable photo or video.
 *
 * [uri] is a content URI with temporary or persisted read access. Consumers should copy the
 * content if they need it after the picker's URI grant is no longer valid.
 */
@Immutable
data class MediaPickerItem(
    val id: String,
    val uri: Uri,
    val kind: MediaKind,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val durationMillis: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val dateAddedMillis: Long = 0L,
)

/**
 * Result emitted when the user confirms a selection.
 */
@Immutable
data class MediaPickerResult(
    val items: List<MediaPickerItem>,
    val accessState: MediaAccessState,
)

/**
 * Configuration for [MediaPickerDialog] and [rememberMediaPickerLauncher].
 */
@Immutable
data class MediaPickerConfig(
    val maxSelection: Int = 9,
    val minSelection: Int = 1,
    val initialSelection: List<MediaPickerItem> = emptyList(),
    val allowedKinds: Set<MediaKind> = setOf(
        MediaKind.Image,
        MediaKind.Video,
    ),
    val initialTab: MediaPickerTab = MediaPickerTab.All,
    val allowCamera: Boolean = true,
    val autoRequestMediaPermission: Boolean = true,
    val maxMediaItems: Int = 10_000,
    val gridColumns: Int? = null,
    val showSelectionNumbers: Boolean = true,
) {
    init {
        require(maxSelection > 0) { "maxSelection must be greater than 0" }
        require(minSelection in 0..maxSelection) {
            "minSelection must be between 0 and maxSelection"
        }
        require(maxMediaItems > 0) { "maxMediaItems must be greater than 0" }
        require(gridColumns == null || gridColumns in 1..8) {
            "gridColumns must be null or between 1 and 8"
        }
        require(initialSelection.size <= maxSelection) {
            "initialSelection cannot exceed maxSelection"
        }
        require(allowedKinds.isNotEmpty()) { "allowedKinds cannot be empty" }
        require(initialTab.isAllowed(allowedKinds)) {
            "initialTab requires its corresponding media kind to be enabled"
        }
    }

    val canBrowseGallery: Boolean
        get() = allowedKinds.contains(MediaKind.Image) || allowedKinds.contains(MediaKind.Video)

    val canCapturePhotos: Boolean
        get() = allowCamera && MediaKind.Image in allowedKinds

    val canCaptureVideos: Boolean
        get() = allowCamera && MediaKind.Video in allowedKinds

    val canPickImages: Boolean
        get() = MediaKind.Image in allowedKinds

    val canPickVideos: Boolean
        get() = MediaKind.Video in allowedKinds

    val showsSourceTile: Boolean
        get() = canCapturePhotos || canCaptureVideos || canPickImages ||
            canPickVideos
}

enum class MediaPickerTab {
    All,
    Photos,
    Videos,
}

internal fun MediaPickerTab.isAllowed(allowedKinds: Set<MediaKind>): Boolean = when (this) {
    MediaPickerTab.All -> true
    MediaPickerTab.Photos -> MediaKind.Image in allowedKinds
    MediaPickerTab.Videos -> MediaKind.Video in allowedKinds
}

internal fun MediaPickerConfig.availableTabs(): List<MediaPickerTab> {
    val tabs = buildList {
        add(MediaPickerTab.All)
        if (MediaKind.Image in allowedKinds || MediaKind.Video in allowedKinds) {
            if (MediaKind.Image in allowedKinds) add(MediaPickerTab.Photos)
            if (MediaKind.Video in allowedKinds) add(MediaPickerTab.Videos)
        }
    }
    return tabs.distinct()
}
