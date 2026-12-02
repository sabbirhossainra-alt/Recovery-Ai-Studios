package com.example.feature.editor

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.model.ImportedMediaAsset
import com.example.core.model.MediaAssetType
import com.example.core.model.VideoProject
import com.example.core.ui.RenameProjectDialog
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.StatusErrorRose
import com.example.core.ui.theme.StatusReadyEmerald
import com.example.core.ui.theme.StudioBorderStrong
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioGraphiteDeep
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioSurfaceElevated
import com.example.core.ui.theme.StudioTextMuted
import com.example.core.ui.theme.StudioTextSecondary
import com.example.core.ui.theme.TimecodeTextStyle
import com.example.feature.timeline.MultiTrackTimeline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var showRenameDialog by remember { mutableStateOf(false) }
    var showMediaBinSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    BackHandler {
        if (uiState.activeToolCategory != null) {
            viewModel.openToolCategory(null)
        } else {
            viewModel.playerController.pause()
            viewModel.saveNow()
            onNavigateBack()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.playerController.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.playerController.pause()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importMedia(uri, MediaAssetType.VIDEO)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importMedia(uri, MediaAssetType.AUDIO)
        }
    }

    val project = uiState.project

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian),
        containerColor = StudioObsidian,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorTopBar(
                project = project,
                saveStatus = uiState.saveStatus,
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                onBack = {
                    viewModel.playerController.pause()
                    viewModel.saveNow()
                    onNavigateBack()
                },
                onRenameClick = { showRenameDialog = true },
                onUndoClick = viewModel::undoLastEdit,
                onRedoClick = viewModel::redoLastEdit,
                onSaveClick = viewModel::saveNow,
                onExportClick = { showExportSheet = true }
            )
        }
    ) { innerPadding ->
        if (project == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = IceCyan)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // 1. Live Video Preview Stage + Compose Overlays
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (uiState.activeToolCategory != null) 0.33f else 0.40f)
                    .background(Color.Black)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(project.aspectRatio.aspectFloat, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioObsidian)
                        .clickable { viewModel.clearSelection() },
                    contentAlignment = Alignment.Center
                ) {
                    EditorPreviewStageOverlay(
                        project = project,
                        currentTimelineMs = uiState.playerSnapshot.currentTimelineMs,
                        activeVideoClip = uiState.playerSnapshot.activeVideoClip,
                        selectedTextOverlayId = uiState.selectedTextOverlayId,
                        selectedMediaOverlayId = uiState.selectedMediaOverlayId,
                        onSelectTextOverlay = viewModel::selectTextOverlay,
                        onSelectMediaOverlay = viewModel::selectMediaOverlay
                    ) { videoModifier ->
                        if (project.videoClips.isNotEmpty()) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        player = viewModel.playerController.player
                                    }
                                },
                                update = { view ->
                                    if (view.player !== viewModel.playerController.player) {
                                        view.player = viewModel.playerController.player
                                    }
                                },
                                modifier = videoModifier
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Movie,
                                    contentDescription = null,
                                    tint = ElectricCobaltBright.copy(alpha = 0.7f),
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "Import footage below or use AI Studio to assemble a cut",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary
                                )
                            }
                        }
                    }

                    // Timecode Badge
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(6.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = StudioObsidian.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, StudioBorderSubtle)
                    ) {
                        val currentTc = TimecodeFormatter.formatTimecode(
                            ms = uiState.playerSnapshot.currentTimelineMs,
                            fps = project.targetFps,
                            showFrames = uiState.preferences.showTimecodeFrames
                        )
                        val totalTc = TimecodeFormatter.formatTimecode(
                            ms = project.totalDurationMs,
                            fps = project.targetFps,
                            showFrames = uiState.preferences.showTimecodeFrames
                        )
                        Text(
                            text = "$currentTc / $totalTc",
                            style = TimecodeTextStyle,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    uiState.playerSnapshot.errorMessage?.let { err ->
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(6.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = StatusErrorRose.copy(alpha = 0.9f)
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 2. Pro Transport, Split & Zoom Controls
            TransportControlsBar(
                isPlaying = uiState.playerSnapshot.isPlaying,
                isMuted = uiState.playerSnapshot.isMuted,
                playbackSpeed = uiState.playerSnapshot.playbackSpeed,
                zoomDpPerSecond = uiState.zoomDpPerSecond,
                canSplit = uiState.selectedVideoClip != null || uiState.selectedAudioClip != null,
                onJumpStart = { viewModel.playerController.seekToTimelineMs(0L) },
                onStepBack = { viewModel.playerController.stepFrame(false, project.targetFps) },
                onPlayPause = { viewModel.playerController.togglePlayPause() },
                onStepForward = { viewModel.playerController.stepFrame(true, project.targetFps) },
                onSplit = viewModel::splitSelectedAtPlayhead,
                onToggleMute = { viewModel.playerController.toggleMute() },
                onCycleSpeed = {
                    val speeds = listOf(0.5f, 1f, 1.5f, 2f)
                    val nextIdx = (speeds.indexOf(uiState.playerSnapshot.playbackSpeed) + 1) % speeds.size
                    viewModel.playerController.setPlaybackSpeed(speeds[nextIdx])
                },
                onZoomOut = { viewModel.setZoomDpPerSecond(uiState.zoomDpPerSecond - 16f) },
                onZoomIn = { viewModel.setZoomDpPerSecond(uiState.zoomDpPerSecond + 16f) }
            )

            // 3. 7-Track Interactive Timeline
            MultiTrackTimeline(
                project = project,
                playheadMs = uiState.playerSnapshot.currentTimelineMs,
                zoomDpPerSecond = uiState.zoomDpPerSecond,
                selectedVideoClipId = uiState.selectedVideoClipId,
                selectedAudioClipId = uiState.selectedAudioClipId,
                selectedTextOverlayId = uiState.selectedTextOverlayId,
                selectedMediaOverlayId = uiState.selectedMediaOverlayId,
                filmstripsByClipId = uiState.filmstripsByClipId,
                onSeekMs = { ms -> viewModel.playerController.seekToTimelineMs(ms) },
                onSelectVideoClip = viewModel::selectVideoClip,
                onSelectAudioClip = viewModel::selectAudioClip,
                onSelectTextOverlay = viewModel::selectTextOverlay,
                onSelectMediaOverlay = viewModel::selectMediaOverlay,
                onReorderVideoClip = { clipId, delta ->
                    viewModel.selectVideoClip(clipId)
                    viewModel.moveSelectedVideoClip(delta)
                },
                onToggleTrackMute = viewModel::toggleTrackMute,
                onToggleTrackLock = viewModel::toggleTrackLock,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (uiState.activeToolCategory != null) 0.34f else 0.48f)
            )

            // 4. Contextual Dedicated Tool Panel Workspace (Apply / Cancel / Reset)
            val activeCat = uiState.activeToolCategory
            AnimatedVisibility(visible = activeCat != null) {
                if (activeCat != null) {
                    EditorToolPanelHost(
                        category = activeCat,
                        project = project,
                        playheadMs = uiState.playerSnapshot.currentTimelineMs,
                        selectedVideoClip = uiState.selectedVideoClip,
                        selectedAudioClip = uiState.selectedAudioClip,
                        selectedTextOverlay = uiState.selectedTextOverlay,
                        selectedMediaOverlay = uiState.selectedMediaOverlay,
                        recordingState = uiState.recordingState,
                        onClosePanel = { viewModel.openToolCategory(null) },
                        onSwitchCategory = { next -> viewModel.openToolCategory(next) },
                        onApplyVideoClip = { updatedClip ->
                            viewModel.updateSelectedVideoClipProperties { updatedClip }
                            viewModel.openToolCategory(null)
                        },
                        onSplitAtPlayhead = viewModel::splitSelectedAtPlayhead,
                        onFreezeFrame = viewModel::freezeFrameAtPlayhead,
                        onImportAudioTrack = { uri, trackId ->
                            viewModel.importMedia(uri, MediaAssetType.AUDIO, targetAudioTrackId = trackId)
                        },
                        onStartRecording = viewModel::startVoiceoverRecording,
                        onStopRecording = viewModel::stopVoiceoverRecording,
                        onSelectAudioClip = viewModel::selectAudioClip,
                        onApplyAudioClip = { updatedAudio ->
                            viewModel.updateSelectedAudioClip { updatedAudio }
                            viewModel.openToolCategory(null)
                        },
                        onAddTextOverlay = viewModel::addTextOverlay,
                        onSelectTextOverlay = viewModel::selectTextOverlay,
                        onApplyTextOverlay = { updatedText ->
                            viewModel.updateTextOverlay(updatedText)
                            viewModel.openToolCategory(null)
                        },
                        onDeleteSelected = viewModel::deleteSelectedClip,
                        onImportMediaOverlay = viewModel::importMediaOverlay,
                        onSelectMediaOverlay = viewModel::selectMediaOverlay,
                        onApplyMediaOverlay = { updatedOverlay ->
                            viewModel.updateMediaOverlay(updatedOverlay)
                            viewModel.openToolCategory(null)
                        },
                        onSaveKeyframe = viewModel::addKeyframeAtPlayhead,
                        onDeleteKeyframe = viewModel::deleteKeyframe,
                        onApplyTransition = { trans ->
                            viewModel.updateSelectedVideoClipTransition(trans)
                            viewModel.openToolCategory(null)
                        }
                    )
                }
            }

            // 5. Bottom Studio Action & 7-Category Tool Rail
            EditorContextToolbar(
                activeCategory = uiState.activeToolCategory,
                hasSelectedAny = uiState.selectedVideoClip != null ||
                    uiState.selectedAudioClip != null ||
                    uiState.selectedTextOverlay != null ||
                    uiState.selectedMediaOverlay != null,
                hasSelectedVideo = uiState.selectedVideoClip != null,
                onImportVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onImportAudio = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                onOpenMediaBin = { showMediaBinSheet = true },
                onSelectCategory = viewModel::openToolCategory,
                onDuplicateVideo = viewModel::duplicateSelectedVideoClip,
                onDeleteSelected = viewModel::deleteSelectedClip
            )
        }

        if (uiState.isImportingMedia) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = IceCyan)
            }
        }
    }

    if (showRenameDialog && project != null) {
        RenameProjectDialog(
            initialTitle = project.title,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle ->
                viewModel.renameProject(newTitle)
                showRenameDialog = false
            }
        )
    }

    if (showMediaBinSheet && project != null) {
        ModalBottomSheet(
            onDismissRequest = { showMediaBinSheet = false },
            containerColor = StudioSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Project Media Bin (${project.mediaAssets.size})", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Source media is referenced in place without duplicating movie files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
                if (project.mediaAssets.isEmpty()) {
                    Text(
                        text = "No imported assets yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextMuted,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(project.mediaAssets, key = { it.id }) { asset ->
                            MediaBinRow(
                                asset = asset,
                                onInsert = {
                                    viewModel.appendAssetFromBin(asset)
                                    showMediaBinSheet = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportSheet && project != null) {
        ExportBottomSheet(
            project = project,
            exportState = uiState.exportState,
            onStartExport = viewModel::startExport,
            onCancelExport = viewModel::cancelExport,
            onSaveExportToUri = viewModel::saveExportedFileToUri,
            onResetExportState = viewModel::resetExportState,
            onDismiss = { showExportSheet = false }
        )
    }
}

@Composable
private fun EditorTopBar(
    project: VideoProject?,
    saveStatus: SaveStatus,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onSaveClick: () -> Unit,
    onExportClick: () -> Unit
) {
    Surface(
        color = StudioGraphiteDeep,
        border = BorderStroke(0.5.dp, StudioBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back_dashboard)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = project != null, onClick = onRenameClick)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = project?.title ?: "Loading…",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (project != null) {
                        Text(
                            text = "${project.aspectRatio.label} · ${project.targetFps}fps",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTextSecondary
                        )
                    }
                    Text(
                        text = "• ${saveStatus.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (saveStatus == SaveStatus.SAVED) StatusReadyEmerald else IceCyan
                    )
                }
            }

            IconButton(
                onClick = onUndoClick,
                enabled = canUndo,
                modifier = Modifier.size(38.dp).testTag("editor_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo last edit",
                    tint = if (canUndo) Color.White else StudioTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onRedoClick,
                enabled = canRedo,
                modifier = Modifier.size(38.dp).testTag("editor_redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo edit",
                    tint = if (canRedo) Color.White else StudioTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onSaveClick,
                modifier = Modifier.size(38.dp).testTag("editor_save_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = stringResource(R.string.cd_save_project),
                    tint = IceCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Button(
                onClick = onExportClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .padding(start = 4.dp)
                    .height(36.dp)
                    .testTag("editor_export_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Upload,
                    contentDescription = stringResource(R.string.cd_export_info),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TransportControlsBar(
    isPlaying: Boolean,
    isMuted: Boolean,
    playbackSpeed: Float,
    zoomDpPerSecond: Float,
    canSplit: Boolean,
    onJumpStart: () -> Unit,
    onStepBack: () -> Unit,
    onPlayPause: () -> Unit,
    onStepForward: () -> Unit,
    onSplit: () -> Unit,
    onToggleMute: () -> Unit,
    onCycleSpeed: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit
) {
    Surface(
        color = StudioGraphite,
        border = BorderStroke(0.5.dp, StudioBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onJumpStart, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.FastRewind,
                        contentDescription = stringResource(R.string.cd_jump_start),
                        tint = StudioTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onStepBack, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_step_back),
                        tint = StudioTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ElectricCobalt,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("editor_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(onClick = onStepForward, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_step_forward),
                        tint = StudioTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onSplit,
                    enabled = canSplit,
                    modifier = Modifier.size(36.dp).testTag("editor_split_shortcut_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = "Split clip at playhead",
                        tint = if (canSplit) IceCyan else StudioTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onCycleSpeed,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(14.dp), tint = IceCyan)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("${playbackSpeed}x", style = MaterialTheme.typography.labelSmall, color = IceCyan)
                }
                IconButton(onClick = onToggleMute, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Toggle preview audio",
                        tint = if (isMuted) StatusErrorRose else StudioTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onZoomOut,
                    enabled = zoomDpPerSecond > 24f,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out timeline", modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = onZoomIn,
                    enabled = zoomDpPerSecond < 140f,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in timeline", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun EditorContextToolbar(
    activeCategory: EditorToolCategory?,
    hasSelectedAny: Boolean,
    hasSelectedVideo: Boolean,
    onImportVideo: () -> Unit,
    onImportAudio: () -> Unit,
    onOpenMediaBin: () -> Unit,
    onSelectCategory: (EditorToolCategory) -> Unit,
    onDuplicateVideo: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Surface(
        color = StudioObsidian,
        border = BorderStroke(0.5.dp, StudioBorderSubtle)
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                ToolActionChip(
                    label = "+ Video",
                    icon = Icons.Filled.VideoFile,
                    accent = IceCyan,
                    isActive = false,
                    onClick = onImportVideo,
                    modifier = Modifier.testTag("editor_import_video_button")
                )
            }
            item {
                ToolActionChip(
                    label = "+ Audio",
                    icon = Icons.Filled.AudioFile,
                    accent = StatusReadyEmerald,
                    isActive = false,
                    onClick = onImportAudio,
                    modifier = Modifier.testTag("editor_import_audio_button")
                )
            }
            item {
                ToolActionChip(
                    label = "Bin",
                    icon = Icons.Filled.FolderOpen,
                    accent = StudioTextSecondary,
                    isActive = false,
                    onClick = onOpenMediaBin
                )
            }

            items(EditorToolCategory.entries) { cat ->
                val icon = when (cat) {
                    EditorToolCategory.VIDEO -> Icons.Filled.Videocam
                    EditorToolCategory.AUDIO -> Icons.Filled.GraphicEq
                    EditorToolCategory.TEXT -> Icons.Filled.Title
                    EditorToolCategory.EFFECTS -> Icons.Filled.AutoFixHigh
                    EditorToolCategory.OVERLAY -> Icons.Filled.Layers
                    EditorToolCategory.ANIMATION -> Icons.Filled.Animation
                    EditorToolCategory.TRANSITIONS -> Icons.Filled.SwapHoriz
                }
                ToolActionChip(
                    label = cat.label,
                    icon = icon,
                    accent = if (activeCategory == cat) IceCyan else ElectricCobaltBright,
                    isActive = activeCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    modifier = Modifier.testTag("tool_tab_${cat.name.lowercase()}")
                )
            }

            if (hasSelectedVideo) {
                item {
                    ToolActionChip(
                        label = "Duplicate",
                        icon = Icons.Filled.ContentCopy,
                        accent = ElectricCobaltBright,
                        isActive = false,
                        onClick = onDuplicateVideo,
                        modifier = Modifier.testTag("editor_duplicate_button")
                    )
                }
            }

            if (hasSelectedAny) {
                item {
                    ToolActionChip(
                        label = "Delete",
                        icon = Icons.Filled.DeleteOutline,
                        accent = StatusErrorRose,
                        isActive = false,
                        onClick = onDeleteSelected,
                        modifier = Modifier.testTag("editor_delete_clip_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isActive) ElectricCobalt.copy(alpha = 0.25f) else StudioGraphite,
        border = BorderStroke(1.dp, if (isActive) IceCyan else StudioBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) IceCyan else Color.White
            )
        }
    }
}

@Composable
private fun MediaBinRow(
    asset: ImportedMediaAsset,
    onInsert: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = StudioGraphite,
        border = BorderStroke(1.dp, StudioBorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(asset.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${asset.mediaType.name} · ${TimecodeFormatter.formatDurationBadge(asset.durationMs)} · ${TimecodeFormatter.formatFileSize(asset.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
            }
            OutlinedButton(onClick = onInsert) {
                Text("Insert")
            }
        }
    }
}
