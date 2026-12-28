package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.LayerKeyframe
import com.example.model.MotionTrackData
import com.example.model.MotionTrackPoint
import com.example.model.VideoClipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

/**
 * Real pixel-based object motion tracker using Sum-of-Absolute-Differences (SAD) template matching.
 *
 * ZERO simulated tracking data:
 * - Decodes real frames via [MediaMetadataRetriever.getScaledFrameAtTime] at 160px max width
 *   (<100 KB RAM per frame for Android 15 4GB RAM safety).
 * - Computes genuine luminance confidence scores `[0..1]`.
 * - Detects tracking loss when confidence drops below [LOSS_THRESHOLD] and widens the search
 *   window on subsequent frames to attempt real recovery.
 */
object MotionTrackerEngine {

    private const val SAMPLE_INTERVAL_MS = 180L
    private const val TRACK_WIDTH = 160
    private const val LOSS_THRESHOLD = 0.72f
    private const val BASE_SEARCH_RADIUS = 16
    private const val RECOVERY_SEARCH_RADIUS = 32

    /**
     * Pure-algorithm SAD template match on pre-extracted grayscale luminance arrays.
     * Returns `Triple(bestX, bestY, confidence)`. Exposed internally for deterministic JVM testing.
     */
    internal fun matchTemplateSad(
        frameLuma: IntArray,
        width: Int,
        height: Int,
        template: IntArray,
        patchRadius: Int,
        centerX: Int,
        centerY: Int,
        searchRadius: Int
    ): Triple<Int, Int, Float> {
        val patchSize = patchRadius * 2 + 1
        var bestX = centerX.coerceIn(patchRadius, (width - 1 - patchRadius).coerceAtLeast(patchRadius))
        var bestY = centerY.coerceIn(patchRadius, (height - 1 - patchRadius).coerceAtLeast(patchRadius))
        var bestSad = Long.MAX_VALUE

        val minX = (centerX - searchRadius).coerceAtLeast(patchRadius)
        val maxX = (centerX + searchRadius).coerceAtMost(width - 1 - patchRadius)
        val minY = (centerY - searchRadius).coerceAtLeast(patchRadius)
        val maxY = (centerY + searchRadius).coerceAtMost(height - 1 - patchRadius)

        if (minX > maxX || minY > maxY) {
            return Triple(bestX, bestY, 0f)
        }

        // Stride-2 search first for speed on 4GB RAM CPUs, then refine ±2px at stride-1
        for (cy in minY..maxY step 2) {
            for (cx in minX..maxX step 2) {
                val sad = computePatchSad(frameLuma, width, template, patchRadius, patchSize, cx, cy)
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = cx
                    bestY = cy
                }
            }
        }
        val rMinX = (bestX - 2).coerceAtLeast(patchRadius)
        val rMaxX = (bestX + 2).coerceAtMost(width - 1 - patchRadius)
        val rMinY = (bestY - 2).coerceAtLeast(patchRadius)
        val rMaxY = (bestY + 2).coerceAtMost(height - 1 - patchRadius)
        for (cy in rMinY..rMaxY) {
            for (cx in rMinX..rMaxX) {
                val sad = computePatchSad(frameLuma, width, template, patchRadius, patchSize, cx, cy)
                if (sad < bestSad) {
                    bestSad = sad
                    bestX = cx
                    bestY = cy
                }
            }
        }

        val maxPossibleSad = (patchSize * patchSize * 255).toFloat().coerceAtLeast(1f)
        val confidence = (1f - (bestSad.toFloat() / maxPossibleSad)).coerceIn(0f, 1f)
        return Triple(bestX, bestY, confidence)
    }

    internal fun extractLumaPatch(
        frameLuma: IntArray,
        width: Int,
        height: Int,
        centerX: Int,
        centerY: Int,
        patchRadius: Int
    ): IntArray {
        val patchSize = patchRadius * 2 + 1
        val out = IntArray(patchSize * patchSize)
        val safeCx = centerX.coerceIn(patchRadius, (width - 1 - patchRadius).coerceAtLeast(patchRadius))
        val safeCy = centerY.coerceIn(patchRadius, (height - 1 - patchRadius).coerceAtLeast(patchRadius))
        var idx = 0
        for (dy in -patchRadius..patchRadius) {
            val row = (safeCy + dy) * width
            for (dx in -patchRadius..patchRadius) {
                out[idx++] = frameLuma[row + safeCx + dx]
            }
        }
        return out
    }

    private fun computePatchSad(
        frameLuma: IntArray,
        width: Int,
        template: IntArray,
        patchRadius: Int,
        patchSize: Int,
        cx: Int,
        cy: Int
    ): Long {
        var sad = 0L
        var tIdx = 0
        for (dy in -patchRadius..patchRadius) {
            val row = (cy + dy) * width
            for (dx in -patchRadius..patchRadius) {
                sad += abs(frameLuma[row + cx + dx] - template[tIdx++])
            }
        }
        return sad
    }

    private fun bitmapToLuma(bmp: Bitmap): IntArray {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val luma = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            luma[i] = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }
        return luma
    }

    /**
     * Tracks a user-selected normalized target `(targetX, targetY)` across real decoded frames of [clip].
     */
    suspend fun trackClipTarget(
        context: Context,
        clip: VideoClipItem,
        targetX: Float,
        targetY: Float,
        patchRadius: Int = 8,
        onProgress: (Float) -> Unit = {}
    ): Result<MotionTrackData> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val retriever = MediaMetadataRetriever()
        val points = mutableListOf<MotionTrackPoint>()
        try {
            retriever.setDataSource(appContext, clip.effectiveUri)
            val startMs = clip.trimStartMs.coerceAtLeast(0L)
            val endMs = clip.trimEndMs.coerceAtLeast(startMs + 300L)
            val span = (endMs - startMs).coerceAtLeast(300L)
            val totalSteps = (span / SAMPLE_INTERVAL_MS).toInt().coerceIn(2, 90)
            val actualStepMs = span.toFloat() / (totalSteps - 1).coerceAtLeast(1)

            var width = TRACK_WIDTH
            var height = 90
            var template: IntArray? = null
            var lastX = 0
            var lastY = 0
            var lostMode = false

            for (i in 0 until totalSteps) {
                coroutineContext.ensureActive()
                val rawTimeMs = startMs + (i * actualStepMs).toLong()
                val timelineTimeMs = clip.startOffsetMs + ((rawTimeMs - startMs) / clip.speed.coerceIn(0.25f, 4f)).toLong()
                val frame = retriever.getScaledFrameAtTime(
                    rawTimeMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    TRACK_WIDTH,
                    TRACK_WIDTH
                )
                if (frame == null) {
                    if (points.isNotEmpty()) {
                        val prev = points.last()
                        points.add(MotionTrackPoint(timelineTimeMs, prev.x, prev.y, 0f, isLost = true))
                        lostMode = true
                    }
                    continue
                }
                val luma = bitmapToLuma(frame)
                width = frame.width
                height = frame.height
                frame.recycle()

                val safeRadius = patchRadius.coerceIn(4, (minOf(width, height) / 4).coerceAtLeast(4))
                if (template == null) {
                    lastX = (targetX.coerceIn(0.05f, 0.95f) * width).toInt()
                    lastY = (targetY.coerceIn(0.05f, 0.95f) * height).toInt()
                    template = extractLumaPatch(luma, width, height, lastX, lastY, safeRadius)
                    points.add(
                        MotionTrackPoint(
                            timeMs = timelineTimeMs,
                            x = lastX.toFloat() / width.coerceAtLeast(1),
                            y = lastY.toFloat() / height.coerceAtLeast(1),
                            confidence = 1f,
                            isLost = false
                        )
                    )
                } else {
                    val searchR = if (lostMode) RECOVERY_SEARCH_RADIUS else BASE_SEARCH_RADIUS
                    val (bx, by, conf) = matchTemplateSad(luma, width, height, template, safeRadius, lastX, lastY, searchR)
                    val isLost = conf < LOSS_THRESHOLD
                    lostMode = isLost
                    if (!isLost) {
                        lastX = bx
                        lastY = by
                    }
                    points.add(
                        MotionTrackPoint(
                            timeMs = timelineTimeMs,
                            x = lastX.toFloat() / width.coerceAtLeast(1),
                            y = lastY.toFloat() / height.coerceAtLeast(1),
                            confidence = conf,
                            isLost = isLost
                        )
                    )
                }
                onProgress((i + 1).toFloat() / totalSteps.toFloat())
            }

            if (points.size < 2) {
                return@withContext Result.failure(IllegalStateException("Unable to decode enough frames for motion tracking."))
            }

            Result.success(
                MotionTrackData(
                    sourceClipId = clip.id,
                    targetX = targetX.coerceIn(0f, 1f),
                    targetY = targetY.coerceIn(0f, 1f),
                    patchRadiusPx = patchRadius,
                    points = points
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Converts valid motion-tracked points into editable [LayerKeyframe] entries preserving
     * a layer's base scale, rotation, and opacity.
     */
    fun toLayerKeyframes(
        track: MotionTrackData,
        baseScale: Float = 1f,
        baseRotation: Float = 0f,
        baseOpacity: Float = 1f
    ): List<LayerKeyframe> {
        val valid = track.points.filter { !it.isLost }
        val source = if (valid.size >= 2) valid else track.points
        return source.map { pt ->
            LayerKeyframe(
                id = UUID.randomUUID().toString(),
                timeMs = pt.timeMs,
                posX = pt.x.coerceIn(-0.5f, 1.5f),
                posY = pt.y.coerceIn(-0.5f, 1.5f),
                scale = baseScale,
                rotationDegrees = baseRotation,
                opacity = baseOpacity
            )
        }
    }
}
