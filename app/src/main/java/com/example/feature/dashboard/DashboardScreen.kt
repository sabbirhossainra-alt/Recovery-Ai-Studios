package com.example.feature.dashboard

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.model.MediaAssetType
import com.example.core.model.VideoProject
import com.example.core.ui.ConfirmDeleteProjectDialog
import com.example.core.ui.CreateProjectDialog
import com.example.core.ui.ProjectSummaryCard
import com.example.core.ui.RenameProjectDialog
import com.example.core.ui.StudioStatusPill
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.ElectricCobaltBright
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.StatusReadyEmerald
import com.example.core.ui.theme.StudioBorderStrong
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioSurfaceElevated
import com.example.core.ui.theme.StudioTextMuted
import com.example.core.ui.theme.StudioTextSecondary

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenProject: (String) -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToAiStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var deleteTarget by remember { mutableStateOf<VideoProject?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importMediaIntoNewProject(uri, MediaAssetType.VIDEO, onOpenProject)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importMediaIntoNewProject(uri, MediaAssetType.AUDIO, onOpenProject)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero Studio Banner
            item {
                StudioHeroCard(
                    projectCount = uiState.projects.size,
                    lowMemoryMode = uiState.preferences.lowMemoryMode,
                    onNewProject = { showCreateDialog = true }
                )
            }

            // Primary Quick Actions Grid (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Studio Workspace",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioActionTile(
                            title = stringResource(R.string.action_new_project),
                            subtitle = "Blank multi-track sequence",
                            icon = Icons.Filled.Add,
                            accent = ElectricCobaltBright,
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_new_project_button")
                        )
                        StudioActionTile(
                            title = stringResource(R.string.action_import_video),
                            subtitle = "Photo Picker / SAF video",
                            icon = Icons.Filled.VideoFile,
                            accent = IceCyan,
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_import_video_button")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioActionTile(
                            title = stringResource(R.string.action_import_audio),
                            subtitle = "Narration or music track",
                            icon = Icons.Filled.AudioFile,
                            accent = StatusReadyEmerald,
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_import_audio_button")
                        )
                        StudioActionTile(
                            title = stringResource(R.string.action_ai_smart_edit),
                            subtitle = "Phase 4 pipeline preview",
                            icon = Icons.Filled.AutoAwesome,
                            accent = Color(0xFF818CF8),
                            onClick = onNavigateToAiStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_ai_smart_edit_button")
                        )
                    }
                }
            }

            // Recent Projects Section Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_projects_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.projects.isNotEmpty()) {
                        TextButton(onClick = onNavigateToProjects) {
                            Text("All (${uiState.projects.size})")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.projects.isEmpty()) {
                item {
                    EmptyProjectsCard(onCreateClick = { showCreateDialog = true })
                }
            } else {
                items(
                    items = uiState.projects.take(6),
                    key = { it.id }
                ) { project ->
                    ProjectSummaryCard(
                        project = project,
                        onOpen = { onOpenProject(project.id) },
                        onRename = { renameTarget = project },
                        onDuplicate = { viewModel.duplicateProject(project.id) },
                        onDelete = { deleteTarget = project }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        if (uiState.isImporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorderStrong)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = IceCyan)
                        Text(
                            text = "Inspecting media & building thumbnail cache…",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            defaultAspectRatio = uiState.preferences.defaultAspectRatio,
            defaultFps = uiState.preferences.defaultFps,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, ratio, fps, rights ->
                showCreateDialog = false
                viewModel.createProject(title, ratio, fps, rights, onOpenProject)
            }
        )
    }

    renameTarget?.let { target ->
        RenameProjectDialog(
            initialTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { newTitle ->
                viewModel.renameProject(target.id, newTitle)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteProjectDialog(
            projectTitle = target.title,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.deleteProject(target.id)
                deleteTarget = null
            }
        )
    }
}

@Composable
private fun StudioHeroCard(
    projectCount: Int,
    lowMemoryMode: Boolean,
    onNewProject: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, StudioBorderStrong.copy(alpha = 0.7f)),
        colors = CardDefaults.cardColors(containerColor = StudioGraphite)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioObsidian.copy(alpha = 0.42f),
                                StudioObsidian.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioStatusPill(
                        label = stringResource(R.string.phase_one_badge),
                        accentColor = IceCyan
                    )
                    StudioStatusPill(
                        label = if (lowMemoryMode) "LOW-RAM MODE" else "MEDIA3 ENGINE",
                        accentColor = if (lowMemoryMode) Color(0xFFF59E0B) else StatusReadyEmerald
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Non-destructive timeline foundation · $projectCount saved ${if (projectCount == 1) "project" else "projects"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onNewProject,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("hero_new_project_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MovieCreation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start New Cut")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = StudioGraphite,
        border = BorderStroke(1.dp, StudioBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyProjectsCard(onCreateClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = StudioGraphite,
        border = BorderStroke(1.dp, StudioBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MovieCreation,
                contentDescription = null,
                tint = IceCyan,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.empty_projects_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.empty_projects_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt),
                modifier = Modifier.testTag("empty_state_create_project_button")
            ) {
                Text("Create First Project")
            }
        }
    }
}
