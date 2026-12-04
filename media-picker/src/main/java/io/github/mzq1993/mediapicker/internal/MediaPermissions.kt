package io.github.mzq1993.mediapicker.internal

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.github.mzq1993.mediapicker.MediaAccessState
import io.github.mzq1993.mediapicker.MediaKind

internal object MediaPermissions {
    fun requiredPermissions(allowedKinds: Set<MediaKind>): Array<String> {
        val needsImages = MediaKind.Image in allowedKinds
        val needsVideos = MediaKind.Video in allowedKinds
        if (!needsImages && !needsVideos) return emptyArray()

        return when {
            Build.VERSION.SDK_INT >= 34 -> buildList {
                if (needsImages) add(Manifest.permission.READ_MEDIA_IMAGES)
                if (needsVideos) add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            }.toTypedArray()

            Build.VERSION.SDK_INT >= 33 -> buildList {
                if (needsImages) add(Manifest.permission.READ_MEDIA_IMAGES)
                if (needsVideos) add(Manifest.permission.READ_MEDIA_VIDEO)
            }.toTypedArray()

            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun resolveAccessState(
        context: Context,
        allowedKinds: Set<MediaKind>,
    ): MediaAccessState {
        val permissions = requiredPermissions(allowedKinds)
        if (permissions.isEmpty()) return MediaAccessState.NotRequired

        return calculateAccessState(
            sdkInt = Build.VERSION.SDK_INT,
            needsImages = MediaKind.Image in allowedKinds,
            needsVideos = MediaKind.Video in allowedKinds,
            imageGranted = isGranted(context, Manifest.permission.READ_MEDIA_IMAGES),
            videoGranted = isGranted(context, Manifest.permission.READ_MEDIA_VIDEO),
            selectedVisualGranted = isGranted(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            ),
            externalStorageGranted = isGranted(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ),
        )
    }

    fun shouldShowRationale(
        activity: Activity?,
        permissions: Array<String>,
    ): Boolean {
        if (activity == null) return false
        return permissions.any {
            ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
        }
    }

    fun canRequestAgain(session: PickerPermissionSession): Boolean {
        return when {
            session.accessState != MediaAccessState.Denied -> false
            session.hasRequestedOnce && session.shouldShowRationale -> true
            !session.hasRequestedOnce -> true
            else -> false
        }
    }

    fun openAppSettings(context: Context) {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null),
        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}

internal fun calculateAccessState(
    sdkInt: Int,
    needsImages: Boolean,
    needsVideos: Boolean,
    imageGranted: Boolean,
    videoGranted: Boolean,
    selectedVisualGranted: Boolean,
    externalStorageGranted: Boolean,
): MediaAccessState {
    if (!needsImages && !needsVideos) return MediaAccessState.NotRequired
    return when {
        sdkInt >= 34 -> {
            val full = (!needsImages || imageGranted) && (!needsVideos || videoGranted)
            when {
                full -> MediaAccessState.Full
                selectedVisualGranted -> MediaAccessState.Partial
                else -> MediaAccessState.Denied
            }
        }
        sdkInt >= 33 -> {
            val full = (!needsImages || imageGranted) && (!needsVideos || videoGranted)
            if (full) MediaAccessState.Full else MediaAccessState.Denied
        }
        else -> {
            if (externalStorageGranted) MediaAccessState.Full else MediaAccessState.Denied
        }
    }
}

internal data class PickerPermissionSession(
    val accessState: MediaAccessState,
    val hasRequestedOnce: Boolean = false,
    val shouldShowRationale: Boolean = false,
)

internal fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

internal fun Activity?.isComponentActivity(): ComponentActivity? = this as? ComponentActivity
