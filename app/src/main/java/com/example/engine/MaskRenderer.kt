package com.example.engine

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.example.model.MaskItem
import com.example.model.MaskType

data class EvaluatedMask(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val opacity: Float
)

/**
 * Real multi-mask geometry, keyframe interpolation, feathering, and inversion engine
 * shared by Canvas export compositing and Compose preview rendering.
 */
object MaskRenderer {

    fun evaluateMaskAt(mask: MaskItem, timeMs: Long): EvaluatedMask {
        val sorted = mask.keyframes.sortedBy { it.timeMs }
        if (sorted.isEmpty()) {
            return EvaluatedMask(mask.centerX, mask.centerY, mask.width, mask.height, mask.opacity)
        }
        if (timeMs <= sorted.first().timeMs) {
            val k = sorted.first()
            return EvaluatedMask(k.centerX, k.centerY, k.width, k.height, k.opacity)
        }
        if (timeMs >= sorted.last().timeMs) {
            val k = sorted.last()
            return EvaluatedMask(k.centerX, k.centerY, k.width, k.height, k.opacity)
        }
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val t = ((timeMs - a.timeMs).toFloat() / (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                return EvaluatedMask(
                    centerX = lerp(a.centerX, b.centerX, t),
                    centerY = lerp(a.centerY, b.centerY, t),
                    width = lerp(a.width, b.width, t),
                    height = lerp(a.height, b.height, t),
                    opacity = lerp(a.opacity, b.opacity, t)
                )
            }
        }
        return EvaluatedMask(mask.centerX, mask.centerY, mask.width, mask.height, mask.opacity)
    }

    /**
     * Builds an Android [Path] for a single mask within [bounds] (rect of the layer/clip content).
     */
    fun buildMaskPath(mask: MaskItem, eval: EvaluatedMask, bounds: RectF): Path {
        val path = Path()
        val bw = bounds.width().coerceAtLeast(1f)
        val bh = bounds.height().coerceAtLeast(1f)
        val cx = bounds.left + bw * eval.centerX
        val cy = bounds.top + bh * eval.centerY
        val mw = (bw * eval.width).coerceAtLeast(4f)
        val mh = (bh * eval.height).coerceAtLeast(4f)
        val rect = RectF(cx - mw / 2f, cy - mh / 2f, cx + mw / 2f, cy + mh / 2f)

        when (mask.type) {
            MaskType.RECTANGLE -> path.addRect(rect, Path.Direction.CW)
            MaskType.ELLIPSE -> path.addOval(rect, Path.Direction.CW)
            MaskType.FREEHAND -> {
                if (mask.points.size >= 3) {
                    val pts = mask.points
                    path.moveTo(bounds.left + bw * pts.first().first, bounds.top + bh * pts.first().second)
                    for (i in 1 until pts.size) {
                        path.lineTo(bounds.left + bw * pts[i].first, bounds.top + bh * pts[i].second)
                    }
                    path.close()
                } else {
                    path.addOval(rect, Path.Direction.CW)
                }
            }
        }
        return path
    }

    /**
     * Applies a stack of masks (supporting feather, opacity, inversion, and animation) onto the
     * currently drawn layer offscreen buffer using DST_IN / DST_OUT compositing.
     */
    fun applyMasksToCanvasLayer(
        canvas: Canvas,
        masks: List<MaskItem>,
        bounds: RectF,
        timeMs: Long
    ) {
        if (masks.isEmpty()) return
        val featherMax = maxOf(bounds.width(), bounds.height()) * 0.14f

        masks.forEach { mask ->
            val eval = evaluateMaskAt(mask, timeMs)
            val path = buildMaskPath(mask, eval, bounds)
            val maskAlpha = (eval.opacity.coerceIn(0f, 1f) * 255f).toInt()
            val featherFilter = if (mask.feather > 0.01f) {
                BlurMaskFilter(
                    (mask.feather.coerceIn(0f, 1f) * featherMax).coerceAtLeast(1f),
                    BlurMaskFilter.Blur.NORMAL
                )
            } else null

            if (mask.inverted) {
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = android.graphics.Color.BLACK
                    alpha = maskAlpha
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                    maskFilter = featherFilter
                }
                canvas.drawPath(path, maskPaint)
            } else {
                // Full-bounds DST_IN layer guarantees pixels outside the mask path become transparent
                val layerPaint = Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                }
                val layerSave = canvas.saveLayer(bounds, layerPaint)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = android.graphics.Color.BLACK
                    alpha = maskAlpha
                    maskFilter = featherFilter
                }
                canvas.drawPath(path, maskPaint)
                canvas.restoreToCount(layerSave)
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
