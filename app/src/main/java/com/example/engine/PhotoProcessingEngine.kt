package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.AspectRatioOption
import com.example.model.ColorGradeState
import com.example.model.TextOverlayLayer
import com.example.model.TextScriptFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class SavedMediaResult(
    val outputFile: File,
    val fileSizeBytes: Long,
    val galleryUri: Uri?,
    val mimeType: String
)

object PhotoProcessingEngine {

    fun loadBitmapSafely(context: Context, uri: Uri, maxDimension: Int = 1920): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildComposeColorMatrix(grade: ColorGradeState): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val sat = ColorMatrix().apply { setSaturation(grade.saturation.coerceIn(0f, 2f)) }
        result.postConcat(sat)

        // 2. Contrast + Exposure + Brightness + RGB Gains + Temperature + Tint + Fade
        val c = grade.contrast.coerceIn(0.2f, 2.5f)
        val expFactor = Math.pow(2.0, grade.exposure.toDouble()).toFloat().coerceIn(0.35f, 2.5f)
        val scale = c * expFactor

        val rGain = (grade.redGain + grade.temperature * 0.22f + grade.tint * 0.08f).coerceIn(0.3f, 2f)
        val gGain = (grade.greenGain - grade.tint * 0.14f).coerceIn(0.3f, 2f)
        val bGain = (grade.blueGain - grade.temperature * 0.24f + grade.tint * 0.08f).coerceIn(0.3f, 2f)

        val fadeLift = grade.fade.coerceIn(0f, 1f) * 48f
        val brightnessOffset = grade.brightness * 120f + (-0.5f * c + 0.5f) * 255f + fadeLift

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                scale * rGain, 0f, 0f, 0f, brightnessOffset,
                0f, scale * gGain, 0f, 0f, brightnessOffset,
                0f, 0f, scale * bGain, 0f, brightnessOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)
        return result
    }

    fun renderEditedBitmap(
        context: Context,
        source: Bitmap,
        grade: ColorGradeState,
        aspectRatio: AspectRatioOption,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        textLayers: List<TextOverlayLayer>,
        stickerLabel: String?,
        includeWatermark: Boolean,
        targetMaxWidth: Int = 1440
    ): Bitmap {
        // 1. Rotate / flip source
        val transform = Matrix().apply {
            postRotate((rotationDegrees % 360).toFloat())
            if (flipHorizontal) postScale(-1f, 1f)
        }
        val oriented = Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)

        // 2. Crop to chosen aspect ratio
        val targetRatio = aspectRatio.toFloatRatio()
        val srcRatio = oriented.width.toFloat() / oriented.height.toFloat()
        val cropW: Int
        val cropH: Int
        val cropX: Int
        val cropY: Int
        if (srcRatio > targetRatio) {
            cropH = oriented.height
            cropW = (cropH * targetRatio).roundToInt().coerceAtLeast(1)
            cropX = (oriented.width - cropW) / 2
            cropY = 0
        } else {
            cropW = oriented.width
            cropH = (cropW / targetRatio).roundToInt().coerceAtLeast(1)
            cropX = 0
            cropY = (oriented.height - cropH) / 2
        }
        val cropped = Bitmap.createBitmap(oriented, cropX, cropY, cropW, cropH)

        // 3. Scale to requested output max width
        val outW: Int
        val outH: Int
        if (cropped.width > targetMaxWidth) {
            outW = targetMaxWidth
            outH = (cropped.height * (targetMaxWidth.toFloat() / cropped.width)).roundToInt().coerceAtLeast(1)
        } else {
            outW = cropped.width
            outH = cropped.height
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildComposeColorMatrix(grade))
        }
        val destRect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
        canvas.drawBitmap(cropped, null, destRect, paint)
        if (cropped !== oriented && cropped !== source && !cropped.isRecycled) cropped.recycle()
        if (oriented !== source && !oriented.isRecycled) oriented.recycle()

        // 4. Blur pass if requested
        var working = output
        if (grade.blurRadius > 0.5f) {
            val scaleDown = (1f / (1f + grade.blurRadius * 0.35f)).coerceIn(0.08f, 0.9f)
            val smallW = (working.width * scaleDown).roundToInt().coerceAtLeast(4)
            val smallH = (working.height * scaleDown).roundToInt().coerceAtLeast(4)
            val small = Bitmap.createScaledBitmap(working, smallW, smallH, true)
            val blurred = Bitmap.createScaledBitmap(small, outW, outH, true)
            if (small !== blurred && small !== working && !small.isRecycled) small.recycle()
            if (blurred !== working && !working.isRecycled) working.recycle()
            working = blurred
        }

        // 5. Simple unsharp sharpen pass if requested
        if (grade.sharpen > 0.1f && working.width <= 1920) {
            val sharpened = applyFastSharpen(working, grade.sharpen.coerceIn(0f, 1f))
            if (sharpened !== working && !working.isRecycled) working.recycle()
            working = sharpened
        }

        if (!working.isMutable) {
            val mutableCopy = working.copy(Bitmap.Config.ARGB_8888, true)
            if (mutableCopy !== working && !working.isRecycled) working.recycle()
            working = mutableCopy
        }

        val finalCanvas = Canvas(working)

        // 6. Vignette
        if (grade.vignette > 0.02f) {
            val radius = maxOf(outW, outH) * 0.72f
            val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    outW / 2f, outH / 2f, radius,
                    intArrayOf(Color.TRANSPARENT, Color.argb((grade.vignette * 195).toInt(), 5, 6, 12)),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            finalCanvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), vignettePaint)
        }

        // 7. Film grain
        if (grade.grain > 0.03f) {
            val grainPaint = Paint().apply {
                strokeWidth = 1.5f
            }
            val rng = Random(42)
            val dotCount = (grade.grain * 2400).toInt()
            repeat(dotCount) {
                val x = rng.nextFloat() * outW
                val y = rng.nextFloat() * outH
                val alpha = rng.nextInt(12, (grade.grain * 80).toInt().coerceAtLeast(20))
                grainPaint.color = if (rng.nextBoolean()) Color.argb(alpha, 255, 255, 255) else Color.argb(alpha, 0, 0, 0)
                finalCanvas.drawPoint(x, y, grainPaint)
            }
        }

        // 8. Text overlay layers
        textLayers.forEach { layer ->
            drawTextLayerOnCanvas(context, finalCanvas, layer, outW, outH)
        }

        // 9. Sticker badge
        if (!stickerLabel.isNullOrBlank()) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 139, 107, 255)
            }
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = outW * 0.042f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tw = txtPaint.measureText(stickerLabel)
            val padX = outW * 0.035f
            val padY = outW * 0.018f
            val bx = outW * 0.06f
            val by = outH * 0.06f
            finalCanvas.drawRoundRect(
                RectF(bx, by, bx + tw + padX * 2, by + txtPaint.textSize + padY * 2),
                24f, 24f, badgePaint
            )
            finalCanvas.drawText(stickerLabel, bx + padX, by + txtPaint.textSize + padY * 0.5f, txtPaint)
        }

        // 10. Optional Yaseen EditX creator watermark
        if (includeWatermark) {
            drawCreatorWatermark(finalCanvas, outW, outH)
        }

        return working
    }

    fun renderCollageBitmap(bitmaps: List<Bitmap>, outSize: Int = 1440): Bitmap {
        val result = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.parseColor("#171717"))
        if (bitmaps.isEmpty()) return result

        val gap = 16f
        val radius = 26f
        val rects = when (bitmaps.size) {
            1 -> listOf(RectF(gap, gap, outSize - gap, outSize - gap))
            2 -> listOf(
                RectF(gap, gap, outSize / 2f - gap / 2f, outSize - gap),
                RectF(outSize / 2f + gap / 2f, gap, outSize - gap, outSize - gap)
            )
            3 -> listOf(
                RectF(gap, gap, outSize / 2f - gap / 2f, outSize - gap),
                RectF(outSize / 2f + gap / 2f, gap, outSize - gap, outSize / 2f - gap / 2f),
                RectF(outSize / 2f + gap / 2f, outSize / 2f + gap / 2f, outSize - gap, outSize - gap)
            )
            else -> listOf(
                RectF(gap, gap, outSize / 2f - gap / 2f, outSize / 2f - gap / 2f),
                RectF(outSize / 2f + gap / 2f, gap, outSize - gap, outSize / 2f - gap / 2f),
                RectF(gap, outSize / 2f + gap / 2f, outSize / 2f - gap / 2f, outSize - gap),
                RectF(outSize / 2f + gap / 2f, outSize / 2f + gap / 2f, outSize - gap, outSize - gap)
            )
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        bitmaps.take(4).forEachIndexed { idx, bmp ->
            val rect = rects[idx]
            canvas.save()
            val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.clipPath(clip)
            val srcRatio = bmp.width.toFloat() / bmp.height.toFloat()
            val dstRatio = rect.width() / rect.height()
            val drawRect = if (srcRatio > dstRatio) {
                val w = rect.height() * srcRatio
                val left = rect.centerX() - w / 2f
                RectF(left, rect.top, left + w, rect.bottom)
            } else {
                val h = rect.width() / srcRatio
                val top = rect.centerY() - h / 2f
                RectF(rect.left, top, rect.right, top + h)
            }
            canvas.drawBitmap(bmp, null, drawRect, paint)
            canvas.restore()
        }
        return result
    }

    fun buildWatermarkOverlayBitmap(width: Int, height: Int, text: String = "Yaseen EditX • PRO EDITOR"): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawCreatorWatermark(canvas, width, height, text)
        return bmp
    }

    fun drawCreatorWatermark(canvas: Canvas, width: Int, height: Int, text: String = "Yaseen EditX") {
        val fontSize = (width * 0.032f).coerceIn(18f, 44f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 10, 12, 20)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 213, 139, 114)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 242, 238, 231)
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val tw = textPaint.measureText(text)
        val padH = fontSize * 0.7f
        val padV = fontSize * 0.4f
        val margin = width * 0.04f
        val rect = RectF(
            width - tw - padH * 2f - margin,
            height - fontSize - padV * 2f - margin,
            width - margin,
            height - margin
        )
        canvas.drawRoundRect(rect, fontSize, fontSize, bgPaint)
        canvas.drawRoundRect(rect, fontSize, fontSize, strokePaint)
        canvas.drawText(text, rect.left + padH, rect.bottom - padV * 1.1f, textPaint)
    }

    private fun drawTextLayerOnCanvas(
        context: Context,
        canvas: Canvas,
        layer: TextOverlayLayer,
        width: Int,
        height: Int
    ) {
        if (layer.text.isBlank()) return
        val hasArabic = FontFileValidator.containsArabicOrUrdu(layer.text)
        val resolvedRtl = FontFileValidator.resolveIsRtl(layer.text, layer.textDirection, layer.isRtl)
        val tf = LayerCompositor.resolveTypeface(
            context = context,
            font = layer.font,
            customPath = layer.customFontPath,
            bold = layer.font != TextScriptFont.URDU,
            textHint = layer.text
        )
        val textSizePx = (width * (layer.fontSizeSp / 320f)).coerceIn(22f, 160f)
        val maxTextW = (width * 0.88f).toInt().coerceAtLeast(100)
        val paint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = textSizePx
            letterSpacing = 0f
            if (layer.shadowEnabled) {
                setShadowLayer(12f, 0f, 4f, Color.argb(190, 0, 0, 0))
            }
        }
        val align = when (layer.textAlign) {
            com.example.model.StudioTextAlign.START -> if (resolvedRtl) android.text.Layout.Alignment.ALIGN_OPPOSITE else android.text.Layout.Alignment.ALIGN_NORMAL
            com.example.model.StudioTextAlign.CENTER -> android.text.Layout.Alignment.ALIGN_CENTER
            com.example.model.StudioTextAlign.END -> if (resolvedRtl) android.text.Layout.Alignment.ALIGN_NORMAL else android.text.Layout.Alignment.ALIGN_OPPOSITE
        }
        val textDir = when (layer.textDirection) {
            com.example.model.TextDirectionMode.RTL -> android.text.TextDirectionHeuristics.RTL
            com.example.model.TextDirectionMode.LTR -> android.text.TextDirectionHeuristics.LTR
            com.example.model.TextDirectionMode.AUTO -> if (hasArabic || layer.isRtl) android.text.TextDirectionHeuristics.RTL else android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR
        }
        val layout = android.text.StaticLayout.Builder
            .obtain(layer.text, 0, layer.text.length, paint, maxTextW)
            .setAlignment(align)
            .setTextDirection(textDir)
            .setLineSpacing(0f, if (hasArabic && layer.font == TextScriptFont.URDU) 1.45f else 1.2f)
            .setIncludePad(hasArabic)
            .build()

        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = maxOf(maxLineW, layout.getLineWidth(i))
        }
        val cx = width * layer.offsetXFraction.coerceIn(0.1f, 0.9f)
        val cy = height * layer.offsetYFraction.coerceIn(0.1f, 0.92f)
        val contentH = layout.height.toFloat()

        canvas.save()
        canvas.translate(cx - maxTextW / 2f, cy - contentH / 2f)

        if (layer.backgroundPill) {
            val baseColor = layer.backgroundColorHex.toInt()
            val alpha = (layer.backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt()
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            }
            val bgLeft = (maxTextW - maxLineW) / 2f - 28f
            val bgRight = (maxTextW + maxLineW) / 2f + 28f
            canvas.drawRoundRect(
                RectF(bgLeft, -14f, bgRight, contentH + 14f),
                24f, 24f, pillPaint
            )
        }

        if (layer.outlineEnabled) {
            val stroke = android.text.TextPaint(paint).apply {
                clearShadowLayer()
                style = Paint.Style.STROKE
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                strokeWidth = textSizePx * 0.08f
                color = Color.argb(235, 23, 23, 23)
                shader = null
            }
            val strokeLayout = android.text.StaticLayout.Builder
                .obtain(layer.text, 0, layer.text.length, stroke, maxTextW)
                .setAlignment(align)
                .setTextDirection(textDir)
                .setLineSpacing(0f, if (hasArabic && layer.font == TextScriptFont.URDU) 1.45f else 1.2f)
                .setIncludePad(hasArabic)
                .build()
            strokeLayout.draw(canvas)
        }

        val startColor = layer.colorHex.toInt()
        val endColor = layer.gradientEndHex?.toInt()
        if (endColor != null) {
            paint.shader = LinearGradient(
                (maxTextW - maxLineW) / 2f, 0f, (maxTextW + maxLineW) / 2f, contentH,
                startColor, endColor, Shader.TileMode.CLAMP
            )
        } else {
            paint.color = startColor
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun applyFastSharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        val out = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val k = amount * 0.6f
        val center = 1f + 4f * k
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = pixels[idx]
                val l = pixels[idx - 1]
                val r = pixels[idx + 1]
                val u = pixels[idx - w]
                val d = pixels[idx + w]
                val red = (Color.red(c) * center - k * (Color.red(l) + Color.red(r) + Color.red(u) + Color.red(d))).toInt().coerceIn(0, 255)
                val grn = (Color.green(c) * center - k * (Color.green(l) + Color.green(r) + Color.green(u) + Color.green(d))).toInt().coerceIn(0, 255)
                val blu = (Color.blue(c) * center - k * (Color.blue(l) + Color.blue(r) + Color.blue(u) + Color.blue(d))).toInt().coerceIn(0, 255)
                out[idx] = Color.argb(Color.alpha(c), red, grn, blu)
            }
        }
        // Keep border rows intact
        for (x in 0 until w) {
            out[x] = pixels[x]
            out[(h - 1) * w + x] = pixels[(h - 1) * w + x]
        }
        for (y in 0 until h) {
            out[y * w] = pixels[y * w]
            out[y * w + (w - 1)] = pixels[y * w + (w - 1)]
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    suspend fun exportBitmapToFileAndGallery(
        context: Context,
        bitmap: Bitmap,
        format: String,
        qualityPercent: Int,
        fileBaseName: String = "ProEditor_${System.currentTimeMillis()}"
    ): Result<SavedMediaResult> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            if (!hasEnoughStorage(exportDir, minBytes = 5L * 1024L * 1024L)) {
                return@withContext Result.failure(IllegalStateException("Insufficient storage space to export image."))
            }
            val isPng = format.equals("PNG", ignoreCase = true)
            val ext = if (isPng) "png" else "jpg"
            val mimeType = if (isPng) "image/png" else "image/jpeg"
            val compressFormat = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val outFile = File(exportDir, "$fileBaseName.$ext")
            FileOutputStream(outFile).use { out ->
                val ok = bitmap.compress(compressFormat, qualityPercent.coerceIn(50, 100), out)
                if (!ok) {
                    return@withContext Result.failure(IllegalStateException("Failed to encode image file."))
                }
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Exported image file was empty."))
            }

            val galleryUri = saveFileToMediaStoreImages(context, outFile, "$fileBaseName.$ext", mimeType)
            Result.success(
                SavedMediaResult(
                    outputFile = outFile,
                    fileSizeBytes = outFile.length(),
                    galleryUri = galleryUri,
                    mimeType = mimeType
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveFileToMediaStoreImages(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Uri? {
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ProEditor")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    fun hasEnoughStorage(directory: File, minBytes: Long): Boolean {
        return try {
            val stat = StatFs(directory.absolutePath)
            stat.availableBytes >= minBytes
        } catch (_: Exception) {
            true
        }
    }

    fun shareExportedFile(context: Context, file: File, mimeType: String) {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share from Pro Editor"))
    }
}
