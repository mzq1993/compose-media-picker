package io.github.mzq1993.mediapicker.internal

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.mzq1993.mediapicker.MediaKind
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class MediaPickerFileProvider : FileProvider()

internal object MediaCapture {
    fun createCaptureFile(context: Context, kind: MediaKind): File {
        val directory = File(context.filesDir, "media_picker/captures").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val extension = if (kind == MediaKind.Video) "mp4" else "jpg"
        return File(directory, "${kind.name.lowercase()}_$stamp.$extension").apply {
            createNewFile()
        }
    }

    fun createCaptureUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.mediapicker.fileprovider",
            file,
        )
    }

    fun imageCaptureIntent(uri: Uri): Intent {
        return Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = android.content.ClipData.newRawUri("capture", uri)
        }
    }

    fun videoCaptureIntent(uri: Uri): Intent {
        return Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            clipData = android.content.ClipData.newRawUri("capture", uri)
        }
    }
}
