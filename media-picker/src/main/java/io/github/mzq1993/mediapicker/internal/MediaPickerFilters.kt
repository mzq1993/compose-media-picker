package io.github.mzq1993.mediapicker.internal

import io.github.mzq1993.mediapicker.MediaKind
import io.github.mzq1993.mediapicker.MediaPickerItem
import io.github.mzq1993.mediapicker.MediaPickerTab

internal fun MediaPickerItem.matchesTab(tab: MediaPickerTab): Boolean {
    return kind.matchesTab(tab)
}

internal fun MediaKind.matchesTab(tab: MediaPickerTab): Boolean {
    return when (tab) {
        MediaPickerTab.All -> true
        MediaPickerTab.Photos -> this == MediaKind.Image
        MediaPickerTab.Videos -> this == MediaKind.Video
    }
}

internal fun remainingSelectionSlots(selectedCount: Int, maxSelection: Int): Int {
    return (maxSelection - selectedCount).coerceAtLeast(0)
}
