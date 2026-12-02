package com.example.feature.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.VideoProject
import com.example.core.ui.ConfirmDeleteProjectDialog
import com.example.core.ui.CreateProjectDialog
import com.example.core.ui.ProjectSummaryCard
import com.example.core.ui.RenameProjectDialog
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioSurfaceElevated
import com.example.core.ui.theme.StudioTextSecondary
import com.example.feature.dashboard.DashboardViewModel

enum class ProjectSortOrder(val label: String) {
    LAST_EDITED("Recent"),
    TITLE("Name"),
    DURATION("Duration")
}

@Composable
fun ProjectsScreen(
    viewModel: DashboardViewModel,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(ProjectSortOrder.LAST_EDITED) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var deleteTarget by remember { mutableStateOf<VideoProject?>(null) }
    var rightsTarget by remember { mutableStateOf<VideoProject?>(null) }

    val filteredProjects = remember(uiState.projects, query, sortOrder) {
        val searched = if (query.isBlank()) {
            uiState.projects
        } else {
            uiState.projects.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.sourceRightsNote.contains(query, ignoreCase = true)
            }
        }
        when (sortOrder) {
            ProjectSortOrder.LAST_EDITED -> searched.sortedByDescending { it.updatedAtEpochMs }
            ProjectSortOrder.TITLE -> searched.sortedBy { it.title.lowercase() }
            ProjectSortOrder.DURATION -> searched.sortedByDescending { it.totalDurationMs }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Projects",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Timeline metadata & source references are stored locally in Room separately from original media.",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search projects or rights notes…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("projects_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProjectSortOrder.entries.forEach { order ->
                    FilterChip(
                        selected = sortOrder == order,
                        onClick = { sortOrder = order },
                        label = { Text(order.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCobalt.copy(alpha = 0.25f),
                            selectedLabelColor = IceCyan
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredProjects.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = StudioGraphite,
                    border = BorderStroke(1.dp, StudioBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (query.isBlank()) "No projects yet" else "No matching projects",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap + to start a new timeline project.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredProjects, key = { it.id }) { project ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ProjectSummaryCard(
                                project = project,
                                onOpen = { onOpenProject(project.id) },
                                onRename = { renameTarget = project },
                                onDuplicate = { viewModel.duplicateProject(project.id) },
                                onDelete = { deleteTarget = project }
                            )
                            TextButton(
                                onClick = { rightsTarget = project },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Rights: ${project.sourceRightsNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = ElectricCobalt,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("projects_fab_new")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Create New Project")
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

    rightsTarget?.let { target ->
        var noteText by remember(target.id) { mutableStateOf(target.sourceRightsNote) }
        AlertDialog(
            onDismissRequest = { rightsTarget = null },
            containerColor = StudioSurfaceElevated,
            title = { Text("Source Media Rights Note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("License / Ownership / Public Domain Info") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateRightsNote(target.id, noteText)
                        rightsTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCobalt)
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { rightsTarget = null }) { Text("Cancel") }
            }
        )
    }
}
