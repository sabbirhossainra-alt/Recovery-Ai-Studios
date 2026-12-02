package com.example.feature.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.media.ExportResolution
import com.example.core.media.ExportState
import com.example.core.model.MediaAssetType
import com.example.core.model.MediaOverlayItem
import com.example.core.model.OverlayMaskShape
import com.example.core.model.TextAlignmentOption
import com.example.core.model.TextAnimationType
import com.example.core.model.TextOverlayItem
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineMath
import com.example.core.model.TransitionType
import com.example.core.model.VideoProject
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.JetBrainsMonoFamily
import com.example.core.ui.theme.PlusJakartaSansFamily
import com.example.core.ui.theme.SpaceGroteskFamily
import com.example.core.ui.theme.StatusErrorRose
import com.example.core.ui.theme.StatusReadyEmerald
import com.example.core.ui.theme.StatusWarningAmber
import com.example.core.ui.theme.StudioBorderStrong
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioSurfaceElevated
import com.example.core.ui.theme.StudioTextMuted
import com.example.core.ui.theme.StudioTextSecondary
import java.io.File
import kotlin.math.roundToInt

/**
 * Computes graphics transformations (keyframes, transition-in, freeze frame, blur)
 * and renders active V2 media overlays & T1/T2 text/subtitle overlays over the PlayerView.
 */
@Composable
fun EditorPreviewStageOverlay(
    project: VideoProject,
    currentTimelineMs: Long,
    activeVideoClip: TimelineClip?,
    selectedTextOverlayId: String?,
    selectedMediaOverlayId: String?,
    onSelectTextOverlay: (String) -> Unit,
    onSelectMediaOverlay: (String) -> Unit,
    videoSurfaceContent: @Composable (Modifier) -> Unit
) {
    val clip = activeVideoClip ?: project.videoClips.firstOrNull {
        currentTimelineMs in it.timelineStartMs..it.timelineEndMs
    }

    val v2Muted = project.tracks.firstOrNull { it.id == "track_v2" }?.isMuted == true
    val t1Muted = project.tracks.firstOrNull { it.id == "track_t1" }?.isMuted == true
    val t2Muted = project.tracks.firstOrNull { it.id == "track_t2" }?.isMuted == true

    val activeOverlays = project.mediaOverlays.filter {
        !v2Muted && currentTimelineMs in it.startMs..it.endMs
    }
    val activeTexts = project.textOverlays.filter { item ->
        val trackMuted = if (item.isSubtitle) t1Muted else t2Muted
        !trackMuted && currentTimelineMs in item.startMs..item.endMs
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Compute active transition progress and interpolated keyframe transform
        var transAlpha = 1f
        var transShiftX = 0f
        var transScale = 1f
        var kfAlpha = 1f
        var kfShiftX = 0f
        var kfShiftY = 0f
        var kfScale = 1f
        var kfRot = 0f
        var blurDp = 0f

        if (clip != null) {
            blurDp = clip.effects.blurRadius.coerceIn(0f, 24f)
            val elapsed = (currentTimelineMs - clip.timelineStartMs).coerceAtLeast(0L)
            val transDur = clip.transitionIn.durationMs.coerceAtLeast(100L)
            if (clip.transitionIn.type != TransitionType.NONE && elapsed < transDur) {
                val p = (elapsed.toFloat() / transDur.toFloat()).coerceIn(0f, 1f)
                when (clip.transitionIn.type) {
                    TransitionType.NONE -> Unit
                    TransitionType.FADE, TransitionType.DISSOLVE -> transAlpha = p
                    TransitionType.SLIDE_LEFT -> transShiftX = stageW * (1f - p)
                    TransitionType.SLIDE_RIGHT -> transShiftX = -stageW * (1f - p)
                    TransitionType.ZOOM_IN -> {
                        transScale = 0.72f + 0.28f * p
                        transAlpha = (0.3f + 0.7f * p).coerceIn(0f, 1f)
                    }
                }
            }
            if (clip.keyframes.isNotEmpty()) {
                val kf = TimelineMath.interpolateKeyframes(clip, currentTimelineMs)
                kfAlpha = kf.opacity.coerceIn(0f, 1f)
                kfShiftX = (kf.posX - 0.5f) * stageW
                kfShiftY = (kf.posY - 0.5f) * stageH
                kfScale = kf.scale.coerceIn(0.2f, 3f)
                kfRot = kf.rotationDegrees
            }
        }

        val videoModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (transAlpha * kfAlpha).coerceIn(0f, 1f)
                translationX = transShiftX + kfShiftX
                translationY = kfShiftY
                scaleX = transScale * kfScale
                scaleY = transScale * kfScale
                rotationZ = kfRot
            }
            .let { mod ->
                if (blurDp > 0.2f) mod.blur(blurDp.dp) else mod
            }

        videoSurfaceContent(videoModifier)

        // Crisp still display for Freeze Frame segments
        if (clip != null && clip.isFreezeFrame && !clip.thumbnailPath.isNullOrBlank() && File(clip.thumbnailPath).exists()) {
            AsyncImage(
                model = File(clip.thumbnailPath),
                contentDescription = "Freeze frame preview",
                contentScale = ContentScale.Fit,
                modifier = videoModifier
            )
        }

        // Render active Media Overlays (V2)
        activeOverlays.forEach { item ->
            MediaOverlayPreviewLayer(
                item = item,
                stageW = stageW,
                stageH = stageH,
                isSelected = item.id == selectedMediaOverlayId,
                onClick = { onSelectMediaOverlay(item.id) }
            )
        }

        // Render active Text & Subtitle Overlays (T1 / T2)
        activeTexts.forEach { item ->
            TextOverlayPreviewLayer(
                item = item,
                currentTimelineMs = currentTimelineMs,
                stageW = stageW,
                stageH = stageH,
                isSelected = item.id == selectedTextOverlayId,
                onClick = { onSelectTextOverlay(item.id) }
            )
        }

        // Honest live preview notices for clip attributes needing specialized decoders
        if (clip != null && (clip.isReversed || clip.effects.sharpen > 0.05f)) {
            val badgeText = buildList {
                if (clip.isReversed) add("Reverse: metadata queued (no real-time GOP reverse)")
                if (clip.effects.sharpen > 0.05f) add("Sharpen slider saved")
            }.joinToString(" · ")
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(6.dp),
                color = StudioObsidian.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, StatusWarningAmber.copy(alpha = 0.5f))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusWarningAmber,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun MediaOverlayPreviewLayer(
    item: MediaOverlayItem,
    stageW: Float,
    stageH: Float,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val boxSizePx = minOf(stageW, stageH) * item.scale.coerceIn(0.15f, 1.5f)
    val boxSizeDp = with(density) { boxSizePx.toDp() }
    val offsetX = (item.posX * stageW - boxSizePx / 2f).roundToInt()
    val offsetY = (item.posY * stageH - boxSizePx / 2f).roundToInt()

    val maskShape = when (item.maskShape) {
        OverlayMaskShape.NONE -> RectangleShape
        OverlayMaskShape.CIRCLE -> CircleShape
        OverlayMaskShape.ROUNDED -> RoundedCornerShape(16.dp)
        OverlayMaskShape.RECTANGLE -> RoundedCornerShape(4.dp)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(boxSizeDp)
            .graphicsLayer {
                rotationZ = item.rotationDegrees
                alpha = item.opacity.coerceIn(0f, 1f)
            }
            .clip(maskShape)
            .then(
                if (isSelected) Modifier.border(2.dp, IceCyan, maskShape)
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = Uri.parse(item.sourceUri),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.mediaType == MediaAssetType.VIDEO) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp),
                shape = RoundedCornerShape(4.dp),
                color = StudioObsidian.copy(alpha = 0.78f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = IceCyan, modifier = Modifier.size(10.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("PiP", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
        if (item.chromaKeyEnabled) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                shape = RoundedCornerShape(4.dp),
                color = StatusWarningAmber.copy(alpha = 0.85f)
            ) {
                Text(
                    text = "Chroma Key Pending Shader",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun TextOverlayPreviewLayer(
    item: TextOverlayItem,
    currentTimelineMs: Long,
    stageW: Float,
    stageH: Float,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val elapsed = (currentTimelineMs - item.startMs).coerceAtLeast(0L)
    val animWindowMs = 600f
    val animP = (elapsed.toFloat() / animWindowMs).coerceIn(0f, 1f)

    var alphaMod = 1f
    var shiftY = 0f
    var scaleMod = 1f
    var displayText = item.text

    when (item.animation) {
        TextAnimationType.NONE -> Unit
        TextAnimationType.FADE_IN -> alphaMod = animP
        TextAnimationType.SLIDE_UP -> {
            alphaMod = animP
            shiftY = 24f * (1f - animP)
        }
        TextAnimationType.SCALE_POP -> {
            scaleMod = 0.65f + 0.35f * animP
            alphaMod = animP
        }
        TextAnimationType.TYPEWRITER -> {
            val charCount = (item.text.length * (elapsed.toFloat() / (item.durationMs.coerceAtLeast(800L) * 0.65f)))
                .toInt()
                .coerceIn(1, item.text.length.coerceAtLeast(1))
            displayText = item.text.take(charCount)
        }
    }

    val fontFamily = when (item.fontKey) {
        "Space Grotesk" -> SpaceGroteskFamily
        "Plus Jakarta Sans" -> PlusJakartaSansFamily
        "JetBrains Mono" -> JetBrainsMonoFamily
        else -> FontFamily.Serif
    }

    val textAlign = when (item.alignment) {
        TextAlignmentOption.LEFT -> TextAlign.Start
        TextAlignmentOption.CENTER -> TextAlign.Center
        TextAlignmentOption.RIGHT -> TextAlign.End
    }

    val density = LocalDensity.current
    val xDp = with(density) { (item.posX.coerceIn(0.08f, 0.92f) * stageW).toDp() }
    val yDp = with(density) { (item.posY.coerceIn(0.08f, 0.92f) * stageH).toDp() }

    Box(
        modifier = Modifier
            .offset(x = (xDp - 120.dp).coerceAtLeast(4.dp), y = (yDp - 24.dp).coerceAtLeast(4.dp))
            .width(240.dp)
            .graphicsLayer {
                alpha = alphaMod
                translationY = shiftY
                scaleX = scaleMod
                scaleY = scaleMod
            }
            .clip(RoundedCornerShape(6.dp))
            .background(Color(item.backgroundColorHex))
            .then(
                if (isSelected) Modifier.border(1.5.dp, IceCyan, RoundedCornerShape(6.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = when (item.alignment) {
            TextAlignmentOption.LEFT -> Alignment.CenterStart
            TextAlignmentOption.CENTER -> Alignment.Center
            TextAlignmentOption.RIGHT -> Alignment.CenterEnd
        }
    ) {
        Box {
            if (item.strokeWidth > 0.2f) {
                Text(
                    text = displayText,
                    textAlign = textAlign,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = item.fontSizeSp.sp,
                        drawStyle = Stroke(
                            width = item.strokeWidth * 2f,
                            join = StrokeJoin.Round
                        ),
                        color = Color(item.strokeColorHex)
                    )
                )
            }
            Text(
                text = displayText,
                textAlign = textAlign,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = item.fontSizeSp.sp,
                    color = Color(item.textColorHex),
                    shadow = if (item.shadowEnabled) {
                        Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(2f, 2f), blurRadius = 6f)
                    } else null
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    project: VideoProject,
    exportState: ExportState,
    onStartExport: (ExportResolution) -> Unit,
    onCancelExport: () -> Unit,
    onSaveExportToUri: (File, Uri) -> Unit,
    onResetExportState: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedResolution by remember { mutableStateOf(ExportResolution.FHD_1080P) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        val src = pendingSaveFile
        if (uri != null && src != null) {
            onSaveExportToUri(src, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("export_sheet_container"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Export Video (Media3 Transformer)", style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ElectricCobalt.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, ElectricCobaltBright.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "MP4 H.264/AAC",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Sequence: \"${project.title}\" · ${project.videoClips.size} V1 clip(s) · ${TimecodeFormatter.formatDurationBadge(project.totalDurationMs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioGraphite,
                border = BorderStroke(1.dp, StudioBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = IceCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Renders V1 trimmed clips, crops, rotations, flips, brightness/contrast/HSL color grades, target resolution, and unmuted audio tracks. Live Compose overlays (text, PiP images, blur, dissolve transitions, keyframes) are preview-only in this release.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTextSecondary
                    )
                }
            }

            when (exportState) {
                is ExportState.Idle -> {
                    Text("Output Resolution", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = selectedResolution == res,
                                onClick = { selectedResolution = res },
                                label = { Text(res.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCobalt.copy(alpha = 0.3f),
                                    selectedLabelColor = IceCyan
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = { onStartExport(selectedResolution) },
                        enabled = project.videoClips.any { it.trackId == "track_v1" },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_real_export_button")
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Render MP4 (${selectedResolution.label})")
                    }
                }

                is ExportState.Exporting -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Encoding MP4… ${exportState.progressPercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceCyan
                        )
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricCobaltBright,
                            trackColor = StudioBorderSubtle
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Cancel Export", color = StatusErrorRose)
                        }
                    }
                }

                is ExportState.Completed -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusReadyEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusReadyEmerald.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusReadyEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Export Complete", style = MaterialTheme.typography.titleMedium, color = StatusReadyEmerald)
                                Text(
                                    text = "${exportState.outputFile.name} (${TimecodeFormatter.formatFileSize(exportState.fileSizeBytes)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                pendingSaveFile = exportState.outputFile
                                val safeName = project.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "RecoveryCut" }
                                saveMp4Launcher.launch("${safeName}.mp4")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Device")
                        }
                        OutlinedButton(
                            onClick = onResetExportState,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("New Export")
                        }
                    }
                }

                is ExportState.Failed -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorRose.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusErrorRose.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = StatusErrorRose)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Export Failed", style = MaterialTheme.typography.titleMedium, color = StatusErrorRose)
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onResetExportState) { Text("Back") }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
