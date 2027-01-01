package com.example.engine

import com.example.model.EasingType
import com.example.model.LayerKeyframe
import com.example.model.StudioLayer
import com.example.model.TextAnimationStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class EvaluatedLayerTransform(
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotationDegrees: Float,
    val opacity: Float,
    val extraTranslateXFraction: Float = 0f,
    val extraTranslateYFraction: Float = 0f,
    val glowPulseFactor: Float = 1f,
    val typewriterVisibleChars: Int? = null
)

data class SnapGuideResult(
    val posX: Float,
    val posY: Float,
    val snapVerticalCenter: Boolean = false,
    val snapHorizontalCenter: Boolean = false,
    val snapThirdX: Float? = null,
    val snapThirdY: Float? = null
)

object KeyframeEngine {

    /**
     * Solves a CSS-style cubic-bezier(x1, y1, x2, y2) curve for parameter t in [0, 1]
     * using Newton-Raphson refinement with binary-search fallback.
     */
    fun evaluateCubicBezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val clampedT = t.coerceIn(0f, 1f)
        if (clampedT <= 0f) return 0f
        if (clampedT >= 1f) return 1f
        val cx1 = x1.coerceIn(0f, 1f)
        val cx2 = x2.coerceIn(0f, 1f)

        var u = clampedT
        for (i in 0 until 6) {
            val err = sampleBezier(u, cx1, cx2) - clampedT
            if (abs(err) < 0.0005f) break
            val slope = sampleBezierSlope(u, cx1, cx2)
            if (abs(slope) < 0.0001f) break
            u = (u - err / slope).coerceIn(0f, 1f)
        }
        return sampleBezier(u, y1, y2)
    }

    private fun sampleBezier(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }

    private fun sampleBezierSlope(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * p1 + 6f * inv * u * (p2 - p1) + 3f * u * u * (1f - p2)
    }

    fun evaluateEasing(
        t: Float,
        easing: EasingType,
        bx1: Float = 0.42f,
        by1: Float = 0f,
        bx2: Float = 0.58f,
        by2: Float = 1f
    ): Float {
        val x = t.coerceIn(0f, 1f)
        return when (easing) {
            EasingType.LINEAR -> x
            EasingType.EASE_IN -> x * x * x
            EasingType.EASE_OUT -> 1f - (1f - x) * (1f - x) * (1f - x)
            EasingType.EASE_IN_OUT -> if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
            EasingType.CUBIC_BEZIER -> evaluateCubicBezier(x, bx1, by1, bx2, by2)
        }
    }

    /**
     * Evaluates the interpolated transform state of a StudioLayer at timeline timestamp [timeMs],
     * combining layer keyframes with independent IN, OUT, and LOOP animations (or legacy single preset).
     */
    fun evaluateLayerAt(layer: StudioLayer, timeMs: Long): EvaluatedLayerTransform {
        var posX = layer.posX
        var posY = layer.posY
        var scale = layer.scale
        var rot = layer.rotationDegrees
        var opacity = layer.opacity

        val sorted = layer.keyframes.sortedBy { it.timeMs }
        if (sorted.isNotEmpty()) {
            when {
                timeMs <= sorted.first().timeMs -> {
                    val k = sorted.first()
                    posX = k.posX; posY = k.posY; scale = k.scale; rot = k.rotationDegrees; opacity = k.opacity
                }
                timeMs >= sorted.last().timeMs -> {
                    val k = sorted.last()
                    posX = k.posX; posY = k.posY; scale = k.scale; rot = k.rotationDegrees; opacity = k.opacity
                }
                else -> {
                    var start = sorted.first()
                    var end = sorted.last()
                    for (i in 0 until sorted.lastIndex) {
                        if (timeMs >= sorted[i].timeMs && timeMs <= sorted[i + 1].timeMs) {
                            start = sorted[i]
                            end = sorted[i + 1]
                            break
                        }
                    }
                    val span = (end.timeMs - start.timeMs).coerceAtLeast(1L).toFloat()
                    val rawT = ((timeMs - start.timeMs).toFloat() / span).coerceIn(0f, 1f)
                    val eased = evaluateEasing(
                        t = rawT,
                        easing = start.easing,
                        bx1 = start.bezierX1,
                        by1 = start.bezierY1,
                        bx2 = start.bezierX2,
                        by2 = start.bezierY2
                    )
                    posX = lerp(start.posX, end.posX, eased)
                    posY = lerp(start.posY, end.posY, eased)
                    scale = lerp(start.scale, end.scale, eased)
                    rot = lerp(start.rotationDegrees, end.rotationDegrees, eased)
                    opacity = lerp(start.opacity, end.opacity, eased)
                }
            }
        }

        val duration = (layer.endMs - layer.startMs).coerceAtLeast(400L)
        val rawElapsed = (timeMs - layer.startMs).coerceAtLeast(0L)
        val delay = layer.animationDelayMs.coerceIn(0L, (duration - 200L).coerceAtLeast(0L))
        val localElapsed = (rawElapsed - delay).coerceAtLeast(0L)
        val remaining = (layer.endMs - timeMs).coerceAtLeast(0L)

        var extraX = 0f
        var extraY = 0f
        var glowPulse = 1f
        var visibleChars: Int? = null

        val hasModernAnim = layer.inAnimation != com.example.model.TextInAnimation.NONE ||
            layer.outAnimation != com.example.model.TextOutAnimation.NONE ||
            layer.loopAnimation != com.example.model.TextLoopAnimation.NONE

        val canAnimate = layer.text.isNotEmpty() || layer.stickerText.isNotEmpty() ||
            layer.type == com.example.model.LayerType.STICKER ||
            layer.type == com.example.model.LayerType.SHAPE ||
            layer.type == com.example.model.LayerType.TEXT

        if (canAnimate && hasModernAnim) {
            if (rawElapsed < delay && layer.inAnimation != com.example.model.TextInAnimation.NONE) {
                opacity = 0f
            } else {
                // 1. IN animation
                val inDur = layer.inDurationMs.coerceIn(100L, duration).toFloat()
                if (localElapsed.toFloat() < inDur && layer.inAnimation != com.example.model.TextInAnimation.NONE) {
                    val p = (localElapsed / inDur).coerceIn(0f, 1f)
                    val eased = evaluateEasing(p, EasingType.EASE_OUT)
                    when (layer.inAnimation) {
                        com.example.model.TextInAnimation.NONE -> Unit
                        com.example.model.TextInAnimation.FADE_IN -> opacity *= eased
                        com.example.model.TextInAnimation.SLIDE_UP -> {
                            extraY += (1f - eased) * 0.12f
                            opacity *= eased
                        }
                        com.example.model.TextInAnimation.SLIDE_DOWN -> {
                            extraY -= (1f - eased) * 0.12f
                            opacity *= eased
                        }
                        com.example.model.TextInAnimation.SLIDE_LEFT -> {
                            extraX += (1f - eased) * 0.18f
                            opacity *= eased
                        }
                        com.example.model.TextInAnimation.SLIDE_RIGHT -> {
                            extraX -= (1f - eased) * 0.18f
                            opacity *= eased
                        }
                        com.example.model.TextInAnimation.ZOOM_IN -> {
                            scale *= (0.45f + 0.55f * eased)
                            opacity *= eased
                        }
                        com.example.model.TextInAnimation.POP -> {
                            val overshoot = evaluateCubicBezier(p, 0.22f, 1.35f, 0.36f, 1f)
                            scale *= (0.25f + 0.75f * overshoot).coerceAtLeast(0.1f)
                            opacity *= (p * 1.4f).coerceIn(0f, 1f)
                        }
                        com.example.model.TextInAnimation.TYPEWRITER -> {
                            val displayLen = layer.text.ifBlank { layer.name }.length
                            if (displayLen > 0) {
                                visibleChars = (displayLen * p).toInt().coerceIn(0, displayLen)
                            }
                        }
                        com.example.model.TextInAnimation.BLUR_REVEAL -> {
                            opacity *= eased
                            scale *= (1.14f - 0.14f * eased)
                        }
                    }
                }
            }

            // 2. LOOP animation (runs smoothly throughout visible clip duration)
            if (layer.loopAnimation != com.example.model.TextLoopAnimation.NONE) {
                val spd = layer.loopSpeed.coerceIn(0.25f, 3f)
                val phase = (localElapsed / 1000.0) * spd * 2.0 * PI
                when (layer.loopAnimation) {
                    com.example.model.TextLoopAnimation.NONE -> Unit
                    com.example.model.TextLoopAnimation.PULSE -> {
                        scale *= (0.94f + 0.08f * sin(phase).toFloat())
                    }
                    com.example.model.TextLoopAnimation.FLOAT -> {
                        extraY += (sin(phase * 0.65) * 0.024f).toFloat()
                    }
                    com.example.model.TextLoopAnimation.WIGGLE -> {
                        rot += (sin(phase * 1.8) * 5.0f).toFloat()
                    }
                    com.example.model.TextLoopAnimation.GLOW_PULSE -> {
                        glowPulse = 0.65f + 0.75f * ((sin(phase) + 1.0) * 0.5).toFloat()
                    }
                    com.example.model.TextLoopAnimation.BOUNCE -> {
                        extraY -= abs(sin(phase * 0.9)).toFloat() * 0.045f
                    }
                    com.example.model.TextLoopAnimation.WAVE -> {
                        extraX += (sin(phase * 0.55) * 0.025f).toFloat()
                        extraY += (kotlin.math.cos(phase * 0.55) * 0.012f).toFloat()
                    }
                }
            }

            // 3. OUT animation (near end of layer duration)
            val outDur = layer.outDurationMs.coerceIn(100L, duration).toFloat()
            if (remaining.toFloat() < outDur && layer.outAnimation != com.example.model.TextOutAnimation.NONE) {
                val p = (1f - (remaining / outDur)).coerceIn(0f, 1f)
                val eased = evaluateEasing(p, EasingType.EASE_IN)
                when (layer.outAnimation) {
                    com.example.model.TextOutAnimation.NONE -> Unit
                    com.example.model.TextOutAnimation.FADE_OUT -> opacity *= (1f - eased)
                    com.example.model.TextOutAnimation.SLIDE_DOWN -> {
                        extraY += eased * 0.12f
                        opacity *= (1f - eased)
                    }
                    com.example.model.TextOutAnimation.SLIDE_UP -> {
                        extraY -= eased * 0.12f
                        opacity *= (1f - eased)
                    }
                    com.example.model.TextOutAnimation.SLIDE_LEFT -> {
                        extraX -= eased * 0.18f
                        opacity *= (1f - eased)
                    }
                    com.example.model.TextOutAnimation.SLIDE_RIGHT -> {
                        extraX += eased * 0.18f
                        opacity *= (1f - eased)
                    }
                    com.example.model.TextOutAnimation.ZOOM_OUT -> {
                        scale *= (1f + 0.35f * eased)
                        opacity *= (1f - eased)
                    }
                    com.example.model.TextOutAnimation.SHRINK -> {
                        scale *= (1f - 0.72f * eased).coerceAtLeast(0.1f)
                        opacity *= (1f - eased)
                    }
                }
            }
        } else if (canAnimate) {
            // Legacy single-preset compatibility
            when (layer.animation) {
                TextAnimationStyle.NONE -> Unit
                TextAnimationStyle.FADE -> {
                    val f = (localElapsed / 550f).coerceIn(0f, 1f)
                    opacity *= f
                }
                TextAnimationStyle.SLIDE_UP -> {
                    val f = evaluateEasing((localElapsed / 600f).coerceIn(0f, 1f), EasingType.EASE_OUT)
                    extraY = (1f - f) * 0.08f
                    opacity *= f
                }
                TextAnimationStyle.PULSE -> {
                    val wave = 0.94f + 0.08f * sin(localElapsed / 240.0 * PI).toFloat()
                    scale *= wave
                }
                TextAnimationStyle.TYPEWRITER -> {
                    val revealWindow = (duration * 0.6f).coerceIn(500f, 3500f)
                    val progress = (localElapsed / revealWindow).coerceIn(0f, 1f)
                    val textLen = layer.text.length
                    if (textLen > 0) {
                        visibleChars = (textLen * progress).toInt().coerceIn(0, textLen)
                    }
                }
                TextAnimationStyle.ZOOM_POP -> {
                    val f = evaluateEasing((localElapsed / 420f).coerceIn(0f, 1f), EasingType.EASE_OUT)
                    scale *= (0.4f + 0.6f * f)
                    opacity *= f
                }
            }
        }

        return EvaluatedLayerTransform(
            posX = posX,
            posY = posY,
            scale = scale.coerceIn(0.1f, 6f),
            rotationDegrees = rot,
            opacity = opacity.coerceIn(0f, 1f),
            extraTranslateXFraction = extraX,
            extraTranslateYFraction = extraY,
            glowPulseFactor = glowPulse,
            typewriterVisibleChars = visibleChars
        )
    }

    /**
     * Computes magnetic alignment guides and snapped coordinates for smooth layer placement.
     * Supports free off-center placement while gently snapping near center (0.5) & thirds (0.333, 0.667).
     */
    fun applySnapGuides(rawX: Float, rawY: Float, enabled: Boolean, threshold: Float = 0.025f): SnapGuideResult {
        if (!enabled) return SnapGuideResult(rawX, rawY)
        var x = rawX
        var y = rawY
        var vCenter = false
        var hCenter = false
        var thirdX: Float? = null
        var thirdY: Float? = null

        when {
            abs(rawX - 0.5f) <= threshold -> { x = 0.5f; vCenter = true }
            abs(rawX - 1f / 3f) <= threshold -> { x = 1f / 3f; thirdX = 1f / 3f }
            abs(rawX - 2f / 3f) <= threshold -> { x = 2f / 3f; thirdX = 2f / 3f }
        }
        when {
            abs(rawY - 0.5f) <= threshold -> { y = 0.5f; hCenter = true }
            abs(rawY - 1f / 3f) <= threshold -> { y = 1f / 3f; thirdY = 1f / 3f }
            abs(rawY - 2f / 3f) <= threshold -> { y = 2f / 3f; thirdY = 2f / 3f }
        }
        return SnapGuideResult(x, y, vCenter, hCenter, thirdX, thirdY)
    }

    fun copyKeyframeToTime(source: LayerKeyframe, targetTimeMs: Long, newId: String): LayerKeyframe {
        return source.copy(id = newId, timeMs = targetTimeMs.coerceAtLeast(0L))
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
