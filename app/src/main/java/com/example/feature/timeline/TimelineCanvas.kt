package com.example.feature.timeline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.model.AudioClip
import com.example.core.model.FilterPreset
import com.example.core.model.MediaOverlayItem
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineTrack
import com.example.core.model.TrackType
import com.example.core.model.TransitionType
import com.example.core.model.VideoProject
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.PlayheadCrimson
import com.example.core.ui.theme.StudioBorderStrong
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioGraphiteDeep
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioTextMuted
import com.example.core.ui.theme.StudioTextSecondary
import com.example.core.ui.theme.TrackEffectsTint
import com.example.core.ui.theme.TrackMusicTint
import com.example.core.ui.theme.TrackVideoMainTint
import com.example.core.ui.theme.TrackVideoOverlayTint
import com.example.core.ui.theme.TrackVoiceoverTint
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun MultiTrackTimeline(
    project: VideoProject,
    playheadMs: Long,
    zoomDpPerSecond: Float,
    selectedVideoClipId: String?,
    selectedAudioClipId: String?,
    selectedTextOverlayId: String?,
    selectedMediaOverlayId: String?,
    filmstripsByClipId: Map<String, List<String>>,
    onSeekMs: (Long) -> Unit,
    onSelectVideoClip: (String?) -> Unit,
    onSelectAudioClip: (String?) -> Unit,
    onSelectTextOverlay: (String?) -> Unit,
    onSelectMediaOverlay: (String?) -> Unit,
    onReorderVideoClip: (String, Int) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalScrollState: ScrollState = rememberScrollState()
    val verticalScrollState: ScrollState = rememberScrollState()
    val density = LocalDensity.current

    val totalSeconds = maxOf(14f, (project.totalDurationMs / 1000f) + 5f)
    val trackCanvasWidthDp = (totalSeconds * zoomDpPerSecond).dp
    val pxPerMs = with(density) { (zoomDpPerSecond.dp.toPx()) / 1000f }

    val headerWidth = 86.dp
    val rulerHeight = 30.dp

    fun laneHeightFor(type: TrackType): Dp = when (type) {
        TrackType.VIDEO_MAIN -> 64.dp
        TrackType.VOICEOVER, TrackType.MUSIC -> 48.dp
        else -> 42.dp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioGraphiteDeep)
            .border(BorderStroke(1.dp, StudioBorderSubtle))
            .testTag("timeline_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rulerHeight)
                .background(StudioObsidian)
        ) {
            Box(
                modifier = Modifier
                    .width(headerWidth)
                    .fillMaxHeight()
                    .border(BorderStroke(0.5.dp, StudioBorderSubtle)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "TRACKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextMuted
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(horizontalScrollState)
            ) {
                TimelineRuler(
                    totalSeconds = totalSeconds,
                    zoomDpPerSecond = zoomDpPerSecond,
                    widthDp = trackCanvasWidthDp,
                    pxPerMs = pxPerMs,
                    playheadMs = playheadMs,
                    onSeekMs = onSeekMs
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(verticalScrollState)
        ) {
            Column(
                modifier = Modifier
                    .width(headerWidth)
                    .background(StudioObsidian)
            ) {
                project.tracks.forEach { track ->
                    TrackHeaderCell(
                        track = track,
                        height = laneHeightFor(track.type),
                        onToggleMute = { onToggleTrackMute(track.id) },
                        onToggleLock = { onToggleTrackLock(track.id) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState)
            ) {
                Column(modifier = Modifier.width(trackCanvasWidthDp)) {
                    project.tracks.forEach { track ->
                        val laneHeight = laneHeightFor(track.type)
                        when (track.type) {
                            TrackType.VIDEO_MAIN -> {
                                val laneClips = project.videoClips.filter { it.trackId == track.id }
                                VideoTrackLane(
                                    track = track,
                                    clips = laneClips,
                                    zoomDpPerSecond = zoomDpPerSecond,
                                    laneHeight = laneHeight,
                                    selectedClipId = selectedVideoClipId,
                                    filmstripsByClipId = filmstripsByClipId,
                                    onSelectClip = onSelectVideoClip,
                                    onReorderClip = onReorderVideoClip,
                                    onTapEmpty = { offsetPx ->
                                        onSelectVideoClip(null)
                                        onSeekMs((offsetPx / pxPerMs).toLong())
                                    }
                                )
                            }

                            TrackType.VIDEO_OVERLAY -> {
                                MediaOverlayTrackLane(
                                    track = track,
                                    items = project.mediaOverlays,
                                    zoomDpPerSecond = zoomDpPerSecond,
                                    laneHeight = laneHeight,
                                    selectedId = selectedMediaOverlayId,
                                    onSelect = onSelectMediaOverlay,
                                    onTapEmpty = { offsetPx ->
                                        onSelectMediaOverlay(null)
                                        onSeekMs((offsetPx / pxPerMs).toLong())
                                    }
                                )
                            }

                            TrackType.VOICEOVER, TrackType.MUSIC, TrackType.SFX -> {
                                val laneAudio = project.audioClips.filter { it.trackId == track.id }
                                AudioTrackLane(
                                    track = track,
                                    clips = laneAudio,
                                    zoomDpPerSecond = zoomDpPerSecond,
                                    laneHeight = laneHeight,
                                    selectedClipId = selectedAudioClipId,
                                    onSelectClip = onSelectAudioClip,
                                    onTapEmpty = { offsetPx ->
                                        onSelectAudioClip(null)
                                        onSeekMs((offsetPx / pxPerMs).toLong())
                                    }
                                )
                            }

                            TrackType.TEXT_SUBTITLE, TrackType.IMAGE_OVERLAY -> {
                                val isSubTrack = track.type == TrackType.TEXT_SUBTITLE
                                val items = project.textOverlays.filter { it.isSubtitle == isSubTrack }
                                TextTrackLane(
                                    track = track,
                                    items = items,
                                    zoomDpPerSecond = zoomDpPerSecond,
                                    laneHeight = laneHeight,
                                    selectedId = selectedTextOverlayId,
                                    onSelect = onSelectTextOverlay,
                                    onTapEmpty = { offsetPx ->
                                        onSelectTextOverlay(null)
                                        onSeekMs((offsetPx / pxPerMs).toLong())
                                    }
                                )
                            }

                            TrackType.EFFECTS -> {
                                EffectsSummaryTrackLane(
                                    clips = project.videoClips,
                                    zoomDpPerSecond = zoomDpPerSecond,
                                    laneHeight = laneHeight,
                                    onSelectClip = onSelectVideoClip
                                )
                            }
                        }
                    }
                }

                val playheadX = (playheadMs * pxPerMs).roundToInt()
                val totalTracksHeight = project.tracks.fold(0.dp) { acc, tr -> acc + laneHeightFor(tr.type) }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(playheadX - 1, 0) }
                        .width(2.dp)
                        .height(totalTracksHeight)
                        .background(PlayheadCrimson)
                )
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    totalSeconds: Float,
    zoomDpPerSecond: Float,
    widthDp: Dp,
    pxPerMs: Float,
    playheadMs: Long,
    onSeekMs: (Long) -> Unit
) {
    var dragOriginMs by remember { mutableStateOf(playheadMs) }

    Box(
        modifier = Modifier
            .width(widthDp)
            .fillMaxHeight()
            .pointerInput(pxPerMs) {
                detectTapGestures { offset ->
                    onSeekMs((offset.x / pxPerMs).toLong().coerceAtLeast(0L))
                }
            }
            .pointerInput(pxPerMs) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        dragOriginMs = (startOffset.x / pxPerMs).toLong().coerceAtLeast(0L)
                        onSeekMs(dragOriginMs)
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragOriginMs = (dragOriginMs + (dragAmount / pxPerMs).toLong()).coerceAtLeast(0L)
                        onSeekMs(dragOriginMs)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val secCount = ceil(totalSeconds).toInt()
            val pxPerSec = zoomDpPerSecond.dp.toPx()
            val stepSec = if (zoomDpPerSecond < 40f) 2 else 1

            for (sec in 0..secCount) {
                val x = sec * pxPerSec
                val isMajor = sec % stepSec == 0
                drawLine(
                    color = if (isMajor) StudioBorderStrong else StudioBorderSubtle,
                    start = Offset(x, size.height),
                    end = Offset(x, if (isMajor) size.height * 0.42f else size.height * 0.68f),
                    strokeWidth = if (isMajor) 2f else 1f
                )
            }
        }

        val secCount = ceil(totalSeconds).toInt()
        val stepSec = if (zoomDpPerSecond < 40f) 2 else 1
        for (sec in 0..secCount step stepSec) {
            Text(
                text = TimecodeFormatter.formatDurationBadge(sec * 1000L),
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                modifier = Modifier.offset(x = (sec * zoomDpPerSecond).dp + 4.dp, y = 2.dp)
            )
        }

        val knobX = with(LocalDensity.current) { (playheadMs * pxPerMs).toDp() }
        Box(
            modifier = Modifier
                .offset(x = knobX - 7.dp, y = 14.dp)
                .size(14.dp)
                .clip(CircleShape)
                .background(PlayheadCrimson)
                .border(1.5.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun TrackHeaderCell(
    track: TimelineTrack,
    height: Dp,
    onToggleMute: () -> Unit,
    onToggleLock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = track.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (track.isMuted) StudioTextMuted else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(24.dp)
                    .testTag("track_mute_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (track.isMuted) "Unmute ${track.label}" else "Mute ${track.label}",
                    tint = if (track.isMuted) PlayheadCrimson else StudioTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
            IconButton(
                onClick = onToggleLock,
                modifier = Modifier
                    .size(24.dp)
                    .testTag("track_lock_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (track.isLocked) "Unlock ${track.label}" else "Lock ${track.label}",
                    tint = if (track.isLocked) IceCyan else StudioTextMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoTrackLane(
    track: TimelineTrack,
    clips: List<TimelineClip>,
    zoomDpPerSecond: Float,
    laneHeight: Dp,
    selectedClipId: String?,
    filmstripsByClipId: Map<String, List<String>>,
    onSelectClip: (String?) -> Unit,
    onReorderClip: (String, Int) -> Unit,
    onTapEmpty: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(laneHeight)
            .background(StudioGraphite.copy(alpha = if (track.isLocked) 0.45f else 0.7f))
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
            .pointerInput(Unit) {
                detectTapGestures { offset -> onTapEmpty(offset.x) }
            }
    ) {
        if (clips.isEmpty()) {
            Text(
                text = "Tap + Video to add footage",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextMuted,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp)
            )
        }

        clips.forEach { clip ->
            val leftDp = ((clip.timelineStartMs / 1000f) * zoomDpPerSecond).dp
            val widthDp = ((clip.effectiveDurationMs / 1000f) * zoomDpPerSecond).dp.coerceAtLeast(40.dp)
            val isSelected = clip.id == selectedClipId
            val frames = filmstripsByClipId[clip.id].orEmpty()
            var dragOffsetPx by remember(clip.id) { mutableFloatStateOf(0f) }

            Surface(
                modifier = Modifier
                    .offset(x = leftDp)
                    .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 1.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .pointerInput(clip.id, track.isLocked) {
                        if (!track.isLocked) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetPx > 60f) onReorderClip(clip.id, 1)
                                    else if (dragOffsetPx < -60f) onReorderClip(clip.id, -1)
                                    dragOffsetPx = 0f
                                },
                                onDragCancel = { dragOffsetPx = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragOffsetPx += dragAmount
                                }
                            )
                        }
                    }
                    .clickable { onSelectClip(clip.id) }
                    .testTag("timeline_video_clip_${clip.id}"),
                shape = RoundedCornerShape(8.dp),
                color = TrackVideoMainTint,
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) IceCyan else StudioBorderStrong
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (frames.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            frames.forEach { framePath ->
                                AsyncImage(
                                    model = File(framePath),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    } else if (!clip.thumbnailPath.isNullOrBlank() && File(clip.thumbnailPath).exists()) {
                        AsyncImage(
                            model = File(clip.thumbnailPath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StudioObsidian.copy(alpha = if (track.isMuted) 0.65f else 0.35f))
                    )

                    if (clip.transitionIn.type != TransitionType.NONE) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(3.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = ElectricCobaltBright
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = clip.transitionIn.type.label,
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(11.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = clip.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = TimecodeFormatter.formatDurationBadge(clip.effectiveDurationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = IceCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaOverlayTrackLane(
    track: TimelineTrack,
    items: List<MediaOverlayItem>,
    zoomDpPerSecond: Float,
    laneHeight: Dp,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onTapEmpty: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(laneHeight)
            .background(StudioGraphiteDeep.copy(alpha = 0.85f))
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
            .pointerInput(Unit) { detectTapGestures { offset -> onTapEmpty(offset.x) } }
    ) {
        if (items.isEmpty()) {
            Text(
                text = "Overlay images / PiP video",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
            )
        }
        items.forEach { item ->
            val leftDp = ((item.startMs / 1000f) * zoomDpPerSecond).dp
            val widthDp = ((item.durationMs / 1000f) * zoomDpPerSecond).dp.coerceAtLeast(36.dp)
            val isSelected = item.id == selectedId
            Surface(
                modifier = Modifier
                    .offset(x = leftDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelect(item.id) },
                shape = RoundedCornerShape(6.dp),
                color = TrackVideoOverlayTint.copy(alpha = if (track.isMuted) 0.35f else 0.85f),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) IceCyan else StudioBorderStrong)
            ) {
                Box(modifier = Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                    Text(item.displayName, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AudioTrackLane(
    track: TimelineTrack,
    clips: List<AudioClip>,
    zoomDpPerSecond: Float,
    laneHeight: Dp,
    selectedClipId: String?,
    onSelectClip: (String?) -> Unit,
    onTapEmpty: (Float) -> Unit
) {
    val tint = if (track.type == TrackType.VOICEOVER) TrackVoiceoverTint else TrackMusicTint

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(laneHeight)
            .background(StudioGraphiteDeep.copy(alpha = if (track.isLocked) 0.5f else 0.85f))
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
            .pointerInput(Unit) { detectTapGestures { offset -> onTapEmpty(offset.x) } }
    ) {
        if (clips.isEmpty()) {
            Text(
                text = if (track.type == TrackType.VOICEOVER) "Voiceover / recorded audio" else "Background music / SFX",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
            )
        }

        clips.forEach { clip ->
            val effectiveStart = (clip.timelineStartMs + clip.syncOffsetMs).coerceAtLeast(0L)
            val leftDp = ((effectiveStart / 1000f) * zoomDpPerSecond).dp
            val widthDp = ((clip.effectiveDurationMs / 1000f) * zoomDpPerSecond).dp.coerceAtLeast(36.dp)
            val isSelected = clip.id == selectedClipId

            Surface(
                modifier = Modifier
                    .offset(x = leftDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelectClip(clip.id) }
                    .testTag("timeline_audio_clip_${clip.id}"),
                shape = RoundedCornerShape(6.dp),
                color = tint.copy(alpha = if (track.isMuted) 0.35f else 0.85f),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) IceCyan else StudioBorderStrong
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        val peaks = clip.waveformPeaks.ifEmpty { List(24) { 0.4f } }
                        val barWidth = (size.width / peaks.size.coerceAtLeast(1)).coerceAtLeast(2f)
                        val midY = size.height / 2f
                        peaks.forEachIndexed { idx, amp ->
                            val x = idx * barWidth + barWidth * 0.3f
                            val halfH = (size.height * 0.45f) * amp.coerceIn(0.1f, 1f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.65f),
                                start = Offset(x, midY - halfH),
                                end = Offset(x, midY + halfH),
                                strokeWidth = (barWidth * 0.55f).coerceIn(2f, 5f)
                            )
                        }
                    }

                    Text(
                        text = clip.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TextTrackLane(
    track: TimelineTrack,
    items: List<TextOverlayItem>,
    zoomDpPerSecond: Float,
    laneHeight: Dp,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onTapEmpty: (Float) -> Unit
) {
    val bgColor = if (track.type == TrackType.TEXT_SUBTITLE) Color(0xFF0F4C81) else Color(0xFF5B21B6)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(laneHeight)
            .background(StudioGraphiteDeep.copy(alpha = 0.85f))
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
            .pointerInput(Unit) { detectTapGestures { offset -> onTapEmpty(offset.x) } }
    ) {
        if (items.isEmpty()) {
            Text(
                text = if (track.type == TrackType.TEXT_SUBTITLE) "Subtitles track" else "Text & titles track",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
            )
        }
        items.forEach { item ->
            val leftDp = ((item.startMs / 1000f) * zoomDpPerSecond).dp
            val widthDp = ((item.durationMs / 1000f) * zoomDpPerSecond).dp.coerceAtLeast(36.dp)
            val isSelected = item.id == selectedId
            Surface(
                modifier = Modifier
                    .offset(x = leftDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelect(item.id) }
                    .testTag("timeline_text_item_${item.id}"),
                shape = RoundedCornerShape(6.dp),
                color = bgColor.copy(alpha = if (track.isMuted) 0.3f else 0.85f),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) IceCyan else StudioBorderStrong)
            ) {
                Box(modifier = Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                    Text(item.text, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EffectsSummaryTrackLane(
    clips: List<TimelineClip>,
    zoomDpPerSecond: Float,
    laneHeight: Dp,
    onSelectClip: (String?) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(laneHeight)
            .background(StudioObsidian.copy(alpha = 0.9f))
            .border(BorderStroke(0.5.dp, StudioBorderSubtle))
    ) {
        val clipsWithFx = clips.filter {
            it.effects.filterPreset != FilterPreset.NONE ||
                it.effects.brightness != 0f ||
                it.effects.contrast != 1f ||
                it.effects.saturation != 1f ||
                it.effects.blurRadius > 0f ||
                it.keyframes.isNotEmpty()
        }
        if (clipsWithFx.isEmpty()) {
            Text(
                text = "Active clip filters, grades & keyframes appear here",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
            )
        }
        clipsWithFx.forEach { clip ->
            val leftDp = ((clip.timelineStartMs / 1000f) * zoomDpPerSecond).dp
            val widthDp = ((clip.effectiveDurationMs / 1000f) * zoomDpPerSecond).dp.coerceAtLeast(42.dp)
            Surface(
                modifier = Modifier
                    .offset(x = leftDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelectClip(clip.id) },
                shape = RoundedCornerShape(6.dp),
                color = TrackEffectsTint.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, StudioBorderStrong)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = IceCyan, modifier = Modifier.size(12.dp))
                    Text(
                        text = clip.effects.filterPreset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
