package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.SpeedRampEngine
import com.example.ui.components.EditorSliderRow
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatDuration

@Composable
fun SpeedAndTrackingPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel
) {
    val context = LocalContext.current
    val clip = state.selectedClip
    var targetX by remember(clip?.id) { mutableFloatStateOf(clip?.motionTrack?.targetX ?: 0.5f) }
    var targetY by remember(clip?.id) { mutableFloatStateOf(clip?.motionTrack?.targetY ?: 0.5f) }

    if (clip == null) {
        Text(
            "Import and select a video clip to configure speed ramping or real SAD motion tracking.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        return
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                "Speed Ramp • Output: ${formatDuration(clip.trimmedDurationMs)} (${clip.speedRamp.size} pts)",
                style = MaterialTheme.typography.labelMedium,
                color = SkyCyan
            )
            Spacer(Modifier.height(4.dp))
            // Visual curve graph sampling SpeedRampEngine smoothstep interpolation
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBlack)
                    .padding(6.dp)
            ) {
                val baseY = size.height - (1f / 4f) * size.height
                drawLine(CharcoalOutline, Offset(0f, baseY), Offset(size.width, baseY), 1.5f)
                val path = Path()
                val steps = 40
                for (i in 0..steps) {
                    val p = i.toFloat() / steps
                    val spd = SpeedRampEngine.sampleSpeedAtProgress(p, clip.speed, clip.speedRamp)
                    val x = p * size.width
                    val y = (size.height - ((spd - 0.25f) / 3.75f) * size.height).coerceIn(0f, size.height)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, SkyCyan, style = Stroke(3.dp.toPx()))
                clip.speedRamp.forEach { pt ->
                    val px = pt.progress * size.width
                    val py = (size.height - ((pt.speed - 0.25f) / 3.75f) * size.height).coerceIn(0f, size.height)
                    drawCircle(ElectricViolet, radius = 5.dp.toPx(), center = Offset(px, py))
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Hero Slow-Mo", "Bullet Time", "Fast In", "Fast Out")) { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { editorViewModel.applySelectedClipSpeedRampPreset(preset) },
                        label = { Text(preset) },
                        modifier = Modifier.testTag("speed_ramp_preset_${preset.lowercase().replace(" ", "_")}")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { editorViewModel.addSpeedRampPoint(0.5f, 0.5f) },
                        leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(14.dp)) },
                        label = { Text("Add Pt") },
                        modifier = Modifier.testTag("speed_ramp_add_point")
                    )
                }
                if (clip.speedRamp.isNotEmpty()) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { editorViewModel.setSelectedClipSpeedRamp(emptyList()) },
                            label = { Text("Clear", color = ErrorRose) }
                        )
                    }
                }
            }
        }

        clip.speedRamp.forEachIndexed { idx, pt ->
            item(key = "ramp_$idx") {
                Surface(shape = RoundedCornerShape(8.dp), color = CharcoalElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Point ${idx + 1} (${(pt.progress * 100).toInt()}% • ${"%.2f".format(pt.speed)}x)", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            IconButton(onClick = { editorViewModel.removeSpeedRampPoint(idx) }) {
                                Icon(Icons.Default.Delete, "Remove ramp point", tint = ErrorRose, modifier = Modifier.size(16.dp))
                            }
                        }
                        EditorSliderRow("Position", pt.progress, 0f..1f, "${(pt.progress * 100).toInt()}%", {
                            editorViewModel.updateSpeedRampPoint(idx, progress = it)
                        })
                        EditorSliderRow("Speed", pt.speed, 0.25f..4f, "${"%.2f".format(pt.speed)}x", {
                            editorViewModel.updateSpeedRampPoint(idx, speed = it)
                        }, accent = SkyCyan)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.GpsFixed, null, tint = SuccessEmerald, modifier = Modifier.size(18.dp))
                        Text("Real Motion Tracking (SAD Matching)", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                    EditorSliderRow("Target X", targetX, 0.05f..0.95f, "${(targetX * 100).toInt()}%", { targetX = it }, accent = SuccessEmerald)
                    EditorSliderRow("Target Y", targetY, 0.05f..0.95f, "${(targetY * 100).toInt()}%", { targetY = it }, accent = SuccessEmerald)

                    if (state.isTrackingMotion) {
                        LinearProgressIndicator(
                            progress = { state.trackingProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = SuccessEmerald,
                            trackColor = CharcoalOutline
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(state.trackingStatus.orEmpty(), style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                            TextButton(onClick = { editorViewModel.cancelMotionTracking() }) {
                                Icon(Icons.Default.Cancel, null, tint = ErrorRose, modifier = Modifier.size(16.dp))
                                Text("Cancel", color = ErrorRose)
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = true,
                                    onClick = { editorViewModel.startMotionTracking(context, targetX, targetY) },
                                    leadingIcon = { Icon(Icons.Default.GpsFixed, null, Modifier.size(14.dp)) },
                                    label = { Text("Track Object") },
                                    modifier = Modifier.testTag("start_motion_track_chip"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SuccessEmerald.copy(0.28f),
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                            if (clip.motionTrack != null) {
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { editorViewModel.clearSelectedClipMotionTrack() },
                                        label = { Text("Clear Track", color = ErrorRose) }
                                    )
                                }
                            }
                        }
                    }

                    clip.motionTrack?.let { track ->
                        val avgPct = (track.averageConfidence * 100).toInt()
                        Text(
                            "${track.points.size} tracked frames • Avg confidence: $avgPct% • Lost: ${track.lostFrameCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (avgPct >= 65) SuccessEmerald else ErrorRose
                        )
                        if (state.layers.isNotEmpty()) {
                            Text("Apply track path to layer:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.layers, key = { it.id }) { layer ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { editorViewModel.applyMotionTrackToLayer(layer.id) },
                                        leadingIcon = { Icon(Icons.Default.Link, null, Modifier.size(14.dp)) },
                                        label = { Text(layer.name.take(14)) },
                                        modifier = Modifier.testTag("apply_track_layer_${layer.id}")
                                    )
                                }
                            }
                        } else {
                            Text("Add a Text or Image layer first to attach tracking keyframes.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
