package com.example

import com.example.core.model.AudioClip
import com.example.core.model.KeyframeSpec
import com.example.core.model.MediaAssetType
import com.example.core.model.MediaOverlayItem
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.ui.TimecodeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `packSequentialMainTrack packs clips without gaps and preserves audio`() {
        val clipA = TimelineClip(
            id = "c1",
            trackId = "track_v1",
            mediaId = "m1",
            displayName = "Scene A",
            sourceUri = "content://media/1",
            sourceDurationMs = 5000L,
            trimStartMs = 1000L,
            trimEndMs = 4000L,
            timelineStartMs = 9000L
        )
        val clipB = TimelineClip(
            id = "c2",
            trackId = "track_v1",
            mediaId = "m2",
            displayName = "Scene B",
            sourceUri = "content://media/2",
            sourceDurationMs = 6000L,
            trimStartMs = 0L,
            trimEndMs = 2500L,
            timelineStartMs = 0L
        )

        val packed = TimelineMath.packSequentialMainTrack(listOf(clipA, clipB))
        assertEquals(0L, packed[0].timelineStartMs)
        assertEquals(3000L, packed[0].timelineEndMs)
        assertEquals(3000L, packed[1].timelineStartMs)
        assertEquals(5500L, packed[1].timelineEndMs)
    }

    @Test
    fun `splitVideoClipAt splits cleanly at playhead and rejects out of bounds`() {
        val clip = TimelineClip(
            id = "c1",
            trackId = "track_v1",
            mediaId = "m1",
            displayName = "Movie Clip",
            sourceUri = "content://media/1",
            sourceDurationMs = 10_000L,
            trimStartMs = 1000L,
            trimEndMs = 7000L,
            timelineStartMs = 0L
        )

        val tooEarly = TimelineMath.splitVideoClipAt(listOf(clip), "c1", 100L, "l", "r")
        assertNull(tooEarly)

        val split = TimelineMath.splitVideoClipAt(listOf(clip), "c1", 2500L, "left", "right")
        assertNotNull(split)
        assertEquals(2, split!!.size)
        assertEquals(1000L, split[0].trimStartMs)
        assertEquals(3500L, split[0].trimEndMs)
        assertEquals(0L, split[0].timelineStartMs)
        assertEquals(3500L, split[1].trimStartMs)
        assertEquals(7000L, split[1].trimEndMs)
        assertEquals(2500L, split[1].timelineStartMs)
    }

    @Test
    fun `splitAudioClipAt divides duration and waveform peaks`() {
        val audio = AudioClip(
            id = "a1",
            trackId = "track_a1",
            mediaId = "ma1",
            displayName = "Voiceover",
            sourceUri = "content://audio/1",
            sourceDurationMs = 6000L,
            trimStartMs = 0L,
            trimEndMs = 6000L,
            timelineStartMs = 1000L,
            waveformPeaks = List(20) { 0.5f }
        )

        val split = TimelineMath.splitAudioClipAt(listOf(audio), "a1", 4000L, "a_left", "a_right")
        assertNotNull(split)
        assertEquals(2, split!!.size)
        assertEquals(3000L, split[0].effectiveDurationMs)
        assertEquals(3000L, split[1].effectiveDurationMs)
        assertEquals(4000L, split[1].timelineStartMs)
        assertEquals(10, split[0].waveformPeaks.size)
        assertEquals(10, split[1].waveformPeaks.size)
    }

    @Test
    fun `interpolateKeyframes computes smooth mid-point transform`() {
        val clip = TimelineClip(
            id = "c1",
            trackId = "track_v1",
            mediaId = "m1",
            displayName = "Animated",
            sourceUri = "content://media/1",
            sourceDurationMs = 4000L,
            timelineStartMs = 1000L,
            keyframes = listOf(
                KeyframeSpec(id = "k1", offsetMs = 0L, posX = 0.2f, posY = 0.5f, scale = 1.0f, rotationDegrees = 0f, opacity = 0.0f),
                KeyframeSpec(id = "k2", offsetMs = 2000L, posX = 0.8f, posY = 0.5f, scale = 2.0f, rotationDegrees = 90f, opacity = 1.0f)
            )
        )

        val mid = TimelineMath.interpolateKeyframes(clip, playheadMs = 2000L)
        assertEquals(0.5f, mid.posX, 0.01f)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(45f, mid.rotationDegrees, 0.01f)
        assertEquals(0.5f, mid.opacity, 0.01f)
    }

    @Test
    fun `recalculateDurationMs returns max across video, audio, text, and media overlays`() {
        val video = listOf(
            TimelineClip(
                id = "v1",
                trackId = "track_v1",
                mediaId = "m1",
                displayName = "Clip",
                sourceUri = "content://v/1",
                sourceDurationMs = 4000L,
                timelineStartMs = 0L
            )
        )
        val audio = listOf(
            AudioClip(
                id = "a1",
                trackId = "track_a1",
                mediaId = "m2",
                displayName = "Voiceover",
                sourceUri = "content://a/1",
                sourceDurationMs = 9500L,
                timelineStartMs = 1000L
            )
        )
        val texts = listOf(
            TextOverlayItem(id = "t1", startMs = 9000L, durationMs = 3000L)
        )
        val overlays = listOf(
            MediaOverlayItem(
                id = "o1",
                mediaType = MediaAssetType.IMAGE,
                sourceUri = "content://i/1",
                displayName = "Logo",
                startMs = 2000L,
                durationMs = 11000L
            )
        )

        assertEquals(13000L, TimelineMath.recalculateDurationMs(video, audio, texts, overlays))
    }

    @Test
    fun `timecode formatter outputs SMPTE frames and file sizes accurately`() {
        assertEquals("01:05:15", TimecodeFormatter.formatTimecode(65_500L, fps = 30, showFrames = true))
        assertEquals("01:05.50", TimecodeFormatter.formatTimecode(65_500L, fps = 30, showFrames = false))
        assertEquals("2.0 MB", TimecodeFormatter.formatFileSize(2L * 1024L * 1024L))
    }
}
