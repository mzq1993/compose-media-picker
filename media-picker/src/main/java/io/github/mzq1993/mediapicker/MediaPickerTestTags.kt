package io.github.mzq1993.mediapicker

/**
 * Stable Compose test tags exposed for host-app UI tests.
 */
object MediaPickerTestTags {
    const val Root = "media_picker_root"
    const val SourceTile = "media_picker_source_tile"
    const val SourceSheet = "media_picker_source_sheet"
    const val SelectionTray = "media_picker_selection_tray"
    const val PreviewSelectedButton = "media_picker_preview_selected"
    const val DoneButton = "media_picker_done"
    const val AccessDialog = "media_picker_access_dialog"
    const val InfoDialog = "media_picker_info_dialog"
    const val EmptyAddButton = "media_picker_empty_add"
    const val SourcePhoto = "media_picker_source_photo"
    const val SourceVideo = "media_picker_source_video"
    const val SourceImages = "media_picker_source_images"
    const val SourceVideos = "media_picker_source_videos"
    const val PreviewDialog = "media_picker_preview"
    const val PreviewPager = "media_picker_preview_pager"
    const val PreviewClose = "media_picker_preview_close"
    const val PreviewPageCount = "media_picker_preview_page_count"
    const val PreviewSelect = "media_picker_preview_select"

    fun mediaItem(id: String): String = "media_picker_item_$id"
    fun mediaItemSelection(id: String): String = "media_picker_item_selection_$id"
    fun selectedItem(id: String): String = "media_picker_selected_item_$id"
}
