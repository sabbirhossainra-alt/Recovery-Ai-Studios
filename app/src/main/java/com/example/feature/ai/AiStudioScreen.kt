package com.example.feature.ai

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.ai.MovieSceneIndexItem
import com.example.core.ai.NarrationSegment
import com.example.core.ai.SmartClipSuggestion
import com.example.core.ai.SuggestionStatus
import com.example.core.ui.StudioStatusPill
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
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
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun AiStudioScreen(
    viewModel: AiStudioViewModel,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var replaceTargetSuggestion by remember { mutableStateOf<SmartClipSuggestion?>(null) }
    var editingSegment by remember { mutableStateOf<NarrationSegment?>(null) }

    val moviePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importMovie(uri)
    }

    val voiceoverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importVoiceover(uri)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .testTag("ai_studio_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Studio Header Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = StudioGraphite,
                    border = BorderStroke(1.dp, StudioBorderStrong)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = IceCyan)
                                Text("AI Smart Cut Studio", style = MaterialTheme.typography.headlineSmall)
                            }
                            StudioStatusPill("GEMINI 3.8 FLASH", IceCyan)
                        }

                        Text(
                            text = "Analyze voiceover speech and movie scenes, semantically match narration to visual moments, review every proposed clip, and assemble directly onto your timeline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )

                        if (uiState.projects.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Project:", style = MaterialTheme.typography.labelMedium, color = StudioTextMuted)
                                uiState.projects.forEach { proj ->
                                    FilterChip(
                                        selected = uiState.selectedProject?.id == proj.id,
                                        onClick = { viewModel.selectProject(proj.id) },
                                        label = { Text(proj.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElectricCobalt.copy(alpha = 0.28f),
                                            selectedLabelColor = IceCyan
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Honest Error / Status Banner
            if (!uiState.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("ai_error_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorRose.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusErrorRose.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = StatusErrorRose)
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearMessages) {
                                Text("Dismiss", color = IceCyan)
                            }
                        }
                    }
                }
            } else if (!uiState.statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = StatusReadyEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusReadyEmerald.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = uiState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusReadyEmerald,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // STEP 1: Import Movie
            item {
                AiStepCard(
                    stepNumber = "STEP 1",
                    title = "Import Source Movie",
                    subtitle = "Reads duration & metadata in-place without duplicating large movie files.",
                    isDone = uiState.movieAsset != null
                ) {
                    val movie = uiState.movieAsset
                    if (movie != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioObsidian),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!movie.thumbnailPath.isNullOrBlank() && File(movie.thumbnailPath).exists()) {
                                    AsyncImage(
                                        model = File(movie.thumbnailPath),
                                        contentDescription = "Movie thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.Movie, contentDescription = null, tint = IceCyan)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(movie.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${TimecodeFormatter.formatDurationBadge(movie.durationMs)} · ${movie.width}x${movie.height} · ${TimecodeFormatter.formatFileSize(movie.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            moviePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        enabled = !uiState.isImportingMovie,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("ai_import_movie_button")
                    ) {
                        if (uiState.isImportingMovie) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (movie == null) "Select Movie / Video" else "Replace Source Movie")
                        }
                    }
                }
            }

            // STEP 2: Import Voiceover & Transcribe Speech
            item {
                AiStepCard(
                    stepNumber = "STEP 2",
                    title = "Voiceover Analysis & Transcription",
                    subtitle = "Generates waveform, detects speech intervals vs silence, and transcribes narration via Gemini.",
                    isDone = uiState.narrationSegments.isNotEmpty()
                ) {
                    val voice = uiState.voiceoverAsset
                    if (voice != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${voice.displayName} (${TimecodeFormatter.formatDurationBadge(voice.durationMs)})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = StudioObsidian,
                                border = BorderStroke(1.dp, StudioBorderSubtle),
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    val peaks = voice.waveformPeaks.ifEmpty { List(28) { 0.35f } }
                                    val barW = (size.width / peaks.size.coerceAtLeast(1)).coerceAtLeast(2f)
                                    val mid = size.height / 2f
                                    peaks.forEachIndexed { idx, amp ->
                                        val x = idx * barW + barW * 0.4f
                                        val h = (size.height * 0.44f) * amp.coerceIn(0.08f, 1f)
                                        drawLine(StatusReadyEmerald, Offset(x, mid - h), Offset(x, mid + h), strokeWidth = (barW * 0.5f).coerceIn(2f, 5f))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { voiceoverPicker.launch(arrayOf("audio/*")) },
                            enabled = !uiState.isImportingVoiceover,
                            modifier = Modifier.weight(1f).height(46.dp).testTag("ai_import_voiceover_button")
                        ) {
                            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (voice == null) "Import Audio" else "Change Audio")
                        }
                        Button(
                            onClick = viewModel::transcribeVoiceoverWithGemini,
                            enabled = voice != null && !uiState.isTranscribing,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            modifier = Modifier.weight(1f).height(46.dp).testTag("ai_transcribe_button")
                        ) {
                            if (uiState.isTranscribing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Transcribe AI")
                            }
                        }
                    }

                    if (voice != null && uiState.narrationSegments.isEmpty()) {
                        OutlinedButton(
                            onClick = viewModel::analyzeExistingVoiceoverSpeech,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Detect Speech Intervals Locally")
                        }
                    }

                    if (uiState.narrationSegments.isNotEmpty()) {
                        Text(
                            text = "Timestamped Narration Segments (${uiState.narrationSegments.size}) — tap any to edit text:",
                            style = MaterialTheme.typography.labelMedium,
                            color = IceCyan
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.narrationSegments.forEach { seg ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { editingSegment = seg },
                                    shape = RoundedCornerShape(8.dp),
                                    color = StudioGraphiteDeep,
                                    border = BorderStroke(1.dp, StudioBorderSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${TimecodeFormatter.formatDurationBadge(seg.startMs)}–${TimecodeFormatter.formatDurationBadge(seg.endMs)}",
                                            style = TimecodeTextStyle,
                                            color = IceCyan
                                        )
                                        Text(
                                            text = seg.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // STEP 3: Analyze Movie Scenes
            item {
                AiStepCard(
                    stepNumber = "STEP 3",
                    title = "Analyze Movie Scenes",
                    subtitle = "Extracts downscaled scene frames on-device and builds a searchable visual scene index with Gemini Vision.",
                    isDone = uiState.scenes.isNotEmpty()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.analyzeMovieScenes(enrichWithGemini = true) },
                            enabled = uiState.movieAsset != null && !uiState.isAnalyzingScenes,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            modifier = Modifier.weight(1f).height(46.dp).testTag("ai_analyze_scenes_button")
                        ) {
                            if (uiState.isAnalyzingScenes) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.MovieFilter, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Analyze Scenes + Vision AI")
                            }
                        }
                    }

                    if (uiState.scenes.isNotEmpty()) {
                        OutlinedTextField(
                            value = uiState.sceneSearchQuery,
                            onValueChange = viewModel::updateSceneSearchQuery,
                            label = { Text("Search scene index (mood, object, action…)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ai_scene_search_input")
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(uiState.filteredScenes, key = { it.id }) { scene ->
                                SceneIndexCard(scene = scene)
                            }
                        }
                    }
                }
            }

            // STEP 4 & 5: Semantic Matching & Smart Clip Proposals
            item {
                AiStepCard(
                    stepNumber = "STEP 4–5",
                    title = "Semantic Scene Matching & Cut Pacing",
                    subtitle = "Matches narration meaning, timestamps, and continuity to flexible ~3–4s or scene-boundary clips.",
                    isDone = uiState.suggestions.isNotEmpty()
                ) {
                    Button(
                        onClick = viewModel::generateSmartCutProposals,
                        enabled = uiState.narrationSegments.isNotEmpty() && uiState.scenes.isNotEmpty() && !uiState.isMatching,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_generate_cuts_button")
                    ) {
                        if (uiState.isMatching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Matching Narration to Scenes…")
                        } else {
                            Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Smart Cut Proposals")
                        }
                    }
                }
            }

            // STEP 6: Review Proposed Clips
            if (uiState.suggestions.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Step 6 · Review Proposed Clips", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${uiState.acceptedSuggestions.size} accepted of ${uiState.suggestions.size} proposed",
                                style = MaterialTheme.typography.bodySmall,
                                color = IceCyan
                            )
                        }
                        OutlinedButton(
                            onClick = viewModel::acceptAllSuggestions,
                            modifier = Modifier.testTag("ai_accept_all_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Accept All")
                        }
                    }
                }

                items(uiState.suggestions, key = { it.id }) { suggestion ->
                    val maxDur = uiState.movieAsset?.durationMs ?: 60_000L
                    SmartCutSuggestionCard(
                        suggestion = suggestion,
                        maxMovieDurationMs = maxDur,
                        isPreviewing = uiState.previewingSuggestionId == suggestion.id,
                        isRegenerating = uiState.regeneratingSuggestionId == suggestion.id,
                        onTogglePreview = { viewModel.togglePreviewSuggestion(suggestion.id) },
                        onAccept = { viewModel.setSuggestionStatus(suggestion.id, SuggestionStatus.ACCEPTED) },
                        onReject = { viewModel.setSuggestionStatus(suggestion.id, SuggestionStatus.REJECTED) },
                        onReplace = { replaceTargetSuggestion = suggestion },
                        onRegenerate = { viewModel.regenerateSuggestion(suggestion.id) },
                        onAdjustRange = { start, end -> viewModel.adjustSuggestionTiming(suggestion.id, start, end) }
                    )
                }

                // STEP 7: Assemble into Real Timeline
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = StudioGraphite,
                        border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Step 7 · Timeline Assembly", style = MaterialTheme.typography.titleMedium, color = IceCyan)
                            Text(
                                text = "Places ${uiState.acceptedSuggestions.size} accepted clip(s) sequentially onto Track V1 and syncs narration on Track A1 so you can refine transitions, effects, subtitles, and export.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                            Button(
                                onClick = {
                                    viewModel.assembleAcceptedIntoTimeline(onAssembled = onOpenProject)
                                },
                                enabled = uiState.acceptedSuggestions.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusReadyEmerald),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ai_assemble_timeline_button")
                            ) {
                                Icon(Icons.Filled.Timeline, contentDescription = null, tint = Color.Black)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Assemble ${uiState.acceptedSuggestions.size} Clips into Editor",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // Scene Replacement Dialog
    replaceTargetSuggestion?.let { target ->
        AlertDialog(
            onDismissRequest = { replaceTargetSuggestion = null },
            containerColor = StudioSurfaceElevated,
            title = { Text("Replace Clip With Scene") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.scenes, key = { it.id }) { scene ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.replaceSuggestionWithScene(target.id, scene)
                                    replaceTargetSuggestion = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioGraphite,
                            border = BorderStroke(1.dp, StudioBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!scene.thumbnailPath.isNullOrBlank() && File(scene.thumbnailPath).exists()) {
                                    AsyncImage(
                                        model = File(scene.thumbnailPath),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(60.dp, 38.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Scene ${scene.index + 1} · ${TimecodeFormatter.formatDurationBadge(scene.startMs)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = IceCyan
                                    )
                                    Text(scene.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { replaceTargetSuggestion = null }) { Text("Close") }
            }
        )
    }

    // Manual Narration Segment Editor Dialog
    editingSegment?.let { seg ->
        var draftText by remember(seg.id) { mutableStateOf(seg.text) }
        AlertDialog(
            onDismissRequest = { editingSegment = null },
            containerColor = StudioSurfaceElevated,
            title = { Text("Edit Narration Transcript") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${TimecodeFormatter.formatDurationBadge(seg.startMs)} – ${TimecodeFormatter.formatDurationBadge(seg.endMs)}",
                        style = TimecodeTextStyle,
                        color = IceCyan
                    )
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        label = { Text("Spoken Sentence") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateNarrationSegmentText(seg.id, draftText)
                        editingSegment = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AiStepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    isDone: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = StudioGraphite,
        border = BorderStroke(1.dp, if (isDone) StatusReadyEmerald.copy(alpha = 0.45f) else StudioBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stepNumber, style = MaterialTheme.typography.labelSmall, color = IceCyan)
                StudioStatusPill(
                    label = if (isDone) "READY" else "PENDING",
                    accentColor = if (isDone) StatusReadyEmerald else StatusWarningAmber
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
            content()
        }
    }
}

@Composable
private fun SceneIndexCard(scene: MovieSceneIndexItem) {
    Surface(
        modifier = Modifier.width(190.dp),
        shape = RoundedCornerShape(10.dp),
        color = StudioGraphiteDeep,
        border = BorderStroke(1.dp, StudioBorderSubtle)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(StudioObsidian)
            ) {
                if (!scene.thumbnailPath.isNullOrBlank() && File(scene.thumbnailPath).exists()) {
                    AsyncImage(
                        model = File(scene.thumbnailPath),
                        contentDescription = "Scene ${scene.index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = StudioObsidian.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = "${TimecodeFormatter.formatDurationBadge(scene.startMs)}–${TimecodeFormatter.formatDurationBadge(scene.endMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Scene ${scene.index + 1}", style = MaterialTheme.typography.labelLarge, color = IceCyan)
                    if (scene.emotionalTone.isNotBlank()) {
                        Text(scene.emotionalTone, style = MaterialTheme.typography.labelSmall, color = StudioTextMuted)
                    }
                }
                Text(scene.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (scene.tags.isNotEmpty()) {
                    Text(
                        text = scene.tags.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartCutSuggestionCard(
    suggestion: SmartClipSuggestion,
    maxMovieDurationMs: Long,
    isPreviewing: Boolean,
    isRegenerating: Boolean,
    onTogglePreview: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onReplace: () -> Unit,
    onRegenerate: () -> Unit,
    onAdjustRange: (Long, Long) -> Unit
) {
    val borderColor = when (suggestion.status) {
        SuggestionStatus.ACCEPTED -> StatusReadyEmerald
        SuggestionStatus.REJECTED -> StatusErrorRose.copy(alpha = 0.6f)
        SuggestionStatus.PENDING -> StudioBorderStrong
    }

    Surface(
        modifier = Modifier.fillMaxWidth().testTag("suggestion_card_${suggestion.id}"),
        shape = MaterialTheme.shapes.large,
        color = StudioGraphite,
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StudioStatusPill(
                        label = "${(suggestion.relevanceScore * 100).roundToInt()}% MATCH",
                        accentColor = IceCyan
                    )
                    Text(
                        text = "${TimecodeFormatter.formatDurationBadge(suggestion.sourceStartMs)}–${TimecodeFormatter.formatDurationBadge(suggestion.sourceEndMs)} (${String.format("%.1fs", suggestion.suggestedDurationMs / 1000f)})",
                        style = TimecodeTextStyle,
                        color = Color.White
                    )
                }
                StudioStatusPill(
                    label = suggestion.status.name,
                    accentColor = when (suggestion.status) {
                        SuggestionStatus.ACCEPTED -> StatusReadyEmerald
                        SuggestionStatus.REJECTED -> StatusErrorRose
                        SuggestionStatus.PENDING -> StatusWarningAmber
                    }
                )
            }

            // Narration & Editorial Reason
            Text(
                text = "Narration: \"${suggestion.narrationText}\"",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White
            )
            Text(
                text = "AI Reason: ${suggestion.reason}",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextSecondary
            )

            // Inline Clipped ExoPlayer Preview or Thumbnail
            if (isPreviewing) {
                InlineClipPreviewPlayer(
                    sourceUri = suggestion.sourceVideoUri,
                    startMs = suggestion.sourceStartMs,
                    endMs = suggestion.sourceEndMs
                )
            } else if (!suggestion.thumbnailPath.isNullOrBlank() && File(suggestion.thumbnailPath).exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioObsidian)
                ) {
                    AsyncImage(
                        model = File(suggestion.thumbnailPath),
                        contentDescription = suggestion.sceneDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Fine In/Out Duration Adjuster
            val safeMax = maxMovieDurationMs.coerceAtLeast(suggestion.sourceEndMs + 500L).toFloat()
            RangeSlider(
                value = suggestion.sourceStartMs.toFloat().coerceIn(0f, safeMax)..suggestion.sourceEndMs.toFloat().coerceIn(0f, safeMax),
                onValueChange = { r ->
                    onAdjustRange(r.start.roundToLong(), r.endInclusive.roundToLong())
                },
                valueRange = 0f..safeMax,
                colors = SliderDefaults.colors(thumbColor = IceCyan, activeTrackColor = ElectricCobaltBright)
            )

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onTogglePreview) {
                    Icon(if (isPreviewing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isPreviewing) "Stop" else "Preview")
                }
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusReadyEmerald),
                    modifier = Modifier.testTag("accept_suggestion_${suggestion.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Accept", color = Color.Black)
                }
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.testTag("reject_suggestion_${suggestion.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = StatusErrorRose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject", color = StatusErrorRose)
                }
                OutlinedButton(onClick = onReplace) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replace")
                }
                OutlinedButton(
                    onClick = onRegenerate,
                    enabled = !isRegenerating,
                    modifier = Modifier.testTag("regenerate_suggestion_${suggestion.id}")
                ) {
                    if (isRegenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Regenerate")
                }
            }
        }
    }
}

@Composable
private fun InlineClipPreviewPlayer(
    sourceUri: String,
    startMs: Long,
    endMs: Long
) {
    val context = LocalContext.current
    val player = remember(sourceUri, startMs, endMs) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            val item = MediaItem.Builder()
                .setUri(Uri.parse(sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs.coerceAtLeast(0L))
                        .setEndPositionMs(endMs.coerceAtLeast(startMs + 400L))
                        .build()
                )
                .build()
            setMediaItem(item)
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
