package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.Build
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.engine.FontFileValidator
import com.example.engine.KeyframeEngine
import com.example.engine.LayerCompositor
import com.example.engine.PhotoProcessingEngine
import com.example.model.LayerType
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextDirectionMode
import com.example.model.TextScriptFont
import com.example.model.VideoEffectType
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioCard
import com.example.ui.theme.ArabicCairoFontFamily
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SecondaryBackground
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduNastaliqFontFamily
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(UnstableApi::class)
@Composable
fun InteractiveLayerCanvas(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    exoPlayer: ExoPlayer,
    onImportVideo: () -> Unit,
    modifier: Modifier = Modifier,
    v2Player: ExoPlayer? = null,
    previewMaxDecodePx: Int = 720,
    onEditTextLayer: ((StudioLayer) -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val activeV1 = state.activeV1ClipAtPlayhead
    val activeV2 = state.activeV2ClipAtPlayhead
    val selectedClip = state.selectedClip
    val canvasRatio = state.customCanvas.toFloatRatio(state.aspectRatio)

    // Cache decoded bitmaps for IMAGE / VIDEO_PIP overlay layers (low-RAM friendly)
    val layerBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val imageLayerKeys = remember(state.layers) {
        state.layers.filter { it.imageUri != null }.map { it.id to it.imageUri!! }
    }
    val safeDecodePx = previewMaxDecodePx.coerceIn(256, 1080)
    LaunchedEffect(imageLayerKeys, safeDecodePx) {
        imageLayerKeys.forEach { (id, uri) ->
            val currentBmp = layerBitmaps[id]
            val needsReload = currentBmp == null || currentBmp.isRecycled || maxOf(currentBmp.width, currentBmp.height) > safeDecodePx + 64
            if (needsReload) {
                val bmp = withContext(Dispatchers.IO) {
                    PhotoProcessingEngine.loadBitmapSafely(context, uri, safeDecodePx)
                }
                if (bmp != null) {
                    layerBitmaps.put(id, bmp)?.let { oldBmp ->
                        if (oldBmp !== bmp) runCatching { if (!oldBmp.isRecycled) oldBmp.recycle() }
                    }
                }
            }
        }
        val activeIds = imageLayerKeys.map { it.first }.toSet()
        layerBitmaps.keys.filter { it !in activeIds }.toList().forEach { staleId ->
            layerBitmaps.remove(staleId)?.let { oldBmp ->
                runCatching { if (!oldBmp.isRecycled) oldBmp.recycle() }
            }
        }
    }

    // Release cached overlay bitmaps when leaving the editor (4GB RAM protection)
    DisposableEffect(Unit) {
        onDispose {
            layerBitmaps.values.forEach { bmp ->
                runCatching { if (!bmp.isRecycled) bmp.recycle() }
            }
            layerBitmaps.clear()
        }
    }

    var activeSnapX by remember { mutableStateOf(false) }
    var activeSnapY by remember { mutableStateOf(false) }
    var activeThirdX by remember { mutableStateOf<Float?>(null) }
    var activeThirdY by remember { mutableStateOf<Float?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(SecondaryBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (activeV1 != null || activeV2 != null || selectedClip != null || state.layers.isNotEmpty()) {
            BoxWithConstraints(
                modifier = Modifier
                    .aspectRatio(canvasRatio)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, CharcoalOutline, RoundedCornerShape(10.dp))
                    .background(ObsidianBlack)
                    .testTag("interactive_editor_canvas")
            ) {
                val canvasWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                val canvasHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
                val latestCanvasW by rememberUpdatedState(canvasWidthPx)
                val latestCanvasH by rememberUpdatedState(canvasHeightPx)
                val vignetteBrush = remember(state.grade.vignette) {
                    if (state.grade.vignette > 0.04f) {
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = (state.grade.vignette * 0.72f).coerceIn(0f, 0.75f)))
                        )
                    } else null
                }
                val activeSortedLayers = remember(state.layers, state.playheadMs) {
                    state.layers.filter { it.isActiveAt(state.playheadMs) }.sortedBy { it.zIndex }
                }

                // Studio matte backdrop shown behind gaps or semi-transparent V1/V2 clips
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(SecondaryBackground)
                    val step = 28.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(ObsidianBlack, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(ObsidianBlack, Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }

                val activeEffects = remember(selectedClip?.effects) {
                    selectedClip?.effects?.filter { it.enabled }?.sortedBy { it.order }.orEmpty()
                }
                val clipBlurExtra = activeEffects
                    .filter { it.type == VideoEffectType.GAUSSIAN_BLUR || it.type == VideoEffectType.MOTION_BLUR }
                    .sumOf { (it.intensity * 12f).toDouble() }
                    .toFloat()
                val effectiveBlur = (state.grade.blurRadius * 0.6f + clipBlurExtra).coerceIn(0f, 18f)
                val previewBlurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlur > 0.5f) {
                    Modifier.blur(effectiveBlur.dp)
                } else Modifier

                // V1 Base Video Track (TextureView supports real alpha/scale/rotation/translation/flip/anchor)
                if (activeV1 != null && state.tracksMeta.videoVisible && activeV1.opacity > 0.01f) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(
                                R.layout.view_studio_player,
                                null,
                                false
                            ) as PlayerView).apply {
                                useController = false
                                player = exoPlayer
                            }
                        },
                        update = { view -> view.player = exoPlayer },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("preview_v1_layer")
                            .then(previewBlurMod)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(activeV1.anchorX.coerceIn(0f, 1f), activeV1.anchorY.coerceIn(0f, 1f))
                                translationX = (activeV1.posX - 0.5f) * canvasWidthPx
                                translationY = (activeV1.posY - 0.5f) * canvasHeightPx
                                rotationZ = activeV1.rotationDegrees.toFloat()
                                val baseScale = activeV1.cropScale.coerceIn(0.25f, 3f)
                                scaleX = if (activeV1.flipHorizontal) -baseScale else baseScale
                                scaleY = if (activeV1.flipVertical) -baseScale else baseScale
                                alpha = activeV1.opacity.coerceIn(0f, 1f)
                            }
                    )
                }

                // V2 Overlay Video Track composited simultaneously above V1
                if (activeV2 != null && v2Player != null && state.tracksMeta.videoVisible && activeV2.opacity > 0.01f) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(
                                R.layout.view_studio_player,
                                null,
                                false
                            ) as PlayerView).apply {
                                useController = false
                                player = v2Player
                            }
                        },
                        update = { view -> view.player = v2Player },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("preview_v2_layer")
                            .then(previewBlurMod)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(activeV2.anchorX.coerceIn(0f, 1f), activeV2.anchorY.coerceIn(0f, 1f))
                                translationX = (activeV2.posX - 0.5f) * canvasWidthPx
                                translationY = (activeV2.posY - 0.5f) * canvasHeightPx
                                rotationZ = activeV2.rotationDegrees.toFloat()
                                val baseScale = activeV2.cropScale.coerceIn(0.25f, 3f)
                                scaleX = if (activeV2.flipHorizontal) -baseScale else baseScale
                                scaleY = if (activeV2.flipVertical) -baseScale else baseScale
                                alpha = activeV2.opacity.coerceIn(0f, 1f)
                            }
                    )
                }

                // Live Grading Preview Wash reflecting ColorGradeState (temp, tint, brightness, exposure, gamma, vibrance, highlights/shadows)
                if (!state.grade.isDefault()) {
                    val gammaShift = (state.grade.gamma - 1f) * 0.35f
                    val bAdj = (state.grade.brightness + state.grade.exposure * 0.4f + gammaShift).coerceIn(-0.6f, 0.6f)
                    if (bAdj > 0.02f) {
                        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = bAdj * 0.25f)))
                    } else if (bAdj < -0.02f) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = -bAdj * 0.38f)))
                    }
                    if (state.grade.vibrance > 0.06f) {
                        Box(Modifier.fillMaxSize().background(ElectricViolet.copy(alpha = (state.grade.vibrance * 0.12f).coerceIn(0f, 0.14f))))
                    }
                    val tintOverlay = when {
                        state.grade.temperature > 0.08f -> Color(0xFFF59E0B).copy(alpha = (state.grade.temperature * 0.22f).coerceIn(0f, 0.25f))
                        state.grade.temperature < -0.08f -> Color(0xFF38BDF8).copy(alpha = (-state.grade.temperature * 0.22f).coerceIn(0f, 0.25f))
                        state.grade.tint > 0.1f -> Color(0xFF8B6BFF).copy(alpha = (state.grade.tint * 0.2f).coerceIn(0f, 0.22f))
                        state.grade.tint < -0.1f -> Color(0xFF22C55E).copy(alpha = (-state.grade.tint * 0.16f).coerceIn(0f, 0.2f))
                        else -> Color.Transparent
                    }
                    if (tintOverlay != Color.Transparent) {
                        Box(Modifier.fillMaxSize().background(tintOverlay))
                    }
                    if (vignetteBrush != null) {
                        Box(Modifier.fillMaxSize().background(vignetteBrush))
                    }
                }

                // Live preview approximation of active per-clip stacked effects
                activeEffects.forEach { fx ->
                    when (fx.type) {
                        VideoEffectType.VIGNETTE -> if (fx.intensity > 0.02f) {
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.radialGradient(
                                        colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = (fx.intensity * 0.72f).coerceIn(0f, 0.8f)))
                                    )
                                )
                            )
                        }
                        VideoEffectType.GLOW -> if (fx.intensity > 0.02f) {
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.radialGradient(
                                        colors = listOf(Color.White.copy(alpha = (fx.intensity * 0.16f).coerceIn(0f, 0.2f)), Color.Transparent)
                                    )
                                )
                            )
                        }
                        VideoEffectType.COLOR_WASH -> if (fx.intensity > 0.02f) {
                            Box(Modifier.fillMaxSize().background(Color(fx.paramHex).copy(alpha = (fx.intensity * 0.24f).coerceIn(0f, 0.35f))))
                        }
                        else -> Unit
                    }
                }

                // Multi-layer Gesture Canvas: two-finger pinch-to-zoom & rotate on selected layer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(state.selectedLayerId, state.tracksMeta.overlayLocked) {
                            if (!state.tracksMeta.overlayLocked && state.selectedLayerId != null) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    if (zoom != 1f || rotation != 0f) {
                                        editorViewModel.transformSelectedLayerGesture(
                                            zoomDelta = zoom,
                                            rotateDeltaDeg = rotation,
                                            panX = pan.x / latestCanvasW,
                                            panY = pan.y / latestCanvasH
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    // Render all active independent layers sorted by exact Z-index
                    if (state.tracksMeta.overlayVisible) {
                        activeSortedLayers.forEach { layer ->
                                val eval = KeyframeEngine.evaluateLayerAt(layer, state.playheadMs)
                                val isSelected = layer.id == state.selectedLayerId
                                val canEdit = !layer.locked && !state.tracksMeta.overlayLocked
                                val centerX = canvasWidthPx * (eval.posX + eval.extraTranslateXFraction)
                                val centerY = canvasHeightPx * (eval.posY + eval.extraTranslateYFraction)

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset {
                                            IntOffset(
                                                (centerX - canvasWidthPx * 0.5f).roundToInt(),
                                                (centerY - canvasHeightPx * 0.5f).roundToInt()
                                            )
                                        }
                                        .fillMaxSize()
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                transformOrigin = TransformOrigin(layer.anchorX.coerceIn(0f, 1f), layer.anchorY.coerceIn(0f, 1f))
                                                scaleX = if (layer.flipHorizontal) -eval.scale else eval.scale
                                                scaleY = if (layer.flipVertical) -eval.scale else eval.scale
                                                rotationZ = eval.rotationDegrees
                                                alpha = eval.opacity
                                            }
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        1.5.dp,
                                                        if (layer.locked) WarningAmber else SkyCyan,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                } else Modifier
                                            )
                                            .pointerInput(layer.id, onEditTextLayer, canEdit) {
                                                detectTapGestures(
                                                    onTap = { editorViewModel.selectLayer(layer.id) },
                                                    onDoubleTap = {
                                                        editorViewModel.selectLayer(layer.id)
                                                        if (canEdit && layer.type == LayerType.TEXT) {
                                                            onEditTextLayer?.invoke(layer)
                                                        }
                                                    }
                                                )
                                            }
                                            .pointerInput(layer.id, canEdit, state.snapGuidesEnabled) {
                                                if (canEdit) {
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            editorViewModel.selectLayer(layer.id)
                                                            editorViewModel.recordUndoCheckpoint()
                                                        },
                                                        onDragEnd = {
                                                            activeSnapX = false
                                                            activeSnapY = false
                                                            activeThirdX = null
                                                            activeThirdY = null
                                                        },
                                                        onDragCancel = {
                                                            activeSnapX = false
                                                            activeSnapY = false
                                                            activeThirdX = null
                                                            activeThirdY = null
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            val dx = dragAmount.x / canvasWidthPx
                                                            val dy = dragAmount.y / canvasHeightPx
                                                            val snap = editorViewModel.moveSelectedLayerBy(dx, dy, state.snapGuidesEnabled)
                                                            activeSnapX = snap.snapVerticalCenter
                                                            activeSnapY = snap.snapHorizontalCenter
                                                            activeThirdX = snap.snapThirdX
                                                            activeThirdY = snap.snapThirdY
                                                        }
                                                    )
                                                }
                                            }
                                            .padding(4.dp)
                                    ) {
                                        LayerVisualContent(
                                            layer = layer,
                                            visibleChars = eval.typewriterVisibleChars,
                                            glowPulseFactor = eval.glowPulseFactor,
                                            bitmap = layerBitmaps[layer.id]
                                        )

                                        // Selection Transform Handles with 48.dp touch targets (compact 22.dp visuals)
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 20.dp, y = (-20).dp)
                                                    .size(48.dp)
                                                    .testTag("layer_resize_handle")
                                                    .pointerInput(layer.id, canEdit) {
                                                        if (canEdit) {
                                                            detectDragGestures(
                                                                onDragStart = { editorViewModel.recordUndoCheckpoint() }
                                                            ) { change, drag ->
                                                                change.consume()
                                                                val factor = 1f + (drag.x - drag.y) / 220f
                                                                editorViewModel.updateLayer(layer.id) {
                                                                    it.copy(scale = (it.scale * factor).coerceIn(0.15f, 5f))
                                                                }
                                                            }
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(if (layer.locked) WarningAmber else ElectricViolet)
                                                        .border(1.5.dp, TextPrimary, CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        if (layer.locked) Icons.Default.Lock else Icons.Default.OpenWith,
                                                        contentDescription = "Resize layer",
                                                        tint = TextPrimary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }

                                            if (canEdit) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .offset(x = 20.dp, y = 20.dp)
                                                        .size(48.dp)
                                                        .testTag("layer_rotate_handle")
                                                        .pointerInput(layer.id) {
                                                            detectDragGestures(
                                                                onDragStart = { editorViewModel.recordUndoCheckpoint() }
                                                            ) { change, drag ->
                                                                change.consume()
                                                                editorViewModel.updateLayer(layer.id) {
                                                                    it.copy(rotationDegrees = (it.rotationDegrees + (drag.x + drag.y) * 0.55f) % 360f)
                                                                }
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(SkyCyan)
                                                            .border(1.5.dp, TextPrimary, CircleShape),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.RotateRight,
                                                            contentDescription = "Rotate layer",
                                                            tint = ObsidianBlack,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                }

                // Live Alignment & Magnetic Snap Guides overlay
                if (state.snapGuidesEnabled && (activeSnapX || activeSnapY || activeThirdX != null || activeThirdY != null)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        if (activeSnapX) {
                            drawLine(SkyCyan, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 2f, pathEffect = dash)
                        }
                        if (activeSnapY) {
                            drawLine(SkyCyan, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 2f, pathEffect = dash)
                        }
                        activeThirdX?.let { fx ->
                            drawLine(ElectricViolet.copy(0.85f), Offset(size.width * fx, 0f), Offset(size.width * fx, size.height), 1.5f, pathEffect = dash)
                        }
                        activeThirdY?.let { fy ->
                            drawLine(ElectricViolet.copy(0.85f), Offset(0f, size.height * fy), Offset(size.width, size.height * fy), 1.5f, pathEffect = dash)
                        }
                    }
                }

                // Motion Tracking path & active point overlay on selected clip
                selectedClip?.motionTrack?.let { track ->
                    if (track.points.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pts = track.points
                            for (i in 1 until pts.size) {
                                val prev = pts[i - 1]
                                val cur = pts[i]
                                drawLine(
                                    color = if (cur.isLost) ErrorRose else SkyCyan.copy(0.8f),
                                    start = Offset(prev.x * size.width, prev.y * size.height),
                                    end = Offset(cur.x * size.width, cur.y * size.height),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                            val localMs = (state.playheadMs - selectedClip.startOffsetMs).coerceAtLeast(0L)
                            val activePt = pts.minByOrNull { kotlin.math.abs(it.timeMs - localMs) } ?: pts.first()
                            val center = Offset(activePt.x * size.width, activePt.y * size.height)
                            val ringColor = if (activePt.isLost) ErrorRose else SuccessEmerald
                            drawCircle(ringColor, radius = 14.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
                            drawLine(ringColor, Offset(center.x - 18.dp.toPx(), center.y), Offset(center.x + 18.dp.toPx(), center.y), 1.5.dp.toPx())
                            drawLine(ringColor, Offset(center.x, center.y - 18.dp.toPx()), Offset(center.x, center.y + 18.dp.toPx()), 1.5.dp.toPx())
                        }
                    }
                }

                // Watermark badge preview
                if (state.exportSettings.includeCreatorWatermark) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ObsidianBlack.copy(0.64f),
                        border = BorderStroke(1.dp, ElectricViolet.copy(0.6f)),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    ) {
                        Text(
                            "Yaseen EditX",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Active canvas ratio & live real-effect status badges
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ObsidianBlack.copy(0.65f)) {
                        Text(
                            "${state.customCanvas.label(state.aspectRatio)} • ${state.layers.count { it.visible }}L",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (selectedClip?.chromaKeyEnabled == true) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SuccessEmerald.copy(0.22f)) {
                            Text(
                                "KEY ${(selectedClip.chromaKeySimilarity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (selectedClip?.reversed == true && selectedClip.reversedUri != null) {
                        Surface(shape = RoundedCornerShape(6.dp), color = ElectricViolet.copy(0.85f)) {
                            Text(
                                "REV",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (selectedClip?.speedRamp?.isNotEmpty() == true) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SkyCyan.copy(0.85f)) {
                            Text(
                                "RAMP",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianBlack,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    val enabledFxCount = activeEffects.size
                    if (enabledFxCount > 0) {
                        Surface(shape = RoundedCornerShape(6.dp), color = ElectricViolet.copy(0.85f)) {
                            Text(
                                "${enabledFxCount}FX",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        } else {
            StudioCard(modifier = Modifier.fillMaxWidth(0.92f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.VideoLibrary, null, tint = ElectricViolet, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Pro Editor Studio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Import video clips or add text, stickers, shapes & image layers directly onto the canvas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    GradientActionButton(
                        text = "Import Video from Gallery",
                        icon = Icons.Default.Add,
                        onClick = onImportVideo,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "video_import_button"
                    )
                }
            }
        }
    }
}

@Composable
fun StudioTextVisual(
    layer: StudioLayer,
    visibleChars: Int? = null,
    glowPulseFactor: Float = 1f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val rawText = layer.text.ifBlank { layer.name }
    val display = if (visibleChars != null) rawText.take(visibleChars) else rawText
    val resolvedRtl = FontFileValidator.resolveIsRtl(rawText, layer.textDirection, layer.isRtl)
    val hasArabicScript = FontFileValidator.containsArabicOrUrdu(rawText)

    val fontFamily = remember(layer.font, layer.customFontPath, layer.fontWeightBold, rawText) {
        when {
            layer.font == TextScriptFont.CUSTOM && !layer.customFontPath.isNullOrBlank() -> {
                val tf = LayerCompositor.resolveTypeface(
                    context = context,
                    font = layer.font,
                    customPath = layer.customFontPath,
                    bold = layer.fontWeightBold,
                    textHint = rawText
                )
                FontFamily(tf)
            }
            hasArabicScript || layer.font == TextScriptFont.URDU || layer.font == TextScriptFont.ARABIC -> {
                val tf = LayerCompositor.resolveTypeface(
                    context = context,
                    font = layer.font,
                    customPath = null,
                    bold = layer.fontWeightBold,
                    textHint = rawText
                )
                FontFamily(tf)
            }
            layer.font == TextScriptFont.DISPLAY -> SpaceGroteskFontFamily
            layer.font == TextScriptFont.CLEAN -> PlusJakartaSansFontFamily
            layer.font == TextScriptFont.MONO -> JetBrainsMonoFontFamily
            else -> SpaceGroteskFontFamily
        }
    }

    val textAlign = when (layer.textAlign) {
        StudioTextAlign.START -> if (resolvedRtl) TextAlign.Right else TextAlign.Left
        StudioTextAlign.CENTER -> TextAlign.Center
        StudioTextAlign.END -> if (resolvedRtl) TextAlign.Left else TextAlign.Right
    }
    val textDirection = when (layer.textDirection) {
        TextDirectionMode.RTL -> TextDirection.Rtl
        TextDirectionMode.LTR -> TextDirection.Ltr
        TextDirectionMode.AUTO -> if (hasArabicScript || layer.isRtl) TextDirection.Rtl else TextDirection.Content
    }
    val safeSpacing = FontFileValidator.safeLetterSpacing(rawText, layer.letterSpacingEm, resolvedRtl)
    val effectiveLineMult = if (hasArabicScript && layer.font == TextScriptFont.URDU) {
        maxOf(layer.lineHeightMultiplier, 1.45f)
    } else {
        layer.lineHeightMultiplier
    }
    val effectiveSizeSp = layer.fontSizeSp.coerceIn(10f, 64f)

    val textShadow = when {
        layer.glowEnabled -> Shadow(
            color = Color(layer.colorHex),
            offset = Offset.Zero,
            blurRadius = (layer.shadowBlurRadius.coerceIn(4f, 40f) * 1.5f * glowPulseFactor)
        )
        layer.shadowEnabled && layer.shadowOpacity > 0.01f -> Shadow(
            color = Color.Black.copy(alpha = layer.shadowOpacity.coerceIn(0f, 1f)),
            offset = Offset(0f, layer.shadowOffsetY * 0.65f),
            blurRadius = layer.shadowBlurRadius.coerceIn(0f, 36f)
        )
        else -> null
    }

    val fillBrush = layer.gradientEndHex?.let { endHex ->
        Brush.linearGradient(colors = listOf(Color(layer.colorHex), Color(endHex)))
    }
    val density = LocalDensity.current
    val strokePx = with(density) {
        (if (layer.strokeWidthDp > 0f) layer.strokeWidthDp else 2.2f).coerceIn(0.8f, 12f).dp.toPx()
    }

    val hasRichEmoji = remember(display, layer.emojiStyle) {
        com.example.engine.CustomEmojiRenderer.containsRichEmoji(display, layer.emojiStyle)
    }
    val richContent = remember(display, layer.emojiStyle, effectiveSizeSp) {
        if (!hasRichEmoji) null else {
            val segments = com.example.engine.CustomEmojiRenderer.parseRichSegments(display, layer.emojiStyle)
            val inlineMap = mutableMapOf<String, androidx.compose.foundation.text.InlineTextContent>()
            val annotated = androidx.compose.ui.text.buildAnnotatedString {
                segments.forEachIndexed { idx, seg ->
                    when (seg) {
                        is com.example.engine.CustomEmojiRenderer.RichEmojiSegment.PlainText -> append(seg.text)
                        is com.example.engine.CustomEmojiRenderer.RichEmojiSegment.IosToken -> {
                            val key = "ios_${idx}_${seg.id}"
                            appendInlineContent(key, "[${seg.id}]")
                            val entry = com.example.data.IosStyleEmojiCatalog.byId(seg.id)
                            inlineMap[key] = androidx.compose.foundation.text.InlineTextContent(
                                placeholder = androidx.compose.ui.text.Placeholder(
                                    width = (effectiveSizeSp * 1.15f).sp,
                                    height = (effectiveSizeSp * 1.15f).sp,
                                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center
                                )
                            ) {
                                val bmp = remember(seg.id) {
                                    com.example.engine.IosStyleEmojiRenderer.renderById(seg.id, 128)
                                }
                                if (bmp != null) {
                                    androidx.compose.foundation.Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = entry?.name ?: seg.id,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(entry?.unicodeGlyph ?: "✦", fontSize = (effectiveSizeSp * 0.9f).sp)
                                }
                            }
                        }
                        is com.example.engine.CustomEmojiRenderer.RichEmojiSegment.CustomToken -> {
                            val key = "ce_${idx}_${seg.id}"
                            appendInlineContent(key, "[${seg.id}]")
                            val asset = com.example.data.CustomEmojiStore.getActiveOrNull()?.findEmojiById(seg.id)
                            inlineMap[key] = androidx.compose.foundation.text.InlineTextContent(
                                placeholder = androidx.compose.ui.text.Placeholder(
                                    width = (effectiveSizeSp * 1.15f).sp,
                                    height = (effectiveSizeSp * 1.15f).sp,
                                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center
                                )
                            ) {
                                if (asset != null) {
                                    com.example.ui.screens.EmojiAssetVisual(
                                        asset = asset,
                                        animTimeMs = 0L,
                                        sizeDp = (effectiveSizeSp * 1.05f).toInt().coerceIn(18, 72)
                                    )
                                } else {
                                    Text("✦", fontSize = (effectiveSizeSp * 0.9f).sp)
                                }
                            }
                        }
                    }
                }
            }
            annotated to inlineMap
        }
    }

    val bgBaseColor = Color(layer.backgroundColorHex)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.then(
            if (layer.backgroundPill) {
                Modifier
                    .background(
                        bgBaseColor.copy(alpha = layer.backgroundOpacity.coerceIn(0f, 1f)),
                        RoundedCornerShape(layer.cornerRadiusDp.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            } else Modifier
        )
    ) {
        if (layer.outlineEnabled) {
            val outlineStyle = TextStyle(
                color = Color(layer.strokeColorHex),
                textDirection = textDirection,
                drawStyle = Stroke(
                    width = strokePx * 1.4f,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            )
            if (richContent != null) {
                Text(
                    text = richContent.first,
                    inlineContent = richContent.second,
                    fontFamily = fontFamily,
                    fontSize = effectiveSizeSp.sp,
                    letterSpacing = safeSpacing.em,
                    lineHeight = (effectiveSizeSp * effectiveLineMult).coerceIn(14f, 96f).sp,
                    fontWeight = if (layer.fontWeightBold && !hasArabicScript) FontWeight.Bold else if (layer.fontWeightBold) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = textAlign,
                    style = outlineStyle
                )
            } else {
                Text(
                    text = display,
                    fontFamily = fontFamily,
                    fontSize = effectiveSizeSp.sp,
                    letterSpacing = safeSpacing.em,
                    lineHeight = (effectiveSizeSp * effectiveLineMult).coerceIn(14f, 96f).sp,
                    fontWeight = if (layer.fontWeightBold && !hasArabicScript) FontWeight.Bold else if (layer.fontWeightBold) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = textAlign,
                    style = outlineStyle
                )
            }
        }
        val fillStyle = if (fillBrush != null) {
            TextStyle(
                brush = fillBrush,
                textDirection = textDirection,
                shadow = textShadow
            )
        } else {
            TextStyle(
                color = Color(layer.colorHex),
                textDirection = textDirection,
                shadow = textShadow
            )
        }
        if (richContent != null) {
            Text(
                text = richContent.first,
                inlineContent = richContent.second,
                fontFamily = fontFamily,
                fontSize = effectiveSizeSp.sp,
                letterSpacing = safeSpacing.em,
                lineHeight = (effectiveSizeSp * effectiveLineMult).coerceIn(14f, 96f).sp,
                fontWeight = if (layer.fontWeightBold && !hasArabicScript) FontWeight.Bold else if (layer.fontWeightBold) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = textAlign,
                style = fillStyle
            )
        } else {
            Text(
                text = display,
                fontFamily = fontFamily,
                fontSize = effectiveSizeSp.sp,
                letterSpacing = safeSpacing.em,
                lineHeight = (effectiveSizeSp * effectiveLineMult).coerceIn(14f, 96f).sp,
                fontWeight = if (layer.fontWeightBold && !hasArabicScript) FontWeight.Bold else if (layer.fontWeightBold) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = textAlign,
                style = fillStyle
            )
        }
    }
}

@Composable
private fun LayerVisualContent(
    layer: StudioLayer,
    visibleChars: Int?,
    glowPulseFactor: Float,
    bitmap: Bitmap?
) {
    when (layer.type) {
        LayerType.TEXT -> StudioTextVisual(
            layer = layer,
            visibleChars = visibleChars,
            glowPulseFactor = glowPulseFactor
        )
        LayerType.STICKER -> {
            val localFile = layer.imageUri?.path?.let { java.io.File(it) }?.takeIf { it.exists() }
            val resolvedBmp = bitmap ?: remember(localFile?.absolutePath, localFile?.lastModified(), layer.name) {
                if (localFile != null) {
                    val fmt = com.example.data.EmojiAssetFormat.fromExtension(localFile.extension)
                        ?: com.example.data.EmojiAssetFormat.PNG
                    com.example.engine.CustomEmojiRenderer.decodeFileBitmap(localFile, fmt, 0L, 256, label = layer.name)
                } else null
            }
            if (resolvedBmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = resolvedBmp.asImageBitmap(),
                    contentDescription = layer.name,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.size(layer.fontSizeSp.coerceIn(36f, 110f).dp)
                )
            } else {
                val label = layer.stickerText.ifBlank { layer.name }
                val isEmoji = label.length <= 4 && label.any { it.code > 255 }
                if (isEmoji) {
                    Text(text = label, fontSize = layer.fontSizeSp.coerceIn(22f, 72f).sp)
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricViolet.copy(0.9f),
                        border = if (layer.strokeWidthDp > 0f) BorderStroke(layer.strokeWidthDp.dp, Color(layer.strokeColorHex)) else null
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(layer.colorHex),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
        LayerType.SHAPE -> {
            val wDp = (220f * layer.widthFraction).coerceIn(28f, 180f).dp
            val hDp = (220f * layer.heightFraction).coerceIn(14f, 140f).dp
            Canvas(modifier = Modifier.size(wDp, hDp)) {
                val fill = Color(layer.colorHex)
                val stroke = if (layer.strokeWidthDp > 0f) Stroke(layer.strokeWidthDp.dp.toPx()) else null
                when (layer.shapeKind) {
                    ShapeKind.CIRCLE -> drawOval(fill)
                    ShapeKind.RECTANGLE -> drawRect(fill)
                    ShapeKind.ROUNDED_RECT, ShapeKind.PILL -> drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(layer.cornerRadiusDp.dp.toPx()))
                    ShapeKind.FRAME -> drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(layer.cornerRadiusDp.dp.toPx()), style = Stroke(4.dp.toPx()))
                    ShapeKind.LINE -> drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                    ShapeKind.ARROW -> {
                        val p = Path().apply {
                            moveTo(0f, size.height * 0.28f)
                            lineTo(size.width * 0.62f, size.height * 0.28f)
                            lineTo(size.width * 0.62f, 0f)
                            lineTo(size.width, size.height * 0.5f)
                            lineTo(size.width * 0.62f, size.height)
                            lineTo(size.width * 0.62f, size.height * 0.72f)
                            lineTo(0f, size.height * 0.72f)
                            close()
                        }
                        drawPath(p, fill)
                    }
                    ShapeKind.STAR -> {
                        val p = Path()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outer = min(cx, cy)
                        val inner = outer * 0.45f
                        var angle = -Math.PI / 2
                        val step = Math.PI / 5
                        for (i in 0 until 10) {
                            val r = if (i % 2 == 0) outer else inner
                            val px = (cx + cos(angle) * r).toFloat()
                            val py = (cy + sin(angle) * r).toFloat()
                            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                            angle += step
                        }
                        p.close()
                        drawPath(p, fill)
                    }
                }
                if (stroke != null && layer.shapeKind != ShapeKind.FRAME) {
                    drawRect(Color(layer.strokeColorHex), style = stroke)
                }
            }
        }
        LayerType.IMAGE, LayerType.VIDEO_PIP -> {
            val wDp = (260f * layer.widthFraction).coerceIn(48f, 180f).dp
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = layer.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(wDp)
                        .clip(RoundedCornerShape(layer.cornerRadiusDp.dp))
                        .then(
                            if (layer.strokeWidthDp > 0f) {
                                Modifier.border(layer.strokeWidthDp.dp, Color(layer.strokeColorHex), RoundedCornerShape(layer.cornerRadiusDp.dp))
                            } else Modifier
                        )
                )
            } else {
                Surface(shape = RoundedCornerShape(8.dp), color = SuccessEmerald.copy(0.25f)) {
                    Text(layer.name, style = MaterialTheme.typography.labelSmall, color = ObsidianBlack, modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
}
