package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.BlendModeType
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object LayerCompositor {

    fun loadLayerBitmaps(context: Context, layers: List<StudioLayer>, maxDim: Int = 960): Map<String, Bitmap> {
        val result = mutableMapOf<String, Bitmap>()
        layers.forEach { layer ->
            val uri = layer.imageUri
            if (uri != null && (layer.type == LayerType.IMAGE || layer.type == LayerType.VIDEO_PIP)) {
                val bmp = PhotoProcessingEngine.loadBitmapSafely(context, uri, maxDim)
                if (bmp != null) {
                    result[layer.id] = bmp
                }
            }
        }
        return result
    }

    fun renderAllLayersOnCanvas(
        context: Context,
        canvas: Canvas,
        width: Int,
        height: Int,
        layers: List<StudioLayer>,
        layerBitmaps: Map<String, Bitmap>,
        timeMs: Long,
        includeWatermark: Boolean = false
    ) {
        val active = layers
            .filter { it.isActiveAt(timeMs) }
            .sortedBy { it.zIndex }

        active.forEach { layer ->
            val eval = KeyframeEngine.evaluateLayerAt(layer, timeMs)
            if (eval.opacity <= 0.01f) return@forEach

            val cx = width * eval.posX
            val cy = height * (eval.posY + eval.extraTranslateYFraction)
            val pivotOffsetX = (layer.anchorX.coerceIn(0f, 1f) - 0.5f) * width * 0.25f
            val pivotOffsetY = (layer.anchorY.coerceIn(0f, 1f) - 0.5f) * height * 0.25f
            val sx = if (layer.flipHorizontal) -eval.scale else eval.scale
            val sy = if (layer.flipVertical) -eval.scale else eval.scale
            val saveCount = canvas.save()
            canvas.translate(cx + pivotOffsetX, cy + pivotOffsetY)
            canvas.rotate(eval.rotationDegrees)
            canvas.scale(sx, sy)
            canvas.translate(-pivotOffsetX, -pivotOffsetY)

            val hasAdvancedMasks = layer.masks.isNotEmpty()
            val needsOffscreenLayer = layer.blendMode != BlendModeType.NORMAL || eval.opacity < 0.99f || hasAdvancedMasks
            if (needsOffscreenLayer) {
                val half = maxOf(width, height) * 0.75f
                val alphaByte = (eval.opacity * 255f).toInt().coerceIn(0, 255)
                val p = Paint().apply {
                    alpha = alphaByte
                    xfermode = blendModeToXfermode(layer.blendMode)
                }
                canvas.saveLayer(-half, -half, half, half, p)
            }

            when (layer.type) {
                LayerType.TEXT -> drawTextLayer(context, canvas, layer, eval.typewriterVisibleChars, width, height)
                LayerType.STICKER -> drawStickerLayer(canvas, layer, width, height)
                LayerType.SHAPE -> drawShapeLayer(canvas, layer, width, height)
                LayerType.IMAGE, LayerType.VIDEO_PIP -> {
                    val bmp = layerBitmaps[layer.id]
                    if (bmp != null) {
                        drawImageLayer(canvas, layer, bmp, width, height)
                    } else {
                        drawPlaceholderPipBadge(canvas, layer, width)
                    }
                }
            }

            if (hasAdvancedMasks) {
                val maskBounds = RectF(-width / 2f, -height / 2f, width / 2f, height / 2f)
                MaskRenderer.applyMasksToCanvasLayer(
                    canvas = canvas,
                    masks = layer.masks,
                    bounds = maskBounds,
                    timeMs = timeMs
                )
            }

            if (needsOffscreenLayer) {
                canvas.restore()
            }
            canvas.restoreToCount(saveCount)
        }

        if (includeWatermark) {
            PhotoProcessingEngine.drawCreatorWatermark(canvas, width, height, "Yaseen Edits • PRO EDITOR")
        }
    }

    fun renderTransitionOverlayOnCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        transition: TransitionStyle,
        clipLocalTimeMs: Long,
        clipDurationMs: Long,
        transitionDurationMs: Long = 450L
    ) {
        if (transition == TransitionStyle.NONE || clipDurationMs < 300L) return
        val maxWindow = (clipDurationMs / 2L).coerceAtLeast(150L)
        val windowMs = transitionDurationMs.coerceIn(150L, maxWindow).toFloat()
        val progressIn = (clipLocalTimeMs.toFloat() / windowMs).coerceIn(0f, 1f)
        val remaining = (clipDurationMs - clipLocalTimeMs).coerceAtLeast(0L)
        val progressOut = (remaining.toFloat() / windowMs).coerceIn(0f, 1f)
        val strength = (1f - min(progressIn, progressOut)).coerceIn(0f, 1f)
        if (strength <= 0.01f) return

        val paint = Paint()
        when (transition) {
            TransitionStyle.FADE_BLACK, TransitionStyle.CROSS_DISSOLVE -> {
                paint.color = Color.argb((strength * 215).toInt(), 6, 8, 13)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            TransitionStyle.GLITCH_FLASH -> {
                paint.color = Color.argb((strength * 190).toInt(), 230, 244, 255)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            TransitionStyle.WHIP_PAN -> {
                paint.color = Color.argb((strength * 150).toInt(), 139, 107, 255)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            TransitionStyle.ZOOM_IN -> {
                paint.color = Color.argb((strength * 120).toInt(), 56, 189, 248)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            }
            TransitionStyle.NONE -> Unit
        }
    }

    private fun drawTextLayer(
        context: Context,
        canvas: Canvas,
        layer: StudioLayer,
        visibleChars: Int?,
        canvasW: Int,
        canvasH: Int
    ) {
        val rawText = layer.text.ifBlank { layer.name }
        val text = if (visibleChars != null) rawText.take(visibleChars) else rawText
        if (text.isEmpty()) return

        val tf = resolveTypeface(context, layer.font, layer.customFontPath, layer.fontWeightBold)
        val textSizePx = (canvasW * (layer.fontSizeSp / 320f)).coerceIn(18f, 220f)
        val maxTextW = (canvasW * 0.86f).toInt().coerceAtLeast(100)

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = textSizePx
            letterSpacing = layer.letterSpacingEm.coerceIn(-0.05f, 0.5f)
            if (layer.glowEnabled) {
                setShadowLayer(textSizePx * 0.45f, 0f, 0f, layer.colorHex.toInt())
            } else if (layer.shadowEnabled) {
                setShadowLayer(12f, 0f, 5f, Color.argb(195, 0, 0, 0))
            }
        }

        val align = when (layer.textAlign) {
            StudioTextAlign.START -> Layout.Alignment.ALIGN_NORMAL
            StudioTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            StudioTextAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, maxTextW)
            .setAlignment(align)
            .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.8f, 2.2f))
            .setIncludePad(false)
            .build()

        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = maxOf(maxLineW, layout.getLineWidth(i))
        }
        val contentH = layout.height.toFloat()

        canvas.save()
        canvas.translate(-maxTextW / 2f, -contentH / 2f)

        if (layer.backgroundPill) {
            val padX = textSizePx * 0.55f
            val padY = textSizePx * 0.28f
            val bgLeft = (maxTextW - maxLineW) / 2f - padX
            val bgRight = (maxTextW + maxLineW) / 2f + padX
            val bgRect = RectF(bgLeft, -padY, bgRight, contentH + padY)
            val bgAlpha = (layer.backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt()
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(bgAlpha, 10, 12, 20)
            }
            canvas.drawRoundRect(bgRect, layer.cornerRadiusDp * (canvasW / 360f), layer.cornerRadiusDp * (canvasW / 360f), pillPaint)
        }

        if (layer.outlineEnabled) {
            val strokePaint = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = (if (layer.strokeWidthDp > 0f) layer.strokeWidthDp else 2.5f) * (canvasW / 360f)
                color = layer.strokeColorHex.toInt()
                shader = null
            }
            val strokeLayout = StaticLayout.Builder
                .obtain(text, 0, text.length, strokePaint, maxTextW)
                .setAlignment(align)
                .setLineSpacing(0f, layer.lineHeightMultiplier.coerceIn(0.8f, 2.2f))
                .setIncludePad(false)
                .build()
            strokeLayout.draw(canvas)
        }

        val endHex = layer.gradientEndHex
        if (endHex != null) {
            paint.shader = LinearGradient(
                (maxTextW - maxLineW) / 2f, 0f,
                (maxTextW + maxLineW) / 2f, contentH,
                layer.colorHex.toInt(), endHex.toInt(),
                Shader.TileMode.CLAMP
            )
        } else {
            paint.color = layer.colorHex.toInt()
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawStickerLayer(canvas: Canvas, layer: StudioLayer, canvasW: Int, canvasH: Int) {
        val label = layer.stickerText.ifBlank { layer.name }
        val isEmoji = label.length <= 4 && label.any { it.code > 255 }
        val sizePx = (canvasW * (layer.fontSizeSp / 260f)).coerceIn(28f, 220f)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorHex.toInt()
            textSize = if (isEmoji) sizePx * 1.6f else sizePx * 0.65f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            if (layer.shadowEnabled) setShadowLayer(10f, 0f, 4f, Color.argb(170, 0, 0, 0))
        }
        val fm = txtPaint.fontMetrics
        val baselineY = -(fm.ascent + fm.descent) / 2f

        if (!isEmoji && layer.backgroundPill) {
            val tw = txtPaint.measureText(label)
            val padX = sizePx * 0.48f
            val padY = sizePx * 0.25f
            val rect = RectF(-tw / 2f - padX, -sizePx * 0.55f - padY, tw / 2f + padX, sizePx * 0.55f + padY)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(225, 139, 107, 255) }
            canvas.drawRoundRect(rect, 26f, 26f, bg)
            if (layer.strokeWidthDp > 0f) {
                val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = layer.strokeWidthDp * (canvasW / 360f)
                    color = layer.strokeColorHex.toInt()
                }
                canvas.drawRoundRect(rect, 26f, 26f, st)
            }
        }
        canvas.drawText(label, 0f, baselineY, txtPaint)
    }

    private fun drawShapeLayer(canvas: Canvas, layer: StudioLayer, canvasW: Int, canvasH: Int) {
        val w = (canvasW * layer.widthFraction).coerceAtLeast(24f)
        val h = (canvasH * layer.heightFraction).coerceAtLeast(24f)
        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val cornerPx = layer.cornerRadiusDp * (canvasW / 360f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = if (layer.shapeKind == ShapeKind.FRAME) Paint.Style.STROKE else Paint.Style.FILL
            strokeWidth = (if (layer.strokeWidthDp > 0f) layer.strokeWidthDp else 4f) * (canvasW / 360f)
            if (layer.shadowEnabled) setShadowLayer(14f, 0f, 6f, Color.argb(160, 0, 0, 0))
            val endHex = layer.gradientEndHex
            if (endHex != null) {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, layer.colorHex.toInt(), endHex.toInt(), Shader.TileMode.CLAMP)
            } else {
                color = layer.colorHex.toInt()
            }
        }

        val strokePaint = if (layer.strokeWidthDp > 0f && layer.shapeKind != ShapeKind.FRAME) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidthDp * (canvasW / 360f)
                color = layer.strokeColorHex.toInt()
            }
        } else null

        val path = when (layer.shapeKind) {
            ShapeKind.CIRCLE -> Path().apply { addOval(rect, Path.Direction.CW) }
            ShapeKind.PILL -> Path().apply { addRoundRect(rect, min(w, h) / 2f, min(w, h) / 2f, Path.Direction.CW) }
            ShapeKind.RECTANGLE -> Path().apply { addRect(rect, Path.Direction.CW) }
            ShapeKind.ROUNDED_RECT, ShapeKind.FRAME -> Path().apply { addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW) }
            ShapeKind.LINE -> Path().apply {
                addRoundRect(RectF(-w / 2f, -6f, w / 2f, 6f), 6f, 6f, Path.Direction.CW)
            }
            ShapeKind.ARROW -> Path().apply {
                moveTo(-w / 2f, -h * 0.22f)
                lineTo(w * 0.12f, -h * 0.22f)
                lineTo(w * 0.12f, -h / 2f)
                lineTo(w / 2f, 0f)
                lineTo(w * 0.12f, h / 2f)
                lineTo(w * 0.12f, h * 0.22f)
                lineTo(-w / 2f, h * 0.22f)
                close()
            }
            ShapeKind.STAR -> buildStarPath(min(w, h) / 2f, min(w, h) / 4.4f, 5)
        }
        canvas.drawPath(path, fillPaint)
        strokePaint?.let { canvas.drawPath(path, it) }
    }

    private fun drawImageLayer(canvas: Canvas, layer: StudioLayer, bitmap: Bitmap, canvasW: Int, canvasH: Int) {
        val targetW = (canvasW * layer.widthFraction).coerceAtLeast(36f)
        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(0.01f)
        val targetH = targetW / ratio
        val rect = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)

        val save = canvas.save()
        buildMaskPath(layer.maskShape, rect, layer.cornerRadiusDp * (canvasW / 360f))?.let { canvas.clipPath(it) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, rect, p)
        canvas.restoreToCount(save)

        if (layer.strokeWidthDp > 0f) {
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidthDp * (canvasW / 360f)
                color = layer.strokeColorHex.toInt()
            }
            val border = buildMaskPath(layer.maskShape, rect, layer.cornerRadiusDp * (canvasW / 360f))
            if (border != null) canvas.drawPath(border, st) else canvas.drawRect(rect, st)
        }
    }

    private fun drawPlaceholderPipBadge(canvas: Canvas, layer: StudioLayer, canvasW: Int) {
        val w = canvasW * 0.34f
        val h = w * 0.6f
        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 16, 185, 129) }
        canvas.drawRoundRect(rect, 18f, 18f, bg)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = w * 0.14f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(layer.name.take(12), 0f, txt.textSize * 0.35f, txt)
    }

    private fun buildMaskPath(mask: MaskShape, rect: RectF, cornerRadius: Float): Path? {
        return when (mask) {
            MaskShape.NONE -> null
            MaskShape.RECTANGLE -> Path().apply { addRect(rect, Path.Direction.CW) }
            MaskShape.ROUNDED_RECT -> Path().apply { addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW) }
            MaskShape.CIRCLE -> Path().apply {
                val r = min(rect.width(), rect.height()) / 2f
                addCircle(rect.centerX(), rect.centerY(), r, Path.Direction.CW)
            }
            MaskShape.HEART -> Path().apply {
                val cx = rect.centerX()
                val cy = rect.centerY()
                val s = min(rect.width(), rect.height()) / 2f
                moveTo(cx, cy + s * 0.85f)
                cubicTo(cx - s * 1.2f, cy + s * 0.1f, cx - s * 0.9f, cy - s * 0.9f, cx, cy - s * 0.25f)
                cubicTo(cx + s * 0.9f, cy - s * 0.9f, cx + s * 1.2f, cy + s * 0.1f, cx, cy + s * 0.85f)
                close()
            }
        }
    }

    private fun buildStarPath(outerR: Float, innerR: Float, points: Int): Path {
        val path = Path()
        val step = Math.PI / points
        var angle = -Math.PI / 2
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outerR else innerR
            val x = (cos(angle) * r).toFloat()
            val y = (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            angle += step
        }
        path.close()
        return path
    }

    private fun blendModeToXfermode(mode: BlendModeType): PorterDuffXfermode? {
        return when (mode) {
            BlendModeType.NORMAL -> null
            BlendModeType.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            BlendModeType.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            BlendModeType.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            BlendModeType.ADD -> PorterDuffXfermode(PorterDuff.Mode.ADD)
            BlendModeType.DARKEN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
            BlendModeType.LIGHTEN -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
        }
    }

    fun resolveTypeface(context: Context, font: TextScriptFont, customPath: String?, bold: Boolean): Typeface {
        if (font == TextScriptFont.CUSTOM && !customPath.isNullOrBlank()) {
            val customFile = File(customPath)
            if (customFile.exists()) {
                val loaded = runCatching { Typeface.createFromFile(customFile) }.getOrNull()
                if (loaded != null) {
                    return if (bold) Typeface.create(loaded, Typeface.BOLD) else loaded
                }
            }
        }
        val resId = when (font) {
            TextScriptFont.DISPLAY -> R.font.space_grotesk
            TextScriptFont.CLEAN -> R.font.plus_jakarta_sans
            TextScriptFont.MONO -> R.font.jetbrains_mono
            TextScriptFont.URDU -> R.font.noto_nastaliq_urdu
            TextScriptFont.ARABIC -> R.font.cairo
            TextScriptFont.CUSTOM -> R.font.space_grotesk
        }
        val base = try {
            ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    fun copyCustomFontToAppStorage(context: Context, uri: Uri): String? {
        return try {
            val fontsDir = File(context.filesDir, "custom_fonts").apply { mkdirs() }
            val outFile = File(fontsDir, "font_${System.currentTimeMillis()}.ttf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { out -> input.copyTo(out) }
            } ?: return null
            if (outFile.length() > 0L) outFile.absolutePath else null
        } catch (_: Exception) {
            null
        }
    }
}
