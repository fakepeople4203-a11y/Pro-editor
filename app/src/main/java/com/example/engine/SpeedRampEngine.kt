package com.example.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import com.example.model.SpeedRampPoint
import kotlin.math.roundToLong

/**
 * Real piecewise smoothstep speed ramping & duration integration engine.
 * Shared across timeline duration recalculation, live ExoPlayer preview playback,
 * and Media3 Transformer MP4 export so preview and export stay in sync.
 */
object SpeedRampEngine {

    private const val MIN_SPEED = 0.25f
    private const val MAX_SPEED = 4f
    private const val INTEGRATION_STEPS = 64

    fun normalizePoints(points: List<SpeedRampPoint>): List<SpeedRampPoint> {
        if (points.isEmpty()) return emptyList()
        return points
            .map { SpeedRampPoint(it.progress.coerceIn(0f, 1f), it.speed.coerceIn(MIN_SPEED, MAX_SPEED)) }
            .sortedBy { it.progress }
    }

    /**
     * Smoothly interpolates speed at normalized raw-clip progress `[0f..1f]`.
     */
    fun sampleSpeedAtProgress(
        progress: Float,
        fallbackSpeed: Float,
        rampPoints: List<SpeedRampPoint>
    ): Float {
        val safeFallback = fallbackSpeed.coerceIn(MIN_SPEED, MAX_SPEED)
        val sorted = normalizePoints(rampPoints)
        if (sorted.isEmpty()) return safeFallback
        val p = progress.coerceIn(0f, 1f)
        if (p <= sorted.first().progress) return sorted.first().speed
        if (p >= sorted.last().progress) return sorted.last().speed

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (p in a.progress..b.progress) {
                val span = (b.progress - a.progress).coerceAtLeast(0.0001f)
                val t = ((p - a.progress) / span).coerceIn(0f, 1f)
                // Smoothstep easing for natural acceleration/deceleration
                val eased = t * t * (3f - 2f * t)
                return (a.speed + (b.speed - a.speed) * eased).coerceIn(MIN_SPEED, MAX_SPEED)
            }
        }
        return safeFallback
    }

    /**
     * Integrates `dt_out = dt_raw / speed(p)` across the clip to compute exact output duration.
     */
    fun computeOutputDurationMs(
        rawDurationMs: Long,
        fallbackSpeed: Float,
        rampPoints: List<SpeedRampPoint>
    ): Long {
        val safeRaw = rawDurationMs.coerceAtLeast(300L)
        if (rampPoints.isEmpty()) {
            return (safeRaw / fallbackSpeed.coerceIn(MIN_SPEED, MAX_SPEED)).toLong().coerceAtLeast(250L)
        }
        val stepRaw = safeRaw.toDouble() / INTEGRATION_STEPS.toDouble()
        var outMs = 0.0
        for (i in 0 until INTEGRATION_STEPS) {
            val pMid = (i + 0.5f) / INTEGRATION_STEPS.toFloat()
            val spd = sampleSpeedAtProgress(pMid, fallbackSpeed, rampPoints).toDouble()
            outMs += stepRaw / spd
        }
        return outMs.roundToLong().coerceAtLeast(250L)
    }

    /**
     * Builds a Media3 [SpeedProvider] stepping across smooth ramp segments for synchronized A/V export.
     */
    @OptIn(UnstableApi::class)
    fun createMedia3SpeedProvider(
        rawDurationMs: Long,
        fallbackSpeed: Float,
        rampPoints: List<SpeedRampPoint>
    ): SpeedProvider {
        val sorted = normalizePoints(rampPoints)
        if (sorted.isEmpty()) {
            return VideoExportEngine.createConstantSpeedProvider(fallbackSpeed)
        }
        val safeRawUs = rawDurationMs.coerceAtLeast(300L) * 1000L
        val segments = 16
        val segDurationUs = (safeRawUs / segments).coerceAtLeast(50_000L)
        return object : SpeedProvider {
            override fun getSpeed(timeUs: Long): Float {
                val p = (timeUs.toFloat() / safeRawUs.toFloat()).coerceIn(0f, 1f)
                return sampleSpeedAtProgress(p, fallbackSpeed, sorted)
            }

            override fun getNextSpeedChangeTimeUs(timeUs: Long): Long {
                val currentSeg = (timeUs.coerceAtLeast(0L) / segDurationUs).toInt()
                val nextStart = (currentSeg + 1) * segDurationUs
                return if (nextStart < safeRawUs) nextStart else C.TIME_UNSET
            }
        }
    }

    /**
     * Built-in ramp presets producing real editable control points.
     */
    fun presetPoints(presetName: String): List<SpeedRampPoint> = when (presetName) {
        "Hero Slow-Mo" -> listOf(
            SpeedRampPoint(0f, 1.5f),
            SpeedRampPoint(0.3f, 0.4f),
            SpeedRampPoint(0.7f, 0.4f),
            SpeedRampPoint(1f, 1.5f)
        )
        "Bullet Time" -> listOf(
            SpeedRampPoint(0f, 2f),
            SpeedRampPoint(0.42f, 0.25f),
            SpeedRampPoint(0.58f, 0.25f),
            SpeedRampPoint(1f, 2f)
        )
        "Fast In" -> listOf(
            SpeedRampPoint(0f, 3f),
            SpeedRampPoint(0.45f, 1f),
            SpeedRampPoint(1f, 1f)
        )
        "Fast Out" -> listOf(
            SpeedRampPoint(0f, 1f),
            SpeedRampPoint(0.55f, 1f),
            SpeedRampPoint(1f, 3f)
        )
        else -> emptyList()
    }
}
