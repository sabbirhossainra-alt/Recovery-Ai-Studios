package com.example.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.model.AudioClip
import com.example.core.model.ClipEffectsSpec
import com.example.core.model.CropRect
import com.example.core.model.FilterPreset
import com.example.core.model.MediaAssetType
import com.example.core.model.MediaOverlayItem
import com.example.core.model.OverlayMaskShape
import com.example.core.model.TextAlignmentOption
import com.example.core.model.TextAnimationType
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.model.TransitionSpec
import com.example.core.model.TransitionType
import com.example.core.model.VideoProject
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.PlayheadCrimson
import com.example.core.ui.theme.StatusErrorRose
import com.example.core.ui.theme.StatusReadyEmerald
import com.example.core.ui.theme.StatusWarningAmber
import com.example.core.ui.theme.StudioBorderStrong
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioGraphiteDeep
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioSurfaceElevated
import com.example.core.ui.theme.StudioTextMuted
import com.example.core.ui.theme.StudioTextSecondary
import com.example.core.ui.theme.TimecodeTextStyle
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun EditorToolPanelHost(
    category: EditorToolCategory,
    project: VideoProject,
    playheadMs: Long,
    selectedVideoClip: TimelineClip?,
    selectedAudioClip: AudioClip?,
    selectedTextOverlay: TextOverlayItem?,
    selectedMediaOverlay: MediaOverlayItem?,
    recordingState: RecordingUiState,
    onClosePanel: () -> Unit,
    onSwitchCategory: (EditorToolCategory) -> Unit,
    onApplyVideoClip: (TimelineClip) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onFreezeFrame: () -> Unit,
    onImportAudioTrack: (Uri, String) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectAudioClip: (String?) -> Unit,
    onApplyAudioClip: (AudioClip) -> Unit,
    onAddTextOverlay: (isSubtitle: Boolean) -> Unit,
    onSelectTextOverlay: (String?) -> Unit,
    onApplyTextOverlay: (TextOverlayItem) -> Unit,
    onDeleteSelected: () -> Unit,
    onImportMediaOverlay: (Uri, MediaAssetType) -> Unit,
    onSelectMediaOverlay: (String?) -> Unit,
    onApplyMediaOverlay: (MediaOverlayItem) -> Unit,
    onSaveKeyframe: (posX: Float, posY: Float, scale: Float, rot: Float, opacity: Float) -> Unit,
    onDeleteKeyframe: (String) -> Unit,
    onApplyTransition: (TransitionSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 290.dp)
            .testTag("tool_panel_${category.name.lowercase()}"),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioBorderStrong)
    ) {
        when (category) {
            EditorToolCategory.VIDEO -> VideoToolWorkspace(
                clip = selectedVideoClip,
                onApply = onApplyVideoClip,
                onSplitAtPlayhead = onSplitAtPlayhead,
                onFreezeFrame = onFreezeFrame,
                onOpenAnimation = { onSwitchCategory(EditorToolCategory.ANIMATION) },
                onCancel = onClosePanel
            )

            EditorToolCategory.AUDIO -> AudioToolWorkspace(
                project = project,
                selectedAudio = selectedAudioClip,
                recordingState = recordingState,
                onImportAudio = onImportAudioTrack,
                onStartRecording = onStartRecording,
                onStopRecording = onStopRecording,
                onSelectAudio = onSelectAudioClip,
                onSplitAtPlayhead = onSplitAtPlayhead,
                onApply = onApplyAudioClip,
                onCancel = onClosePanel
            )

            EditorToolCategory.TEXT -> TextToolWorkspace(
                project = project,
                selectedItem = selectedTextOverlay,
                onAddText = { onAddTextOverlay(false) },
                onAddSubtitle = { onAddTextOverlay(true) },
                onSelectItem = onSelectTextOverlay,
                onApply = onApplyTextOverlay,
                onDelete = onDeleteSelected,
                onCancel = onClosePanel
            )

            EditorToolCategory.EFFECTS -> EffectsToolWorkspace(
                clip = selectedVideoClip,
                onApplyEffects = { fx ->
                    if (selectedVideoClip != null) onApplyVideoClip(selectedVideoClip.copy(effects = fx))
                },
                onCancel = onClosePanel
            )

            EditorToolCategory.OVERLAY -> OverlayToolWorkspace(
                project = project,
                selectedOverlay = selectedMediaOverlay,
                onImportOverlay = onImportMediaOverlay,
                onSelectOverlay = onSelectMediaOverlay,
                onApply = onApplyMediaOverlay,
                onDelete = onDeleteSelected,
                onCancel = onClosePanel
            )

            EditorToolCategory.ANIMATION -> AnimationToolWorkspace(
                clip = selectedVideoClip,
                playheadMs = playheadMs,
                onSaveKeyframe = onSaveKeyframe,
                onDeleteKeyframe = onDeleteKeyframe,
                onResetAll = {
                    if (selectedVideoClip != null) onApplyVideoClip(selectedVideoClip.copy(keyframes = emptyList()))
                },
                onCancel = onClosePanel
            )

            EditorToolCategory.TRANSITIONS -> TransitionsToolWorkspace(
                clip = selectedVideoClip,
                onApply = onApplyTransition,
                onCancel = onClosePanel
            )
        }
    }
}

@Composable
private fun PanelHeader(
    title: String,
    subtitle: String? = null,
    canApply: Boolean = true,
    onReset: (() -> Unit)? = null,
    onCancel: () -> Unit,
    onApply: (() -> Unit)? = null
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioGraphiteDeep)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (onReset != null) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.testTag("tool_reset_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = StudioTextSecondary)
                        Spacer(Modifier.width(3.dp))
                        Text("Reset", color = StudioTextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                TextButton(
                    onClick = onCancel,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.testTag("tool_cancel_button")
                ) {
                    Text("Cancel", color = StudioTextSecondary, style = MaterialTheme.typography.labelMedium)
                }
                if (onApply != null) {
                    Button(
                        onClick = onApply,
                        enabled = canApply,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                        modifier = Modifier.height(34.dp).testTag("tool_apply_button")
                    ) {
                        Text("Apply", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close panel", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(StudioBorderSubtle))
    }
}

@Composable
private fun EmptySelectionMessage(message: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = StudioTextSecondary)
    }
}

@Composable
private fun StudioLabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = StudioTextSecondary)
            Text(valueText, style = TimecodeTextStyle, color = IceCyan)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = IceCyan,
                activeTrackColor = ElectricCobaltBright,
                inactiveTrackColor = StudioBorderSubtle
            )
        )
    }
}

// =====================================================================
// 1. VIDEO TOOL WORKSPACE
// =====================================================================
@Composable
private fun VideoToolWorkspace(
    clip: TimelineClip?,
    onApply: (TimelineClip) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onFreezeFrame: () -> Unit,
    onOpenAnimation: () -> Unit,
    onCancel: () -> Unit
) {
    if (clip == null) {
        Column {
            PanelHeader(title = "Video Tools", canApply = false, onCancel = onCancel)
            EmptySelectionMessage("Select a video clip on V1 to trim, split, crop, rotate, flip, speed, freeze, or adjust audio.")
        }
        return
    }

    var trimStart by remember(clip.id, clip.trimStartMs) { mutableFloatStateOf(clip.trimStartMs.toFloat()) }
    var trimEnd by remember(clip.id, clip.trimEndMs) { mutableFloatStateOf(clip.trimEndMs.toFloat()) }
    var crop by remember(clip.id, clip.crop) { mutableStateOf(clip.crop) }
    var rotation by remember(clip.id, clip.rotationDegrees) { mutableFloatStateOf(clip.rotationDegrees) }
    var flipH by remember(clip.id, clip.flipHorizontal) { mutableStateOf(clip.flipHorizontal) }
    var flipV by remember(clip.id, clip.flipVertical) { mutableStateOf(clip.flipVertical) }
    var speed by remember(clip.id, clip.speed) { mutableFloatStateOf(clip.speed) }
    var volume by remember(clip.id, clip.volume) { mutableFloatStateOf(clip.volume) }
    var reversed by remember(clip.id, clip.isReversed) { mutableStateOf(clip.isReversed) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Video · ${clip.displayName}",
            subtitle = "Source ${TimecodeFormatter.formatDurationBadge(clip.sourceDurationMs)}",
            onReset = {
                trimStart = 0f
                trimEnd = clip.sourceDurationMs.toFloat()
                crop = CropRect()
                rotation = 0f
                flipH = false
                flipV = false
                speed = 1f
                volume = 1f
                reversed = false
            },
            onCancel = onCancel,
            onApply = {
                val safeStart = trimStart.roundToLong().coerceIn(0L, (clip.sourceDurationMs - 300L).coerceAtLeast(0L))
                val safeEnd = trimEnd.roundToLong().coerceIn(safeStart + 300L, clip.sourceDurationMs.coerceAtLeast(safeStart + 300L))
                onApply(
                    clip.copy(
                        trimStartMs = safeStart,
                        trimEndMs = safeEnd,
                        crop = crop,
                        rotationDegrees = rotation,
                        flipHorizontal = flipH,
                        flipVertical = flipV,
                        speed = speed,
                        volume = volume,
                        isReversed = reversed
                    )
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Direct Timeline Actions
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onSplitAtPlayhead, modifier = Modifier.testTag("video_split_button")) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Split at Playhead")
                }
                OutlinedButton(onClick = onFreezeFrame, modifier = Modifier.testTag("video_freeze_button")) {
                    Text("Freeze Frame 2s")
                }
                OutlinedButton(onClick = onOpenAnimation) {
                    Text("Keyframes →")
                }
            }

            // Trim
            val maxDur = clip.sourceDurationMs.coerceAtLeast(1000L).toFloat()
            Text(
                text = "Trim: ${TimecodeFormatter.formatDurationBadge(trimStart.roundToLong())} – ${TimecodeFormatter.formatDurationBadge(trimEnd.roundToLong())}",
                style = TimecodeTextStyle,
                color = IceCyan
            )
            RangeSlider(
                value = trimStart.coerceIn(0f, maxDur)..trimEnd.coerceIn(0f, maxDur),
                onValueChange = { range ->
                    trimStart = range.start
                    trimEnd = range.endInclusive.coerceAtLeast(range.start + 300f)
                },
                valueRange = 0f..maxDur,
                colors = SliderDefaults.colors(thumbColor = IceCyan, activeTrackColor = ElectricCobaltBright)
            )

            // Speed & Volume
            StudioLabeledSlider("Playback Speed", String.format("%.2fx", speed), speed, 0.25f..3.0f) { speed = it }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 1f, 1.5f, 2f).forEach { sp ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - sp) < 0.05f,
                        onClick = { speed = sp },
                        label = { Text("${sp}x") }
                    )
                }
            }

            StudioLabeledSlider("Clip Volume", "${(volume * 100).roundToInt()}%", volume, 0f..1f) { volume = it }

            // Rotation & Flip
            Text("Transform & Flip", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0f, 90f, 180f, 270f).forEach { deg ->
                    FilterChip(
                        selected = kotlin.math.abs((rotation % 360f) - deg) < 1f,
                        onClick = { rotation = deg },
                        label = { Text("${deg.toInt()}°") }
                    )
                }
                FilterChip(selected = flipH, onClick = { flipH = !flipH }, label = { Text("Flip H") })
                FilterChip(selected = flipV, onClick = { flipV = !flipV }, label = { Text("Flip V") })
            }
            StudioLabeledSlider("Fine Rotation", "${rotation.roundToInt()}°", rotation, -180f..180f) { rotation = it }

            // Crop Presets & Margins
            Text("Crop Inset (applied in preview & MP4 export)", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = crop.isDefault,
                    onClick = { crop = CropRect() },
                    label = { Text("Full") }
                )
                FilterChip(
                    selected = kotlin.math.abs(crop.left - 0.1f) < 0.02f,
                    onClick = { crop = CropRect(0.1f, 0.1f, 0.9f, 0.9f) },
                    label = { Text("Tight 10%") }
                )
                FilterChip(
                    selected = kotlin.math.abs(crop.left - 0.22f) < 0.02f,
                    onClick = { crop = CropRect(0.22f, 0f, 0.78f, 1f) },
                    label = { Text("Center 9:16") }
                )
            }
            StudioLabeledSlider("Left Edge", "${(crop.left * 100).roundToInt()}%", crop.left, 0f..0.4f) {
                crop = crop.copy(left = it.coerceAtMost(crop.right - 0.2f))
            }
            StudioLabeledSlider("Top Edge", "${(crop.top * 100).roundToInt()}%", crop.top, 0f..0.4f) {
                crop = crop.copy(top = it.coerceAtMost(crop.bottom - 0.2f))
            }

            // Reverse Flag (Honest status)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reverse Clip (Metadata Tag)", style = MaterialTheme.typography.bodyMedium)
                    Text("Saved on clip; GOP frame reversal transcode not yet active", style = MaterialTheme.typography.labelSmall, color = StatusWarningAmber)
                }
                Switch(
                    checked = reversed,
                    onCheckedChange = { reversed = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = IceCyan, checkedTrackColor = ElectricCobalt)
                )
            }
        }
    }
}

// =====================================================================
// 2. AUDIO TOOL WORKSPACE
// =====================================================================
@Composable
private fun AudioToolWorkspace(
    project: VideoProject,
    selectedAudio: AudioClip?,
    recordingState: RecordingUiState,
    onImportAudio: (Uri, String) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectAudio: (String?) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onApply: (AudioClip) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var targetImportTrack by remember { mutableStateOf("track_a1") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAudio(uri, targetImportTrack)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartRecording()
    }

    var trimStart by remember(selectedAudio?.id, selectedAudio?.trimStartMs) { mutableFloatStateOf((selectedAudio?.trimStartMs ?: 0L).toFloat()) }
    var trimEnd by remember(selectedAudio?.id, selectedAudio?.trimEndMs) { mutableFloatStateOf((selectedAudio?.trimEndMs ?: 1000L).toFloat()) }
    var volume by remember(selectedAudio?.id, selectedAudio?.volume) { mutableFloatStateOf(selectedAudio?.volume ?: 1f) }
    var fadeInMs by remember(selectedAudio?.id, selectedAudio?.fadeInMs) { mutableFloatStateOf((selectedAudio?.fadeInMs ?: 0L).toFloat()) }
    var fadeOutMs by remember(selectedAudio?.id, selectedAudio?.fadeOutMs) { mutableFloatStateOf((selectedAudio?.fadeOutMs ?: 0L).toFloat()) }
    var syncOffsetMs by remember(selectedAudio?.id, selectedAudio?.syncOffsetMs) { mutableFloatStateOf((selectedAudio?.syncOffsetMs ?: 0L).toFloat()) }
    var noiseReduction by remember(selectedAudio?.id, selectedAudio?.noiseReductionEnabled) { mutableStateOf(selectedAudio?.noiseReductionEnabled ?: false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = selectedAudio?.let { "Audio · ${it.displayName}" } ?: "Audio Studio",
            subtitle = if (recordingState.isRecording) "Recording ${TimecodeFormatter.formatDurationBadge(recordingState.elapsedMs)}" else "${project.audioClips.size} audio clip(s)",
            canApply = selectedAudio != null,
            onReset = if (selectedAudio != null) {
                {
                    trimStart = 0f
                    trimEnd = selectedAudio.sourceDurationMs.toFloat()
                    volume = 1f
                    fadeInMs = 0f
                    fadeOutMs = 0f
                    syncOffsetMs = 0f
                    noiseReduction = false
                }
            } else null,
            onCancel = onCancel,
            onApply = if (selectedAudio != null) {
                {
                    val safeStart = trimStart.roundToLong().coerceIn(0L, (selectedAudio.sourceDurationMs - 300L).coerceAtLeast(0L))
                    val safeEnd = trimEnd.roundToLong().coerceIn(safeStart + 300L, selectedAudio.sourceDurationMs.coerceAtLeast(safeStart + 300L))
                    onApply(
                        selectedAudio.copy(
                            trimStartMs = safeStart,
                            trimEndMs = safeEnd,
                            volume = volume,
                            fadeInMs = fadeInMs.roundToLong(),
                            fadeOutMs = fadeOutMs.roundToLong(),
                            syncOffsetMs = syncOffsetMs.roundToLong(),
                            noiseReductionEnabled = noiseReduction
                        )
                    )
                }
            } else null
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Import & Microphone Record Row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        targetImportTrack = "track_a1"
                        audioPicker.launch(arrayOf("audio/*"))
                    }
                ) {
                    Text("+ Voiceover (A1)")
                }
                OutlinedButton(
                    onClick = {
                        targetImportTrack = "track_a2"
                        audioPicker.launch(arrayOf("audio/*"))
                    }
                ) {
                    Text("+ Music (A2)")
                }
                Button(
                    onClick = {
                        if (recordingState.isRecording) {
                            onStopRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartRecording() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (recordingState.isRecording) StatusErrorRose else ElectricCobalt
                    ),
                    modifier = Modifier.testTag("audio_record_button")
                ) {
                    Icon(if (recordingState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (recordingState.isRecording) "Stop (${TimecodeFormatter.formatDurationBadge(recordingState.elapsedMs)})" else "Record Mic")
                }
            }

            if (recordingState.isRecording) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StudioObsidian)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(recordingState.amplitude.coerceIn(0.05f, 1f))
                            .height(10.dp)
                            .background(PlayheadCrimson)
                    )
                }
            }

            // Audio Clip Selector Chips
            if (project.audioClips.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    project.audioClips.forEach { clip ->
                        FilterChip(
                            selected = selectedAudio?.id == clip.id,
                            onClick = { onSelectAudio(clip.id) },
                            label = { Text(clip.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            if (selectedAudio == null) {
                EmptySelectionMessage("Import or record audio, or tap an audio clip in A1/A2 to trim, split, fade, or sync.")
            } else {
                // Waveform preview
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StudioObsidian,
                    border = BorderStroke(1.dp, StudioBorderSubtle),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        val peaks = selectedAudio.waveformPeaks.ifEmpty { List(32) { 0.35f } }
                        val barW = (size.width / peaks.size.coerceAtLeast(1)).coerceAtLeast(2f)
                        val mid = size.height / 2f
                        peaks.forEachIndexed { idx, amp ->
                            val x = idx * barW + barW * 0.4f
                            val h = (size.height * 0.45f) * amp.coerceIn(0.08f, 1f)
                            drawLine(IceCyan, Offset(x, mid - h), Offset(x, mid + h), strokeWidth = (barW * 0.55f).coerceIn(2f, 5f))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSplitAtPlayhead) {
                        Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Split Audio at Playhead")
                    }
                }

                val maxMs = selectedAudio.sourceDurationMs.coerceAtLeast(1000L).toFloat()
                Text(
                    text = "Trim: ${TimecodeFormatter.formatDurationBadge(trimStart.roundToLong())} – ${TimecodeFormatter.formatDurationBadge(trimEnd.roundToLong())}",
                    style = TimecodeTextStyle,
                    color = IceCyan
                )
                RangeSlider(
                    value = trimStart.coerceIn(0f, maxMs)..trimEnd.coerceIn(0f, maxMs),
                    onValueChange = { r ->
                        trimStart = r.start
                        trimEnd = r.endInclusive.coerceAtLeast(r.start + 300f)
                    },
                    valueRange = 0f..maxMs
                )

                StudioLabeledSlider("Volume", "${(volume * 100).roundToInt()}%", volume, 0f..1.5f) { volume = it }
                StudioLabeledSlider("Fade In", "${fadeInMs.roundToLong()}ms", fadeInMs, 0f..5000f) { fadeInMs = it }
                StudioLabeledSlider("Fade Out", "${fadeOutMs.roundToLong()}ms", fadeOutMs, 0f..5000f) { fadeOutMs = it }
                StudioLabeledSlider("Audio Sync Offset", "${syncOffsetMs.roundToLong()}ms", syncOffsetMs, -2000f..2000f) { syncOffsetMs = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Noise Reduction (DSP Flag)", style = MaterialTheme.typography.bodyMedium)
                        Text("Stored per clip; hardware/TFLite spectral suppressor pending", style = MaterialTheme.typography.labelSmall, color = StatusWarningAmber)
                    }
                    Switch(checked = noiseReduction, onCheckedChange = { noiseReduction = it })
                }
            }
        }
    }
}

// =====================================================================
// 3. TEXT & SUBTITLE TOOL WORKSPACE
// =====================================================================
@Composable
private fun TextToolWorkspace(
    project: VideoProject,
    selectedItem: TextOverlayItem?,
    onAddText: () -> Unit,
    onAddSubtitle: () -> Unit,
    onSelectItem: (String?) -> Unit,
    onApply: (TextOverlayItem) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    var draft by remember(selectedItem) { mutableStateOf(selectedItem) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = if (draft?.isSubtitle == true) "Subtitle Editor" else "Text & Title Studio",
            canApply = draft != null,
            onReset = if (draft != null && selectedItem != null) { { draft = selectedItem } } else null,
            onCancel = onCancel,
            onApply = if (draft != null) { { draft?.let(onApply) } } else null
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddText,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                    modifier = Modifier.testTag("text_add_title_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Text")
                }
                OutlinedButton(
                    onClick = onAddSubtitle,
                    modifier = Modifier.testTag("text_add_subtitle_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Subtitle")
                }
                if (draft != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete text", tint = StatusErrorRose)
                    }
                }
            }

            if (project.textOverlays.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    project.textOverlays.forEach { item ->
                        FilterChip(
                            selected = draft?.id == item.id,
                            onClick = { onSelectItem(item.id) },
                            label = { Text(item.text.take(16), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            val current = draft
            if (current == null) {
                EmptySelectionMessage("Tap Add Text or Add Subtitle above to create customizable on-screen titles and captions.")
            } else {
                OutlinedTextField(
                    value = current.text,
                    onValueChange = { draft = current.copy(text = it) },
                    label = { Text("Caption / Title Text") },
                    modifier = Modifier.fillMaxWidth().testTag("text_overlay_input")
                )

                Text("Font Family", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Space Grotesk", "Plus Jakarta Sans", "JetBrains Mono", "Serif").forEach { font ->
                        FilterChip(
                            selected = current.fontKey == font,
                            onClick = { draft = current.copy(fontKey = font) },
                            label = { Text(font) }
                        )
                    }
                }

                StudioLabeledSlider("Font Size", "${current.fontSizeSp.roundToInt()}sp", current.fontSizeSp, 12f..52f) {
                    draft = current.copy(fontSizeSp = it)
                }

                Text("Text Color & Background", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0xFFFFFFFF, 0xFF38BDF8, 0xFFFACC15, 0xFFF43F5E, 0xFF10B981, 0xFF000000).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (current.textColorHex == hex) 2.5.dp else 1.dp, if (current.textColorHex == hex) IceCyan else Color.White.copy(alpha = 0.4f), CircleShape)
                                .clickable { draft = current.copy(textColorHex = hex) }
                        )
                    }
                }

                StudioLabeledSlider("Outline Stroke", "${current.strokeWidth.roundToInt()}px", current.strokeWidth, 0f..6f) {
                    draft = current.copy(strokeWidth = it)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Drop Shadow", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = current.shadowEnabled, onCheckedChange = { draft = current.copy(shadowEnabled = it) })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Backdrop Box", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = current.backgroundColorHex != 0x00000000L,
                        onCheckedChange = { enabled ->
                            draft = current.copy(backgroundColorHex = if (enabled) 0x80000000L else 0x00000000L)
                        }
                    )
                }

                Text("Alignment", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextAlignmentOption.entries.forEach { align ->
                        FilterChip(
                            selected = current.alignment == align,
                            onClick = { draft = current.copy(alignment = align) },
                            label = { Text(align.label) }
                        )
                    }
                }

                StudioLabeledSlider("Position X", "${(current.posX * 100).roundToInt()}%", current.posX, 0.1f..0.9f) {
                    draft = current.copy(posX = it)
                }
                StudioLabeledSlider("Position Y", "${(current.posY * 100).roundToInt()}%", current.posY, 0.1f..0.9f) {
                    draft = current.copy(posY = it)
                }

                Text("Text Animation", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextAnimationType.entries.forEach { anim ->
                        FilterChip(
                            selected = current.animation == anim,
                            onClick = { draft = current.copy(animation = anim) },
                            label = { Text(anim.label) }
                        )
                    }
                }

                StudioLabeledSlider("Start Time", TimecodeFormatter.formatDurationBadge(current.startMs), current.startMs.toFloat(), 0f..60000f) {
                    draft = current.copy(startMs = it.roundToLong())
                }
                StudioLabeledSlider("Duration", "${(current.durationMs / 1000f).let { String.format("%.1fs", it) }}", current.durationMs.toFloat(), 500f..15000f) {
                    draft = current.copy(durationMs = it.roundToLong())
                }
            }
        }
    }
}

// =====================================================================
// 4. EFFECTS & COLOR GRADING WORKSPACE
// =====================================================================
@Composable
private fun EffectsToolWorkspace(
    clip: TimelineClip?,
    onApplyEffects: (ClipEffectsSpec) -> Unit,
    onCancel: () -> Unit
) {
    if (clip == null) {
        Column {
            PanelHeader(title = "Effects & Color Grade", canApply = false, onCancel = onCancel)
            EmptySelectionMessage("Select a video clip on V1 to apply filters, brightness, contrast, saturation, temperature, blur, or sharpen.")
        }
        return
    }

    var fx by remember(clip.id, clip.effects) { mutableStateOf(clip.effects) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Effects · ${clip.displayName}",
            subtitle = "Preset: ${fx.filterPreset.label}",
            onReset = { fx = ClipEffectsSpec() },
            onCancel = onCancel,
            onApply = { onApplyEffects(fx) }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Filter Presets (Media3 GPU + Export)", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = fx.filterPreset == preset,
                        onClick = { fx = fx.copy(filterPreset = preset) },
                        label = { Text(preset.label) },
                        leadingIcon = if (preset != FilterPreset.NONE) {
                            { Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null
                    )
                }
            }

            StudioLabeledSlider("Brightness", String.format("%+.2f", fx.brightness), fx.brightness, -0.5f..0.5f) {
                fx = fx.copy(brightness = it)
            }
            StudioLabeledSlider("Contrast", String.format("%.2fx", fx.contrast), fx.contrast, 0.4f..1.8f) {
                fx = fx.copy(contrast = it)
            }
            StudioLabeledSlider("Saturation", String.format("%.2fx", fx.saturation), fx.saturation, 0f..2.0f) {
                fx = fx.copy(saturation = it)
            }
            StudioLabeledSlider("Color Temperature", String.format("%+.2f", fx.temperature), fx.temperature, -0.6f..0.6f) {
                fx = fx.copy(temperature = it)
            }
            StudioLabeledSlider("Blur (Live Preview)", "${fx.blurRadius.roundToInt()}dp", fx.blurRadius, 0f..20f) {
                fx = fx.copy(blurRadius = it)
            }
            StudioLabeledSlider("Sharpen (Metadata Spec)", "${(fx.sharpen * 100).roundToInt()}%", fx.sharpen, 0f..1f) {
                fx = fx.copy(sharpen = it)
            }
        }
    }
}

// =====================================================================
// 5. OVERLAY WORKSPACE
// =====================================================================
@Composable
private fun OverlayToolWorkspace(
    project: VideoProject,
    selectedOverlay: MediaOverlayItem?,
    onImportOverlay: (Uri, MediaAssetType) -> Unit,
    onSelectOverlay: (String?) -> Unit,
    onApply: (MediaOverlayItem) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    var pendingType by remember { mutableStateOf(MediaAssetType.IMAGE) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImportOverlay(uri, pendingType)
    }

    var draft by remember(selectedOverlay) { mutableStateOf(selectedOverlay) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Overlay & PiP (V2)",
            canApply = draft != null,
            onReset = if (draft != null && selectedOverlay != null) {
                { draft = selectedOverlay.copy(posX = 0.5f, posY = 0.5f, scale = 0.45f, rotationDegrees = 0f, opacity = 1f, maskShape = OverlayMaskShape.NONE, chromaKeyEnabled = false) }
            } else null,
            onCancel = onCancel,
            onApply = if (draft != null) { { draft?.let(onApply) } } else null
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        pendingType = MediaAssetType.IMAGE
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Image")
                }
                OutlinedButton(
                    onClick = {
                        pendingType = MediaAssetType.VIDEO
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                ) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Video")
                }
                if (draft != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete overlay", tint = StatusErrorRose)
                    }
                }
            }

            if (project.mediaOverlays.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    project.mediaOverlays.forEach { item ->
                        FilterChip(
                            selected = draft?.id == item.id,
                            onClick = { onSelectOverlay(item.id) },
                            label = { Text(item.displayName.take(18), maxLines = 1) }
                        )
                    }
                }
            }

            val current = draft
            if (current == null) {
                EmptySelectionMessage("Import an overlay image or PiP video onto V2 to position, scale, rotate, mask, and blend.")
            } else {
                StudioLabeledSlider("Position X", "${(current.posX * 100).roundToInt()}%", current.posX, 0.1f..0.9f) {
                    draft = current.copy(posX = it)
                }
                StudioLabeledSlider("Position Y", "${(current.posY * 100).roundToInt()}%", current.posY, 0.1f..0.9f) {
                    draft = current.copy(posY = it)
                }
                StudioLabeledSlider("Scale", String.format("%.2fx", current.scale), current.scale, 0.15f..1.35f) {
                    draft = current.copy(scale = it)
                }
                StudioLabeledSlider("Rotation", "${current.rotationDegrees.roundToInt()}°", current.rotationDegrees, -180f..180f) {
                    draft = current.copy(rotationDegrees = it)
                }
                StudioLabeledSlider("Opacity", "${(current.opacity * 100).roundToInt()}%", current.opacity, 0.05f..1f) {
                    draft = current.copy(opacity = it)
                }

                Text("Mask Shape", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OverlayMaskShape.entries.forEach { shape ->
                        FilterChip(
                            selected = current.maskShape == shape,
                            onClick = { draft = current.copy(maskShape = shape) },
                            label = { Text(shape.label) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chroma Key (GL Shader Pending)", style = MaterialTheme.typography.bodyMedium)
                        Text("Stores key color & threshold; live alpha keying requires custom GLSL shader", style = MaterialTheme.typography.labelSmall, color = StatusWarningAmber)
                    }
                    Switch(checked = current.chromaKeyEnabled, onCheckedChange = { draft = current.copy(chromaKeyEnabled = it) })
                }

                StudioLabeledSlider("Start Time", TimecodeFormatter.formatDurationBadge(current.startMs), current.startMs.toFloat(), 0f..60000f) {
                    draft = current.copy(startMs = it.roundToLong())
                }
                StudioLabeledSlider("Duration", "${(current.durationMs / 1000f).let { String.format("%.1fs", it) }}", current.durationMs.toFloat(), 500f..15000f) {
                    draft = current.copy(durationMs = it.roundToLong())
                }
            }
        }
    }
}

// =====================================================================
// 6. ANIMATION KEYFRAME WORKSPACE
// =====================================================================
@Composable
private fun AnimationToolWorkspace(
    clip: TimelineClip?,
    playheadMs: Long,
    onSaveKeyframe: (posX: Float, posY: Float, scale: Float, rot: Float, opacity: Float) -> Unit,
    onDeleteKeyframe: (String) -> Unit,
    onResetAll: () -> Unit,
    onCancel: () -> Unit
) {
    if (clip == null) {
        Column {
            PanelHeader(title = "Keyframe Animation", canApply = false, onCancel = onCancel)
            EmptySelectionMessage("Select a video clip on V1 to animate Position, Scale, Rotation, and Opacity over time.")
        }
        return
    }

    val interpolated = remember(clip, playheadMs) { TimelineMath.interpolateKeyframes(clip, playheadMs) }
    var posX by remember(clip.id, playheadMs) { mutableFloatStateOf(interpolated.posX) }
    var posY by remember(clip.id, playheadMs) { mutableFloatStateOf(interpolated.posY) }
    var scale by remember(clip.id, playheadMs) { mutableFloatStateOf(interpolated.scale) }
    var rot by remember(clip.id, playheadMs) { mutableFloatStateOf(interpolated.rotationDegrees) }
    var opacity by remember(clip.id, playheadMs) { mutableFloatStateOf(interpolated.opacity) }

    val offsetInClip = (playheadMs - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Animate · ${clip.displayName}",
            subtitle = "Offset ${offsetInClip}ms · ${clip.keyframes.size} keyframe(s)",
            onReset = onResetAll,
            onCancel = onCancel,
            onApply = { onSaveKeyframe(posX, posY, scale, rot, opacity) }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onSaveKeyframe(posX, posY, scale, rot, opacity) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                    modifier = Modifier.testTag("add_keyframe_button")
                ) {
                    Text("+ Set Keyframe @ ${offsetInClip}ms")
                }
            }

            if (clip.keyframes.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    clip.keyframes.forEach { kf ->
                        FilterChip(
                            selected = kotlin.math.abs(kf.offsetMs - offsetInClip) < 150L,
                            onClick = {
                                posX = kf.posX
                                posY = kf.posY
                                scale = kf.scale
                                rot = kf.rotationDegrees
                                opacity = kf.opacity
                            },
                            label = { Text("${kf.offsetMs}ms") },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove keyframe",
                                    modifier = Modifier.size(14.dp).clickable { onDeleteKeyframe(kf.id) }
                                )
                            }
                        )
                    }
                }
            }

            StudioLabeledSlider("Position X", "${(posX * 100).roundToInt()}%", posX, 0.1f..0.9f) { posX = it }
            StudioLabeledSlider("Position Y", "${(posY * 100).roundToInt()}%", posY, 0.1f..0.9f) { posY = it }
            StudioLabeledSlider("Scale", String.format("%.2fx", scale), scale, 0.4f..2.2f) { scale = it }
            StudioLabeledSlider("Rotation", "${rot.roundToInt()}°", rot, -180f..180f) { rot = it }
            StudioLabeledSlider("Opacity", "${(opacity * 100).roundToInt()}%", opacity, 0f..1f) { opacity = it }
        }
    }
}

// =====================================================================
// 7. TRANSITIONS WORKSPACE
// =====================================================================
@Composable
private fun TransitionsToolWorkspace(
    clip: TimelineClip?,
    onApply: (TransitionSpec) -> Unit,
    onCancel: () -> Unit
) {
    if (clip == null) {
        Column {
            PanelHeader(title = "Transitions", canApply = false, onCancel = onCancel)
            EmptySelectionMessage("Select a video clip on V1 to configure its entry transition (Fade, Dissolve, Slide, Zoom).")
        }
        return
    }

    var type by remember(clip.id, clip.transitionIn) { mutableStateOf(clip.transitionIn.type) }
    var durationMs by remember(clip.id, clip.transitionIn) { mutableFloatStateOf(clip.transitionIn.durationMs.toFloat()) }

    Column(modifier = Modifier.fillMaxWidth()) {
        PanelHeader(
            title = "Transition In · ${clip.displayName}",
            subtitle = "${type.label} (${durationMs.roundToLong()}ms)",
            onReset = {
                type = TransitionType.NONE
                durationMs = 500f
            },
            onCancel = onCancel,
            onApply = { onApply(TransitionSpec(type = type, durationMs = durationMs.roundToLong())) }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Transition Style (Live Preview)", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TransitionType.entries.forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = { type = option },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCobalt.copy(alpha = 0.28f),
                            selectedLabelColor = IceCyan
                        )
                    )
                }
            }
            StudioLabeledSlider("Duration", "${durationMs.roundToLong()}ms", durationMs, 200f..2000f) {
                durationMs = it
            }
        }
    }
}
