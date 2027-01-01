package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.IosEmojiEntry
import com.example.data.IosEmojiVisualKind
import com.example.data.IosStyleEmojiCatalog
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original glossy, volumetric 3D-shaded vector renderer for the iOS-inspired emoji pack.
 * Every emoji is drawn locally via Android Canvas gradients, specular highlights, and sculpted shapes.
 * Zero Apple proprietary assets are bundled or redistributed.
 */
object IosStyleEmojiRenderer {

    private const val MAX_CACHE_ENTRIES = 160
    private val cache = LinkedHashMap<String, Bitmap>(64, 0.75f, true)

    fun renderBitmap(entry: IosEmojiEntry, sizePx: Int = 128): Bitmap {
        val dim = sizePx.coerceIn(32, 320)
        val key = "${entry.id}_$dim"
        synchronized(cache) {
            cache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }
        val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawEntry(canvas, entry, dim.toFloat())
        synchronized(cache) {
            cache[key] = bmp
            while (cache.size > MAX_CACHE_ENTRIES) {
                val it = cache.entries.iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
        }
        return bmp
    }

    fun renderById(id: String, sizePx: Int = 128): Bitmap? {
        val entry = IosStyleEmojiCatalog.byId(id) ?: return null
        return renderBitmap(entry, sizePx)
    }

    /**
     * Exports an iOS-inspired glossy emoji to private local PNG storage so it can be attached
     * as a persistent STICKER layer and survive project save/reopen & MP4/PNG export.
     */
    fun exportToLocalPng(context: Context, entry: IosEmojiEntry, sizePx: Int = 192): File {
        val dir = File(context.filesDir, "ios_emoji_cache").apply { mkdirs() }
        val file = File(dir, "${entry.id}_${sizePx}.png")
        if (file.exists() && file.length() > 0L) return file
        val bmp = renderBitmap(entry, sizePx)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    private fun drawEntry(canvas: Canvas, entry: IosEmojiEntry, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        when {
            entry.category == "Faces" -> drawFace(canvas, entry, s, cx, cy)
            entry.category == "Hearts" -> drawHeartEmoji(canvas, entry, s, cx, cy)
            entry.category == "Hands" -> drawHandEmoji(canvas, entry, s, cx, cy)
            entry.category == "Animals" -> drawAnimalEmoji(canvas, entry, s, cx, cy)
            entry.category == "Nature" -> drawNatureEmoji(canvas, entry, s, cx, cy)
            entry.category == "Food" -> drawFoodEmoji(canvas, entry, s, cx, cy)
            entry.category == "Objects" -> drawObjectEmoji(canvas, entry, s, cx, cy)
            else -> drawSymbolEmoji(canvas, entry, s, cx, cy)
        }
    }

    // =========================================================================
    // FACES — glossy 3D yellow/colored spheres with sculpted eyes/blush/mouths
    // =========================================================================
    private fun drawFace(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.43f
        // Subtle ambient drop shadow
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy + r * 0.94f, r * 0.85f,
                intArrayOf(Color.argb(90, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawOval(RectF(cx - r * 0.78f, cy + r * 0.72f, cx + r * 0.78f, cy + r * 1.05f), shadow)

        // Main glossy 3D sphere
        val sphere = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.30f, cy - r * 0.35f, r * 1.35f,
                intArrayOf(blendWhite(entry.primaryColor, 0.35f), entry.primaryColor, entry.secondaryColor),
                floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, sphere)

        // Rim stroke
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.018f).coerceAtLeast(1f)
            color = Color.argb(80, Color.red(entry.secondaryColor), Color.green(entry.secondaryColor), Color.blue(entry.secondaryColor))
        }
        canvas.drawCircle(cx, cy, r - rim.strokeWidth * 0.5f, rim)

        // Soft glossy specular oval at top-left
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx, cy - r * 0.95f, cx, cy - r * 0.15f,
                Color.argb(150, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawOval(RectF(cx - r * 0.62f, cy - r * 0.88f, cx + r * 0.42f, cy - r * 0.30f), gloss)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = entry.accentColor
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val strokeInk = Paint(ink).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.048f).coerceAtLeast(2f)
        }
        val blush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(125, 255, 102, 128)
        }

        val eyeY = cy - r * 0.14f
        val eyeDX = r * 0.35f
        val eyeR = r * 0.125f

        when (entry.visualKind) {
            IosEmojiVisualKind.FACE_SMILE, IosEmojiVisualKind.FACE_BLUSH -> {
                canvas.drawCircle(cx - r * 0.52f, cy + r * 0.12f, r * 0.17f, blush)
                canvas.drawCircle(cx + r * 0.52f, cy + r * 0.12f, r * 0.17f, blush)
                // Happy arched eyes
                canvas.drawArc(RectF(cx - eyeDX - eyeR, eyeY - eyeR * 0.5f, cx - eyeDX + eyeR, eyeY + eyeR * 1.1f), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.5f, cx + eyeDX + eyeR, eyeY + eyeR * 1.1f), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx - r * 0.38f, cy - r * 0.05f, cx + r * 0.38f, cy + r * 0.46f), 18f, 144f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_GRIN -> {
                canvas.drawOval(RectF(cx - eyeDX - eyeR * 0.8f, eyeY - eyeR * 1.1f, cx - eyeDX + eyeR * 0.8f, eyeY + eyeR * 0.9f), ink)
                canvas.drawOval(RectF(cx + eyeDX - eyeR * 0.8f, eyeY - eyeR * 1.1f, cx + eyeDX + eyeR * 0.8f, eyeY + eyeR * 0.9f), ink)
                val mouth = RectF(cx - r * 0.48f, cy + r * 0.02f, cx + r * 0.48f, cy + r * 0.56f)
                val mouthBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(122, 34, 24) }
                canvas.drawArc(mouth, 0f, 180f, true, mouthBg)
                val teeth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawArc(RectF(mouth.left + s * 0.02f, mouth.top, mouth.right - s * 0.02f, mouth.top + r * 0.28f), 0f, 180f, true, teeth)
            }
            IosEmojiVisualKind.FACE_LAUGH_TEARS -> {
                // Tilted laughing eyes + wide mouth + glossy blue tear drops
                canvas.drawArc(RectF(cx - eyeDX - eyeR, eyeY - eyeR * 0.6f, cx - eyeDX + eyeR, eyeY + eyeR * 0.9f), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.6f, cx + eyeDX + eyeR, eyeY + eyeR * 0.9f), 195f, 150f, false, strokeInk)
                val mouth = RectF(cx - r * 0.50f, cy + r * 0.02f, cx + r * 0.50f, cy + r * 0.60f)
                canvas.drawArc(mouth, 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(120, 28, 22) })
                canvas.drawRect(RectF(mouth.left + r * 0.06f, mouth.top, mouth.right - r * 0.06f, mouth.top + r * 0.14f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                drawTearDrop(canvas, cx - r * 0.72f, cy + r * 0.12f, r * 0.24f, -28f)
                drawTearDrop(canvas, cx + r * 0.72f, cy + r * 0.12f, r * 0.24f, 28f)
            }
            IosEmojiVisualKind.FACE_HEART_EYES -> {
                drawHeartShape(canvas, cx - eyeDX, eyeY + r * 0.02f, r * 0.25f, 0xFFFF4D6D.toInt(), 0xFFD90429.toInt())
                drawHeartShape(canvas, cx + eyeDX, eyeY + r * 0.02f, r * 0.25f, 0xFFFF4D6D.toInt(), 0xFFD90429.toInt())
                val mouth = RectF(cx - r * 0.38f, cy + r * 0.06f, cx + r * 0.38f, cy + r * 0.52f)
                canvas.drawArc(mouth, 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(138, 28, 42) })
            }
            IosEmojiVisualKind.FACE_STAR_STRUCK -> {
                drawStarShape(canvas, cx - eyeDX, eyeY, r * 0.25f, r * 0.11f, 5, 0xFFFFD166.toInt(), 0xFFEA580C.toInt())
                drawStarShape(canvas, cx + eyeDX, eyeY, r * 0.25f, r * 0.11f, 5, 0xFFFFD166.toInt(), 0xFFEA580C.toInt())
                val mouth = RectF(cx - r * 0.44f, cy + r * 0.06f, cx + r * 0.44f, cy + r * 0.54f)
                canvas.drawArc(mouth, 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(120, 28, 22) })
                canvas.drawRect(RectF(mouth.left + r * 0.08f, mouth.top, mouth.right - r * 0.08f, mouth.top + r * 0.12f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            IosEmojiVisualKind.FACE_COOL -> {
                // Glossy sunglasses
                val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, eyeY - r * 0.2f, cx, eyeY + r * 0.25f, 0xFF334155.toInt(), 0xFF090D16.toInt(), Shader.TileMode.CLAMP)
                }
                canvas.drawRoundRect(RectF(cx - r * 0.80f, eyeY - r * 0.22f, cx + r * 0.80f, eyeY - r * 0.12f), r * 0.05f, r * 0.05f, shadePaint)
                canvas.drawRoundRect(RectF(cx - r * 0.72f, eyeY - r * 0.18f, cx - r * 0.08f, eyeY + r * 0.24f), r * 0.14f, r * 0.14f, shadePaint)
                canvas.drawRoundRect(RectF(cx + r * 0.08f, eyeY - r * 0.18f, cx + r * 0.72f, eyeY + r * 0.24f), r * 0.14f, r * 0.14f, shadePaint)
                // Gloss streaks on shades
                val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 255, 255, 255)
                    strokeWidth = (s * 0.028f).coerceAtLeast(1.5f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(cx - r * 0.56f, eyeY - r * 0.06f, cx - r * 0.36f, eyeY + r * 0.12f, glint)
                canvas.drawLine(cx + r * 0.24f, eyeY - r * 0.06f, cx + r * 0.44f, eyeY + r * 0.12f, glint)
                // Confident smirk
                canvas.drawArc(RectF(cx - r * 0.32f, cy + r * 0.08f, cx + r * 0.38f, cy + r * 0.44f), 20f, 130f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_WINK -> {
                canvas.drawOval(RectF(cx - eyeDX - eyeR * 0.75f, eyeY - eyeR * 1.1f, cx - eyeDX + eyeR * 0.75f, eyeY + eyeR * 0.9f), ink)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.4f, cx + eyeDX + eyeR, eyeY + eyeR * 1.0f), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx - r * 0.36f, cy + r * 0.02f, cx + r * 0.36f, cy + r * 0.46f), 18f, 144f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_KISS -> {
                canvas.drawOval(RectF(cx - eyeDX - eyeR * 0.7f, eyeY - eyeR, cx - eyeDX + eyeR * 0.7f, eyeY + eyeR), ink)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.4f, cx + eyeDX + eyeR, eyeY + eyeR * 1.0f), 195f, 150f, false, strokeInk)
                canvas.drawCircle(cx, cy + r * 0.32f, r * 0.09f, strokeInk)
                drawHeartShape(canvas, cx + r * 0.62f, cy + r * 0.25f, r * 0.22f, 0xFFFF5C7A.toInt(), 0xFFD90429.toInt())
            }
            IosEmojiVisualKind.FACE_PARTY -> {
                // Party hat cone
                val hat = Path().apply {
                    moveTo(cx - r * 0.62f, cy - r * 0.56f)
                    lineTo(cx - r * 0.12f, cy - r * 1.05f)
                    lineTo(cx + r * 0.18f, cy - r * 0.48f)
                    close()
                }
                canvas.drawPath(hat, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r * 0.5f, cy - r, cx, cy - r * 0.4f, 0xFFA78BFA.toInt(), 0xFF67DCEB.toInt(), Shader.TileMode.CLAMP)
                })
                canvas.drawArc(RectF(cx - eyeDX - eyeR, eyeY - eyeR * 0.4f, cx - eyeDX + eyeR, eyeY + eyeR), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.4f, cx + eyeDX + eyeR, eyeY + eyeR), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx - r * 0.32f, cy + r * 0.04f, cx + r * 0.32f, cy + r * 0.42f), 20f, 140f, false, strokeInk)
                // Confetti dots
                canvas.drawCircle(cx + r * 0.62f, cy - r * 0.62f, r * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFB7185.toInt() })
                canvas.drawCircle(cx + r * 0.80f, cy - r * 0.18f, r * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF67DCEB.toInt() })
            }
            IosEmojiVisualKind.FACE_HALO -> {
                // Floating glowing cyan/gold halo
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.068f).coerceAtLeast(3f)
                    color = 0xFF67DCEB.toInt()
                }
                canvas.drawOval(RectF(cx - r * 0.64f, cy - r * 1.06f, cx + r * 0.64f, cy - r * 0.72f), haloPaint)
                canvas.drawArc(RectF(cx - eyeDX - eyeR, eyeY - eyeR * 0.4f, cx - eyeDX + eyeR, eyeY + eyeR), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.4f, cx + eyeDX + eyeR, eyeY + eyeR), 195f, 150f, false, strokeInk)
                canvas.drawArc(RectF(cx - r * 0.34f, cy + r * 0.02f, cx + r * 0.34f, cy + r * 0.44f), 20f, 140f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_DEVIL -> {
                val hornP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.secondaryColor }
                val lh = Path().apply {
                    moveTo(cx - r * 0.68f, cy - r * 0.56f)
                    lineTo(cx - r * 0.80f, cy - r * 1.02f)
                    lineTo(cx - r * 0.32f, cy - r * 0.76f)
                    close()
                }
                val rh = Path().apply {
                    moveTo(cx + r * 0.68f, cy - r * 0.56f)
                    lineTo(cx + r * 0.80f, cy - r * 1.02f)
                    lineTo(cx + r * 0.32f, cy - r * 0.76f)
                    close()
                }
                canvas.drawPath(lh, hornP)
                canvas.drawPath(rh, hornP)
                canvas.drawLine(cx - eyeDX - eyeR, eyeY - eyeR * 1.1f, cx - eyeDX + eyeR, eyeY - eyeR * 0.4f, strokeInk)
                canvas.drawLine(cx + eyeDX + eyeR, eyeY - eyeR * 1.1f, cx + eyeDX - eyeR, eyeY - eyeR * 0.4f, strokeInk)
                canvas.drawCircle(cx - eyeDX, eyeY + r * 0.06f, eyeR * 0.72f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY + r * 0.06f, eyeR * 0.72f, ink)
                canvas.drawArc(RectF(cx - r * 0.38f, cy + r * 0.02f, cx + r * 0.38f, cy + r * 0.48f), 15f, 150f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_CRY -> {
                val tearBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt() }
                canvas.drawRoundRect(RectF(cx - eyeDX - eyeR * 0.75f, eyeY, cx - eyeDX + eyeR * 0.75f, cy + r * 0.68f), eyeR * 0.4f, eyeR * 0.4f, tearBar)
                canvas.drawRoundRect(RectF(cx + eyeDX - eyeR * 0.75f, eyeY, cx + eyeDX + eyeR * 0.75f, cy + r * 0.68f), eyeR * 0.4f, eyeR * 0.4f, tearBar)
                canvas.drawLine(cx - eyeDX - eyeR, eyeY, cx - eyeDX + eyeR, eyeY, strokeInk)
                canvas.drawLine(cx + eyeDX - eyeR, eyeY, cx + eyeDX + eyeR, eyeY, strokeInk)
                canvas.drawArc(RectF(cx - r * 0.32f, cy + r * 0.16f, cx + r * 0.32f, cy + r * 0.62f), 185f, 170f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(122, 34, 24) })
            }
            IosEmojiVisualKind.FACE_ANGRY -> {
                canvas.drawLine(cx - eyeDX - eyeR, eyeY - eyeR * 1.1f, cx - eyeDX + eyeR, eyeY - eyeR * 0.3f, strokeInk)
                canvas.drawLine(cx + eyeDX + eyeR, eyeY - eyeR * 1.1f, cx + eyeDX - eyeR, eyeY - eyeR * 0.3f, strokeInk)
                canvas.drawCircle(cx - eyeDX, eyeY + r * 0.08f, eyeR * 0.7f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY + r * 0.08f, eyeR * 0.7f, ink)
                canvas.drawArc(RectF(cx - r * 0.34f, cy + r * 0.28f, cx + r * 0.34f, cy + r * 0.68f), 200f, 140f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_PLEAD -> {
                // Big glossy puppy eyes
                canvas.drawCircle(cx - eyeDX, eyeY + r * 0.02f, eyeR * 1.55f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY + r * 0.02f, eyeR * 1.55f, ink)
                val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(cx - eyeDX - eyeR * 0.45f, eyeY - eyeR * 0.35f, eyeR * 0.55f, white)
                canvas.drawCircle(cx + eyeDX - eyeR * 0.45f, eyeY - eyeR * 0.35f, eyeR * 0.55f, white)
                canvas.drawArc(RectF(cx - r * 0.22f, cy + r * 0.32f, cx + r * 0.22f, cy + r * 0.58f), 200f, 140f, false, strokeInk)
            }
            IosEmojiVisualKind.FACE_SLEEPY -> {
                canvas.drawArc(RectF(cx - eyeDX - eyeR, eyeY - eyeR * 0.2f, cx - eyeDX + eyeR, eyeY + eyeR * 0.9f), 20f, 140f, false, strokeInk)
                canvas.drawArc(RectF(cx + eyeDX - eyeR, eyeY - eyeR * 0.2f, cx + eyeDX + eyeR, eyeY + eyeR * 0.9f), 20f, 140f, false, strokeInk)
                canvas.drawCircle(cx, cy + r * 0.30f, r * 0.13f, ink)
                val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF60A5FA.toInt()
                    textSize = r * 0.42f
                    typeface = Typeface.DEFAULT_BOLD
                }
                canvas.drawText("Z", cx + r * 0.44f, cy - r * 0.42f, zPaint)
            }
            IosEmojiVisualKind.FACE_SHOCKED -> {
                val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(cx - eyeDX, eyeY, eyeR * 1.4f, white)
                canvas.drawCircle(cx + eyeDX, eyeY, eyeR * 1.4f, white)
                canvas.drawCircle(cx - eyeDX, eyeY, eyeR * 0.5f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY, eyeR * 0.5f, ink)
                canvas.drawOval(RectF(cx - r * 0.22f, cy + r * 0.18f, cx + r * 0.22f, cy + r * 0.62f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(120, 28, 22) })
            }
            IosEmojiVisualKind.FACE_MIND_BLOWN -> {
                // Burst cloud top
                val puff = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97316.toInt() }
                canvas.drawCircle(cx - r * 0.25f, cy - r * 0.78f, r * 0.26f, puff)
                canvas.drawCircle(cx + r * 0.22f, cy - r * 0.80f, r * 0.24f, puff)
                canvas.drawCircle(cx, cy - r * 0.90f, r * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt() })
                canvas.drawCircle(cx - eyeDX, eyeY + r * 0.04f, eyeR * 0.88f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY + r * 0.04f, eyeR * 0.88f, ink)
                canvas.drawOval(RectF(cx - r * 0.20f, cy + r * 0.24f, cx + r * 0.20f, cy + r * 0.56f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(120, 28, 22) })
            }
            else -> { // THINKING / SALUTE
                canvas.drawCircle(cx - eyeDX, eyeY, eyeR * 0.85f, ink)
                canvas.drawCircle(cx + eyeDX, eyeY, eyeR * 0.85f, ink)
                canvas.drawLine(cx - r * 0.28f, cy + r * 0.28f, cx + r * 0.28f, cy + r * 0.24f, strokeInk)
                // Little hand resting near brow/chin
                val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF59E0B.toInt() }
                val hy = if (entry.visualKind == IosEmojiVisualKind.FACE_SALUTE) cy - r * 0.26f else cy + r * 0.54f
                canvas.drawRoundRect(RectF(cx - r * 0.52f, hy - r * 0.14f, cx - r * 0.04f, hy + r * 0.16f), r * 0.12f, r * 0.12f, hand)
            }
        }
    }

    private fun drawTearDrop(canvas: Canvas, x: Float, y: Float, size: Float, rotDeg: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(rotDeg)
        val p = Path().apply {
            moveTo(0f, -size)
            cubicTo(size * 0.9f, -size * 0.1f, size * 0.8f, size * 0.9f, 0f, size)
            cubicTo(-size * 0.8f, size * 0.9f, -size * 0.9f, -size * 0.1f, 0f, -size)
            close()
        }
        canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, -size, 0f, size, 0xFFBAE6FD.toInt(), 0xFF0284C7.toInt(), Shader.TileMode.CLAMP)
        })
        canvas.restore()
    }

    // =========================================================================
    // HEARTS — glossy 3D sculpted hearts
    // =========================================================================
    private fun drawHeartEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        if (entry.visualKind == IosEmojiVisualKind.HEART_TWO) {
            drawHeartShape(canvas, cx - r * 0.34f, cy - r * 0.20f, r * 0.62f, entry.primaryColor, entry.secondaryColor)
            drawHeartShape(canvas, cx + r * 0.30f, cy + r * 0.22f, r * 0.72f, entry.primaryColor, entry.secondaryColor)
            return
        }
        drawHeartShape(canvas, cx, cy + r * 0.08f, r, entry.primaryColor, entry.secondaryColor)
        when (entry.visualKind) {
            IosEmojiVisualKind.HEART_SPARKLING -> {
                drawSparkleCross(canvas, cx - r * 0.68f, cy - r * 0.56f, r * 0.26f, 0xFFFDE047.toInt())
                drawSparkleCross(canvas, cx + r * 0.72f, cy + r * 0.46f, r * 0.22f, 0xFFFFFFFF.toInt())
            }
            IosEmojiVisualKind.HEART_GROWING -> {
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.032f).coerceAtLeast(1.5f)
                    color = Color.argb(140, 255, 192, 220)
                }
                canvas.drawCircle(cx, cy, r * 1.04f, ring)
            }
            IosEmojiVisualKind.HEART_BROKEN -> {
                val crack = Path().apply {
                    moveTo(cx, cy - r * 0.42f)
                    lineTo(cx - r * 0.16f, cy - r * 0.06f)
                    lineTo(cx + r * 0.16f, cy + r * 0.18f)
                    lineTo(cx - r * 0.08f, cy + r * 0.72f)
                }
                canvas.drawPath(crack, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.055f).coerceAtLeast(2.5f)
                    color = Color.WHITE
                })
            }
            IosEmojiVisualKind.HEART_RIBBON -> {
                val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFDE047.toInt()
                    strokeWidth = (s * 0.07f).coerceAtLeast(3f)
                    style = Paint.Style.STROKE
                }
                canvas.drawLine(cx - r * 0.65f, cy - r * 0.18f, cx + r * 0.65f, cy + r * 0.18f, gold)
                canvas.drawCircle(cx, cy - r * 0.05f, r * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt() })
            }
            IosEmojiVisualKind.HEART_FIRE -> {
                val flame = Path().apply {
                    moveTo(cx, cy - r * 1.05f)
                    quadTo(cx + r * 0.55f, cy - r * 0.40f, cx + r * 0.25f, cy + r * 0.10f)
                    lineTo(cx - r * 0.25f, cy + r * 0.10f)
                    quadTo(cx - r * 0.55f, cy - r * 0.40f, cx, cy - r * 1.05f)
                    close()
                }
                canvas.drawPath(flame, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r, cx, cy, 0xFFFDE047.toInt(), 0xFFEF4444.toInt(), Shader.TileMode.CLAMP)
                })
            }
            else -> Unit
        }
    }

    private fun drawHeartShape(canvas: Canvas, cx: Float, cy: Float, r: Float, topColor: Int, botColor: Int) {
        val p = Path().apply {
            moveTo(cx, cy + r * 0.85f)
            cubicTo(cx - r * 1.15f, cy + r * 0.15f, cx - r * 1.02f, cy - r * 0.90f, cx, cy - r * 0.30f)
            cubicTo(cx + r * 1.02f, cy - r * 0.90f, cx + r * 1.15f, cy + r * 0.15f, cx, cy + r * 0.85f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.32f, cy - r * 0.45f, r * 1.45f,
                intArrayOf(blendWhite(topColor, 0.35f), topColor, botColor),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(p, paint)
        // Specular highlight
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 255, 255, 255) }
        canvas.drawOval(RectF(cx - r * 0.58f, cy - r * 0.56f, cx - r * 0.16f, cy - r * 0.24f), gloss)
    }

    // =========================================================================
    // HANDS — sculpted warm glossy badges/gestures
    // =========================================================================
    private fun drawHandEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        val skinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.25f, cy - r * 0.35f, r * 1.4f,
                intArrayOf(blendWhite(entry.primaryColor, 0.32f), entry.primaryColor, entry.secondaryColor),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
        }
        // Soft circular pill glow backing keeps hand silhouettes crisp over dark video frames
        val aura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r * 1.08f, intArrayOf(Color.argb(65, 255, 230, 190), Color.TRANSPARENT), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, r * 1.08f, aura)

        when (entry.visualKind) {
            IosEmojiVisualKind.HAND_THUMBS_UP, IosEmojiVisualKind.HAND_THUMBS_DOWN -> {
                canvas.save()
                if (entry.visualKind == IosEmojiVisualKind.HAND_THUMBS_DOWN) canvas.rotate(180f, cx, cy)
                // Palm block
                canvas.drawRoundRect(RectF(cx - r * 0.48f, cy - r * 0.12f, cx + r * 0.54f, cy + r * 0.66f), r * 0.24f, r * 0.24f, skinPaint)
                // Thumb up
                canvas.drawRoundRect(RectF(cx - r * 0.36f, cy - r * 0.80f, cx + r * 0.04f, cy + r * 0.06f), r * 0.20f, r * 0.20f, skinPaint)
                // Finger creases
                val crease = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 140, 72, 18); strokeWidth = (s * 0.025f).coerceAtLeast(1.2f) }
                canvas.drawLine(cx + r * 0.02f, cy + r * 0.12f, cx + r * 0.50f, cy + r * 0.12f, crease)
                canvas.drawLine(cx + r * 0.02f, cy + r * 0.32f, cx + r * 0.50f, cy + r * 0.32f, crease)
                canvas.drawLine(cx + r * 0.02f, cy + r * 0.50f, cx + r * 0.44f, cy + r * 0.50f, crease)
                canvas.restore()
            }
            IosEmojiVisualKind.HAND_HEART_HANDS -> {
                drawHeartShape(canvas, cx, cy + r * 0.02f, r * 0.84f, 0xFFFDE0A5.toInt(), 0xFFE5A462.toInt())
                drawHeartShape(canvas, cx, cy + r * 0.06f, r * 0.48f, 0xFFFF5C7A.toInt(), 0xFFD90429.toInt())
            }
            else -> {
                // Crisp sculpted glossy badge with palm + expressive Unicode silhouette overlay for unmistakable clarity
                val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Color.argb(235, 36, 35, 61), Color.argb(235, 22, 24, 48), Shader.TileMode.CLAMP)
                }
                canvas.drawCircle(cx, cy, r * 0.92f, badge)
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.048f).coerceAtLeast(2f)
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                }
                canvas.drawCircle(cx, cy, r * 0.88f, ring)
                // Gloss top arc
                val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r * 0.85f, cx, cy - r * 0.10f, Color.argb(95, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                }
                canvas.drawOval(RectF(cx - r * 0.58f, cy - r * 0.78f, cx + r * 0.58f, cy - r * 0.16f), gloss)
                // Finger fan icon inside
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = entry.primaryColor
                    textAlign = Paint.Align.CENTER
                    textSize = r * 1.15f
                }
                canvas.drawText(entry.unicodeGlyph, cx, cy - (tp.descent() + tp.ascent()) / 2f, tp)
            }
        }
    }

    // =========================================================================
    // ANIMALS — cute sculpted heads with glossy shading & ears
    // =========================================================================
    private fun drawAnimalEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.39f
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx - r * 0.25f, cy - r * 0.3f, r * 1.4f, intArrayOf(blendWhite(entry.primaryColor, 0.28f), entry.primaryColor, entry.secondaryColor), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        val earAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.accentColor }

        when (entry.visualKind) {
            IosEmojiVisualKind.ANIMAL_PAW -> {
                canvas.drawOval(RectF(cx - r * 0.55f, cy - r * 0.05f, cx + r * 0.55f, cy + r * 0.78f), bodyPaint)
                canvas.drawCircle(cx - r * 0.56f, cy - r * 0.24f, r * 0.24f, bodyPaint)
                canvas.drawCircle(cx - r * 0.20f, cy - r * 0.58f, r * 0.24f, bodyPaint)
                canvas.drawCircle(cx + r * 0.20f, cy - r * 0.58f, r * 0.24f, bodyPaint)
                canvas.drawCircle(cx + r * 0.56f, cy - r * 0.24f, r * 0.24f, bodyPaint)
                drawHeartShape(canvas, cx, cy + r * 0.34f, r * 0.28f, entry.accentColor, 0xFFFB7185.toInt())
            }
            IosEmojiVisualKind.ANIMAL_BUTTERFLY -> {
                val leftW = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                }
                canvas.drawOval(RectF(cx - r * 1.0f, cy - r * 0.78f, cx - r * 0.05f, cy + r * 0.12f), leftW)
                canvas.drawOval(RectF(cx + r * 0.05f, cy - r * 0.78f, cx + r * 1.0f, cy + r * 0.12f), leftW)
                canvas.drawOval(RectF(cx - r * 0.78f, cy - r * 0.05f, cx - r * 0.06f, cy + r * 0.78f), leftW)
                canvas.drawOval(RectF(cx + r * 0.06f, cy - r * 0.05f, cx + r * 0.78f, cy + r * 0.78f), leftW)
                canvas.drawRoundRect(RectF(cx - r * 0.12f, cy - r * 0.65f, cx + r * 0.12f, cy + r * 0.70f), r * 0.12f, r * 0.12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() })
            }
            else -> {
                // Ears
                if (entry.visualKind == IosEmojiVisualKind.ANIMAL_RABBIT) {
                    canvas.drawOval(RectF(cx - r * 0.56f, cy - r * 1.15f, cx - r * 0.16f, cy - r * 0.30f), bodyPaint)
                    canvas.drawOval(RectF(cx + r * 0.16f, cy - r * 1.15f, cx + r * 0.56f, cy - r * 0.30f), bodyPaint)
                    canvas.drawOval(RectF(cx - r * 0.44f, cy - r * 1.0f, cx - r * 0.28f, cy - r * 0.45f), earAccent)
                    canvas.drawOval(RectF(cx + r * 0.28f, cy - r * 1.0f, cx + r * 0.44f, cy - r * 0.45f), earAccent)
                } else {
                    canvas.drawCircle(cx - r * 0.62f, cy - r * 0.62f, r * 0.34f, if (entry.visualKind == IosEmojiVisualKind.ANIMAL_PANDA) earAccent else bodyPaint)
                    canvas.drawCircle(cx + r * 0.62f, cy - r * 0.62f, r * 0.34f, if (entry.visualKind == IosEmojiVisualKind.ANIMAL_PANDA) earAccent else bodyPaint)
                }
                // Main sculpted head
                canvas.drawOval(RectF(cx - r * 0.92f, cy - r * 0.78f, cx + r * 0.92f, cy + r * 0.86f), bodyPaint)
                // Glossy eyes & cute snout
                val eyeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
                if (entry.visualKind == IosEmojiVisualKind.ANIMAL_PANDA) {
                    canvas.drawOval(RectF(cx - r * 0.58f, cy - r * 0.24f, cx - r * 0.14f, cy + r * 0.18f), eyeP)
                    canvas.drawOval(RectF(cx + r * 0.14f, cy - r * 0.24f, cx + r * 0.58f, cy + r * 0.18f), eyeP)
                } else {
                    canvas.drawCircle(cx - r * 0.34f, cy - r * 0.04f, r * 0.13f, eyeP)
                    canvas.drawCircle(cx + r * 0.34f, cy - r * 0.04f, r * 0.13f, eyeP)
                }
                val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(cx - r * 0.38f, cy - r * 0.08f, r * 0.05f, white)
                canvas.drawCircle(cx + r * 0.30f, cy - r * 0.08f, r * 0.05f, white)
                // Nose
                canvas.drawOval(RectF(cx - r * 0.14f, cy + r * 0.18f, cx + r * 0.14f, cy + r * 0.36f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() })
                // Horn for unicorn
                if (entry.visualKind == IosEmojiVisualKind.ANIMAL_UNICORN) {
                    val horn = Path().apply {
                        moveTo(cx - r * 0.14f, cy - r * 0.68f)
                        lineTo(cx, cy - r * 1.18f)
                        lineTo(cx + r * 0.14f, cy - r * 0.68f)
                        close()
                    }
                    canvas.drawPath(horn, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt() })
                }
            }
        }
    }

    // =========================================================================
    // NATURE — glowing celestial, fire, floral, and weather icons
    // =========================================================================
    private fun drawNatureEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        when (entry.visualKind) {
            IosEmojiVisualKind.NATURE_SUN -> {
                val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = entry.secondaryColor
                    strokeWidth = (s * 0.055f).coerceAtLeast(2.5f)
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4.0
                    canvas.drawLine(
                        cx + (r * 0.68f * cos(a)).toFloat(), cy + (r * 0.68f * sin(a)).toFloat(),
                        cx + (r * 0.98f * cos(a)).toFloat(), cy + (r * 0.98f * sin(a)).toFloat(), ray
                    )
                }
                canvas.drawCircle(cx, cy, r * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx - r * 0.2f, cy - r * 0.2f, r * 0.8f, intArrayOf(entry.accentColor, entry.primaryColor, entry.secondaryColor), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                })
            }
            IosEmojiVisualKind.NATURE_CRESCENT -> {
                val moon = Path().apply {
                    addCircle(cx, cy, r * 0.82f, Path.Direction.CW)
                }
                val cut = Path().apply {
                    addCircle(cx + r * 0.40f, cy - r * 0.24f, r * 0.70f, Path.Direction.CW)
                }
                moon.op(cut, Path.Op.DIFFERENCE)
                canvas.drawPath(moon, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx - r * 0.35f, cy, r * 1.1f, intArrayOf(entry.accentColor, entry.primaryColor, entry.secondaryColor), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                })
            }
            IosEmojiVisualKind.NATURE_STAR -> {
                drawStarShape(canvas, cx, cy, r * 0.94f, r * 0.44f, 5, entry.primaryColor, entry.secondaryColor)
            }
            IosEmojiVisualKind.NATURE_FIRE -> {
                val outer = Path().apply {
                    moveTo(cx, cy - r * 0.98f)
                    cubicTo(cx + r * 0.35f, cy - r * 0.45f, cx + r * 0.88f, cy - r * 0.05f, cx + r * 0.68f, cy + r * 0.52f)
                    cubicTo(cx + r * 0.48f, cy + r * 0.96f, cx - r * 0.48f, cy + r * 0.96f, cx - r * 0.68f, cy + r * 0.52f)
                    cubicTo(cx - r * 0.88f, cy - r * 0.05f, cx - r * 0.35f, cy - r * 0.32f, cx - r * 0.20f, cy - r * 0.58f)
                    lineTo(cx - r * 0.02f, cy - r * 0.34f)
                    quadTo(cx + r * 0.08f, cy - r * 0.68f, cx, cy - r * 0.98f)
                    close()
                }
                canvas.drawPath(outer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r, cx, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                })
                val inner = Path().apply {
                    moveTo(cx, cy - r * 0.10f)
                    cubicTo(cx + r * 0.38f, cy + r * 0.25f, cx + r * 0.32f, cy + r * 0.78f, cx, cy + r * 0.82f)
                    cubicTo(cx - r * 0.32f, cy + r * 0.78f, cx - r * 0.38f, cy + r * 0.25f, cx, cy - r * 0.10f)
                    close()
                }
                canvas.drawPath(inner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFEF08A.toInt() })
            }
            IosEmojiVisualKind.NATURE_LIGHTNING -> {
                val bolt = Path().apply {
                    moveTo(cx + r * 0.18f, cy - r * 0.96f)
                    lineTo(cx - r * 0.48f, cy + r * 0.06f)
                    lineTo(cx + r * 0.04f, cy + r * 0.06f)
                    lineTo(cx - r * 0.20f, cy + r * 0.96f)
                    lineTo(cx + r * 0.52f, cy - r * 0.14f)
                    lineTo(cx - r * 0.02f, cy - r * 0.14f)
                    close()
                }
                canvas.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r, cx, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                })
            }
            IosEmojiVisualKind.NATURE_BLOSSOM, IosEmojiVisualKind.NATURE_ROSE, IosEmojiVisualKind.NATURE_TULIP -> {
                val petalP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx, cy, r * 0.85f, intArrayOf(blendWhite(entry.primaryColor, 0.35f), entry.primaryColor, entry.secondaryColor), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                }
                for (i in 0 until 5) {
                    val a = i * (2.0 * Math.PI / 5.0) - Math.PI / 2.0
                    canvas.drawCircle(cx + (r * 0.42f * cos(a)).toFloat(), cy + (r * 0.42f * sin(a)).toFloat(), r * 0.34f, petalP)
                }
                canvas.drawCircle(cx, cy, r * 0.26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.accentColor })
            }
            else -> drawGlossyDiscBadge(canvas, entry, s, cx, cy, r)
        }
    }

    // =========================================================================
    // FOOD — vibrant glossy food badges & sculpted classics
    // =========================================================================
    private fun drawFoodEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        when (entry.visualKind) {
            IosEmojiVisualKind.FOOD_DONUT -> {
                canvas.drawCircle(cx, cy, r * 0.86f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.secondaryColor })
                canvas.drawArc(RectF(cx - r * 0.86f, cy - r * 0.86f, cx + r * 0.86f, cy + r * 0.86f), 170f, 200f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.primaryColor })
                canvas.drawCircle(cx, cy, r * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.TRANSPARENT; xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR) })
                canvas.drawCircle(cx - r * 0.36f, cy - r * 0.36f, r * 0.08f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.accentColor })
                canvas.drawCircle(cx + r * 0.32f, cy - r * 0.42f, r * 0.08f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF67DCEB.toInt() })
            }
            IosEmojiVisualKind.FOOD_STRAWBERRY -> {
                val p = Path().apply {
                    moveTo(cx, cy + r * 0.90f)
                    cubicTo(cx - r * 0.92f, cy + r * 0.35f, cx - r * 0.82f, cy - r * 0.56f, cx, cy - r * 0.44f)
                    cubicTo(cx + r * 0.82f, cy - r * 0.56f, cx + r * 0.92f, cy + r * 0.35f, cx, cy + r * 0.90f)
                    close()
                }
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(cx - r * 0.25f, cy - r * 0.2f, r * 1.2f, intArrayOf(entry.primaryColor, entry.secondaryColor), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                })
                canvas.drawOval(RectF(cx - r * 0.48f, cy - r * 0.72f, cx + r * 0.48f, cy - r * 0.34f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.accentColor })
                val seed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFEF08A.toInt() }
                canvas.drawCircle(cx - r * 0.24f, cy, r * 0.06f, seed)
                canvas.drawCircle(cx + r * 0.24f, cy, r * 0.06f, seed)
                canvas.drawCircle(cx, cy + r * 0.32f, r * 0.06f, seed)
            }
            else -> drawGlossyDiscBadge(canvas, entry, s, cx, cy, r)
        }
    }

    // =========================================================================
    // OBJECTS — glossy studio & luxury icons
    // =========================================================================
    private fun drawObjectEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        when (entry.visualKind) {
            IosEmojiVisualKind.OBJ_CROWN -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.82f, cy + r * 0.46f)
                    lineTo(cx - r * 0.92f, cy - r * 0.36f)
                    lineTo(cx - r * 0.36f, cy + r * 0.04f)
                    lineTo(cx, cy - r * 0.62f)
                    lineTo(cx + r * 0.36f, cy + r * 0.04f)
                    lineTo(cx + r * 0.92f, cy - r * 0.36f)
                    lineTo(cx + r * 0.82f, cy + r * 0.46f)
                    close()
                }
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r, cx, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                })
                canvas.drawRoundRect(RectF(cx - r * 0.82f, cy + r * 0.40f, cx + r * 0.82f, cy + r * 0.64f), r * 0.10f, r * 0.10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.secondaryColor })
                canvas.drawCircle(cx, cy + r * 0.14f, r * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = entry.accentColor })
            }
            IosEmojiVisualKind.OBJ_DIAMOND -> {
                val p = Path().apply {
                    moveTo(cx - r * 0.56f, cy - r * 0.58f)
                    lineTo(cx + r * 0.56f, cy - r * 0.58f)
                    lineTo(cx + r * 0.96f, cy - r * 0.10f)
                    lineTo(cx, cy + r * 0.88f)
                    lineTo(cx - r * 0.96f, cy - r * 0.10f)
                    close()
                }
                canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, entry.accentColor, entry.primaryColor, Shader.TileMode.CLAMP)
                })
                val facet = Path().apply {
                    moveTo(cx - r * 0.96f, cy - r * 0.10f)
                    lineTo(cx + r * 0.96f, cy - r * 0.10f)
                    lineTo(cx, cy + r * 0.88f)
                    close()
                }
                canvas.drawPath(facet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 2, 132, 199) })
            }
            else -> drawGlossyDiscBadge(canvas, entry, s, cx, cy, r)
        }
    }

    // =========================================================================
    // SYMBOLS — crisp glossy badges & vector emblems
    // =========================================================================
    private fun drawSymbolEmoji(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float) {
        val r = s * 0.42f
        when (entry.visualKind) {
            IosEmojiVisualKind.SYM_SPARKLES -> {
                drawSparkleCross(canvas, cx - r * 0.14f, cy + r * 0.08f, r * 0.68f, entry.primaryColor)
                drawSparkleCross(canvas, cx + r * 0.52f, cy - r * 0.48f, r * 0.36f, entry.accentColor)
                drawSparkleCross(canvas, cx - r * 0.58f, cy - r * 0.54f, r * 0.24f, 0xFF67DCEB.toInt())
            }
            IosEmojiVisualKind.SYM_CHECK -> {
                canvas.drawRoundRect(RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f), r * 0.42f, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx, cy - r, cx, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                })
                val tick = Path().apply {
                    moveTo(cx - r * 0.44f, cy + r * 0.02f)
                    lineTo(cx - r * 0.12f, cy + r * 0.36f)
                    lineTo(cx + r * 0.48f, cy - r * 0.32f)
                }
                canvas.drawPath(tick, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (s * 0.10f).coerceAtLeast(4f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = Color.WHITE
                })
            }
            IosEmojiVisualKind.SYM_PLAY -> {
                canvas.drawRoundRect(RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f), r * 0.42f, r * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, entry.primaryColor, entry.secondaryColor, Shader.TileMode.CLAMP)
                })
                val tri = Path().apply {
                    moveTo(cx - r * 0.26f, cy - r * 0.40f)
                    lineTo(cx + r * 0.44f, cy)
                    lineTo(cx - r * 0.26f, cy + r * 0.40f)
                    close()
                }
                canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            IosEmojiVisualKind.SYM_HUNDRED -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = entry.secondaryColor
                    textAlign = Paint.Align.CENTER
                    textSize = r * 0.96f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    setShadowLayer(4f, 0f, 3f, Color.argb(120, 0, 0, 0))
                }
                canvas.drawText("100", cx, cy + r * 0.16f, tp)
                canvas.drawLine(cx - r * 0.72f, cy + r * 0.44f, cx + r * 0.72f, cy + r * 0.34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = entry.primaryColor; strokeWidth = (s * 0.06f).coerceAtLeast(2.5f); strokeCap = Paint.Cap.ROUND
                })
                canvas.drawLine(cx - r * 0.62f, cy + r * 0.62f, cx + r * 0.62f, cy + r * 0.54f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = entry.primaryColor; strokeWidth = (s * 0.05f).coerceAtLeast(2f); strokeCap = Paint.Cap.ROUND
                })
            }
            else -> drawGlossyDiscBadge(canvas, entry, s, cx, cy, r)
        }
    }

    // Shared glossy iOS-inspired disc badge for richly detailed objects/food/symbols
    private fun drawGlossyDiscBadge(canvas: Canvas, entry: IosEmojiEntry, s: Float, cx: Float, cy: Float, r: Float) {
        val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.25f, cy - r * 0.35f, r * 1.45f,
                intArrayOf(blendWhite(entry.primaryColor, 0.25f), entry.primaryColor, entry.secondaryColor),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(cx - r * 0.90f, cy - r * 0.90f, cx + r * 0.90f, cy + r * 0.90f), r * 0.52f, r * 0.52f, disc)
        // Crisp glass specular streak across the top half
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - r * 0.88f, cx, cy - r * 0.04f, Color.argb(135, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(cx - r * 0.74f, cy - r * 0.78f, cx + r * 0.74f, cy - r * 0.08f), r * 0.38f, r * 0.38f, gloss)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (s * 0.025f).coerceAtLeast(1.2f)
            color = Color.argb(100, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f), r * 0.50f, r * 0.50f, border)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = entry.accentColor
            textAlign = Paint.Align.CENTER
            textSize = r * 1.08f
        }
        canvas.drawText(entry.unicodeGlyph, cx, cy - (tp.descent() + tp.ascent()) / 2f, tp)
    }

    private fun drawStarShape(canvas: Canvas, cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int, topColor: Int, botColor: Int) {
        val p = Path()
        val step = Math.PI / points
        var angle = -Math.PI / 2
        for (i in 0 until points * 2) {
            val rad = if (i % 2 == 0) outerR else innerR
            val x = cx + (cos(angle) * rad).toFloat()
            val y = cy + (sin(angle) * rad).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            angle += step
        }
        p.close()
        canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - outerR, cx, cy + outerR, topColor, botColor, Shader.TileMode.CLAMP)
        })
    }

    private fun drawSparkleCross(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx + r * 0.14f, cy - r * 0.14f, cx + r, cy)
            quadTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r)
            quadTo(cx - r * 0.14f, cy + r * 0.14f, cx - r, cy)
            quadTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r)
            close()
        }
        canvas.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun blendWhite(color: Int, factor: Float): Int {
        val inv = 1f - factor
        return Color.rgb(
            (Color.red(color) * inv + 255 * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * inv + 255 * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * inv + 255 * factor).toInt().coerceIn(0, 255)
        )
    }

    fun clearCache() {
        synchronized(cache) { cache.clear() }
    }
}
