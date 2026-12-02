package com.example.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ProjectAspectRatio(
    val label: String,
    val widthRatio: Float,
    val heightRatio: Float
) {
    LANDSCAPE_16_9("16:9", 16f, 9f),
    PORTRAIT_9_16("9:16", 9f, 16f),
    SQUARE_1_1("1:1", 1f, 1f),
    SOCIAL_4_5("4:5", 4f, 5f);

    val aspectFloat: Float
        get() = widthRatio / heightRatio
}

@Serializable
enum class MediaAssetType {
    VIDEO,
    AUDIO,
    IMAGE
}

@Serializable
enum class TrackType(val defaultLabel: String, val isAudioOnly: Boolean) {
    VIDEO_MAIN("V1 · Main", false),
    VIDEO_OVERLAY("V2 · Overlay", false),
    VOICEOVER("A1 · Voice", true),
    MUSIC("A2 · Music", true),
    SFX("A3 · SFX", true),
    TEXT_SUBTITLE("T1 · Subtitles", false),
    IMAGE_OVERLAY("O1 · Text/Img", false),
    EFFECTS("FX · Effects", false)
}

@Serializable
enum class FilterPreset(val label: String) {
    NONE("Original"),
    CINEMA_TEAL("Cinema"),
    NOIR_BW("Noir B&W"),
    WARM_GOLD("Warm Gold"),
    VIVID_POP("Vivid"),
    COOL_SLATE("Cool Slate")
}

@Serializable
enum class TransitionType(val label: String) {
    NONE("Cut"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    ZOOM_IN("Zoom In")
}

@Serializable
enum class TextAlignmentOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
enum class TextAnimationType(val label: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    SLIDE_UP("Slide Up"),
    SCALE_POP("Pop"),
    TYPEWRITER("Typewriter")
}

@Serializable
enum class OverlayMaskShape(val label: String) {
    NONE("None"),
    CIRCLE("Circle"),
    ROUNDED("Rounded"),
    RECTANGLE("Frame")
}

@Serializable
data class TransitionSpec(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 500L
)

@Serializable
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isDefault: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

@Serializable
data class ClipEffectsSpec(
    val filterPreset: FilterPreset = FilterPreset.NONE,
    val blurRadius: Float = 0f,
    val brightness: Float = 0f,     // -1f..1f
    val contrast: Float = 1f,       // 0.2f..2f
    val saturation: Float = 1f,     // 0f..2f
    val temperature: Float = 0f,    // -1f..1f
    val sharpen: Float = 0f         // 0f..1f
)

@Serializable
data class KeyframeSpec(
    val id: String,
    val offsetMs: Long = 0L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f
)

@Serializable
data class TimelineTrack(
    val id: String,
    val type: TrackType,
    val label: String = type.defaultLabel,
    val isMuted: Boolean = false,
    val isLocked: Boolean = false,
    val orderIndex: Int = 0
)

@Serializable
data class TimelineClip(
    val id: String,
    val trackId: String,
    val mediaId: String,
    val displayName: String,
    val sourceUri: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val volume: Float = 1f,
    val speed: Float = 1f,
    val thumbnailPath: String? = null,
    val crop: CropRect = CropRect(),
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val isReversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val freezeFrameSourceMs: Long? = null,
    val effects: ClipEffectsSpec = ClipEffectsSpec(),
    val transitionIn: TransitionSpec = TransitionSpec(),
    val keyframes: List<KeyframeSpec> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = if (isFreezeFrame) {
            (trimEndMs - trimStartMs).coerceAtLeast(500L)
        } else {
            ((trimEndMs - trimStartMs).coerceAtLeast(100L) / speed.coerceAtLeast(0.25f)).toLong()
        }

    val timelineEndMs: Long
        get() = timelineStartMs + effectiveDurationMs
}

@Serializable
data class AudioClip(
    val id: String,
    val trackId: String,
    val mediaId: String,
    val displayName: String,
    val sourceUri: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val syncOffsetMs: Long = 0L,
    val noiseReductionEnabled: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val timelineEndMs: Long
        get() = (timelineStartMs + syncOffsetMs).coerceAtLeast(0L) + effectiveDurationMs
}

@Serializable
data class TextOverlayItem(
    val id: String,
    val trackId: String = "track_t2",
    val isSubtitle: Boolean = false,
    val text: String = "New Title",
    val fontKey: String = "Space Grotesk",
    val fontSizeSp: Float = 24f,
    val textColorHex: Long = 0xFFFFFFFF,
    val strokeColorHex: Long = 0xFF000000,
    val strokeWidth: Float = 2f,
    val shadowEnabled: Boolean = true,
    val backgroundColorHex: Long = 0x80000000,
    val alignment: TextAlignmentOption = TextAlignmentOption.CENTER,
    val posX: Float = 0.5f,
    val posY: Float = 0.82f,
    val animation: TextAnimationType = TextAnimationType.FADE_IN,
    val startMs: Long = 0L,
    val durationMs: Long = 3000L
) {
    val endMs: Long get() = startMs + durationMs
}

@Serializable
data class MediaOverlayItem(
    val id: String,
    val trackId: String = "track_v2",
    val mediaType: MediaAssetType = MediaAssetType.IMAGE,
    val sourceUri: String,
    val displayName: String,
    val startMs: Long = 0L,
    val durationMs: Long = 3000L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 0.45f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: Long = 0xFF00FF00,
    val chromaKeyThreshold: Float = 0.3f
) {
    val endMs: Long get() = startMs + durationMs
}

@Serializable
data class ImportedMediaAsset(
    val id: String,
    val projectId: String,
    val mediaType: MediaAssetType,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val durationMs: Long,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float? = null,
    val fileSizeBytes: Long = 0L,
    val thumbnailPath: String? = null,
    val waveformPeaks: List<Float> = emptyList(),
    val importedAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class TimelinePayload(
    val tracks: List<TimelineTrack> = defaultStudioTracks(),
    val videoClips: List<TimelineClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val mediaOverlays: List<MediaOverlayItem> = emptyList()
)

data class VideoProject(
    val id: String,
    val title: String,
    val description: String = "",
    val aspectRatio: ProjectAspectRatio = ProjectAspectRatio.LANDSCAPE_16_9,
    val targetFps: Int = 30,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val totalDurationMs: Long,
    val thumbnailPath: String? = null,
    val sourceRightsNote: String = "User-owned / licensed source media",
    val tracks: List<TimelineTrack> = defaultStudioTracks(),
    val videoClips: List<TimelineClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val mediaOverlays: List<MediaOverlayItem> = emptyList(),
    val mediaAssets: List<ImportedMediaAsset> = emptyList()
)

data class StudioPreferences(
    val lowMemoryMode: Boolean = false,
    val autosaveIntervalSeconds: Int = 30,
    val defaultAspectRatio: ProjectAspectRatio = ProjectAspectRatio.LANDSCAPE_16_9,
    val defaultFps: Int = 30,
    val showTimecodeFrames: Boolean = true,
    val preferredAiProvider: String = "Firebase AI Logic (Gemini 3.8 Flash)"
)

fun defaultStudioTracks(): List<TimelineTrack> = listOf(
    TimelineTrack(id = "track_v1", type = TrackType.VIDEO_MAIN, label = "V1 · Main", orderIndex = 0),
    TimelineTrack(id = "track_v2", type = TrackType.VIDEO_OVERLAY, label = "V2 · Overlay", orderIndex = 1),
    TimelineTrack(id = "track_a1", type = TrackType.VOICEOVER, label = "A1 · Voice", orderIndex = 2),
    TimelineTrack(id = "track_a2", type = TrackType.MUSIC, label = "A2 · Music", orderIndex = 3),
    TimelineTrack(id = "track_t1", type = TrackType.TEXT_SUBTITLE, label = "T1 · Subtitles", orderIndex = 4),
    TimelineTrack(id = "track_t2", type = TrackType.IMAGE_OVERLAY, label = "T2 · Text", orderIndex = 5),
    TimelineTrack(id = "track_fx", type = TrackType.EFFECTS, label = "FX · Grade", orderIndex = 6)
)

fun defaultPhaseOneTracks(): List<TimelineTrack> = defaultStudioTracks()

object TimelineMath {
    fun recalculateDurationMs(
        videoClips: List<TimelineClip>,
        audioClips: List<AudioClip>,
        textOverlays: List<TextOverlayItem> = emptyList(),
        mediaOverlays: List<MediaOverlayItem> = emptyList()
    ): Long {
        val maxVideoEnd = videoClips.maxOfOrNull { it.timelineEndMs } ?: 0L
        val maxAudioEnd = audioClips.maxOfOrNull { it.timelineEndMs } ?: 0L
        val maxTextEnd = textOverlays.maxOfOrNull { it.endMs } ?: 0L
        val maxOverlayEnd = mediaOverlays.maxOfOrNull { it.endMs } ?: 0L
        return maxOf(maxVideoEnd, maxAudioEnd, maxTextEnd, maxOverlayEnd)
    }

    fun ensureAllStudioTracks(existing: List<TimelineTrack>): List<TimelineTrack> {
        val defaults = defaultStudioTracks()
        val byId = existing.associateBy { it.id }
        return defaults.map { def -> byId[def.id] ?: def }
    }

    fun packSequentialMainTrack(clips: List<TimelineClip>): List<TimelineClip> {
        val mainTrackClips = clips.filter { it.trackId == "track_v1" }
        val otherClips = clips.filter { it.trackId != "track_v1" }
        var cursorMs = 0L
        val repacked = mainTrackClips.map { clip ->
            val updated = clip.copy(timelineStartMs = cursorMs)
            cursorMs = updated.timelineEndMs
            updated
        }
        return repacked + otherClips
    }

    fun splitVideoClipAt(
        clips: List<TimelineClip>,
        clipId: String,
        playheadMs: Long,
        firstId: String,
        secondId: String
    ): List<TimelineClip>? {
        val targetIndex = clips.indexOfFirst { it.id == clipId }
        if (targetIndex < 0) return null
        val target = clips[targetIndex]
        val relativeTimelineMs = playheadMs - target.timelineStartMs
        if (relativeTimelineMs <= 250L || relativeTimelineMs >= target.effectiveDurationMs - 250L) {
            return null
        }
        val sourceSplitMs = target.trimStartMs + (relativeTimelineMs * target.speed).toLong()
        if (sourceSplitMs <= target.trimStartMs + 150L || sourceSplitMs >= target.trimEndMs - 150L) {
            return null
        }

        val left = target.copy(
            id = firstId,
            trimEndMs = sourceSplitMs
        )
        val right = target.copy(
            id = secondId,
            trimStartMs = sourceSplitMs
        )
        val mutable = clips.toMutableList()
        mutable.removeAt(targetIndex)
        mutable.add(targetIndex, left)
        mutable.add(targetIndex + 1, right)
        return packSequentialMainTrack(mutable)
    }

    fun splitAudioClipAt(
        clips: List<AudioClip>,
        clipId: String,
        playheadMs: Long,
        firstId: String,
        secondId: String
    ): List<AudioClip>? {
        val targetIndex = clips.indexOfFirst { it.id == clipId }
        if (targetIndex < 0) return null
        val target = clips[targetIndex]
        val effectiveStart = (target.timelineStartMs + target.syncOffsetMs).coerceAtLeast(0L)
        val relativeMs = playheadMs - effectiveStart
        if (relativeMs <= 250L || relativeMs >= target.effectiveDurationMs - 250L) {
            return null
        }
        val sourceSplitMs = target.trimStartMs + relativeMs
        val midRatio = (relativeMs.toFloat() / target.effectiveDurationMs.toFloat()).coerceIn(0.1f, 0.9f)
        val peakSplitIdx = (target.waveformPeaks.size * midRatio).toInt().coerceIn(0, target.waveformPeaks.size)

        val left = target.copy(
            id = firstId,
            trimEndMs = sourceSplitMs,
            fadeOutMs = 0L,
            waveformPeaks = target.waveformPeaks.take(peakSplitIdx)
        )
        val right = target.copy(
            id = secondId,
            trimStartMs = sourceSplitMs,
            timelineStartMs = playheadMs,
            syncOffsetMs = 0L,
            fadeInMs = 0L,
            waveformPeaks = target.waveformPeaks.drop(peakSplitIdx)
        )
        val mutable = clips.toMutableList()
        mutable.removeAt(targetIndex)
        mutable.add(targetIndex, left)
        mutable.add(targetIndex + 1, right)
        return mutable
    }

    fun interpolateKeyframes(clip: TimelineClip, playheadMs: Long): KeyframeSpec {
        if (clip.keyframes.isEmpty()) {
            return KeyframeSpec(id = "default")
        }
        val sorted = clip.keyframes.sortedBy { it.offsetMs }
        val offset = (playheadMs - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)
        if (offset <= sorted.first().offsetMs) return sorted.first()
        if (offset >= sorted.last().offsetMs) return sorted.last()

        val nextIdx = sorted.indexOfFirst { it.offsetMs >= offset }.coerceAtLeast(1)
        val a = sorted[nextIdx - 1]
        val b = sorted[nextIdx]
        val span = (b.offsetMs - a.offsetMs).coerceAtLeast(1L).toFloat()
        val t = ((offset - a.offsetMs) / span).coerceIn(0f, 1f)
        return KeyframeSpec(
            id = "interp",
            offsetMs = offset,
            posX = a.posX + (b.posX - a.posX) * t,
            posY = a.posY + (b.posY - a.posY) * t,
            scale = a.scale + (b.scale - a.scale) * t,
            rotationDegrees = a.rotationDegrees + (b.rotationDegrees - a.rotationDegrees) * t,
            opacity = a.opacity + (b.opacity - a.opacity) * t
        )
    }
}
