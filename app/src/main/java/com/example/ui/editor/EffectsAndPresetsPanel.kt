package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CustomTransformPreset
import com.example.data.StudioPresetStore
import com.example.model.VideoEffectType
import com.example.ui.components.EditorSliderRow
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

@Composable
fun EffectsStackPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel
) {
    val clip = state.selectedClip
    if (clip == null) {
        Text(
            "Select a video clip to build a stacked GPU effects chain (exported in MP4).",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        return
    }
    val sorted = remember(clip.effects) { clip.effects.sortedBy { it.order } }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("Add Effect to ${clip.label} (single-pass GLSL shader)", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VideoEffectType.entries) { type ->
                    FilterChip(
                        selected = false,
                        onClick = { editorViewModel.addEffectToSelectedClip(type) },
                        leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(14.dp)) },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("add_fx_${type.name.lowercase()}")
                    )
                }
            }
        }
        if (sorted.isEmpty()) {
            item {
                Text(
                    "No stacked effects yet. Add blur, motion blur, sharpen, vignette, glow, tint, vibrance, or gamma above.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        } else {
            items(sorted, key = { it.id }) { fx ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, if (fx.enabled) ElectricViolet.copy(0.45f) else CharcoalOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "${fx.order + 1}. ${fx.type.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (fx.enabled) TextPrimary else TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = fx.enabled,
                                onCheckedChange = { editorViewModel.updateClipEffect(fx.id, enabled = it) }
                            )
                            IconButton(onClick = { editorViewModel.moveClipEffectOrder(fx.id, moveUp = true) }) {
                                Icon(Icons.Default.ArrowUpward, "Move effect up", tint = SkyCyan, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { editorViewModel.moveClipEffectOrder(fx.id, moveUp = false) }) {
                                Icon(Icons.Default.ArrowDownward, "Move effect down", tint = SkyCyan, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { editorViewModel.removeClipEffect(fx.id) }) {
                                Icon(Icons.Default.Delete, "Remove effect", tint = ErrorRose, modifier = Modifier.size(16.dp))
                            }
                        }
                        EditorSliderRow(
                            "Intensity",
                            fx.intensity,
                            0f..1f,
                            "${(fx.intensity * 100).toInt()}%",
                            { editorViewModel.updateClipEffect(fx.id, intensity = it) },
                            accent = ElectricViolet
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PresetsManagerPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    presetStore: StudioPresetStore
) {
    val scope = rememberCoroutineScope()
    val colorPresets by presetStore.colorPresets.collectAsStateWithLifecycle()
    val effectPresets by presetStore.effectPresets.collectAsStateWithLifecycle()
    val transformPresets by presetStore.transformPresets.collectAsStateWithLifecycle()

    var saveKind by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = { saveKind = "COLOR" },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(14.dp)) },
                        label = { Text("Save Color") },
                        modifier = Modifier.testTag("save_color_preset_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        enabled = state.selectedClip?.effects?.isNotEmpty() == true,
                        onClick = { saveKind = "FX" },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(14.dp)) },
                        label = { Text("Save FX Stack") },
                        modifier = Modifier.testTag("save_fx_preset_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        enabled = state.selectedLayer != null || state.selectedClip != null,
                        onClick = { saveKind = "TRANSFORM" },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(14.dp)) },
                        label = { Text("Save Transform") },
                        modifier = Modifier.testTag("save_transform_preset_chip")
                    )
                }
            }
        }

        if (colorPresets.isNotEmpty()) {
            item { Text("Color Grading Presets", style = MaterialTheme.typography.labelSmall, color = SkyCyan) }
            items(colorPresets, key = { it.id }) { p ->
                PresetRow(
                    title = p.name,
                    subtitle = p.grade.summary(),
                    onApply = { editorViewModel.setGrade(p.grade, recordUndo = true) },
                    onRename = { renameTarget = Triple("COLOR", p.id, p.name) },
                    onDelete = { scope.launch { presetStore.deleteColorPreset(p.id) } }
                )
            }
        }

        if (effectPresets.isNotEmpty()) {
            item { Text("Effect Stack Presets", style = MaterialTheme.typography.labelSmall, color = ElectricViolet) }
            items(effectPresets, key = { it.id }) { p ->
                PresetRow(
                    title = p.name,
                    subtitle = "${p.effects.size} stacked GPU effects",
                    onApply = { editorViewModel.applyEffectPresetToSelectedClip(p.effects) },
                    onRename = { renameTarget = Triple("FX", p.id, p.name) },
                    onDelete = { scope.launch { presetStore.deleteEffectPreset(p.id) } }
                )
            }
        }

        if (transformPresets.isNotEmpty()) {
            item { Text("Transform Presets", style = MaterialTheme.typography.labelSmall, color = TextPrimary) }
            items(transformPresets, key = { it.id }) { p ->
                PresetRow(
                    title = p.name,
                    subtitle = "S:${"%.2f".format(p.scale)}x R:${p.rotationDegrees.toInt()}° O:${(p.opacity * 100).toInt()}%",
                    onApply = { editorViewModel.applyTransformPreset(p) },
                    onRename = { renameTarget = Triple("TRANSFORM", p.id, p.name) },
                    onDelete = { scope.launch { presetStore.deleteTransformPreset(p.id) } }
                )
            }
        }

        if (colorPresets.isEmpty() && effectPresets.isEmpty() && transformPresets.isEmpty()) {
            item {
                Text(
                    "No custom presets saved yet. Save your current color grade, FX stack, or transform to reuse across projects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        item { Spacer(Modifier.height(6.dp)) }
    }

    saveKind?.let { kind ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveKind = null },
            containerColor = CharcoalElevated,
            title = { Text("Save $kind Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Preset Name") })
            },
            confirmButton = {
                TextButton(onClick = {
                    val safe = name.trim()
                    if (safe.isNotBlank()) {
                        scope.launch {
                            when (kind) {
                                "COLOR" -> presetStore.saveColorPreset(safe, state.grade)
                                "FX" -> state.selectedClip?.effects?.let { presetStore.saveEffectPreset(safe, it) }
                                "TRANSFORM" -> {
                                    val l = state.selectedLayer
                                    val c = state.selectedClip
                                    val preset = if (l != null) {
                                        CustomTransformPreset(
                                            name = safe,
                                            posX = l.posX, posY = l.posY, scale = l.scale,
                                            rotationDegrees = l.rotationDegrees, opacity = l.opacity,
                                            anchorX = l.anchorX, anchorY = l.anchorY,
                                            flipHorizontal = l.flipHorizontal, flipVertical = l.flipVertical
                                        )
                                    } else if (c != null) {
                                        CustomTransformPreset(
                                            name = safe,
                                            posX = c.posX, posY = c.posY, scale = c.cropScale,
                                            rotationDegrees = c.rotationDegrees.toFloat(), opacity = c.opacity,
                                            anchorX = c.anchorX, anchorY = c.anchorY,
                                            flipHorizontal = c.flipHorizontal, flipVertical = c.flipVertical
                                        )
                                    } else null
                                    preset?.let { presetStore.saveTransformPreset(it) }
                                }
                            }
                        }
                        saveKind = null
                    }
                }) { Text("Save", color = SkyCyan) }
            },
            dismissButton = { TextButton(onClick = { saveKind = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    renameTarget?.let { (kind, id, currentName) ->
        var draft by remember(id) { mutableStateOf(currentName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = CharcoalElevated,
            title = { Text("Rename Preset", color = TextPrimary) },
            text = { OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("New Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (kind) {
                            "COLOR" -> presetStore.updateColorPreset(id, draft)
                            "FX" -> presetStore.renameEffectPreset(id, draft)
                            "TRANSFORM" -> presetStore.renameTransformPreset(id, draft)
                        }
                    }
                    renameTarget = null
                }) { Text("Update", color = SkyCyan) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
private fun PresetRow(
    title: String,
    subtitle: String,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, CharcoalOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            }
            TextButton(onClick = onApply) { Text("Apply", color = SkyCyan) }
            IconButton(onClick = onRename) { Icon(Icons.Default.Edit, "Rename preset", tint = TextSecondary, modifier = Modifier.size(16.dp)) }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Delete preset", tint = ErrorRose, modifier = Modifier.size(16.dp)) }
        }
    }
}
