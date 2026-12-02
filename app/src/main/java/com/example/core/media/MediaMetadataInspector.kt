package com.example.core.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.MediaAssetType
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaMetadataInspector(private val context: Context) {

    private val thumbnailDir: File
        get() = File(context.cacheDir, "thumbnails").apply {
            if (!exists()) mkdirs()
        }

    suspend fun inspectAndCacheAsset(
        projectId: String,
        uri: Uri,
        expectedType: MediaAssetType,
        lowMemoryMode: Boolean
    ): ImportedMediaAsset = withContext(Dispatchers.IO) {
        tryTakePersistablePermission(uri)

        val (displayName, sizeBytes) = queryOpenableMetadata(uri)
        val mimeType = context.contentResolver.getType(uri)
            ?: when (expectedType) {
                MediaAssetType.VIDEO -> "video/mp4"
                MediaAssetType.AUDIO -> "audio/mpeg"
                MediaAssetType.IMAGE -> "image/*"
            }

        val assetId = UUID.randomUUID().toString()
        var durationMs = 0L
        var width = 0
        var height = 0
        var frameRate: Float? = null
        var thumbPath: String? = null
        var peaks: List<Float> = emptyList()

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            if (expectedType == MediaAssetType.VIDEO) {
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                if (rotation == 90 || rotation == 270) {
                    width = rawHeight
                    height = rawWidth
                } else {
                    width = rawWidth
                    height = rawHeight
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                        ?.toFloatOrNull()
                }
                val targetWidth = if (lowMemoryMode) 240 else 420
                val targetHeight = if (width > 0 && height > 0) {
                    max(135, (targetWidth.toFloat() / width * height).toInt())
                } else {
                    240
                }
                val frameTimeUs = min(durationMs * 1000L / 4L, 1_500_000L).coerceAtLeast(0L)
                val bitmap = extractScaledBitmap(retriever, frameTimeUs, targetWidth, targetHeight)
                if (bitmap != null) {
                    thumbPath = saveThumbnailBitmap(bitmap, "cover_${assetId}.jpg")
                    bitmap.recycle()
                }
            }
        } catch (_: Exception) {
            // Keep safe defaults if metadata retriever cannot inspect an exotic container
        } finally {
            runCatching { retriever.release() }
        }

        if (expectedType == MediaAssetType.AUDIO) {
            peaks = extractLightweightAudioPeaks(uri, bucketCount = if (lowMemoryMode) 32 else 56)
            if (durationMs <= 0L) {
                durationMs = readAudioDurationWithExtractor(uri)
            }
        }

        ImportedMediaAsset(
            id = assetId,
            projectId = projectId,
            mediaType = expectedType,
            uri = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            durationMs = durationMs.coerceAtLeast(1000L),
            width = width,
            height = height,
            frameRate = frameRate,
            fileSizeBytes = sizeBytes,
            thumbnailPath = thumbPath,
            waveformPeaks = peaks,
            importedAtEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun extractFilmstripForClip(
        mediaId: String,
        sourceUri: String,
        trimStartMs: Long,
        trimEndMs: Long,
        frameCount: Int,
        lowMemoryMode: Boolean
    ): List<String> = withContext(Dispatchers.IO) {
        val count = frameCount.coerceIn(2, if (lowMemoryMode) 4 else 8)
        val uri = Uri.parse(sourceUri)
        val resultPaths = mutableListOf<String>()
        val spanMs = (trimEndMs - trimStartMs).coerceAtLeast(500L)
        val width = if (lowMemoryMode) 128 else 180
        val height = if (lowMemoryMode) 72 else 102

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            for (index in 0 until count) {
                val ratio = index.toFloat() / count.toFloat()
                val timeUs = (trimStartMs + (spanMs * ratio).toLong()) * 1000L
                val fileName = "strip_${mediaId}_${trimStartMs}_${trimEndMs}_$index.jpg"
                val existing = File(thumbnailDir, fileName)
                if (existing.exists()) {
                    resultPaths.add(existing.absolutePath)
                } else {
                    val bmp = extractScaledBitmap(retriever, timeUs, width, height)
                    if (bmp != null) {
                        saveThumbnailBitmap(bmp, fileName)?.let { resultPaths.add(it) }
                        bmp.recycle()
                    }
                }
            }
        } catch (_: Exception) {
            // Return whatever frames were extracted
        } finally {
            runCatching { retriever.release() }
        }
        resultPaths
    }

    suspend fun extractFreezeFrameToFile(
        sourceUri: String,
        sourceTimeMs: Long
    ): String? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(sourceUri))
            val bmp = extractScaledBitmap(retriever, sourceTimeMs * 1000L, 1280, 720)
                ?: return@withContext null
            val path = saveThumbnailBitmap(bmp, "freeze_${UUID.randomUUID()}.jpg")
            bmp.recycle()
            path
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun getThumbnailCacheSizeBytes(): Long {
        return thumbnailDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun clearThumbnailCache(): Long {
        val freed = getThumbnailCacheSizeBytes()
        thumbnailDir.listFiles()?.forEach { it.delete() }
        return freed
    }

    private fun tryTakePersistablePermission(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Photo Picker URIs may grant temporary read access without persistable flags
        } catch (_: IllegalArgumentException) {
            // Ignore non-document URIs
        }
    }

    private fun queryOpenableMetadata(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Media"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    private fun extractScaledBitmap(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                targetW,
                targetH
            )
        } else {
            val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }

    private fun saveThumbnailBitmap(bitmap: Bitmap, fileName: String): String? {
        return try {
            val file = File(thumbnailDir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun readAudioDurationWithExtractor(uri: Uri): Long {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/") && format.containsKey(MediaFormat.KEY_DURATION)) {
                    return format.getLong(MediaFormat.KEY_DURATION) / 1000L
                }
            }
            0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun extractLightweightAudioPeaks(uri: Uri, bucketCount: Int): List<Float> {
        val extractor = MediaExtractor()
        val peaks = FloatArray(bucketCount)
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var durationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        format.getLong(MediaFormat.KEY_DURATION)
                    } else 0L
                    break
                }
            }
            if (audioTrackIndex < 0) return emptyList()
            extractor.selectTrack(audioTrackIndex)

            val buffer = ByteBuffer.allocate(16 * 1024)
            if (durationUs > 0L) {
                val stepUs = (durationUs / bucketCount).coerceAtLeast(10_000L)
                for (bucket in 0 until bucketCount) {
                    extractor.seekTo(bucket * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize > 0) {
                        var sum = 0L
                        val limit = min(sampleSize, 256)
                        for (b in 0 until limit) {
                            sum += abs(buffer.get(b).toInt())
                        }
                        val normalized = (sum.toFloat() / (limit * 128f)).coerceIn(0.12f, 1f)
                        peaks[bucket] = normalized
                    } else {
                        peaks[bucket] = 0.15f
                    }
                    buffer.clear()
                }
            } else {
                var idx = 0
                while (idx < bucketCount) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize <= 0) break
                    peaks[idx] = (sampleSize / 4096f).coerceIn(0.15f, 1f)
                    buffer.clear()
                    extractor.advance()
                    idx++
                }
            }
            return peaks.toList()
        } catch (_: Exception) {
            return List(bucketCount) { 0.25f }
        } finally {
            runCatching { extractor.release() }
        }
    }
}
