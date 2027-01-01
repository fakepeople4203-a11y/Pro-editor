package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.MaskItem
import com.example.model.MaskType
import com.example.ui.components.EditorSliderRow
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel

@Composable
fun MaskToolPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel
) {
    val hasLayer = state.selectedLayer != null
    val hasClip = state.selectedClip != null
    var targetIsClip by remember(hasLayer, hasClip) { mutableStateOf(!hasLayer && hasClip) }
    var drawingFreehand by remember { mutableStateOf(false) }
    val freehandPoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    val masks: List<MaskItem> = if (targetIsClip) {
        state.selectedClip?.masks.orEmpty()
    } else {
        state.selectedLayer?.masks.orEmpty()
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !targetIsClip,
                    enabled = hasLayer,
                    onClick = { targetIsClip = false },
                    label = { Text("Layer (${state.selectedLayer?.masks?.size ?: 0})") },
                    modifier = Modifier.testTag("mask_target_layer_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricViolet, selectedLabelColor = ObsidianBlack)
                )
                FilterChip(
                    selected = targetIsClip,
                    enabled = hasClip,
                    onClick = { targetIsClip = true },
                    label = { Text("Clip (${state.selectedClip?.masks?.size ?: 0})") },
                    modifier = Modifier.testTag("mask_target_clip_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricViolet, selectedLabelColor = ObsidianBlack)
                )
            }
        }

        if (!hasLayer && !hasClip) {
            item {
                Text(
                    "Select a layer or video clip to attach Rectangle, Ellipse, or Freehand masks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { editorViewModel.addMaskToSelectedTarget(MaskType.RECTANGLE, targetIsClip) },
                            leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) },
                            label = { Text("Rectangle") },
                            modifier = Modifier.testTag("add_rect_mask_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { editorViewModel.addMaskToSelectedTarget(MaskType.ELLIPSE, targetIsClip) },
                            leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) },
                            label = { Text("Ellipse") },
                            modifier = Modifier.testTag("add_ellipse_mask_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = drawingFreehand,
                            onClick = {
                                drawingFreehand = !drawingFreehand
                                freehandPoints.clear()
                            },
                            leadingIcon = { Icon(Icons.Default.Draw, null, Modifier.size(16.dp)) },
                            label = { Text(if (drawingFreehand) "Cancel Draw" else "Freehand") },
                            modifier = Modifier.testTag("toggle_freehand_mask_chip")
                        )
                    }
                }
            }

            if (drawingFreehand) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Draw closed mask contour (${freehandPoints.size} pts)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyCyan
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBlack)
                                .border(1.dp, SkyCyan.copy(0.6f), RoundedCornerShape(10.dp))
                                .testTag("freehand_mask_pad")
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            freehandPoints.clear()
                                            freehandPoints.add(
                                                (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) to
                                                    (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val last = freehandPoints.lastOrNull()
                                            if (last == null || kotlin.math.hypot(nx - last.first, ny - last.second) > 0.025f) {
                                                freehandPoints.add(nx to ny)
                                            }
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                if (freehandPoints.size >= 2) {
                                    val path = Path()
                                    freehandPoints.forEachIndexed { idx, (px, py) ->
                                        val pt = Offset(px * size.width, py * size.height)
                                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                                    }
                                    drawPath(path, SkyCyan, style = Stroke(3.dp.toPx()))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = false,
                                enabled = freehandPoints.size >= 3,
                                onClick = {
                                    editorViewModel.addMaskToSelectedTarget(
                                        type = MaskType.FREEHAND,
                                        isClip = targetIsClip,
                                        freehandPoints = freehandPoints.toList()
                                    )
                                    freehandPoints.clear()
                                    drawingFreehand = false
                                },
                                label = { Text("Apply Freehand Mask") },
                                modifier = Modifier.testTag("apply_freehand_mask_chip")
                            )
                        }
                    }
                }
            }

            if (masks.isEmpty()) {
                item {
                    Text(
                        "No masks on this ${if (targetIsClip) "clip" else "layer"}. Stack multiple masks above.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            } else {
                items(masks, key = { it.id }) { mask ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CharcoalElevated,
                        border = BorderStroke(1.dp, CharcoalOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${mask.type.label} • ${mask.keyframes.size} KF",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkyCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = mask.inverted,
                                    onClick = { editorViewModel.updateMask(targetIsClip, mask.id) { it.copy(inverted = !it.inverted) } },
                                    leadingIcon = { Icon(Icons.Default.InvertColors, null, Modifier.size(14.dp)) },
                                    label = { Text(if (mask.inverted) "Inverted" else "Invert") }
                                )
                                IconButton(
                                    onClick = { editorViewModel.addMaskKeyframeAtPlayhead(targetIsClip, mask.id) },
                                    modifier = Modifier.testTag("mask_add_kf_${mask.id}")
                                ) {
                                    Icon(Icons.Default.Diamond, "Add mask keyframe", tint = ElectricViolet, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { editorViewModel.deleteMask(targetIsClip, mask.id) },
                                    modifier = Modifier.testTag("mask_delete_${mask.id}")
                                ) {
                                    Icon(Icons.Default.Delete, "Delete mask", tint = ErrorRose, modifier = Modifier.size(18.dp))
                                }
                            }
                            EditorSliderRow("Center X", mask.centerX, 0f..1f, "${(mask.centerX * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(centerX = it) }
                            })
                            EditorSliderRow("Center Y", mask.centerY, 0f..1f, "${(mask.centerY * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(centerY = it) }
                            })
                            EditorSliderRow("Width", mask.width, 0.08f..1.4f, "${(mask.width * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(width = it) }
                            })
                            EditorSliderRow("Height", mask.height, 0.08f..1.4f, "${(mask.height * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(height = it) }
                            })
                            EditorSliderRow("Feather", mask.feather, 0f..0.4f, "${(mask.feather * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(feather = it) }
                            }, accent = SkyCyan)
                            EditorSliderRow("Opacity", mask.opacity, 0f..1f, "${(mask.opacity * 100).toInt()}%", {
                                editorViewModel.updateMask(targetIsClip, mask.id) { m -> m.copy(opacity = it) }
                            }, accent = ElectricViolet)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
