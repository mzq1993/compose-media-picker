package io.github.mzq1993.mediapicker.internal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.annotation.WorkerThread
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.Dimension
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Video thumbnails are fetched through MediaStore on Android 10+ instead of opening the original
 * video for every grid item. The system thumbnail service is both faster and usually already
 * warm. [MediaMetadataRetriever] remains as an OEM-safe fallback for older devices and for
 * content providers that do not implement `loadThumbnail`.
 */
internal object VideoThumbnailFetcherFactory : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
        if (data.scheme != "content") return null
        return VideoThumbnailFetcher(data = data, options = options)
    }
}

private class VideoThumbnailFetcher(
    private val data: Uri,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val targetSize = options.targetSizePx
        val cacheFile = VideoThumbnailDiskCache.fileFor(
            context = options.context,
            key = options.diskCacheKey ?: data.toString(),
        )

        if (cacheFile != null && cacheFile.isFile) {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            }
            if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                withContext(Dispatchers.IO) {
                    cacheFile.setLastModified(System.currentTimeMillis())
                }
                return bitmap.asDrawableResult(options.context)
            }
            withContext(Dispatchers.IO) {
                cacheFile.delete()
            }
        }

        val bitmap = withContext(Dispatchers.IO) {
            videoThumbnailSemaphore.withPermit {
                loadVideoThumbnail(options.context, data, targetSize)
            }
        } ?: return null

        if (cacheFile != null) {
            withContext(Dispatchers.IO) {
                VideoThumbnailDiskCache.write(cacheFile = cacheFile, bitmap = bitmap)
            }
        }
        return bitmap.asDrawableResult(options.context)
    }
}

private val videoThumbnailSemaphore = Semaphore(permits = 2)

@WorkerThread
private fun loadVideoThumbnail(
    context: Context,
    uri: Uri,
    targetSize: Int,
): Bitmap? {
    if (Build.VERSION.SDK_INT >= 29) {
        runCatching {
            context.contentResolver.loadThumbnail(uri, Size(targetSize, targetSize), null)
        }.getOrNull()?.let { if (!it.isRecycled) return it }
    }
    return loadVideoFrameFallback(context, uri, targetSize)
}

@WorkerThread
private fun loadVideoFrameFallback(
    context: Context,
    uri: Uri,
    targetSize: Int,
): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: 0L
        val frameTimeUs = (durationMs * 100L).coerceAtLeast(0L)
        val frame = if (Build.VERSION.SDK_INT >= 27) {
            retriever.getScaledFrameAtTime(
                frameTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                targetSize,
                targetSize,
            )
        } else {
            retriever.getFrameAtTime(
                frameTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )?.scaleDownTo(targetSize)
        }
        frame?.takeUnless { it.isRecycled }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun Bitmap.scaleDownTo(targetSize: Int): Bitmap {
    val longestEdge = maxOf(width, height)
    if (longestEdge <= targetSize) return this
    val scale = targetSize.toFloat() / longestEdge.toFloat()
    val scaled = Bitmap.createScaledBitmap(
        this,
        (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1),
        true,
    )
    if (scaled !== this) recycle()
    return scaled
}

private fun Bitmap.asDrawableResult(context: Context): DrawableResult {
    val drawable = BitmapDrawable(context.resources, this).apply {
        setTargetDensity(context.resources.displayMetrics.densityDpi)
    }
    return DrawableResult(
        drawable = drawable,
        isSampled = true,
        dataSource = DataSource.DISK,
    )
}

private val Options.targetSizePx: Int
    get() = when (val width = size.width) {
        is Dimension.Pixels -> width.px
        else -> 384
    }.coerceIn(128, 1_024)

private object VideoThumbnailDiskCache {
    private const val MAX_CACHE_BYTES = 48L * 1024L * 1024L
    private const val TARGET_CACHE_BYTES = 42L * 1024L * 1024L
    private const val FRAME_QUALITY = 86
    private const val PRUNE_EVERY_WRITES = 64
    private var writesSincePrune = 0

    fun fileFor(context: Context, key: String?): File? {
        if (key.isNullOrBlank()) return null
        val directory = File(context.cacheDir, "media_picker_video_thumbs")
        if (!directory.exists() && !directory.mkdirs()) return null
        return File(directory, sha256(key) + ".jpg")
    }

    fun write(cacheFile: File, bitmap: Bitmap) {
        synchronized(this) {
            val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            runCatching {
                FileOutputStream(tempFile).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, FRAME_QUALITY, output)
                }
                if (tempFile.length() <= 0L) return@runCatching
                if (cacheFile.exists()) cacheFile.delete()
                if (!tempFile.renameTo(cacheFile)) {
                    tempFile.copyTo(cacheFile, overwrite = true)
                }
            }.onFailure {
                tempFile.delete()
            }

            writesSincePrune += 1
            if (writesSincePrune >= PRUNE_EVERY_WRITES) {
                writesSincePrune = 0
                prune(cacheFile.parentFile)
            }
        }
    }

    private fun prune(directory: File?) {
        val files = directory?.listFiles()?.filter { it.isFile } ?: return
        var totalBytes = files.sumOf { it.length() }
        if (totalBytes <= MAX_CACHE_BYTES) return

        files.sortedBy { it.lastModified() }.forEach { file ->
            if (totalBytes <= TARGET_CACHE_BYTES) return@forEach
            totalBytes -= file.length()
            file.delete()
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                append(((byte.toInt() ushr 4) and 0x0f).toString(16))
                append((byte.toInt() and 0x0f).toString(16))
            }
        }
    }
}
