package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ImportedFontRecord
import com.example.engine.KeyframeEngine
import com.example.model.AspectRatioOption
import com.example.model.BuiltInStudioCatalog
import com.example.model.EasingType
import com.example.model.LayerType
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextAnimationStyle
import com.example.model.TextScriptFont
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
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
import com.example.viewmodel.formatDuration

@Composable
fun KeyframeToolPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel
) {
    val layer = state.selectedLayer
    var selectedKfId by remember(layer?.id, layer?.keyframes?.size) {
        mutableStateOf(layer?.keyframes?.lastOrNull()?.id)
    }
    val activeKf = layer?.keyframes?.firstOrNull { it.id == selectedKfId } ?: layer?.keyframes?.lastOrNull()

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = false,
                    onClick = { editorViewModel.addOrUpdateKeyframeOnSelectedLayer() },
                    leadingIcon = { Icon(Icons.Default.Diamond, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (layer != null) "+ KF (${layer.name.take(8)})" else "+ KF") },
                    modifier = Modifier.testTag("keyframe_add_button")
                )
                if (activeKf != null) {
                    IconButton(onClick = { editorViewModel.copyKeyframe(activeKf) }) {
                        Icon(Icons.Default.ContentCopy, "Copy keyframe", tint = SkyCyan, modifier = Modifier.size(18.dp))
                    }
                }
                if (layer != null && state.clipboardKeyframe != null) {
                    IconButton(onClick = { editorViewModel.pasteKeyframeAtPlayhead(layer.id) }) {
                        Icon(Icons.Default.ContentPaste, "Paste keyframe", tint = ElectricViolet, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (layer == null) {
            item {
                Text(
                    "Select a text, sticker, shape, or image layer to add keyframe animations (position, scale, rotation, opacity & Bezier easing).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            item {
                // Visual Proportional Keyframe Timeline Track (tap anywhere to seek playhead)
                val spanStart = layer.startMs
                val spanDur = (layer.endMs - layer.startMs).coerceAtLeast(300L)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CharcoalElevated)
                        .border(1.dp, CharcoalOutline, RoundedCornerShape(8.dp))
                        .pointerInput(layer.id, spanStart, spanDur) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val targetMs = spanStart + (spanDur * frac).toLong()
                                editorViewModel.setPlayheadMs(targetMs)
                            }
                        }
                        .testTag("keyframe_timeline_bar")
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
                        val midY = size.height / 2f
                        drawLine(CharcoalOutline, Offset(8f, midY), Offset(size.width - 8f, midY), strokeWidth = 3f)
                        val playFrac = ((state.playheadMs - spanStart).toFloat() / spanDur.toFloat()).coerceIn(0f, 1f)
                        val playX = 8f + playFrac * (size.width - 16f)
                        drawLine(SkyCyan, Offset(playX, 3f), Offset(playX, size.height - 3f), strokeWidth = 3f)
                        layer.keyframes.sortedBy { it.timeMs }.forEach { kf ->
                            val frac = ((kf.timeMs - spanStart).toFloat() / spanDur.toFloat()).coerceIn(0f, 1f)
                            val cx = 8f + frac * (size.width - 16f)
                            val r = if (kf.id == activeKf?.id) 8f else 6f
                            val dPath = Path().apply {
                                moveTo(cx, midY - r)
                                lineTo(cx + r, midY)
                                lineTo(cx, midY + r)
                                lineTo(cx - r, midY)
                                close()
                            }
                            drawPath(dPath, if (kf.id == activeKf?.id) SkyCyan else ElectricViolet)
                        }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(layer.keyframes.sortedBy { it.timeMs }, key = { it.id }) { kf ->
                        FilterChip(
                            selected = kf.id == activeKf?.id,
                            onClick = {
                                selectedKfId = kf.id
                                editorViewModel.setPlayheadMs(kf.timeMs)
                            },
                            label = { Text("${formatDuration(kf.timeMs)} • ${kf.easing.label}") }
                        )
                    }
                }
            }
            if (activeKf != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Live Easing / Cubic Bezier Preview Graph
                        Canvas(
                            modifier = Modifier
                                .size(68.dp)
                                .background(CharcoalElevated, RoundedCornerShape(8.dp))
                                .border(1.dp, CharcoalOutline, RoundedCornerShape(8.dp))
                                .padding(6.dp)
                        ) {
                            val path = Path()
                            val steps = 24
                            for (i in 0..steps) {
                                val t = i.toFloat() / steps
                                val yVal = KeyframeEngine.evaluateEasing(t, activeKf.easing, activeKf.bezierX1, activeKf.bezierY1, activeKf.bezierX2, activeKf.bezierY2)
                                val px = t * size.width
                                val py = (1f - yVal.coerceIn(0f, 1f)) * size.height
                                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(path, SkyCyan, style = Stroke(width = 3f))
                            drawCircle(ElectricViolet, 4f, Offset(0f, size.height))
                            drawCircle(ElectricViolet, 4f, Offset(size.width, 0f))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(EasingType.entries) { easing ->
                                    FilterChip(
                                        selected = activeKf.easing == easing,
                                        onClick = {
                                            editorViewModel.updateKeyframeEasing(
                                                layer.id, activeKf.id, easing,
                                                activeKf.bezierX1, activeKf.bezierY1, activeKf.bezierX2, activeKf.bezierY2
                                            )
                                        },
                                        label = { Text(easing.label) }
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Scale:${"%.1f".format(activeKf.scale)} Rot:${activeKf.rotationDegrees.toInt()}° Op:${(activeKf.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(1f))
                                IconButton(onClick = { editorViewModel.deleteKeyframe(layer.id, activeKf.id) }) {
                                    Icon(Icons.Default.Delete, "Delete keyframe", tint = ErrorRose, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                if (activeKf.easing == EasingType.CUBIC_BEZIER) {
                    item {
                        EditorSliderRow("Bezier X1", activeKf.bezierX1, 0f..1f, "%.2f".format(activeKf.bezierX1), { v ->
                            editorViewModel.updateKeyframeEasing(layer.id, activeKf.id, EasingType.CUBIC_BEZIER, v, activeKf.bezierY1, activeKf.bezierX2, activeKf.bezierY2)
                        }, accent = SkyCyan)
                        EditorSliderRow("Bezier Y1", activeKf.bezierY1, -0.3f..1.3f, "%.2f".format(activeKf.bezierY1), { v ->
                            editorViewModel.updateKeyframeEasing(layer.id, activeKf.id, EasingType.CUBIC_BEZIER, activeKf.bezierX1, v, activeKf.bezierX2, activeKf.bezierY2)
                        }, accent = ElectricViolet)
                        EditorSliderRow("Bezier X2", activeKf.bezierX2, 0f..1f, "%.2f".format(activeKf.bezierX2), { v ->
                            editorViewModel.updateKeyframeEasing(layer.id, activeKf.id, EasingType.CUBIC_BEZIER, activeKf.bezierX1, activeKf.bezierY1, v, activeKf.bezierY2)
                        }, accent = SkyCyan)
                        EditorSliderRow("Bezier Y2", activeKf.bezierY2, -0.3f..1.3f, "%.2f".format(activeKf.bezierY2), { v ->
                            editorViewModel.updateKeyframeEasing(layer.id, activeKf.id, EasingType.CUBIC_BEZIER, activeKf.bezierX1, activeKf.bezierY1, activeKf.bezierX2, v)
                        }, accent = ElectricViolet)
                    }
                }
                item {
                    val minT = layer.startMs.toFloat()
                    val maxT = layer.endMs.coerceAtLeast(layer.startMs + 300L).toFloat()
                    EditorSliderRow("KF Time", activeKf.timeMs.toFloat().coerceIn(minT, maxT), minT..maxT, formatDuration(activeKf.timeMs), { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, timeMs = v.toLong())
                    }, accent = SkyCyan)
                    EditorSliderRow("KF Pos X", activeKf.posX, -0.25f..1.25f, "${(activeKf.posX * 100).toInt()}%", { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, posX = v)
                    })
                    EditorSliderRow("KF Pos Y", activeKf.posY, -0.25f..1.25f, "${(activeKf.posY * 100).toInt()}%", { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, posY = v)
                    })
                    EditorSliderRow("KF Scale", activeKf.scale, 0.15f..4f, "${"%.2f".format(activeKf.scale)}x", { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, scale = v)
                    }, accent = ElectricViolet)
                    EditorSliderRow("KF Rotate", activeKf.rotationDegrees, -180f..180f, "${activeKf.rotationDegrees.toInt()}°", { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, rotationDegrees = v)
                    })
                    EditorSliderRow("KF Opacity", activeKf.opacity, 0f..1f, "${(activeKf.opacity * 100).toInt()}%", { v ->
                        editorViewModel.updateKeyframeProperties(layer.id, activeKf.id, opacity = v)
                    }, accent = SkyCyan)
                }
            }
        }
    }
}

@Composable
fun StickerAndShapeToolPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onImportImageOverlay: () -> Unit,
    emojiStore: com.example.data.CustomEmojiStore? = com.example.data.CustomEmojiStore.getActiveOrNull(),
    onOpenEmojiStudio: (() -> Unit)? = null
) {
    val selected = state.selectedLayer
    val palette = listOf(0xFFF5F3FF, 0xFFA78BFA, 0xFF67DCEB, 0xFFE7D4A5, 0xFFAAA9BE, 0xFFFB7185, 0xFF101426)
    val quickCustomEmojis = remember(emojiStore) {
        if (emojiStore == null) emptyList()
        else (emojiStore.favoriteEmojis() + emojiStore.recentEmojis() + emojiStore.allEmojis())
            .distinctBy { it.id }
            .take(18)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = onImportImageOverlay,
                        leadingIcon = { Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Import PNG / Image") },
                        modifier = Modifier.testTag("overlay_import_png_button")
                    )
                }
                if (onOpenEmojiStudio != null) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = onOpenEmojiStudio,
                            label = { Text("Custom Emoji Studio") },
                            modifier = Modifier.testTag("sticker_open_emoji_studio_button")
                        )
                    }
                }
            }
        }
        if (quickCustomEmojis.isNotEmpty()) {
            item {
                Text("Custom Emoji Library", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickCustomEmojis, key = { it.id }) { asset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalElevated,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { editorViewModel.addCustomEmojiStickerLayer(asset) }
                                .testTag("sticker_custom_emoji_${asset.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                com.example.ui.screens.EmojiAssetVisual(asset = asset, animTimeMs = 0L, sizeDp = 28)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("Badge Stickers", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BuiltInStudioCatalog.stickerLabels) { lbl ->
                    FilterChip(selected = false, onClick = { editorViewModel.addStickerLayer(lbl) }, label = { Text(lbl) })
                }
            }
        }
        item {
            Text("Quick Emojis", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BuiltInStudioCatalog.emojiStickers) { emoji ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CharcoalElevated,
                        modifier = Modifier.size(48.dp).clickable { editorViewModel.addStickerLayer(emoji) }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 22.sp) }
                    }
                }
            }
        }
        item {
            Text("Vector Shapes", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ShapeKind.entries) { kind ->
                    FilterChip(selected = false, onClick = { editorViewModel.addShapeLayer(kind) }, label = { Text(kind.label) })
                }
            }
        }
        if (selected != null && (selected.type == LayerType.SHAPE || selected.type == LayerType.STICKER || selected.type == LayerType.IMAGE)) {
            item {
                Text("Color / Border / Radius", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(palette) { hex ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (selected.colorHex == hex) 2.dp else 1.dp, if (selected.colorHex == hex) SkyCyan else CharcoalOutline, CircleShape)
                                .clickable { editorViewModel.updateLayer(selected.id) { it.copy(colorHex = hex) } }
                        )
                    }
                }
                EditorSliderRow("Border", selected.strokeWidthDp, 0f..10f, "${selected.strokeWidthDp.toInt()}dp", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(strokeWidthDp = v) }
                })
                EditorSliderRow("Corners", selected.cornerRadiusDp, 0f..36f, "${selected.cornerRadiusDp.toInt()}dp", { v ->
                    editorViewModel.updateLayer(selected.id) { it.copy(cornerRadiusDp = v) }
                })
            }
        }
    }
}

@Composable
fun TypographyToolPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onAddTextDialog: () -> Unit,
    onImportCustomFont: () -> Unit,
    importedFonts: List<ImportedFontRecord> = emptyList(),
    onEditTextLayer: ((StudioLayer) -> Unit)? = null
) {
    val activeText = state.selectedLayer?.takeIf { it.type == LayerType.TEXT }
        ?: state.layers.lastOrNull { it.type == LayerType.TEXT }
    val palette = listOf(0xFFF2EEE7, 0xFFD58B72, 0xFFA9A39A, 0xFFD4B483, 0xFF6B655D, 0xFFC96860, 0xFF171717)
    var showEditTextDialog by remember { mutableStateOf(false) }
    var textDraft by remember(activeText?.id, activeText?.text) { mutableStateOf(activeText?.text.orEmpty()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientActionButton(
                    text = "Add Text Layer",
                    icon = Icons.Default.TextFields,
                    onClick = onAddTextDialog,
                    modifier = Modifier.weight(1f).height(46.dp)
                )
                if (activeText != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CharcoalElevated,
                        border = BorderStroke(1.dp, ElectricViolet.copy(0.55f)),
                        modifier = Modifier.height(46.dp).clickable {
                            if (onEditTextLayer != null) {
                                onEditTextLayer(activeText)
                            } else {
                                textDraft = activeText.text.ifBlank { activeText.name }
                                showEditTextDialog = true
                            }
                        }.testTag("edit_text_content_button")
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, "Edit text", tint = ElectricViolet, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, SkyCyan.copy(0.55f)),
                    modifier = Modifier.height(46.dp).clickable { onImportCustomFont() }.testTag("import_font_button")
                ) {
                    Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FontDownload, "Import font", tint = SkyCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("TTF", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }
        if (activeText != null) {
            item {
                Text("Font", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextScriptFont.entries) { font ->
                        FilterChip(
                            selected = activeText.font == font && (font != TextScriptFont.CUSTOM || activeText.customFontPath == null),
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(font = font) } },
                            label = { Text(font.label) }
                        )
                    }
                }
                if (importedFonts.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("My Fonts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(importedFonts, key = { it.id }) { fontRec ->
                            val previewFamily = remember(fontRec.filePath) {
                                fontRec.loadTypeface()?.let { FontFamily(it) } ?: FontFamily.Default
                            }
                            FilterChip(
                                selected = activeText.font == TextScriptFont.CUSTOM && activeText.customFontPath == fontRec.filePath,
                                onClick = {
                                    editorViewModel.updateLayer(activeText.id, recordUndo = true) {
                                        it.copy(font = TextScriptFont.CUSTOM, customFontPath = fontRec.filePath)
                                    }
                                },
                                label = { Text(fontRec.displayName, fontFamily = previewFamily, maxLines = 1) }
                            )
                        }
                    }
                }
            }
            item {
                Text("Text Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(palette) { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (activeText.colorHex == hex) 2.dp else 1.dp, if (activeText.colorHex == hex) SkyCyan else CharcoalOutline, CircleShape)
                                .clickable { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(colorHex = hex) } }
                        )
                    }
                }
                EditorSliderRow("Size", activeText.fontSizeSp, 12f..64f, "${activeText.fontSizeSp.toInt()}sp", { v ->
                    editorViewModel.updateLayer(activeText.id) { it.copy(fontSizeSp = v) }
                })
                EditorSliderRow("Stroke", activeText.strokeWidthDp, 0f..8f, "${"%.1f".format(activeText.strokeWidthDp)}dp", { v ->
                    editorViewModel.updateLayer(activeText.id) { it.copy(strokeWidthDp = v, outlineEnabled = v > 0.05f) }
                })
                Text("Stroke Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(palette) { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (activeText.strokeColorHex == hex) 2.dp else 1.dp, if (activeText.strokeColorHex == hex) ElectricViolet else CharcoalOutline, CircleShape)
                                .clickable { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(strokeColorHex = hex) } }
                        )
                    }
                }
                EditorSliderRow("Spacing", activeText.letterSpacingEm, -0.04f..0.4f, "%.2f".format(activeText.letterSpacingEm), { v ->
                    editorViewModel.updateLayer(activeText.id) { it.copy(letterSpacingEm = v) }
                })
                EditorSliderRow("Line Ht", activeText.lineHeightMultiplier, 0.8f..2f, "%.2f".format(activeText.lineHeightMultiplier), { v ->
                    editorViewModel.updateLayer(activeText.id) { it.copy(lineHeightMultiplier = v) }
                })
                if (activeText.backgroundPill) {
                    EditorSliderRow("BG Opacity", activeText.backgroundOpacity, 0f..1f, "${(activeText.backgroundOpacity * 100).toInt()}%", { v ->
                        editorViewModel.updateLayer(activeText.id) { it.copy(backgroundOpacity = v) }
                    }, accent = SkyCyan)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudioTextAlign.entries) { align ->
                        FilterChip(
                            selected = activeText.textAlign == align,
                            onClick = { editorViewModel.updateLayer(activeText.id) { it.copy(textAlign = align) } },
                            label = { Text(align.label) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeText.shadowEnabled,
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(shadowEnabled = !it.shadowEnabled) } },
                            label = { Text("Shadow") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeText.glowEnabled,
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(glowEnabled = !it.glowEnabled) } },
                            label = { Text("Glow") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeText.fontWeightBold,
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(fontWeightBold = !it.fontWeightBold) } },
                            label = { Text("Bold") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeText.backgroundPill,
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(backgroundPill = !it.backgroundPill) } },
                            label = { Text("Pill BG") }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextAnimationStyle.entries) { anim ->
                        FilterChip(
                            selected = activeText.animation == anim,
                            onClick = { editorViewModel.updateLayer(activeText.id, recordUndo = true) { it.copy(animation = anim) } },
                            label = { Text(anim.label) }
                        )
                    }
                }
            }
        }
    }

    if (showEditTextDialog && activeText != null) {
        AlertDialog(
            onDismissRequest = { showEditTextDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Edit Text Layer", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    label = { Text("Text Content") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("edit_text_input")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = textDraft.trim()
                    if (trimmed.isNotBlank()) {
                        editorViewModel.updateLayer(activeText.id, recordUndo = true) {
                            it.copy(text = trimmed, name = trimmed.take(22))
                        }
                    }
                    showEditTextDialog = false
                }) { Text("Save", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showEditTextDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
fun CanvasAndRatioPanel(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel
) {
    var widthInput by remember(state.customCanvas.width) { mutableStateOf(state.customCanvas.width.toString()) }
    var heightInput by remember(state.customCanvas.height) { mutableStateOf(state.customCanvas.height.toString()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Preset Aspect Ratios", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AspectRatioOption.entries) { ratio ->
                    FilterChip(
                        selected = !state.customCanvas.enabled && state.aspectRatio == ratio,
                        onClick = { editorViewModel.setAspectRatio(ratio) },
                        label = { Text(ratio.label) }
                    )
                }
            }
        }
        item {
            Text("Custom Canvas Dimensions (px)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = widthInput,
                    onValueChange = { widthInput = it.filter(Char::isDigit).take(4) },
                    label = { Text("Width") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = heightInput,
                    onValueChange = { heightInput = it.filter(Char::isDigit).take(4) },
                    label = { Text("Height") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = state.customCanvas.enabled,
                    onClick = {
                        val w = widthInput.toIntOrNull() ?: 1080
                        val h = heightInput.toIntOrNull() ?: 1920
                        editorViewModel.setCustomCanvasSize(w, h, enabled = true)
                    },
                    label = { Text("Apply") }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Magnetic Alignment & Snap Guides", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Text("Snap layers to center & rule-of-thirds lines", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Switch(
                    checked = state.snapGuidesEnabled,
                    onCheckedChange = { editorViewModel.toggleSnapGuides() }
                )
            }
        }
    }
}
