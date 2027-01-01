package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.engine.ClipThumbnailCache
import com.example.model.AudioTrackLayer
import com.example.model.LayerType
import com.example.model.VideoClipItem
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.CharcoalOutlineSubtle
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SecondaryBackground
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.StudioCoralPink
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrackAudio
import com.example.ui.theme.TrackOverlay
import com.example.ui.theme.TrackText
import com.example.ui.theme.TrackVideo
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.TimelineTarget
import com.example.viewmodel.formatDuration
import com.example.viewmodel.formatTimecode
import kotlin.math.abs

private val RULER_HEIGHT = 22.dp
private val VIDEO_LANE_HEIGHT = 42.dp
private val AUDIO_LANE_HEIGHT = 34.dp
private val OVERLAY_LANE_HEIGHT = 30.dp
private val LANE_GAP = 4.dp
private val HEADER_WIDTH = 56.dp
private val TRIM_HANDLE_TOUCH_WIDTH = 16.dp
private val TRIM_HANDLE_VISUAL_WIDTH = 6.dp
private val SNAP_GUIDE_COLOR = WarningAmber

/**
 * Touch-based multi-track timeline editor:
 * - Always-visible draggable left/right edge trim handles on EVERY video and audio clip.
 * - Direct horizontal clip movement + vertical lane transfer (V1 <-> V2, A1 <-> A2) with snapping
 *   and live vertical alignment guide line.
 * - Two-finger pinch-to-zoom without interfering with single-finger scrolling or clip editing.
 * - Crisp Canvas time ruler with major/minor ticks, tap-to-seek, and drag scrubbing.
 * - Low-RAM cached video frame thumbnail strips and full-width audio waveforms.
 * - Quick toolbar: frame step, split at playhead, duplicate, delete, undo/redo, and zoom controls.
 */
@Composable
fun MultiTrackTimeline(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onAddVideoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val totalMs = state.totalDurationMs.coerceAtLeast(10_000L)
    val pxPerSecDp = (42f * state.timelineZoom).coerceIn(18f, 160f)
    val pxPerSecPx = with(density) { pxPerSecDp.dp.toPx().coerceAtLeast(1f) }
    val timelineWidthDp = ((totalMs / 1000f) * pxPerSecDp + 64f).coerceAtLeast(300f).dp
    val laneSwitchThresholdPx = with(density) { 26.dp.toPx() }
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    var activeSnapGuideMs by remember { mutableStateOf<Long?>(null) }
    val latestZoom by rememberUpdatedState(state.timelineZoom)

    val sortedLayers = state.layers.sortedByDescending { it.zIndex }
    val overlayLanesCount = sortedLayers.size.coerceAtLeast(1)

    val videoGroupHeight = VIDEO_LANE_HEIGHT * 2 + LANE_GAP
    val audioGroupHeight = AUDIO_LANE_HEIGHT * 2 + LANE_GAP
    val overlayGroupHeight = OVERLAY_LANE_HEIGHT * overlayLanesCount + LANE_GAP * (overlayLanesCount - 1)
    val totalTimelineContentHeight = RULER_HEIGHT + LANE_GAP + videoGroupHeight + LANE_GAP + overlayGroupHeight + LANE_GAP + audioGroupHeight

    val hasActiveItem = when (state.activeTimelineTarget) {
        TimelineTarget.VIDEO -> state.selectedClip != null
        TimelineTarget.AUDIO -> state.selectedAudioTrack != null
        TimelineTarget.LAYER -> state.selectedLayer != null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SecondaryBackground)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Primary timeline control toolbar: Frame Step, Timecode, Split, Duplicate, Delete, Undo/Redo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(
                onClick = { editorViewModel.stepPlayheadByFrames(-1) },
                modifier = Modifier.testTag("timeline_prev_frame_button")
            ) {
                Icon(Icons.Default.ChevronLeft, "Previous frame", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = formatTimecode(state.playheadMs, state.exportSettings.fps),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = StudioCoralPink,
                maxLines = 1
            )
            IconButton(
                onClick = { editorViewModel.stepPlayheadByFrames(1) },
                modifier = Modifier.testTag("timeline_next_frame_button")
            ) {
                Icon(Icons.Default.ChevronRight, "Next frame", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }

            IconButton(
                onClick = { editorViewModel.splitActiveTimelineItemAtPlayhead() },
                enabled = hasActiveItem,
                modifier = Modifier.testTag("timeline_split_button")
            ) {
                Icon(
                    Icons.Default.ContentCut,
                    "Split at playhead",
                    tint = if (hasActiveItem) StudioCoralPink else TextSecondary.copy(0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { editorViewModel.duplicateActiveTimelineItem() },
                enabled = hasActiveItem,
                modifier = Modifier.testTag("timeline_duplicate_button")
            ) {
                Icon(
                    Icons.Default.ContentCopy,
                    "Duplicate selected",
                    tint = if (hasActiveItem) TextPrimary else TextSecondary.copy(0.35f),
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(
                onClick = { editorViewModel.deleteActiveTimelineItem() },
                enabled = hasActiveItem,
                modifier = Modifier.testTag("timeline_delete_button")
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    "Delete selected",
                    tint = if (hasActiveItem) ErrorRose else TextSecondary.copy(0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { editorViewModel.undo() },
                enabled = state.canUndo,
                modifier = Modifier.testTag("timeline_undo_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    "Undo",
                    tint = if (state.canUndo) TextPrimary else TextSecondary.copy(0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { editorViewModel.redo() },
                enabled = state.canRedo,
                modifier = Modifier.testTag("timeline_redo_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    "Redo",
                    tint = if (state.canRedo) TextPrimary else TextSecondary.copy(0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = { editorViewModel.setTimelineZoom(state.timelineZoom - 0.3f) },
                modifier = Modifier.testTag("timeline_zoom_out_button")
            ) {
                Icon(Icons.Default.ZoomOut, "Zoom out timeline", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
            Text(
                "${"%.1f".format(state.timelineZoom)}x",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
            IconButton(
                onClick = { editorViewModel.setTimelineZoom(state.timelineZoom + 0.3f) },
                modifier = Modifier.testTag("timeline_zoom_in_button")
            ) {
                Icon(Icons.Default.ZoomIn, "Zoom in timeline", tint = TextSecondary, modifier = Modifier.size(19.dp))
            }
        }

        // Playhead Scrubber Slider synced directly with ExoPlayer seek
        Slider(
            value = state.playheadMs.toFloat().coerceIn(0f, totalMs.toFloat()),
            onValueChange = { editorViewModel.seekPlayheadTo(it.toLong()) },
            valueRange = 0f..totalMs.toFloat(),
            colors = SliderDefaults.colors(thumbColor = StudioCoralPink, activeTrackColor = StudioCoralPink, inactiveTrackColor = CharcoalOutline),
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .testTag("timeline_playhead_slider")
        )

        // Multi-Track Headers + Pinch-Zoomable Scrollable Track Area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 196.dp)
                .verticalScroll(vScroll)
        ) {
            // Sticky Left Track Headers (V2, V1, Overlay, A1, A2)
            Column(
                modifier = Modifier.width(HEADER_WIDTH),
                verticalArrangement = Arrangement.spacedBy(LANE_GAP)
            ) {
                Spacer(Modifier.height(RULER_HEIGHT))
                TrackHeaderCell(
                    label = "V2",
                    tint = TrackVideo.copy(0.9f),
                    visible = state.tracksMeta.videoVisible,
                    locked = state.tracksMeta.videoLocked,
                    heightDp = VIDEO_LANE_HEIGHT,
                    onToggleVisible = { editorViewModel.updateTracksMeta { it.copy(videoVisible = !it.videoVisible) } },
                    onToggleLocked = { editorViewModel.updateTracksMeta { it.copy(videoLocked = !it.videoLocked) } }
                )
                TrackHeaderCell(
                    label = "V1",
                    tint = TrackVideo,
                    visible = state.tracksMeta.videoVisible,
                    locked = state.tracksMeta.videoLocked,
                    heightDp = VIDEO_LANE_HEIGHT,
                    onToggleVisible = { editorViewModel.updateTracksMeta { it.copy(videoVisible = !it.videoVisible) } },
                    onToggleLocked = { editorViewModel.updateTracksMeta { it.copy(videoLocked = !it.videoLocked) } }
                )
                TrackHeaderCell(
                    label = "T/S",
                    tint = TrackText,
                    visible = state.tracksMeta.overlayVisible,
                    locked = state.tracksMeta.overlayLocked,
                    heightDp = overlayGroupHeight,
                    icon = Icons.Default.Layers,
                    onToggleVisible = { editorViewModel.updateTracksMeta { it.copy(overlayVisible = !it.overlayVisible) } },
                    onToggleLocked = { editorViewModel.updateTracksMeta { it.copy(overlayLocked = !it.overlayLocked) } }
                )
                TrackHeaderCell(
                    label = "A1",
                    tint = TrackAudio,
                    visible = state.tracksMeta.audioVisible,
                    locked = state.tracksMeta.audioLocked,
                    heightDp = AUDIO_LANE_HEIGHT,
                    onToggleVisible = { editorViewModel.updateTracksMeta { it.copy(audioVisible = !it.audioVisible) } },
                    onToggleLocked = { editorViewModel.updateTracksMeta { it.copy(audioLocked = !it.audioLocked) } }
                )
                TrackHeaderCell(
                    label = "A2",
                    tint = TrackAudio.copy(0.85f),
                    visible = state.tracksMeta.audioVisible,
                    locked = state.tracksMeta.audioLocked,
                    heightDp = AUDIO_LANE_HEIGHT,
                    onToggleVisible = { editorViewModel.updateTracksMeta { it.copy(audioVisible = !it.audioVisible) } },
                    onToggleLocked = { editorViewModel.updateTracksMeta { it.copy(audioLocked = !it.audioLocked) } }
                )
            }

            Spacer(Modifier.width(4.dp))

            // Pinch-to-Zoom + Horizontally Scrollable Lanes
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(Unit) {
                        // Intercept ONLY multi-touch pinch gestures so single-finger scroll & drags pass through untouched.
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    if (abs(zoomChange - 1f) > 0.005f) {
                                        editorViewModel.setTimelineZoom(latestZoom * zoomChange)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .horizontalScroll(hScroll)
            ) {
                Column(
                    modifier = Modifier.width(timelineWidthDp),
                    verticalArrangement = Arrangement.spacedBy(LANE_GAP)
                ) {
                    // Accurate Canvas Time Ruler (tap or scrub horizontally to seek playhead)
                    TimelineRuler(
                        totalMs = totalMs,
                        pxPerSecDp = pxPerSecDp,
                        pxPerSecPx = pxPerSecPx,
                        zoom = state.timelineZoom,
                        onSeek = { editorViewModel.seekPlayheadTo(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RULER_HEIGHT)
                            .testTag("timeline_ruler")
                    )

                    // Shared V2 (top, trackIndex = 1) + V1 (bottom, trackIndex = 0) container
                    // Keeps clip gestures alive when dragging vertically between V1 and V2.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(videoGroupHeight)
                            .testTag("timeline_video_tracks")
                    ) {
                        // V2 lane background
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(VIDEO_LANE_HEIGHT)
                                .background(CharcoalElevated.copy(0.32f), RoundedCornerShape(6.dp))
                                .border(0.6.dp, CharcoalOutlineSubtle, RoundedCornerShape(6.dp))
                                .testTag("timeline_track_v2"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.clips.none { it.trackIndex == 1 }) {
                                Text("  V2 Overlay / B-Roll", style = MaterialTheme.typography.labelSmall, color = TextSecondary.copy(0.76f))
                            }
                        }

                        // V1 lane background
                        Box(
                            modifier = Modifier
                                .offset(y = VIDEO_LANE_HEIGHT + LANE_GAP)
                                .fillMaxWidth()
                                .height(VIDEO_LANE_HEIGHT)
                                .background(CharcoalElevated.copy(0.48f), RoundedCornerShape(6.dp))
                                .border(0.6.dp, CharcoalOutlineSubtle, RoundedCornerShape(6.dp))
                                .testTag("timeline_track_v1"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.clips.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CharcoalHigh,
                                    border = BorderStroke(0.8.dp, StudioCoralPink.copy(0.72f)),
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .height(VIDEO_LANE_HEIGHT - 4.dp)
                                        .width(152.dp)
                                        .clickable { onAddVideoClick() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("+ Add Video Clip", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                                    }
                                }
                            } else if (state.clips.none { it.trackIndex == 0 }) {
                                Text("  V1 Main Track", style = MaterialTheme.typography.labelSmall, color = TextSecondary.copy(0.76f))
                            }
                        }

                        // Video Clips positioned by real startOffsetMs and trackIndex
                        state.clips.forEach { clip ->
                            key(clip.id) {
                                val isSel = clip.id == state.selectedClip?.id && state.activeTimelineTarget == TimelineTarget.VIDEO
                                val canEdit = !clip.locked && !state.tracksMeta.videoLocked
                                val startDp = ((clip.startOffsetMs / 1000f) * pxPerSecDp).dp
                                val wDp = ((clip.trimmedDurationMs / 1000f) * pxPerSecDp).coerceAtLeast(48f).dp
                                val topDp = if (clip.trackIndex == 1) 0.dp else VIDEO_LANE_HEIGHT + LANE_GAP
                                val latestClip by rememberUpdatedState(clip)
                                val latestSnapEnabled by rememberUpdatedState(state.snapGuidesEnabled)

                                // Low-RAM cached frame thumbnails
                                val thumbCount = (wDp.value / 42f).toInt().coerceIn(1, 5)
                                var thumbs by remember(clip.uri) {
                                    mutableStateOf(ClipThumbnailCache.getCached(clip.uri, clip.trimStartMs, clip.trimEndMs, thumbCount).orEmpty())
                                }
                                LaunchedEffect(clip.uri, clip.trimStartMs / 250L, clip.trimEndMs / 250L, thumbCount) {
                                    val loaded = ClipThumbnailCache.loadStrip(context, clip.uri, clip.trimStartMs, clip.trimEndMs, thumbCount)
                                    if (loaded.isNotEmpty()) thumbs = loaded
                                }

                                VideoTimelineClipBlock(
                                    clip = clip,
                                    thumbs = thumbs,
                                    isSelected = isSel,
                                    trackVisible = state.tracksMeta.videoVisible,
                                    canEdit = canEdit,
                                    widthDp = wDp,
                                    laneSwitchThresholdPx = laneSwitchThresholdPx,
                                    pxPerSecPx = pxPerSecPx,
                                    onSelect = { editorViewModel.selectClip(clip.id) },
                                    onDragStart = {
                                        editorViewModel.selectClip(clip.id)
                                        editorViewModel.recordUndoCheckpoint()
                                    },
                                    onMove = { deltaMs, targetTrack ->
                                        activeSnapGuideMs = editorViewModel.moveVideoClipTiming(
                                            clipId = latestClip.id,
                                            deltaMs = deltaMs,
                                            targetTrackIndex = targetTrack,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onTrimLeft = { deltaTimelineMs ->
                                        val cur = latestClip
                                        val deltaSourceMs = (deltaTimelineMs * cur.speed.coerceIn(0.25f, 4f)).toLong()
                                        activeSnapGuideMs = editorViewModel.trimVideoClipEdge(
                                            clipId = cur.id,
                                            newTrimStartMs = cur.trimStartMs + deltaSourceMs,
                                            newTrimEndMs = cur.trimEndMs,
                                            anchorRightEdge = true,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onTrimRight = { deltaTimelineMs ->
                                        val cur = latestClip
                                        val deltaSourceMs = (deltaTimelineMs * cur.speed.coerceIn(0.25f, 4f)).toLong()
                                        activeSnapGuideMs = editorViewModel.trimVideoClipEdge(
                                            clipId = cur.id,
                                            newTrimStartMs = cur.trimStartMs,
                                            newTrimEndMs = cur.trimEndMs + deltaSourceMs,
                                            anchorRightEdge = false,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onDragFinished = { activeSnapGuideMs = null },
                                    modifier = Modifier
                                        .offset(x = startDp, y = topDp)
                                        .zIndex(if (isSel) 2f else 1f)
                                )
                            }
                        }
                    }

                    // Overlay Layer Lanes (distinct lane per overlay layer + trim handles + keyframe diamonds)
                    if (sortedLayers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(OVERLAY_LANE_HEIGHT)
                                .background(CharcoalElevated.copy(0.42f), RoundedCornerShape(6.dp))
                                .border(0.6.dp, CharcoalOutlineSubtle, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text("  Text, Sticker & PIP Layers", style = MaterialTheme.typography.labelSmall, color = TextSecondary.copy(0.76f))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(LANE_GAP)) {
                            sortedLayers.forEach { layer ->
                                key(layer.id) {
                                    val isSel = layer.id == state.selectedLayerId && state.activeTimelineTarget == TimelineTarget.LAYER
                                    val canEdit = !layer.locked && !state.tracksMeta.overlayLocked
                                    val startDp = ((layer.startMs / 1000f) * pxPerSecDp).dp
                                    val wDp = (((layer.endMs - layer.startMs).coerceAtLeast(500L) / 1000f) * pxPerSecDp).coerceAtLeast(52f).dp
                                    val trackColor = when (layer.type) {
                                        LayerType.TEXT -> TrackText
                                        LayerType.STICKER -> TrackText
                                        LayerType.SHAPE -> SkyCyan
                                        LayerType.IMAGE, LayerType.VIDEO_PIP -> TrackOverlay
                                    }
                                    val latestLayer by rememberUpdatedState(layer)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(OVERLAY_LANE_HEIGHT)
                                            .background(CharcoalElevated.copy(0.28f), RoundedCornerShape(5.dp))
                                            .testTag("timeline_layer_lane_${layer.id}")
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = trackColor.copy(
                                                alpha = if (!layer.visible || !state.tracksMeta.overlayVisible) 0.18f else if (isSel) 0.80f else 0.44f
                                            ),
                                            border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) SkyCyan else trackColor.copy(0.75f)),
                                            modifier = Modifier
                                                .offset(x = startDp)
                                                .height(OVERLAY_LANE_HEIGHT)
                                                .width(wDp)
                                                .clickable { editorViewModel.selectLayer(layer.id) }
                                                .pointerInput(layer.id, canEdit, pxPerSecPx) {
                                                    if (canEdit) {
                                                        detectHorizontalDragGestures(
                                                            onDragStart = {
                                                                editorViewModel.selectLayer(layer.id)
                                                                editorViewModel.recordUndoCheckpoint()
                                                            },
                                                            onDragEnd = { activeSnapGuideMs = null },
                                                            onDragCancel = { activeSnapGuideMs = null }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            val deltaMs = ((dragAmount / pxPerSecPx) * 1000f).toLong()
                                                            if (deltaMs != 0L) editorViewModel.moveLayerTiming(layer.id, deltaMs)
                                                        }
                                                    }
                                                }
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                Text(
                                                    text = layer.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .align(Alignment.CenterStart)
                                                        .padding(horizontal = if (canEdit) 16.dp else 6.dp)
                                                )

                                                // Keyframe diamond markers
                                                val spanMs = (layer.endMs - layer.startMs).coerceAtLeast(1L)
                                                layer.keyframes.forEach { kf ->
                                                    val frac = ((kf.timeMs - layer.startMs).toFloat() / spanMs).coerceIn(0f, 1f)
                                                    Icon(
                                                        Icons.Default.Diamond,
                                                        contentDescription = "Keyframe",
                                                        tint = SkyCyan,
                                                        modifier = Modifier
                                                            .align(Alignment.CenterStart)
                                                            .offset(x = (wDp * frac) - 5.dp)
                                                            .size(10.dp)
                                                    )
                                                }

                                                if (canEdit) {
                                                    TrimEdgeHandle(
                                                        isLeft = true,
                                                        isSelected = isSel,
                                                        accentColor = SkyCyan,
                                                        tag = "layer_trim_left_${layer.id}",
                                                        pxPerSecPx = pxPerSecPx,
                                                        onDragStart = {
                                                            editorViewModel.selectLayer(layer.id)
                                                            editorViewModel.recordUndoCheckpoint()
                                                        },
                                                        onDragDeltaMs = { deltaMs ->
                                                            val cur = latestLayer
                                                            editorViewModel.trimLayerTiming(cur.id, cur.startMs + deltaMs, cur.endMs)
                                                        },
                                                        onDragEnd = { activeSnapGuideMs = null },
                                                        modifier = Modifier.align(Alignment.CenterStart)
                                                    )
                                                    TrimEdgeHandle(
                                                        isLeft = false,
                                                        isSelected = isSel,
                                                        accentColor = SkyCyan,
                                                        tag = "layer_trim_right_${layer.id}",
                                                        pxPerSecPx = pxPerSecPx,
                                                        onDragStart = {
                                                            editorViewModel.selectLayer(layer.id)
                                                            editorViewModel.recordUndoCheckpoint()
                                                        },
                                                        onDragDeltaMs = { deltaMs ->
                                                            val cur = latestLayer
                                                            editorViewModel.trimLayerTiming(cur.id, cur.startMs, cur.endMs + deltaMs)
                                                        },
                                                        onDragEnd = { activeSnapGuideMs = null },
                                                        modifier = Modifier.align(Alignment.CenterEnd)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Shared A1 (top, trackIndex = 0) + A2 (bottom, trackIndex = 1) container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(audioGroupHeight)
                            .testTag("timeline_audio_tracks")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AUDIO_LANE_HEIGHT)
                                .background(CharcoalElevated.copy(0.42f), RoundedCornerShape(6.dp))
                                .border(0.6.dp, CharcoalOutlineSubtle, RoundedCornerShape(6.dp))
                                .testTag("timeline_track_a1"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.audioTracks.none { it.trackIndex == 0 }) {
                                Text("  A1 Audio Track", style = MaterialTheme.typography.labelSmall, color = TextSecondary.copy(0.76f))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .offset(y = AUDIO_LANE_HEIGHT + LANE_GAP)
                                .fillMaxWidth()
                                .height(AUDIO_LANE_HEIGHT)
                                .background(CharcoalElevated.copy(0.32f), RoundedCornerShape(6.dp))
                                .border(0.6.dp, CharcoalOutlineSubtle, RoundedCornerShape(6.dp))
                                .testTag("timeline_track_a2"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.audioTracks.none { it.trackIndex == 1 }) {
                                Text("  A2 Music / SFX", style = MaterialTheme.typography.labelSmall, color = TextSecondary.copy(0.76f))
                            }
                        }

                        state.audioTracks.forEach { track ->
                            key(track.id) {
                                val isSel = track.id == state.selectedAudioId && state.activeTimelineTarget == TimelineTarget.AUDIO
                                val canEdit = !track.locked && !state.tracksMeta.audioLocked
                                val startDp = ((track.startOffsetMs / 1000f) * pxPerSecDp).dp
                                val wDp = ((track.trimmedDurationMs / 1000f) * pxPerSecDp).coerceAtLeast(56f).dp
                                val topDp = if (track.trackIndex == 1) AUDIO_LANE_HEIGHT + LANE_GAP else 0.dp
                                val latestTrack by rememberUpdatedState(track)
                                val latestSnapEnabled by rememberUpdatedState(state.snapGuidesEnabled)

                                AudioTimelineClipBlock(
                                    track = track,
                                    isSelected = isSel,
                                    trackVisible = state.tracksMeta.audioVisible,
                                    canEdit = canEdit,
                                    widthDp = wDp,
                                    laneSwitchThresholdPx = laneSwitchThresholdPx,
                                    pxPerSecPx = pxPerSecPx,
                                    onSelect = { editorViewModel.selectAudioTrack(track.id) },
                                    onDragStart = {
                                        editorViewModel.selectAudioTrack(track.id)
                                        editorViewModel.recordUndoCheckpoint()
                                    },
                                    onMove = { deltaMs, targetTrack ->
                                        activeSnapGuideMs = editorViewModel.moveAudioTrackTiming(
                                            trackId = latestTrack.id,
                                            deltaMs = deltaMs,
                                            targetTrackIndex = targetTrack,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onTrimLeft = { deltaTimelineMs ->
                                        val cur = latestTrack
                                        val deltaSourceMs = (deltaTimelineMs * cur.speed.coerceIn(0.5f, 2f)).toLong()
                                        activeSnapGuideMs = editorViewModel.trimAudioClipEdge(
                                            trackId = cur.id,
                                            newTrimStartMs = cur.trimStartMs + deltaSourceMs,
                                            newTrimEndMs = cur.trimEndMs,
                                            anchorRightEdge = true,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onTrimRight = { deltaTimelineMs ->
                                        val cur = latestTrack
                                        val deltaSourceMs = (deltaTimelineMs * cur.speed.coerceIn(0.5f, 2f)).toLong()
                                        activeSnapGuideMs = editorViewModel.trimAudioClipEdge(
                                            trackId = cur.id,
                                            newTrimStartMs = cur.trimStartMs,
                                            newTrimEndMs = cur.trimEndMs + deltaSourceMs,
                                            anchorRightEdge = false,
                                            snapEnabled = latestSnapEnabled
                                        )
                                    },
                                    onDragFinished = { activeSnapGuideMs = null },
                                    modifier = Modifier
                                        .offset(x = startDp, y = topDp)
                                        .zIndex(if (isSel) 2f else 1f)
                                )
                            }
                        }
                    }
                }

                // Live dashed snap alignment guide line
                val snapMs = activeSnapGuideMs
                if (snapMs != null) {
                    val guideX = ((snapMs / 1000f) * pxPerSecDp).dp
                    Canvas(
                        modifier = Modifier
                            .offset(x = guideX)
                            .width(2.dp)
                            .height(totalTimelineContentHeight)
                            .testTag("timeline_snap_guide")
                    ) {
                        drawLine(
                            color = SNAP_GUIDE_COLOR,
                            start = Offset(size.width / 2f, 0f),
                            end = Offset(size.width / 2f, size.height),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    }
                }

                // Vertical Playhead Line + top triangular cap
                val playheadX = ((state.playheadMs / 1000f) * pxPerSecDp).dp
                Box(
                    modifier = Modifier
                        .offset(x = playheadX - 4.dp)
                        .width(10.dp)
                        .height(totalTimelineContentHeight)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(width = 10.dp, height = 8.dp)
                            .background(StudioCoralPink, RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = 6.dp)
                            .width(2.dp)
                            .height(totalTimelineContentHeight - 6.dp)
                            .background(StudioCoralPink)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    totalMs: Long,
    pxPerSecDp: Float,
    pxPerSecPx: Float,
    zoom: Float,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val majorStepSec = when {
        zoom >= 2.2f -> 1
        zoom >= 1.1f -> 2
        else -> 4
    }
    val subDivisions = if (zoom >= 1.8f) 4 else 2

    Box(
        modifier = modifier
            .background(ObsidianBlack, RoundedCornerShape(5.dp))
            .pointerInput(pxPerSecPx, totalMs) {
                detectTapGestures { offset ->
                    val ms = ((offset.x / pxPerSecPx) * 1000f).toLong().coerceIn(0L, totalMs)
                    onSeek(ms)
                }
            }
            .pointerInput(pxPerSecPx, totalMs) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ms = ((change.position.x / pxPerSecPx) * 1000f).toLong().coerceIn(0L, totalMs)
                    onSeek(ms)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalSec = (totalMs / 1000f)
            val tickSpacingSec = majorStepSec.toFloat() / subDivisions
            var sec = 0f
            var index = 0
            while (sec <= totalSec + 0.01f && index < 600) {
                val x = sec * pxPerSecPx
                if (x > size.width) break
                val isMajor = index % subDivisions == 0
                val tickH = if (isMajor) size.height * 0.52f else size.height * 0.25f
                drawLine(
                    color = if (isMajor) TextSecondary.copy(0.85f) else TextSecondary.copy(0.35f),
                    start = Offset(x, size.height - tickH),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                sec += tickSpacingSec
                index++
            }
        }
        var labelSec = 0
        while (labelSec * 1000L <= totalMs && labelSec <= 240) {
            Text(
                text = formatDuration(labelSec * 1000L),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextSecondary.copy(0.85f),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (labelSec * pxPerSecDp + 3f).dp, y = 1.dp)
            )
            labelSec += majorStepSec
        }
    }
}

@Composable
private fun VideoTimelineClipBlock(
    clip: VideoClipItem,
    thumbs: List<Bitmap>,
    isSelected: Boolean,
    trackVisible: Boolean,
    canEdit: Boolean,
    widthDp: Dp,
    laneSwitchThresholdPx: Float,
    pxPerSecPx: Float,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onMove: (deltaMs: Long, targetTrack: Int) -> Unit,
    onTrimLeft: (deltaTimelineMs: Long) -> Unit,
    onTrimRight: (deltaTimelineMs: Long) -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestClip by rememberUpdatedState(clip)
    val latestThreshold by rememberUpdatedState(laneSwitchThresholdPx)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragFinished by rememberUpdatedState(onDragFinished)

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = TrackVideo.copy(alpha = if (!trackVisible) 0.22f else if (isSelected) 0.90f else 0.56f),
        border = BorderStroke(if (isSelected) 1.8.dp else 0.8.dp, if (isSelected) TextPrimary else CharcoalOutline),
        modifier = modifier
            .height(VIDEO_LANE_HEIGHT)
            .width(widthDp)
            .testTag("video_clip_block_${clip.id}")
            .clickable { onSelect() }
            .pointerInput(clip.id, canEdit, pxPerSecPx) {
                if (canEdit) {
                    var accumY = 0f
                    detectDragGestures(
                        onDragStart = {
                            accumY = 0f
                            latestOnDragStart()
                        },
                        onDragEnd = {
                            accumY = 0f
                            latestOnDragFinished()
                        },
                        onDragCancel = {
                            accumY = 0f
                            latestOnDragFinished()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaMs = ((dragAmount.x / pxPerSecPx) * 1000f).toLong()
                        accumY += dragAmount.y
                        var targetTrack = latestClip.trackIndex
                        // V2 is top (trackIndex = 1), V1 is bottom (trackIndex = 0)
                        if (accumY < -latestThreshold && targetTrack == 0) {
                            targetTrack = 1
                            accumY = 0f
                        } else if (accumY > latestThreshold && targetTrack == 1) {
                            targetTrack = 0
                            accumY = 0f
                        }
                        if (deltaMs != 0L || targetTrack != latestClip.trackIndex) {
                            latestOnMove(deltaMs, targetTrack)
                        }
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp))) {
            // Cached frame thumbnail filmstrip
            if (thumbs.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    thumbs.forEach { bmp ->
                        if (!bmp.isRecycled) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alpha = if (trackVisible) 0.78f else 0.25f,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize().background(SecondaryBackground.copy(alpha = 0.56f)))
            }

            // Clip label & status badges
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(horizontal = if (canEdit) 18.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append(clip.label)
                        if (clip.reversed && clip.reversedUri != null) append(" [R]")
                        if (clip.chromaKeyEnabled) append(" [K]")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (clip.speed != 1f) {
                    Text(
                        "${"%.1f".format(clip.speed)}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = SkyCyan
                    )
                }
            }

            // Always-visible dedicated trim handles (consume pointer events so body never moves while trimming)
            if (canEdit) {
                TrimEdgeHandle(
                    isLeft = true,
                    isSelected = isSelected,
                    accentColor = SkyCyan,
                    tag = "video_trim_left_${clip.id}",
                    pxPerSecPx = pxPerSecPx,
                    onDragStart = onDragStart,
                    onDragDeltaMs = onTrimLeft,
                    onDragEnd = onDragFinished,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                TrimEdgeHandle(
                    isLeft = false,
                    isSelected = isSelected,
                    accentColor = SkyCyan,
                    tag = "video_trim_right_${clip.id}",
                    pxPerSecPx = pxPerSecPx,
                    onDragStart = onDragStart,
                    onDragDeltaMs = onTrimRight,
                    onDragEnd = onDragFinished,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun AudioTimelineClipBlock(
    track: AudioTrackLayer,
    isSelected: Boolean,
    trackVisible: Boolean,
    canEdit: Boolean,
    widthDp: Dp,
    laneSwitchThresholdPx: Float,
    pxPerSecPx: Float,
    onSelect: () -> Unit,
    onDragStart: () -> Unit,
    onMove: (deltaMs: Long, targetTrack: Int) -> Unit,
    onTrimLeft: (deltaTimelineMs: Long) -> Unit,
    onTrimRight: (deltaTimelineMs: Long) -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestTrack by rememberUpdatedState(track)
    val latestThreshold by rememberUpdatedState(laneSwitchThresholdPx)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragFinished by rememberUpdatedState(onDragFinished)

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = TrackAudio.copy(alpha = if (track.muted || !trackVisible) 0.18f else if (isSelected) 0.56f else 0.34f),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) SkyCyan else TrackAudio.copy(0.8f)),
        modifier = modifier
            .height(AUDIO_LANE_HEIGHT)
            .width(widthDp)
            .testTag("audio_clip_block_${track.id}")
            .clickable { onSelect() }
            .pointerInput(track.id, canEdit, pxPerSecPx) {
                if (canEdit) {
                    var accumY = 0f
                    detectDragGestures(
                        onDragStart = {
                            accumY = 0f
                            latestOnDragStart()
                        },
                        onDragEnd = {
                            accumY = 0f
                            latestOnDragFinished()
                        },
                        onDragCancel = {
                            accumY = 0f
                            latestOnDragFinished()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val deltaMs = ((dragAmount.x / pxPerSecPx) * 1000f).toLong()
                        accumY += dragAmount.y
                        var targetTrack = latestTrack.trackIndex
                        // A1 is top (trackIndex = 0), A2 is bottom (trackIndex = 1)
                        if (accumY > latestThreshold && targetTrack == 0) {
                            targetTrack = 1
                            accumY = 0f
                        } else if (accumY < -latestThreshold && targetTrack == 1) {
                            targetTrack = 0
                            accumY = 0f
                        }
                        if (deltaMs != 0L || targetTrack != latestTrack.trackIndex) {
                            latestOnMove(deltaMs, targetTrack)
                        }
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp))) {
            // Full-width waveform visualization background
            TimelineWaveformBars(
                bars = track.waveform,
                color = if (track.muted || !trackVisible) TextSecondary.copy(0.3f) else TrackAudio.copy(0.9f),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (canEdit) 12.dp else 4.dp, vertical = 4.dp)
            )

            Text(
                text = if (track.muted) "${track.title} (Muted)" else track.title,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = if (canEdit) 18.dp else 6.dp)
                    .background(SecondaryBackground.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp)
            )

            if (canEdit) {
                TrimEdgeHandle(
                    isLeft = true,
                    isSelected = isSelected,
                    accentColor = SkyCyan,
                    tag = "audio_trim_left_${track.id}",
                    pxPerSecPx = pxPerSecPx,
                    onDragStart = onDragStart,
                    onDragDeltaMs = onTrimLeft,
                    onDragEnd = onDragFinished,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                TrimEdgeHandle(
                    isLeft = false,
                    isSelected = isSelected,
                    accentColor = SkyCyan,
                    tag = "audio_trim_right_${track.id}",
                    pxPerSecPx = pxPerSecPx,
                    onDragStart = onDragStart,
                    onDragDeltaMs = onTrimRight,
                    onDragEnd = onDragFinished,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun TrimEdgeHandle(
    isLeft: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    tag: String,
    pxPerSecPx: Float,
    onDragStart: () -> Unit,
    onDragDeltaMs: (Long) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barColor = if (isSelected) accentColor else TextPrimary.copy(alpha = 0.62f)
    val shape = if (isLeft) {
        RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
    } else {
        RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
    }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDeltaMs by rememberUpdatedState(onDragDeltaMs)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    Box(
        modifier = modifier
            .width(TRIM_HANDLE_TOUCH_WIDTH)
            .fillMaxHeight()
            .testTag(tag)
            .pointerInput(pxPerSecPx) {
                detectHorizontalDragGestures(
                    onDragStart = { latestOnDragStart() },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() }
                ) { change, dragAmount ->
                    change.consume()
                    val deltaMs = ((dragAmount / pxPerSecPx) * 1000f).toLong()
                    if (deltaMs != 0L) latestOnDragDeltaMs(deltaMs)
                }
            },
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .width(if (isSelected) TRIM_HANDLE_VISUAL_WIDTH + 2.dp else TRIM_HANDLE_VISUAL_WIDTH)
                .fillMaxHeight()
                .background(barColor, shape),
            contentAlignment = Alignment.Center
        ) {
            // Tactile white grip pip
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(12.dp)
                    .background(SecondaryBackground.copy(alpha = 0.85f), RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
private fun TrackHeaderCell(
    label: String,
    tint: Color,
    visible: Boolean,
    locked: Boolean,
    heightDp: Dp,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onToggleVisible: () -> Unit,
    onToggleLocked: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(heightDp.coerceAtLeast(30.dp))
            .fillMaxWidth()
            .background(CharcoalElevated, RoundedCornerShape(6.dp))
            .border(0.8.dp, CharcoalOutline, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(if (visible) tint else CharcoalOutline)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clickable { onToggleVisible() }
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!visible) {
                    Icon(Icons.Default.VisibilityOff, "Toggle track visibility", tint = TextSecondary.copy(0.45f), modifier = Modifier.size(13.dp))
                } else if (icon != null) {
                    Icon(icon, "Toggle track visibility", tint = tint, modifier = Modifier.size(14.dp))
                } else {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }
            Icon(
                if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Toggle track lock",
                tint = if (locked) SNAP_GUIDE_COLOR else TextSecondary.copy(0.65f),
                modifier = Modifier
                    .size(13.dp)
                    .clickable { onToggleLocked() }
            )
        }
    }
}

@Composable
fun TimelineWaveformBars(bars: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val barWidthPx = 4f
        val barGapPx = 3f
        val stepPx = barWidthPx + barGapPx
        val totalSlots = (size.width / stepPx).toInt().coerceAtLeast(1)
        for (i in 0 until totalSlots) {
            val sampleIdx = (i * bars.size) / totalSlots
            val v = bars[sampleIdx.coerceIn(0, bars.lastIndex)].coerceIn(0.12f, 1f)
            val h = v * size.height
            drawRoundRect(
                color = color,
                topLeft = Offset(i * stepPx, (size.height - h) / 2f),
                size = Size(barWidthPx, h),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}
