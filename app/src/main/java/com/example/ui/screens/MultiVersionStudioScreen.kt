package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProjectVersionRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioTopBar
import com.example.ui.components.glassTextFieldColors
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.EditorStudioUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * FEATURE 02 — One Project, Multi-Version Studio
 * Lets creators maintain multiple independent edits (e.g. Clean Cut, Reels 9:16, YouTube 16:9)
 * attached to one parent project while preserving original media URIs.
 */
@Composable
fun MultiVersionStudioScreen(
    editorState: EditorStudioUiState,
    versions: List<ProjectVersionRecord>,
    onCreateVersion: (name: String, notes: String) -> Unit,
    onDuplicateVersion: (versionId: String) -> Unit,
    onRenameVersion: (versionId: String, newName: String, newNotes: String) -> Unit,
    onDeleteVersion: (versionId: String) -> Unit,
    onSwitchVersion: (versionId: String, autoBackupActive: Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalStudioPalette.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var newVersionName by remember { mutableStateOf("") }
    var newVersionNotes by remember { mutableStateOf("") }

    var renameTarget by remember { mutableStateOf<ProjectVersionRecord?>(null) }
    var renameName by remember { mutableStateOf("") }
    var renameNotes by remember { mutableStateOf("") }

    var switchTarget by remember { mutableStateOf<ProjectVersionRecord?>(null) }
    var autoBackupBeforeSwitch by remember { mutableStateOf(true) }

    var deleteTarget by remember { mutableStateOf<ProjectVersionRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag("multi_version_studio_screen")
    ) {
        StudioTopBar(
            title = "Multi-Version Studio",
            subtitle = "${editorState.projectTitle} • ${versions.size} version${if (versions.size == 1) "" else "s"}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = palette.primary.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Active Workspace",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${editorState.projectTitle} • ${editorState.aspectRatio.label} • ${editorState.clips.size} clips • ${editorState.layers.size} layers",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            label = if (editorState.hasUnsavedChanges) "UNSAVED" else "ACTIVE",
                            accent = if (editorState.hasUnsavedChanges) palette.gold else SuccessEmerald
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassButton(
                        text = "Save Current as New Version",
                        icon = Icons.Default.Add,
                        prominent = true,
                        onClick = {
                            newVersionName = "Version ${versions.size + 1}"
                            newVersionNotes = ""
                            showCreateDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "versions_create_button"
                    )
                }
            }

            if (versions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Layers,
                        title = "One project, unlimited cuts",
                        subtitle = "Snapshot alternate edits like Reels Cut, Slow-Mo, or Client Draft without duplicating original media files.",
                        actionLabel = "Create First Version",
                        onActionClick = {
                            newVersionName = "Main Cut v1"
                            newVersionNotes = "Baseline master snapshot"
                            showCreateDialog = true
                        },
                        accent = palette.primary,
                        testTag = "versions_empty_state"
                    )
                }
            } else {
                item {
                    Text(
                        text = "Saved Project Versions (${versions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary
                    )
                }
                itemsIndexed(versions, key = { _, v -> v.id }) { idx, version ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("version_card_$idx"),
                        borderColor = palette.borderSubtle
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(label = "V${version.versionNumber}", accent = palette.secondary)
                                    Text(
                                        text = version.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (version.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = version.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${version.snapshot.aspectRatio} • ${version.clipCount} clips • ${version.layerCount} layers • ${version.audioCount} audio • ${version.gradePreset}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary
                                )
                                Text(
                                    text = "Updated ${formatVersionTimestamp(version.updatedAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassButton(
                                text = "Switch",
                                icon = Icons.Default.SwapHoriz,
                                prominent = true,
                                onClick = {
                                    autoBackupBeforeSwitch = editorState.hasUnsavedChanges || versions.isNotEmpty()
                                    switchTarget = version
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "version_switch_button_$idx"
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.cardSurfaceSolid.copy(alpha = 0.72f),
                                border = BorderStroke(0.8.dp, palette.borderSubtle)
                            ) {
                                Row {
                                    IconButton(
                                        onClick = { onDuplicateVersion(version.id) },
                                        modifier = Modifier.testTag("version_duplicate_button_$idx")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate version", tint = palette.secondary)
                                    }
                                    IconButton(
                                        onClick = {
                                            renameTarget = version
                                            renameName = version.name
                                            renameNotes = version.notes
                                        },
                                        modifier = Modifier.testTag("version_rename_button_$idx")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename version", tint = palette.textPrimary)
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = version },
                                        modifier = Modifier.testTag("version_delete_button_$idx")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete version", tint = ErrorRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Create Project Version", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newVersionName,
                        onValueChange = { newVersionName = it },
                        label = { Text("Version Name") },
                        placeholder = { Text("e.g., Instagram Reels Cut") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("version_name_input")
                    )
                    OutlinedTextField(
                        value = newVersionNotes,
                        onValueChange = { newVersionNotes = it },
                        label = { Text("Notes (optional)") },
                        placeholder = { Text("What changed in this cut?") },
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("version_notes_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateVersion(newVersionName, newVersionNotes)
                        showCreateDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("version_confirm_create_button")
                ) { Text("Create", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Rename Version", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renameName,
                        onValueChange = { renameName = it },
                        label = { Text("Version Name") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("version_rename_input")
                    )
                    OutlinedTextField(
                        value = renameNotes,
                        onValueChange = { renameNotes = it },
                        label = { Text("Notes") },
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameName.isNotBlank()) {
                            onRenameVersion(target.id, renameName, renameNotes)
                        }
                        renameTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("version_confirm_rename_button")
                ) { Text("Save", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    switchTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { switchTarget = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Switch to \"${target.name}\"?", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Loads this independent editing snapshot while keeping original media links intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = autoBackupBeforeSwitch,
                            onCheckedChange = { autoBackupBeforeSwitch = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Auto-backup active workspace first",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSwitchVersion(target.id, autoBackupBeforeSwitch)
                        switchTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("version_confirm_switch_button")
                ) { Text("Switch Now", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { switchTarget = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Delete Version?", color = palette.textPrimary) },
            text = {
                Text(
                    "Remove \"${target.name}\" permanently? Your original media files and other project versions are not affected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteVersion(target.id)
                        deleteTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("version_confirm_delete_button")
                ) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

private fun formatVersionTimestamp(ms: Long): String {
    return runCatching {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("Recently")
}
