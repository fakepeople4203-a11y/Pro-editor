package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HistoryEntry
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
import kotlin.math.roundToInt

/**
 * FEATURE 01 — Timeline Time Machine
 * Interactive Liquid Glass editing history browser layered directly over EditorViewModel's
 * existing undo/redo EditorSnapshot stack.
 */
@Composable
fun TimelineTimeMachineScreen(
    editorState: EditorStudioUiState,
    onRecordCheckpoint: (String) -> Unit,
    onRestoreEntry: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalStudioPalette.current
    val entries = editorState.timeMachineEntries

    var selectedIndex by remember(entries.size) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    val previewEntry = entries.getOrNull(safeIndex)

    var showCheckpointDialog by remember { mutableStateOf(false) }
    var checkpointLabel by remember { mutableStateOf("") }
    var pendingRestoreEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag("timeline_time_machine_screen")
    ) {
        StudioTopBar(
            title = "Time Machine",
            subtitle = "${editorState.projectTitle} • ${entries.size} checkpoint${if (entries.size == 1) "" else "s"}",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = onUndo,
                    enabled = editorState.canUndo,
                    modifier = Modifier.testTag("time_machine_undo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (editorState.canUndo) palette.textPrimary else palette.textTertiary
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = editorState.canRedo,
                    modifier = Modifier.testTag("time_machine_redo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (editorState.canRedo) palette.textPrimary else palette.textTertiary
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Live State Summary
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
                                text = "Current Live Timeline",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${editorState.clips.size} clips • ${editorState.layers.size} layers • ${editorState.audioTracks.size} audio • ${editorState.grade.presetName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        StatusPill(
                            label = if (editorState.hasUnsavedChanges) "UNSAVED" else "SYNCED",
                            accent = if (editorState.hasUnsavedChanges) palette.gold else SuccessEmerald
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassButton(
                            text = "Save Checkpoint",
                            icon = Icons.Default.BookmarkAdd,
                            prominent = true,
                            onClick = {
                                checkpointLabel = ""
                                showCheckpointDialog = true
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "time_machine_save_checkpoint_button"
                        )
                        if (entries.isNotEmpty()) {
                            GlassButton(
                                text = "Clear",
                                icon = Icons.Default.DeleteOutline,
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.width(108.dp),
                                testTag = "time_machine_clear_button"
                            )
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.History,
                        title = "No Time Machine checkpoints yet",
                        subtitle = "Make edits in the timeline or tap Save Checkpoint to record undoable editing states.",
                        actionLabel = "Save Checkpoint Now",
                        onActionClick = {
                            checkpointLabel = "Initial Snapshot"
                            showCheckpointDialog = true
                        },
                        accent = palette.secondary,
                        testTag = "time_machine_empty_state"
                    )
                }
            } else {
                // Interactive Time Scrubber & Preview Card
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = palette.secondary.copy(alpha = 0.42f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Timeline, contentDescription = null, tint = palette.secondary)
                            Text(
                                text = "Interactive History Scrubber",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (previewEntry != null) {
                                "Previewing #${entries.size - safeIndex}: ${previewEntry.label}"
                            } else {
                                "Scrub to inspect earlier states"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entries.size > 1) {
                            Slider(
                                value = safeIndex.toFloat(),
                                onValueChange = { selectedIndex = it.roundToInt().coerceIn(0, entries.lastIndex) },
                                valueRange = 0f..entries.lastIndex.toFloat(),
                                steps = (entries.size - 2).coerceAtLeast(0),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.secondary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.borderSubtle
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("time_machine_scrubber")
                            )
                        }
                        if (previewEntry != null) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DiffChip("Clips", "${editorState.clips.size} ← ${previewEntry.clipCount}", palette.primary, Modifier.weight(1f))
                                DiffChip("Layers", "${editorState.layers.size} ← ${previewEntry.layerCount}", palette.secondary, Modifier.weight(1f))
                                DiffChip("Grade", previewEntry.gradePreset, palette.gold, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            GlassButton(
                                text = "Restore Selected State",
                                icon = Icons.Default.Restore,
                                prominent = true,
                                onClick = { pendingRestoreEntry = previewEntry },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "time_machine_restore_preview_button"
                            )
                        }
                    }
                }

                // Chronological History List
                item {
                    Text(
                        text = "Chronological Timeline (${entries.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                itemsIndexed(entries, key = { _, item -> item.id }) { index, entry ->
                    val isSelected = index == safeIndex
                    val hasSnapshot = entry.snapshot != null
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("time_machine_entry_$index"),
                        borderColor = if (isSelected) palette.secondary.copy(alpha = 0.72f) else palette.borderSubtle,
                        onClick = { selectedIndex = index }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (entry.category == "MANUAL") palette.secondary.copy(0.22f) else palette.primary.copy(0.20f),
                                border = BorderStroke(1.dp, if (isSelected) palette.secondary else palette.borderSubtle),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "#${entries.size - index}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.summarySubtitle(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatTimeMachineTimestamp(entry.timestampMs)} • ${entry.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary
                                )
                            }
                            IconButton(
                                onClick = { pendingRestoreEntry = entry },
                                enabled = hasSnapshot,
                                modifier = Modifier.testTag("time_machine_restore_entry_$index")
                            ) {
                                Icon(
                                    Icons.Default.Restore,
                                    contentDescription = "Restore checkpoint",
                                    tint = if (hasSnapshot) palette.secondary else palette.textTertiary
                                )
                            }
                            IconButton(
                                onClick = { onDeleteEntry(entry.id) },
                                modifier = Modifier.testTag("time_machine_delete_entry_$index")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete checkpoint",
                                    tint = ErrorRose.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCheckpointDialog) {
        AlertDialog(
            onDismissRequest = { showCheckpointDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Save History Checkpoint", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Give this editing state a clear label so you can jump back to it anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = checkpointLabel,
                        onValueChange = { checkpointLabel = it },
                        label = { Text("Checkpoint Name") },
                        placeholder = { Text("e.g., Before Color Grade") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("time_machine_checkpoint_name_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRecordCheckpoint(checkpointLabel.trim().ifBlank { "Manual Checkpoint" })
                        showCheckpointDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("time_machine_confirm_save_button")
                ) { Text("Save", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showCheckpointDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    pendingRestoreEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingRestoreEntry = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Restore Checkpoint?", color = palette.textPrimary) },
            text = {
                Text(
                    "Your current timeline will automatically be pushed to the Undo stack first, so restoring \"${entry.label}\" is completely reversible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRestoreEntry(entry.id)
                        pendingRestoreEntry = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("time_machine_confirm_restore_button")
                ) { Text("Restore Safely", color = palette.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreEntry = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Clear History?", color = palette.textPrimary) },
            text = {
                Text(
                    "This removes all saved Time Machine checkpoints for \"${editorState.projectTitle}\". Your active project timeline stays untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearConfirm = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("time_machine_confirm_clear_button")
                ) { Text("Clear All", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun DiffChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.36f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.labelMedium,
                color = LocalStudioPalette.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatTimeMachineTimestamp(ms: Long): String {
    return runCatching {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("Recently")
}
