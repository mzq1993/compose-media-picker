package io.github.mzq1993.mediapicker.internal

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.WorkerThread
import androidx.core.content.FileProvider
import io.github.mzq1993.mediapicker.MediaKind
import io.github.mzq1993.mediapicker.MediaPickerItem
import io.github.mzq1993.mediapicker.MediaPickerTab
import java.io.File

internal class MediaStoreDataSource(
    private val context: Context,
) {
    @WorkerThread
    fun loadMedia(
        tab: MediaPickerTab,
        allowedKinds: Set<MediaKind>,
        limit: Int,
    ): List<MediaPickerItem> {
        val includeImages = MediaKind.Image in allowedKinds &&
            tab in setOf(MediaPickerTab.All, MediaPickerTab.Photos)
        val includeVideos = MediaKind.Video in allowedKinds &&
            tab in setOf(MediaPickerTab.All, MediaPickerTab.Videos)
        if (!includeImages && !includeVideos) return emptyList()

        val contentUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.WIDTH,
            MediaStore.Files.FileColumns.HEIGHT,
            MediaStore.Files.FileColumns.DURATION,
        )
        val typePredicates = buildList {
            if (includeImages) add("${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?")
            if (includeVideos) add("${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?")
        }
        val selection = typePredicates.joinToString(" OR ", prefix = "(", postfix = ")")
        val selectionArgs = buildList {
            if (includeImages) add(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
            if (includeVideos) add(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
        }.toTypedArray()
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"

        val result = ArrayList<MediaPickerItem>()
        val cursor = queryMediaStore(
            contentUri = contentUri,
            projection = projection,
            selection = selection,
            selectionArgs = selectionArgs,
            sortOrder = sortOrder,
            limit = limit,
        )

        cursor?.use { c ->
            val idColumn = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
            if (idColumn < 0) return emptyList()
            val nameColumn = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val mimeColumn = c.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
            val sizeColumn = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
            val dateColumn = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
            val typeColumn = c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
            if (typeColumn < 0) return emptyList()
            val widthColumn = c.getColumnIndex(MediaStore.Files.FileColumns.WIDTH)
            val heightColumn = c.getColumnIndex(MediaStore.Files.FileColumns.HEIGHT)
            val durationColumn = c.getColumnIndex(MediaStore.Files.FileColumns.DURATION)
            while (c.moveToNext() && result.size < limit) {
                val id = c.getLong(idColumn)
                val mediaType = c.getInt(typeColumn)
                val kind = when (mediaType) {
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaKind.Image
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaKind.Video
                    else -> continue
                }
                val uri = ContentUris.withAppendedId(contentUri, id)
                val fallbackName = if (kind == MediaKind.Image) "image_$id" else "video_$id"
                val mimeType = c.getStringOrNull(mimeColumn) ?: when (kind) {
                    MediaKind.Image -> "image/*"
                    MediaKind.Video -> "video/*"
                }
                result += MediaPickerItem(
                    id = uri.toString(),
                    uri = uri,
                    kind = kind,
                    displayName = c.getStringOrNull(nameColumn) ?: fallbackName,
                    mimeType = mimeType,
                    sizeBytes = c.getLongOrZero(sizeColumn),
                    durationMillis = c.getLongOrNull(durationColumn),
                    width = c.getIntOrNull(widthColumn),
                    height = c.getIntOrNull(heightColumn),
                    dateAddedMillis = c.getLongOrZero(dateColumn) * 1_000L,
                )
            }
        }
        return result
    }

    private fun queryMediaStore(
        contentUri: Uri,
        projection: Array<String>,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String,
        limit: Int,
    ): android.database.Cursor? {
        if (Build.VERSION.SDK_INT >= 26) {
            val args = android.os.Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sortOrder)
                putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit)
            }
            runCatching {
                context.contentResolver.query(contentUri, projection, args, null)
            }.getOrNull()?.let { return it }
        }
        @Suppress("DEPRECATION")
        return context.contentResolver.query(
            contentUri,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )
    }

    @WorkerThread
    fun resolvePickedUri(uri: Uri, kindHint: MediaKind? = null): MediaPickerItem? {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected_media"
        var size = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (c.moveToFirst()) {
                    val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) displayName = c.getStringOrNull(nameIndex) ?: displayName
                    if (sizeIndex >= 0) size = c.getLongOrZero(sizeIndex)
                }
            }

        val mimeType = resolver.getType(uri) ?: inferMimeType(displayName)
        val kind = kindHint ?: inferKind(mimeType, displayName) ?: return null
        val metadata = if (kind == MediaKind.Video) {
            readVideoMetadata(uri)
        } else {
            null
        }
        return MediaPickerItem(
            id = uri.toString(),
            uri = uri,
            kind = kind,
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = size,
            durationMillis = metadata?.duration,
            width = metadata?.width,
            height = metadata?.height,
            dateAddedMillis = System.currentTimeMillis(),
        )
    }

    @WorkerThread
    fun resolveCapturedFile(
        file: File,
        kind: MediaKind,
    ): MediaPickerItem? {
        if (!file.exists() || file.length() == 0L) return null
        val providerUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.mediapicker.fileprovider",
            file,
        )
        val mimeType = when (kind) {
            MediaKind.Image -> "image/jpeg"
            MediaKind.Video -> "video/mp4"
        }
        val metadata = if (kind == MediaKind.Video) readVideoMetadata(providerUri) else null
        return MediaPickerItem(
            id = providerUri.toString(),
            uri = providerUri,
            kind = kind,
            displayName = file.name,
            mimeType = mimeType,
            sizeBytes = file.length(),
            durationMillis = metadata?.duration,
            width = metadata?.width,
            height = metadata?.height,
            dateAddedMillis = System.currentTimeMillis(),
        )
    }

    private fun readVideoMetadata(uri: Uri): VideoMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            VideoMetadata(
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull(),
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull(),
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull(),
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class VideoMetadata(
        val duration: Long?,
        val width: Int?,
        val height: Int?,
    )
}

internal fun inferKind(mimeType: String, displayName: String): MediaKind? {
    return when {
        mimeType.startsWith("image/") -> MediaKind.Image
        mimeType.startsWith("video/") -> MediaKind.Video
        displayName.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS -> MediaKind.Image
        displayName.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS -> MediaKind.Video
        else -> null
    }
}

internal fun inferMimeType(displayName: String): String {
    return when (displayName.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic", "heif" -> "image/heic"
        "mp4" -> "video/mp4"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        else -> "application/octet-stream"
    }
}

private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif",
)
private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "3gp", "mkv", "webm", "m4v")
private fun android.database.Cursor.getStringOrNull(index: Int): String? =
    if (index < 0 || isNull(index)) null else getString(index)

private fun android.database.Cursor.getLongOrNull(index: Int): Long? =
    if (index < 0 || isNull(index)) null else getLong(index)

private fun android.database.Cursor.getLongOrZero(index: Int): Long =
    if (index < 0 || isNull(index)) 0L else getLong(index)

private fun android.database.Cursor.getIntOrNull(index: Int): Int? =
    if (index < 0 || isNull(index)) null else getInt(index)
