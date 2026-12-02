package com.example.feature.settings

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.model.ProjectAspectRatio
import com.example.core.ui.PhaseStatusBadge
import com.example.core.ui.TimecodeFormatter
import com.example.core.ui.theme.ElectricCobalt
import com.example.core.ui.theme.IceCyan
import com.example.core.ui.theme.StudioBorderSubtle
import com.example.core.ui.theme.StudioGraphite
import com.example.core.ui.theme.StudioObsidian
import com.example.core.ui.theme.StudioTextSecondary

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Studio Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Performance profiles, timeline defaults, and cache management.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTextSecondary
                    )
                }
            }

            // Performance & Low-RAM Optimization
            item {
                SettingsSectionCard(title = "Memory & Performance") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Low-Memory Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Reduces filmstrip frame density and thumbnail resolution for mid-range devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.preferences.lowMemoryMode,
                            onCheckedChange = viewModel::setLowMemoryMode,
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCobalt),
                            modifier = Modifier.testTag("settings_low_memory_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Thumbnail Disk Cache", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Currently using ${TimecodeFormatter.formatFileSize(uiState.cacheSizeBytes)} in app cache.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = viewModel::clearThumbnailCache,
                            modifier = Modifier.testTag("settings_clear_cache_button")
                        ) {
                            Text("Clear Cache")
                        }
                    }

                    uiState.lastFeedback?.let { feedback ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.labelMedium,
                            color = IceCyan
                        )
                    }
                }
            }

            // Project & Timeline Defaults
            item {
                SettingsSectionCard(title = "Timeline & Autosave Defaults") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("SMPTE Frame Timecode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Display MM:SS:FF frames instead of centiseconds in the editor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.preferences.showTimecodeFrames,
                            onCheckedChange = viewModel::setShowTimecodeFrames,
                            colors = SwitchDefaults.colors(checkedTrackColor = ElectricCobalt)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Autosave Cadence", style = MaterialTheme.typography.titleSmall, color = StudioTextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { seconds ->
                            FilterChip(
                                selected = uiState.preferences.autosaveIntervalSeconds == seconds,
                                onClick = { viewModel.setAutosaveIntervalSeconds(seconds) },
                                label = { Text("${seconds}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCobalt.copy(alpha = 0.25f),
                                    selectedLabelColor = IceCyan
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Default Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = StudioTextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProjectAspectRatio.entries.forEach { ratio ->
                            FilterChip(
                                selected = uiState.preferences.defaultAspectRatio == ratio,
                                onClick = { viewModel.setDefaultAspectRatio(ratio) },
                                label = { Text(ratio.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCobalt.copy(alpha = 0.25f),
                                    selectedLabelColor = IceCyan
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Default Frame Rate", style = MaterialTheme.typography.titleSmall, color = StudioTextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24, 30, 60).forEach { fps ->
                            FilterChip(
                                selected = uiState.preferences.defaultFps == fps,
                                onClick = { viewModel.setDefaultFps(fps) },
                                label = { Text("${fps} FPS") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCobalt.copy(alpha = 0.25f),
                                    selectedLabelColor = IceCyan
                                )
                            )
                        }
                    }
                }
            }

            // Studio Architecture & Feature Status
            item {
                SettingsSectionCard(title = "Studio Engine & Feature Status") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PhaseStatusRow("Core Workspace & Persistence", "Dashboard, Room multi-track schema, DataStore, 7-track timeline, Undo/Redo", true)
                        PhaseStatusRow("Editing Tools & Effects", "Trim, Split, Crop, Rotate, Flip, Speed, Freeze Frame, Keyframes, Filters, Text & PiP", true)
                        PhaseStatusRow("Media3 Playback & Export", "Synced A/V preview + H.264/AAC MP4 Transformer export (Compose overlays preview-only)", true)
                        PhaseStatusRow("AI Smart Cut Studio", "Speech interval detection, Gemini 3.8 Flash transcription, Vision scene indexing & matching", true)
                        PhaseStatusRow("Hardware Shaders & GOP Reverse", "Custom GL chroma key, GPU blur/sharpen export & reverse GOP decoder pending", false)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = StudioGraphite,
        border = BorderStroke(1.dp, StudioBorderSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun PhaseStatusRow(title: String, detail: String, active: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
        }
        PhaseStatusBadge(
            isImplemented = active,
            phaseLabel = if (active) "ACTIVE" else "PLANNED"
        )
    }
}
