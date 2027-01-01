package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Vignette
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.VideoClipItem
import com.example.ui.components.GlassNavigationSurface
import com.example.ui.components.UnsavedChangesPill
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.PrimaryAccentContainer
import com.example.ui.theme.SecondaryBackground
import com.example.ui.theme.StudioCoralPink
import com.example.ui.theme.StudioCoralPinkContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.formatDuration
import com.example.viewmodel.formatTimecode

data class StudioToolbarItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color = TextPrimary,
    val active: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit
)

/**
 * Clean mobile-first top bar inspired by modern editors:
 * Back arrow, compact title + ratio/unsaved badge, XML, Save, and coral-pink Export pill.
 */
@Composable
fun StudioMobileTopBar(
    title: String,
    subtitle: String,
    hasUnsavedChanges: Boolean,
    onBack: () -> Unit,
    onOpenXml: () -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit
) {
    GlassNavigationSurface(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 2.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("video_back_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title.ifBlank { "Untitled Video" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    UnsavedChangesPill(hasUnsavedChanges = hasUnsavedChanges)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenXml, modifier = Modifier.testTag("video_xml_button")) {
                Icon(Icons.Default.Code, "Import or export XML", tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onSave, modifier = Modifier.testTag("video_save_button")) {
                Icon(
                    Icons.Default.Save,
                    "Save project",
                    tint = if (hasUnsavedChanges) WarningAmber else TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onExport)
                    .testTag("video_export_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PrimaryAccent
                ) {
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = SecondaryBackground,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * Playback controls positioned directly beneath the large video preview:
 * Timecode on left, Play/Pause + frame step in center, Undo/Redo/Fullscreen on right.
 */
@Composable
fun StudioPlaybackControlBar(
    playheadMs: Long,
    totalDurationMs: Long,
    fps: Int,
    playing: Boolean,
    canPlay: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    fullscreenPreview: Boolean,
    onStepBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onStepForward: () -> Unit,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onToggleFullscreen: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(SecondaryBackground)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        val showInlineUndoRedo = maxWidth >= 390.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Crisp tabular timecode
            Column(modifier = Modifier.widthIn(min = 60.dp)) {
                Text(
                    text = formatTimecode(playheadMs, fps),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = "/ ${formatDuration(totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    ),
                    color = TextSecondary,
                    maxLines = 1
                )
            }

            // Center: Frame Step + Prominent Coral-Pink Play/Pause
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onStepBack,
                    enabled = canPlay
                ) {
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = "Step back 1 frame",
                        tint = if (canPlay) TextSecondary else TextSecondary.copy(0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePlay,
                    enabled = canPlay,
                    modifier = Modifier.testTag("video_play_pause_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (canPlay) PrimaryAccent else CharcoalOutline),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = if (canPlay) SecondaryBackground else TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onStepForward,
                    enabled = canPlay
                ) {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = "Step forward 1 frame",
                        tint = if (canPlay) TextSecondary else TextSecondary.copy(0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Right: Undo/Redo (on >=390dp) & Preview expand (always visible)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showInlineUndoRedo) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) TextPrimary else TextSecondary.copy(0.3f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = canRedo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) TextPrimary else TextSecondary.copy(0.3f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("video_workspace_preset_button")
                ) {
                    Icon(
                        if (fullscreenPreview) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = if (fullscreenPreview) "Exit fullscreen preview" else "Expand preview",
                        tint = if (fullscreenPreview) StudioCoralPink else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Primary bottom horizontal editing toolbar (InShot-inspired order):
 * Canvas, Audio, Sticker, Text, Effects, Filters, PIP — plus scrollable pro tools.
 */
@Composable
fun PrimaryBottomEditingToolbar(
    activeTool: String?,
    onSelectTool: (String) -> Unit,
    onOpenSelectedClipTools: (() -> Unit)? = null,
    onAddMedia: (() -> Unit)? = null,
    onOpenTemplates: (() -> Unit)? = null,
    onOpenAiLab: (() -> Unit)? = null,
    onOpenXml: (() -> Unit)? = null,
    onOpenTimeMachine: (() -> Unit)? = null,
    onOpenMultiVersion: (() -> Unit)? = null
) {
    val primaryItems = buildList {
        if (onAddMedia != null) {
            add(StudioToolbarItem("MEDIA", "Media", Icons.Default.VideoLibrary, testTag = "tool_tab_media") { onAddMedia() })
        }
        add(StudioToolbarItem("RATIO", "Canvas", Icons.Default.Crop, testTag = "tool_tab_ratio") { onSelectTool("RATIO") })
        add(StudioToolbarItem("AUDIO", "Audio", Icons.Default.MusicNote, testTag = "tool_tab_audio") { onSelectTool("AUDIO") })
        add(StudioToolbarItem("STICKERS", "Sticker", Icons.Default.SentimentSatisfiedAlt, testTag = "tool_tab_stickers") { onSelectTool("STICKERS") })
        add(StudioToolbarItem("TEXT", "Text", Icons.Default.TextFields, testTag = "tool_tab_text") { onSelectTool("TEXT") })
        add(StudioToolbarItem("FX_STACK", "Effects", Icons.Default.AutoFixHigh, testTag = "tool_tab_fx_stack") { onSelectTool("FX_STACK") })
        add(StudioToolbarItem("GRADE", "Filters", Icons.Default.FilterBAndW, testTag = "tool_tab_grade") { onSelectTool("GRADE") })
        add(StudioToolbarItem("FX", "PIP", Icons.Default.PictureInPictureAlt, testTag = "tool_tab_fx") { onSelectTool("FX") })
        if (onOpenTimeMachine != null) {
            add(StudioToolbarItem("TIME_MACHINE", "History", Icons.Default.History, testTag = "tool_tab_time_machine") { onOpenTimeMachine() })
        }
        if (onOpenMultiVersion != null) {
            add(StudioToolbarItem("VERSIONS", "Versions", Icons.Default.Layers, testTag = "tool_tab_versions") { onOpenMultiVersion() })
        }
        if (onOpenTemplates != null) {
            add(StudioToolbarItem("TEMPLATES", "Templates", Icons.Default.Style, testTag = "tool_tab_templates") { onOpenTemplates() })
        }
        if (onOpenAiLab != null) {
            add(StudioToolbarItem("AI_LAB", "AI Lab", Icons.Default.AutoAwesome, testTag = "tool_tab_ai_lab") { onOpenAiLab() })
        }
        if (onOpenXml != null) {
            add(StudioToolbarItem("XML", "XML", Icons.Default.Code, testTag = "tool_tab_xml") { onOpenXml() })
        }
        // Secondary pro capabilities remain 1 tap away on horizontal scroll
        add(StudioToolbarItem("LAYERS", "Layers", Icons.Default.Layers, testTag = "tool_tab_layers") { onSelectTool("LAYERS") })
        add(StudioToolbarItem("KF", "Keyframe", Icons.Default.Diamond, testTag = "tool_tab_kf") { onSelectTool("KF") })
        add(StudioToolbarItem("MASKS", "Mask", Icons.Default.Vignette, testTag = "tool_tab_masks") { onSelectTool("MASKS") })
        add(StudioToolbarItem("SPEED", "Ramp", Icons.Default.Speed, testTag = "tool_tab_speed") { onSelectTool("SPEED") })
        add(StudioToolbarItem("PRESETS", "Presets", Icons.Default.Bookmark, testTag = "tool_tab_presets") { onSelectTool("PRESETS") })
    }

    Surface(
        color = SecondaryBackground,
        border = BorderStroke(0.8.dp, CharcoalOutline),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("primary_editing_toolbar")
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenSelectedClipTools != null) {
                item(key = "clip_edit_shortcut") {
                    ToolbarIconButton(
                        label = "Edit Clip",
                        icon = Icons.Default.ContentCut,
                        active = false,
                        tint = StudioCoralPink,
                        testTag = "tool_tab_edit",
                        onClick = onOpenSelectedClipTools
                    )
                }
            }
            items(primaryItems, key = { it.key }) { item ->
                ToolbarIconButton(
                    label = item.label,
                    icon = item.icon,
                    active = activeTool == item.key,
                    tint = TextPrimary,
                    testTag = item.testTag,
                    onClick = item.onClick
                )
            }
        }
    }
}

/**
 * Contextual video clip editing toolbar displayed when a video clip is selected:
 * Back button + Split, Trim, Copy, Delete, Rotate, Freeze, Speed, Volume
 * (plus scrollable Reverse, Flip H/V, V1/V2, Transform, Mask, Reorder).
 */
@Composable
fun ContextualClipEditingToolbar(
    selectedClip: VideoClipItem,
    activeSubPanel: String?,
    isReversing: Boolean,
    onDismissContext: () -> Unit,
    onSplit: () -> Unit,
    onToggleTrim: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRotate: () -> Unit,
    onFreeze: () -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleVolume: () -> Unit,
    onReverse: () -> Unit,
    onToggleTransform: () -> Unit,
    onOpenMasks: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit
) {
    val actions = listOf(
        StudioToolbarItem("SPLIT", "Split", Icons.Default.ContentCut, testTag = "ctx_clip_split") { onSplit() },
        StudioToolbarItem("TRIM", "Trim", Icons.Default.SwapHoriz, active = activeSubPanel == "CLIP_TRIM", testTag = "ctx_clip_trim") { onToggleTrim() },
        StudioToolbarItem("COPY", "Copy", Icons.Default.ContentCopy, testTag = "ctx_clip_copy") { onCopy() },
        StudioToolbarItem("DELETE", "Delete", Icons.Default.DeleteOutline, tint = ErrorRose, testTag = "ctx_clip_delete") { onDelete() },
        StudioToolbarItem("ROTATE", "Rotate", Icons.AutoMirrored.Filled.RotateRight, testTag = "ctx_clip_rotate") { onRotate() },
        StudioToolbarItem("FREEZE", "Freeze", Icons.Default.AcUnit, testTag = "ctx_clip_freeze") { onFreeze() },
        StudioToolbarItem("SPEED", "Speed", Icons.Default.Speed, active = activeSubPanel == "CLIP_SPEED", testTag = "ctx_clip_speed") { onToggleSpeed() },
        StudioToolbarItem(
            "VOLUME",
            if (selectedClip.muted) "Muted" else "Volume",
            if (selectedClip.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            active = activeSubPanel == "CLIP_VOLUME",
            tint = if (selectedClip.muted) WarningAmber else TextPrimary,
            testTag = "ctx_clip_volume"
        ) { onToggleVolume() },
        StudioToolbarItem(
            "REVERSE",
            if (selectedClip.reversed) "Unreverse" else if (isReversing) "Reversing" else "Reverse",
            Icons.AutoMirrored.Filled.Undo,
            active = selectedClip.reversed,
            testTag = "ctx_clip_reverse"
        ) { if (!isReversing) onReverse() },
        StudioToolbarItem("TRANSFORM", "Transform", Icons.Default.Tune, active = activeSubPanel == "CLIP_TRANSFORM", testTag = "ctx_clip_transform") { onToggleTransform() },
        StudioToolbarItem("MASK", "Mask", Icons.Default.Vignette, active = activeSubPanel == "MASKS", testTag = "ctx_clip_mask") { onOpenMasks() },
        StudioToolbarItem("LEFT", "Move L", Icons.AutoMirrored.Filled.ArrowBack, testTag = "ctx_clip_left") { onMoveLeft() },
        StudioToolbarItem("RIGHT", "Move R", Icons.AutoMirrored.Filled.ArrowForward, testTag = "ctx_clip_right") { onMoveRight() }
    )

    Surface(
        color = SecondaryBackground,
        border = BorderStroke(0.8.dp, CharcoalOutline),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("contextual_clip_toolbar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left dismiss pill returns smoothly to Primary Toolbar
            Box(
                modifier = Modifier
                    .padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                    .size(width = 48.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioCoralPinkContainer)
                    .border(0.8.dp, StudioCoralPink.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onDismissContext)
                    .testTag("ctx_clip_close"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Done editing clip",
                    tint = StudioCoralPink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(CharcoalOutline)
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(actions, key = { it.key }) { item ->
                    ToolbarIconButton(
                        label = item.label,
                        icon = item.icon,
                        active = item.active,
                        tint = item.tint,
                        testTag = item.testTag,
                        onClick = item.onClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    tint: Color,
    testTag: String?,
    onClick: () -> Unit
) {
    val activeColor = StudioCoralPink
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) StudioCoralPinkContainer else Color.Transparent)
            .border(
                width = if (active) 0.8.dp else 0.dp,
                color = if (active) StudioCoralPink.copy(alpha = 0.35f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) activeColor else tint.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Rounded-top inline dark charcoal drawer container used by every tool & contextual sheet.
 */
@Composable
fun StudioToolSheetContainer(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        color = CharcoalElevated,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = BorderStroke(0.8.dp, CharcoalOutline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(StudioCoralPink)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("tool_sheet_close_button")) {
                    Icon(Icons.Default.Check, contentDescription = "Apply and close", tint = StudioCoralPink, modifier = Modifier.size(20.dp))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun ClipTrimSheetContent(
    clip: VideoClipItem,
    onTrimChange: (Long, Long) -> Unit
) {
    val maxDur = clip.originalDurationMs.toFloat().coerceAtLeast(1000f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("In: ${formatDuration(clip.trimStartMs)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("Duration: ${formatDuration(clip.trimmedDurationMs)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = StudioCoralPink)
            Text("Out: ${formatDuration(clip.trimEndMs)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        RangeSlider(
            value = clip.trimStartMs.toFloat().coerceIn(0f, maxDur)..clip.trimEndMs.toFloat().coerceIn(0f, maxDur),
            onValueChange = { range -> onTrimChange(range.start.toLong(), range.endInclusive.toLong()) },
            valueRange = 0f..maxDur,
            colors = SliderDefaults.colors(
                thumbColor = StudioCoralPink,
                activeTrackColor = StudioCoralPink,
                inactiveTrackColor = CharcoalOutline
            )
        )
        Text(
            "Tip: You can also drag the left or right trim handles directly on the timeline.",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextSecondary
        )
    }
}

@Composable
fun ClipSpeedSheetContent(
    clip: VideoClipItem,
    onSetSpeed: (Float) -> Unit,
    onOpenSpeedRamp: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Current Speed: ${"%.2f".format(clip.speed)}x • Clip length ${formatDuration(clip.trimmedDurationMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)) { spd ->
                val selected = kotlin.math.abs(clip.speed - spd) < 0.01f
                FilterChip(
                    selected = selected,
                    onClick = { onSetSpeed(spd) },
                    label = { Text("${spd}x") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryAccent,
                        selectedLabelColor = SecondaryBackground
                    )
                )
            }
        }
        FilterChip(
            selected = false,
            onClick = onOpenSpeedRamp,
            leadingIcon = { Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = StudioCoralPink) },
            label = { Text("Open Speed Curve & Motion Tracking") }
        )
    }
}

@Composable
fun ClipVolumeSheetContent(
    clip: VideoClipItem,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (clip.muted) "Clip audio muted" else "Clip volume: ${(clip.volume * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (clip.muted) WarningAmber else TextPrimary
            )
            FilterChip(
                selected = clip.muted,
                onClick = onToggleMute,
                leadingIcon = {
                    Icon(
                        if (clip.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(if (clip.muted) "Unmute" else "Mute") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WarningAmber.copy(alpha = 0.25f),
                    selectedLabelColor = WarningAmber
                )
            )
        }
        Slider(
            value = if (clip.muted) 0f else clip.volume.coerceIn(0f, 1f),
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = StudioCoralPink,
                activeTrackColor = StudioCoralPink,
                inactiveTrackColor = CharcoalOutline
            )
        )
    }
}
