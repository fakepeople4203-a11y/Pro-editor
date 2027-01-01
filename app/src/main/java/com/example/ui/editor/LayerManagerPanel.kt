package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BlendModeType
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.StudioLayer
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

@Composable
fun LayerManagerPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onAddTextClick: () -> Unit,
    onAddImageClick: () -> Unit,
    onAddShapeClick: () -> Unit,
    onEditTextLayer: ((StudioLayer) -> Unit)? = null
) {
    var renameLayer by remember { mutableStateOf<StudioLayer?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var showNumericDialog by remember { mutableStateOf(false) }
    val selected = state.selectedLayer

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = false,
                    onClick = onAddTextClick,
                    leadingIcon = { Icon(Icons.Default.TextFields, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Text") },
                    modifier = Modifier.testTag("layer_add_text_button")
                )
                FilterChip(
                    selected = false,
                    onClick = onAddImageClick,
                    leadingIcon = { Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Image/PNG") },
                    modifier = Modifier.testTag("layer_add_image_button")
                )
                FilterChip(
                    selected = false,
                    onClick = onAddShapeClick,
                    leadingIcon = { Icon(Icons.Default.ShapeLine, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Shape") },
                    modifier = Modifier.testTag("layer_add_shape_button")
                )
            }
        }

        // Layer stack ordered top-to-bottom (highest Z-index first)
        items(state.layers.sortedByDescending { it.zIndex }, key = { it.id }) { layer ->
            val isSel = layer.id == state.selectedLayerId
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSel) ElectricViolet.copy(0.24f) else CharcoalElevated,
                border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) SkyCyan else CharcoalOutline),
                modifier = Modifier.fillMaxWidth().clickable { editorViewModel.selectLayer(layer.id) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${layer.name}${if (layer.groupId != null) " • GRP" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${layer.type.label} • Z:${layer.zIndex} • ${layer.keyframes.size} KF",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { editorViewModel.moveLayerZOrder(layer.id, bringForward = true) }) {
                        Icon(Icons.Default.ArrowUpward, "Move forward", tint = SkyCyan, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { editorViewModel.moveLayerZOrder(layer.id, bringForward = false) }) {
                        Icon(Icons.Default.ArrowDownward, "Move backward", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { editorViewModel.updateLayer(layer.id) { it.copy(visible = !it.visible) } }) {
                        Icon(
                            if (layer.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            "Toggle visibility",
                            tint = if (layer.visible) TextPrimary else TextSecondary.copy(0.4f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = { editorViewModel.updateLayer(layer.id) { it.copy(locked = !it.locked) } }) {
                        Icon(
                            if (layer.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                            "Toggle lock",
                            tint = if (layer.locked) SkyCyan else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Inspector controls for the currently selected layer
        if (selected != null) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        renameLayer = selected
                        renameDraft = selected.name
                    }) { Icon(Icons.Default.Edit, "Rename layer", tint = TextPrimary, modifier = Modifier.size(18.dp)) }
                    if (selected.type == LayerType.TEXT && onEditTextLayer != null) {
                        IconButton(
                            onClick = { onEditTextLayer(selected) },
                            modifier = Modifier.testTag("layer_edit_text_button")
                        ) {
                            Icon(Icons.Default.TextFields, "Edit text", tint = ElectricViolet, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = { editorViewModel.duplicateLayer(selected.id) }) {
                        Icon(Icons.Default.ContentCopy, "Duplicate layer", tint = SkyCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { editorViewModel.toggleGroupWithPrevious(selected.id) }) {
                        Icon(Icons.Default.GroupWork, "Group or ungroup layer", tint = if (selected.groupId != null) SkyCyan else TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { editorViewModel.centerSelectedLayer() }) {
                        Icon(Icons.Default.CenterFocusStrong, "Center layer", tint = ElectricViolet, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { editorViewModel.deleteLayer(selected.id) }) {
                        Icon(Icons.Default.Delete, "Delete layer", tint = ErrorRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selected.flipHorizontal,
                            onClick = { editorViewModel.toggleLayerFlip(selected.id, horizontal = true) },
                            leadingIcon = { Icon(Icons.Default.Flip, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Flip H") },
                            modifier = Modifier.testTag("layer_flip_h_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = selected.flipVertical,
                            onClick = { editorViewModel.toggleLayerFlip(selected.id, horizontal = false) },
                            leadingIcon = { Icon(Icons.Default.Flip, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Flip V") },
                            modifier = Modifier.testTag("layer_flip_v_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showNumericDialog = true },
                            leadingIcon = { Icon(Icons.Default.Tune, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Numeric") },
                            modifier = Modifier.testTag("layer_numeric_transform_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { editorViewModel.resetLayerTransform(selected.id) },
                            leadingIcon = { Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Reset") },
                            modifier = Modifier.testTag("layer_reset_transform_chip")
                        )
                    }
                }
                EditorSliderRow("Opacity", selected.opacity, 0f..1f, "${(selected.opacity * 100).toInt()}%", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(opacity = v) }
                })
                EditorSliderRow("Pos X", selected.posX, -0.25f..1.25f, "${(selected.posX * 100).toInt()}%", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(posX = v) }
                }, accent = SkyCyan)
                EditorSliderRow("Pos Y", selected.posY, -0.25f..1.25f, "${(selected.posY * 100).toInt()}%", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(posY = v) }
                }, accent = SkyCyan)
                EditorSliderRow("Scale", selected.scale, 0.15f..4f, "${"%.2f".format(selected.scale)}x", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(scale = v) }
                })
                EditorSliderRow("Rotation", selected.rotationDegrees, -180f..180f, "${selected.rotationDegrees.toInt()}°", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(rotationDegrees = v) }
                })
                EditorSliderRow("Anchor X", selected.anchorX, 0f..1f, "${(selected.anchorX * 100).toInt()}%", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(anchorX = v) }
                }, accent = ElectricViolet)
                EditorSliderRow("Anchor Y", selected.anchorY, 0f..1f, "${(selected.anchorY * 100).toInt()}%", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(anchorY = v) }
                }, accent = ElectricViolet)
            }
            item {
                Text("Blend Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BlendModeType.entries) { mode ->
                        FilterChip(
                            selected = selected.blendMode == mode,
                            onClick = { editorViewModel.updateLayer(selected.id) { it.copy(blendMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
            if (selected.type == LayerType.IMAGE || selected.type == LayerType.VIDEO_PIP) {
                item {
                    Text("Mask Shape", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MaskShape.entries) { mask ->
                            FilterChip(
                                selected = selected.maskShape == mask,
                                onClick = { editorViewModel.updateLayer(selected.id) { it.copy(maskShape = mask) } },
                                label = { Text(mask.label) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (renameLayer != null) {
        AlertDialog(
            onDismissRequest = { renameLayer = null },
            containerColor = CharcoalElevated,
            title = { Text("Rename Layer", color = TextPrimary) },
            text = {
                OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, label = { Text("Layer Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameDraft.trim()
                    if (name.isNotBlank()) {
                        editorViewModel.updateLayer(renameLayer!!.id, recordUndo = true) { it.copy(name = name.take(40)) }
                    }
                    renameLayer = null
                }) { Text("Save", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { renameLayer = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showNumericDialog && selected != null) {
        NumericTransformDialog(
            title = "Transform: ${selected.name.take(18)}",
            initial = NumericTransformValues(
                posX = selected.posX,
                posY = selected.posY,
                scale = selected.scale,
                rotationDegrees = selected.rotationDegrees,
                opacity = selected.opacity,
                anchorX = selected.anchorX,
                anchorY = selected.anchorY
            ),
            onDismiss = { showNumericDialog = false },
            onApply = { v ->
                editorViewModel.updateLayer(selected.id, recordUndo = true) {
                    it.copy(
                        posX = v.posX,
                        posY = v.posY,
                        scale = v.scale,
                        rotationDegrees = v.rotationDegrees,
                        opacity = v.opacity,
                        anchorX = v.anchorX,
                        anchorY = v.anchorY
                    )
                }
                showNumericDialog = false
            }
        )
    }
}
