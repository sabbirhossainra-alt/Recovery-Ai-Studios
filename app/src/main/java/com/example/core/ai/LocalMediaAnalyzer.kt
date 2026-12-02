package com.example.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalMediaAnalyzer(private val context: Context) {

    private val sceneThumbDir: File
        get() = File(context.cacheDir, "ai_scenes").apply { if (!exists()) mkdirs() }

    /**
     * On-device speech vs silence interval detection using MediaExtractor frame energy sampling.
     * Does not load the audio file into memory.
     */
    suspend fun detectSpeechSegments(
        audioUri: Uri,
        totalDurationMs: Long
    ): List<NarrationSegment> = withContext(Dispatchers.IO) {
        val durationMs = totalDurationMs.coerceAtLeast(1000L)
        val windowMs = 500L
        val windowCount = (durationMs / windowMs).toInt().coerceIn(2, 240)
        val energies = FloatArray(windowCount)

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, audioUri, null)
            var audioTrack = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            if (audioTrack >= 0) {
                extractor.selectTrack(audioTrack)
                val buffer = ByteBuffer.allocate(8 * 1024)
                for (w in 0 until windowCount) {
                    val targetUs = w * windowMs * 1000L
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize > 0) {
                        var sum = 0L
                        val limit = min(sampleSize, 256)
                        for (b in 0 until limit) {
                            sum += abs(buffer.get(b).toInt())
                        }
                        energies[w] = (sum.toFloat() / (limit * 128f)).coerceIn(0f, 1f)
                    } else {
                        energies[w] = 0.05f
                    }
                    buffer.clear()
                }
            }
        } catch (_: Exception) {
            for (w in 0 until windowCount) energies[w] = 0.45f
        } finally {
            runCatching { extractor.release() }
        }

        val sorted = energies.sorted()
        val floorEnergy = sorted.getOrElse((sorted.size * 0.2f).toInt()) { 0.1f }
        val speechThreshold = max(0.14f, floorEnergy * 1.35f)

        val rawSegments = mutableListOf<NarrationSegment>()
        var currentStartMs = 0L
        var currentIsSpeech = energies.firstOrNull()?.let { it >= speechThreshold } ?: true
        var energySum = 0f
        var energyCount = 0

        for (w in energies.indices) {
            val isSpeech = energies[w] >= speechThreshold
            val winStart = w * windowMs
            if (isSpeech != currentIsSpeech && (winStart - currentStartMs) >= 1000L) {
                if (currentIsSpeech) {
                    val avg = if (energyCount > 0) energySum / energyCount else 0.5f
                    rawSegments.add(
                        NarrationSegment(
                            id = UUID.randomUUID().toString(),
                            index = rawSegments.size,
                            startMs = currentStartMs,
                            endMs = winStart,
                            text = "Speech segment ${rawSegments.size + 1} (tap Transcribe with Gemini or edit manually)",
                            isSilence = false,
                            energyLevel = avg
                        )
                    )
                }
                currentStartMs = winStart
                currentIsSpeech = isSpeech
                energySum = 0f
                energyCount = 0
            }
            energySum += energies[w]
            energyCount++
        }

        if (currentIsSpeech && durationMs - currentStartMs >= 500L) {
            val avg = if (energyCount > 0) energySum / energyCount else 0.5f
            rawSegments.add(
                NarrationSegment(
                    id = UUID.randomUUID().toString(),
                    index = rawSegments.size,
                    startMs = currentStartMs,
                    endMs = durationMs,
                    text = "Speech segment ${rawSegments.size + 1} (tap Transcribe with Gemini or edit manually)",
                    isSilence = false,
                    energyLevel = avg
                )
            )
        }

        // Split overly long speech intervals into ~3.5-5s natural beats for cut pacing
        val refined = mutableListOf<NarrationSegment>()
        rawSegments.forEach { seg ->
            if (seg.durationMs <= 6500L) {
                refined.add(seg.copy(index = refined.size))
            } else {
                var cursor = seg.startMs
                val beatMs = 4000L
                while (cursor < seg.endMs) {
                    val nextEnd = min(seg.endMs, cursor + beatMs)
                    if (nextEnd - cursor >= 800L || refined.isEmpty()) {
                        refined.add(
                            NarrationSegment(
                                id = UUID.randomUUID().toString(),
                                index = refined.size,
                                startMs = cursor,
                                endMs = nextEnd,
                                text = "Narration beat ${refined.size + 1}",
                                isSilence = false,
                                energyLevel = seg.energyLevel
                            )
                        )
                    }
                    cursor = nextEnd
                }
            }
        }

        if (refined.isEmpty()) {
            refined.add(
                NarrationSegment(
                    id = UUID.randomUUID().toString(),
                    index = 0,
                    startMs = 0L,
                    endMs = min(durationMs, 4000L),
                    text = "Full narration clip",
                    isSilence = false,
                    energyLevel = 0.5f
                )
            )
        }
        refined
    }

    /**
     * On-device scene boundary detection & representative thumbnail extraction.
     * Samples downscaled frames along the movie without duplicating or loading the full video.
     */
    suspend fun analyzeMovieScenes(
        videoUri: Uri,
        totalDurationMs: Long,
        lowMemoryMode: Boolean
    ): List<MovieSceneIndexItem> = withContext(Dispatchers.IO) {
        val durationMs = totalDurationMs.coerceAtLeast(1000L)
        val maxSamples = if (lowMemoryMode) 12 else 20
        val stepMs = max(1500L, durationMs / maxSamples)
        val sampleTimes = mutableListOf<Long>()
        var t = 500L
        while (t < durationMs && sampleTimes.size < maxSamples) {
            sampleTimes.add(t)
            t += stepMs
        }
        if (sampleTimes.isEmpty()) sampleTimes.add(0L)

        val retriever = MediaMetadataRetriever()
        val sampledFrames = mutableListOf<Triple<Long, Float, String?>>()
        var prevLumaGrid: FloatArray? = null
        val deltas = mutableListOf<Float>()

        try {
            retriever.setDataSource(context, videoUri)
            for ((idx, timeMs) in sampleTimes.withIndex()) {
                val bmp = extractThumb(retriever, timeMs * 1000L, if (lowMemoryMode) 192 else 288)
                if (bmp != null) {
                    val grid = computeLumaGrid(bmp)
                    val brightness = grid.average().toFloat()
                    val delta = prevLumaGrid?.let { prev ->
                        grid.indices.map { abs(grid[it] - prev[it]) }.average().toFloat()
                    } ?: 0.5f
                    prevLumaGrid = grid

                    val file = File(sceneThumbDir, "scene_${UUID.randomUUID()}.jpg")
                    FileOutputStream(file).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 76, out)
                    }
                    bmp.recycle()

                    sampledFrames.add(Triple(timeMs, brightness, file.absolutePath))
                    deltas.add(delta)
                } else {
                    sampledFrames.add(Triple(timeMs, 0.5f, null))
                    deltas.add(0.2f)
                }
            }
        } catch (_: Exception) {
            if (sampledFrames.isEmpty()) {
                sampledFrames.add(Triple(0L, 0.5f, null))
                deltas.add(0.2f)
            }
        } finally {
            runCatching { retriever.release() }
        }

        // Group consecutive similar frames or keep strong cut points as scene entries
        val scenes = mutableListOf<MovieSceneIndexItem>()
        for (i in sampledFrames.indices) {
            val (startTime, brightness, path) = sampledFrames[i]
            val endTime = if (i < sampledFrames.lastIndex) {
                sampledFrames[i + 1].first
            } else {
                durationMs
            }
            val safeStart = max(0L, startTime - 500L)
            val safeEnd = min(durationMs, max(safeStart + 1500L, endTime))
            val delta = deltas.getOrElse(i) { 0.2f }
            scenes.add(
                MovieSceneIndexItem(
                    id = "scene_${i + 1}",
                    index = i,
                    startMs = safeStart,
                    endMs = safeEnd,
                    thumbnailPath = path,
                    brightnessAvg = brightness,
                    motionDelta = delta,
                    description = "Visual scene ${i + 1} (${if (delta > 0.18f) "Scene cut" else "Continuous shot"})",
                    tags = listOf(if (brightness > 0.55f) "bright" else "moody"),
                    emotionalTone = if (delta > 0.22f) "Dynamic" else "Steady"
                )
            )
        }
        scenes
    }

    private fun extractThumb(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetW: Int
    ): Bitmap? {
        val targetH = (targetW * 9f / 16f).toInt().coerceAtLeast(90)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, targetW, targetH)
        } else {
            val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }

    private fun computeLumaGrid(bmp: Bitmap): FloatArray {
        val cols = 4
        val rows = 4
        val out = FloatArray(cols * rows)
        val stepX = max(1, bmp.width / cols)
        val stepY = max(1, bmp.height / rows)
        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val px = bmp.getPixel(min(bmp.width - 1, c * stepX + stepX / 2), min(bmp.height - 1, r * stepY + stepY / 2))
                val red = (px shr 16) and 0xFF
                val green = (px shr 8) and 0xFF
                val blue = px and 0xFF
                out[idx++] = (0.299f * red + 0.587f * green + 0.114f * blue) / 255f
            }
        }
        return out
    }
}
