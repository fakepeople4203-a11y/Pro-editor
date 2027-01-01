package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.RectF
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import com.example.data.CustomEmojiAsset
import com.example.data.CustomEmojiStore
import com.example.data.EmojiAssetFormat
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders custom emoji assets (PNG, WebP, GIF, and basic Lottie JSON animated badges)
 * cleanly in both live preview canvases and exported MP4/PNG frames.
 */
object CustomEmojiRenderer {

    private val inlineTokenRegex = Regex("""\[(ce|ios):([a-zA-Z0-9_\-]+)\]""")
    private val staticCache = LinkedHashMap<String, Bitmap>(24, 0.75f, true)
    private const val MAX_CACHE_ENTRIES = 32

    sealed class RichEmojiSegment {
        data class PlainText(val text: String) : RichEmojiSegment()
        data class CustomToken(val id: String) : RichEmojiSegment()
        data class IosToken(val id: String) : RichEmojiSegment()
    }

    fun containsInlineTokens(text: String): Boolean = inlineTokenRegex.containsMatchIn(text)

    fun containsRichEmoji(text: String, emojiStyle: String = "ANDROID"): Boolean {
        if (containsInlineTokens(text)) return true
        if (!emojiStyle.equals("IOS_INSPIRED", ignoreCase = true)) return false
        var i = 0
        while (i < text.length) {
            if (com.example.data.IosStyleEmojiCatalog.matchUnicodeAt(text, i) != null) return true
            i++
        }
        return false
    }

    /**
     * Unified parser shared by BOTH Compose previews (`StudioTextVisual`) and Canvas/MP4 exports
     * (`LayerCompositor.drawTextLayer`) so Android native, iOS-inspired glossy, and custom imported
     * emoji tokens stay pixel-consistent everywhere.
     */
    fun parseRichSegments(rawText: String, emojiStyle: String = "ANDROID"): List<RichEmojiSegment> {
        if (rawText.isEmpty()) return emptyList()
        val iosAutoMode = emojiStyle.equals("IOS_INSPIRED", ignoreCase = true)
        val result = mutableListOf<RichEmojiSegment>()
        val buf = StringBuilder()

        fun flushPlain() {
            if (buf.isNotEmpty()) {
                result.add(RichEmojiSegment.PlainText(buf.toString()))
                buf.setLength(0)
            }
        }

        var i = 0
        while (i < rawText.length) {
            if (rawText[i] == '[') {
                val m = inlineTokenRegex.matchAt(rawText, i)
                if (m != null) {
                    flushPlain()
                    val kind = m.groupValues[1]
                    val id = m.groupValues[2]
                    if (kind == "ios") {
                        result.add(RichEmojiSegment.IosToken(id))
                    } else {
                        result.add(RichEmojiSegment.CustomToken(id))
                    }
                    i = m.range.last + 1
                    continue
                }
            }
            if (iosAutoMode) {
                val hit = com.example.data.IosStyleEmojiCatalog.matchUnicodeAt(rawText, i)
                if (hit != null) {
                    flushPlain()
                    result.add(RichEmojiSegment.IosToken(hit.second.id))
                    i += hit.first
                    continue
                }
            }
            buf.append(rawText[i])
            i++
        }
        flushPlain()
        return result
    }

    /**
     * Replaces `[ce:<id>]`, `[ios:<id>]`, and (when `emojiStyle == "IOS_INSPIRED"`) matching
     * Unicode emojis with real ImageSpan bitmaps so both styles render cleanly in previews & exports.
     */
    fun buildStyledCharSequence(
        rawText: String,
        textSizePx: Float,
        timeMs: Long,
        store: CustomEmojiStore? = CustomEmojiStore.getActiveOrNull(),
        emojiStyle: String = "ANDROID"
    ): CharSequence {
        if (!containsRichEmoji(rawText, emojiStyle)) return rawText
        val segments = parseRichSegments(rawText, emojiStyle)
        if (segments.isEmpty()) return rawText

        val sb = SpannableStringBuilder()
        val iconPx = (textSizePx * 1.15f).toInt().coerceIn(20, 160)

        for (seg in segments) {
            when (seg) {
                is RichEmojiSegment.PlainText -> sb.append(seg.text)
                is RichEmojiSegment.IosToken -> {
                    val bmp = IosStyleEmojiRenderer.renderById(seg.id, iconPx)
                    if (bmp != null) {
                        val start = sb.length
                        sb.append("□")
                        val drawable = android.graphics.drawable.BitmapDrawable(null, bmp).apply {
                            setBounds(0, 0, iconPx, iconPx)
                        }
                        sb.setSpan(ImageSpan(drawable, ImageSpan.ALIGN_BOTTOM), start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else {
                        val fallback = com.example.data.IosStyleEmojiCatalog.byId(seg.id)?.unicodeGlyph ?: "✦"
                        sb.append(fallback)
                    }
                }
                is RichEmojiSegment.CustomToken -> {
                    val asset = store?.findEmojiById(seg.id)
                    when {
                        asset == null -> sb.append("✦")
                        asset.format == EmojiAssetFormat.UNICODE && asset.unicodeGlyph.isNotBlank() -> sb.append(asset.unicodeGlyph)
                        else -> {
                            val bmp = decodeAssetBitmap(asset, timeMs, iconPx)
                            if (bmp != null) {
                                val start = sb.length
                                sb.append("□")
                                val drawable = android.graphics.drawable.BitmapDrawable(null, bmp).apply {
                                    setBounds(0, 0, iconPx, iconPx)
                                }
                                sb.setSpan(ImageSpan(drawable, ImageSpan.ALIGN_BOTTOM), start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else {
                                sb.append(asset.unicodeGlyph.ifBlank { "✦" })
                            }
                        }
                    }
                }
            }
        }
        return sb
    }

    /**
     * Decodes a custom emoji asset at a specific playback timestamp.
     * - PNG / static WebP: downsampled Bitmap (cached)
     * - Animated GIF: frame sampled at `timeMs` via android.graphics.Movie
     * - Lottie JSON: crisp animated motion badge using real parsed duration/fps
     */
    fun decodeAssetBitmap(asset: CustomEmojiAsset, timeMs: Long, maxDim: Int = 256): Bitmap? {
        if (asset.filePath.isBlank()) return null
        val file = File(asset.filePath)
        if (!file.exists() || file.length() == 0L) return null
        return decodeFileBitmap(file, asset.format, timeMs, maxDim, asset.lottieDurationMs, asset.name)
    }

    fun decodeFileBitmap(
        file: File,
        format: EmojiAssetFormat,
        timeMs: Long,
        maxDim: Int = 256,
        lottieDurationMs: Long = 1500L,
        label: String = ""
    ): Bitmap? {
        return try {
            when (format) {
                EmojiAssetFormat.GIF -> decodeGifFrame(file, timeMs, maxDim)
                EmojiAssetFormat.LOTTIE -> renderLottieFrameBadge(timeMs, maxDim, lottieDurationMs, label)
                EmojiAssetFormat.PNG, EmojiAssetFormat.WEBP -> decodeStaticCached(file, maxDim)
                EmojiAssetFormat.UNICODE -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeStaticCached(file: File, maxDim: Int): Bitmap? {
        val key = "${file.absolutePath}|${file.lastModified()}|$maxDim"
        synchronized(staticCache) {
            staticCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > maxDim * 2) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val out = if (maxOf(raw.width, raw.height) > maxDim) {
            val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }
        synchronized(staticCache) {
            staticCache[key] = out
            while (staticCache.size > MAX_CACHE_ENTRIES) {
                val eldest = staticCache.entries.iterator()
                if (eldest.hasNext()) {
                    eldest.next()
                    eldest.remove()
                }
            }
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun decodeGifFrame(file: File, timeMs: Long, maxDim: Int): Bitmap? {
        val movie = Movie.decodeFile(file.absolutePath) ?: return decodeStaticCached(file, maxDim)
        val w = movie.width().coerceAtLeast(1)
        val h = movie.height().coerceAtLeast(1)
        val dur = movie.duration().coerceAtLeast(1)
        movie.setTime(((timeMs % dur) + dur).toInt() % dur)

        val scale = (maxDim.toFloat() / maxOf(w, h).toFloat()).coerceAtMost(2f)
        val outW = (w * scale).toInt().coerceAtLeast(1)
        val outH = (h * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        movie.draw(canvas, 0f, 0f)
        return bmp
    }

    /**
     * Lightweight animated vector badge rendered for validated Lottie JSON assets so
     * they preview and export cleanly without bundling a heavy third-party native runtime.
     */
    private fun renderLottieFrameBadge(
        timeMs: Long,
        size: Int,
        durationMs: Long,
        label: String
    ): Bitmap {
        val dim = size.coerceIn(48, 256)
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val dur = durationMs.coerceAtLeast(400L)
        val phase = ((timeMs % dur).toFloat() / dur.toFloat())
        val angle = phase * Math.PI * 2.0
        val pulse = 0.88f + 0.12f * sin(angle).toFloat()

        val cx = dim / 2f
        val cy = dim / 2f
        val baseR = dim * 0.42f * pulse

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 36, 35, 61)
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (dim * 0.06f).coerceAtLeast(2f)
            color = Color.argb(235, 167, 139, 250)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 103, 220, 235)
        }
        canvas.drawCircle(cx, cy, baseR, bgPaint)
        val oval = RectF(cx - baseR, cy - baseR, cx + baseR, cy + baseR)
        canvas.drawArc(oval, phase * 360f, 240f, false, ringPaint)

        val ox = cx + (baseR * 0.85f) * cos(angle).toFloat()
        val oy = cy + (baseR * 0.85f) * sin(angle).toFloat()
        canvas.drawCircle(ox, oy, (dim * 0.07f).coerceAtLeast(2f), dotPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 245, 243, 255)
            textAlign = Paint.Align.CENTER
            textSize = dim * 0.24f
            isFakeBoldText = true
        }
        val monogram = label.trim().take(2).uppercase().ifBlank { "LT" }
        val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(monogram, cx, textY, textPaint)
        return bmp
    }

    fun clearCache() {
        synchronized(staticCache) {
            staticCache.clear()
        }
    }
}
