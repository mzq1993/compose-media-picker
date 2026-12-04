package io.github.mzq1993.mediapicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/**
 * A small, activity-result-aware launcher for the Compose media picker.
 *
 * The launcher owns all permission, camera, photo-picker and document-picker activity result
 * registrations. Call [launch] from a `clickable` or `onClick` callback.
 */
@Stable
class MediaPickerLauncher internal constructor(
    private val launchAction: () -> Unit,
) {
    fun launch() = launchAction()
}

/**
 * Creates a [MediaPickerLauncher] and hosts the picker UI while it is open.
 *
 * [onResult] is delivered on the main thread. [onDismiss] is called when the user leaves without
 * confirming.
 */
@Composable
fun rememberMediaPickerLauncher(
    config: MediaPickerConfig = MediaPickerConfig(),
    onResult: (MediaPickerResult) -> Unit,
    onDismiss: () -> Unit = {},
): MediaPickerLauncher {
    val host = rememberMediaPickerHost(
        config = config,
        onResult = onResult,
        onDismiss = onDismiss,
    )
    return host.launcher
}
