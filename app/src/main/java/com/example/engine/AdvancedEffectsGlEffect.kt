package com.example.engine

import android.content.Context
import android.graphics.Color
import android.media.MediaCodecList
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType

/**
 * Hardware codec capability checker used by the Export screen and VideoExportEngine.
 */
object ExportCodecSupport {
    fun isHevcEncodingSupported(): Boolean {
        return try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            codecList.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) }
            }
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Compact, single-pass OpenGL ES 2.0 Media3 [GlEffect] combining Phase 6 advanced color grading
 * (vibrance, gamma, global blur) and an ordered stack of per-clip [VideoEffectItem] effects
 * (Gaussian blur, motion blur, sharpen, vignette, glow, color wash, vibrance, gamma).
 *
 * Uses a single shader pass per frame to keep GPU fill-rate and memory overhead suitable for
 * 4GB RAM Android devices.
 */
@OptIn(UnstableApi::class)
class AdvancedEffectsGlEffect(
    val effects: List<VideoEffectItem> = emptyList(),
    val vibrance: Float = 0f,
    val gamma: Float = 1f,
    val globalBlurRadius: Float = 0f
) : GlEffect {

    private val enabledSorted = effects.filter { it.enabled && it.intensity > 0.005f }.sortedBy { it.order }

    private fun sumIntensity(type: VideoEffectType): Float =
        enabledSorted.filter { it.type == type }.sumOf { it.intensity.toDouble() }.toFloat()

    val gaussianBlurStrength: Float = (
        sumIntensity(VideoEffectType.GAUSSIAN_BLUR) +
            (globalBlurRadius / 25f).coerceIn(0f, 1f)
        ).coerceIn(0f, 1f)

    val motionBlurStrength: Float = sumIntensity(VideoEffectType.MOTION_BLUR).coerceIn(0f, 1f)
    val sharpenStrength: Float = sumIntensity(VideoEffectType.SHARPEN).coerceIn(0f, 1f)
    val vignetteStrength: Float = sumIntensity(VideoEffectType.VIGNETTE).coerceIn(0f, 1f)
    val glowStrength: Float = sumIntensity(VideoEffectType.GLOW).coerceIn(0f, 1f)
    val colorWashStrength: Float = sumIntensity(VideoEffectType.COLOR_WASH).coerceIn(0f, 1f)
    val colorWashHex: Long = enabledSorted.lastOrNull { it.type == VideoEffectType.COLOR_WASH }?.paramHex ?: 0xFF8B6BFF

    val effectiveVibrance: Float = (vibrance + sumIntensity(VideoEffectType.VIBRANCE) * 0.8f).coerceIn(-1f, 1f)
    val effectiveGamma: Float = (gamma + sumIntensity(VideoEffectType.GAMMA) * 0.6f).coerceIn(0.4f, 2.2f)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return gaussianBlurStrength <= 0.005f &&
            motionBlurStrength <= 0.005f &&
            sharpenStrength <= 0.005f &&
            vignetteStrength <= 0.005f &&
            glowStrength <= 0.005f &&
            colorWashStrength <= 0.005f &&
            kotlin.math.abs(effectiveVibrance) <= 0.005f &&
            kotlin.math.abs(effectiveGamma - 1f) <= 0.005f
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return AdvancedEffectsShaderProgram(
            gaussianBlur = gaussianBlurStrength,
            motionBlur = motionBlurStrength,
            sharpen = sharpenStrength,
            vignette = vignetteStrength,
            glow = glowStrength,
            colorWash = colorWashStrength,
            colorWashHex = colorWashHex,
            vibrance = effectiveVibrance,
            gamma = effectiveGamma,
            useHdr = useHdr
        )
    }

    internal companion object {
        const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uGaussianBlur;
            uniform float uMotionBlur;
            uniform float uSharpen;
            uniform float uVignette;
            uniform float uGlow;
            uniform float uColorWash;
            uniform vec3 uWashColor;
            uniform float uVibrance;
            uniform float uGamma;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec4 baseSample = texture2D(uTexSampler, uv);
                vec3 col = baseSample.rgb;

                // 9-tap lightweight Gaussian approximation
                if (uGaussianBlur > 0.005) {
                    vec2 step = uTexelSize * (1.0 + uGaussianBlur * 5.0);
                    vec3 acc = col * 0.24;
                    acc += texture2D(uTexSampler, uv + vec2(step.x, 0.0)).rgb * 0.12;
                    acc += texture2D(uTexSampler, uv - vec2(step.x, 0.0)).rgb * 0.12;
                    acc += texture2D(uTexSampler, uv + vec2(0.0, step.y)).rgb * 0.12;
                    acc += texture2D(uTexSampler, uv - vec2(0.0, step.y)).rgb * 0.12;
                    acc += texture2D(uTexSampler, uv + vec2(step.x, step.y)).rgb * 0.07;
                    acc += texture2D(uTexSampler, uv + vec2(-step.x, step.y)).rgb * 0.07;
                    acc += texture2D(uTexSampler, uv + vec2(step.x, -step.y)).rgb * 0.07;
                    acc += texture2D(uTexSampler, uv + vec2(-step.x, -step.y)).rgb * 0.07;
                    col = mix(col, acc, clamp(uGaussianBlur, 0.0, 1.0));
                }

                // 5-tap horizontal motion blur
                if (uMotionBlur > 0.005) {
                    float dx = uTexelSize.x * (2.0 + uMotionBlur * 14.0);
                    vec3 m = col * 0.28;
                    m += texture2D(uTexSampler, uv + vec2(dx, 0.0)).rgb * 0.22;
                    m += texture2D(uTexSampler, uv - vec2(dx, 0.0)).rgb * 0.22;
                    m += texture2D(uTexSampler, uv + vec2(dx * 2.0, 0.0)).rgb * 0.14;
                    m += texture2D(uTexSampler, uv - vec2(dx * 2.0, 0.0)).rgb * 0.14;
                    col = mix(col, m, clamp(uMotionBlur, 0.0, 1.0));
                }

                // 3x3 cross sharpen kernel
                if (uSharpen > 0.005) {
                    vec3 north = texture2D(uTexSampler, uv + vec2(0.0, uTexelSize.y)).rgb;
                    vec3 south = texture2D(uTexSampler, uv - vec2(0.0, uTexelSize.y)).rgb;
                    vec3 east  = texture2D(uTexSampler, uv + vec2(uTexelSize.x, 0.0)).rgb;
                    vec3 west  = texture2D(uTexSampler, uv - vec2(uTexelSize.x, 0.0)).rgb;
                    vec3 edge = col * 5.0 - (north + south + east + west);
                    col = mix(col, clamp(edge, 0.0, 1.0), clamp(uSharpen * 0.75, 0.0, 0.85));
                }

                // Bright-pass glow bloom approximation
                if (uGlow > 0.005) {
                    vec2 g = uTexelSize * (2.0 + uGlow * 6.0);
                    vec3 b = (
                        texture2D(uTexSampler, uv + vec2(g.x, 0.0)).rgb +
                        texture2D(uTexSampler, uv - vec2(g.x, 0.0)).rgb +
                        texture2D(uTexSampler, uv + vec2(0.0, g.y)).rgb +
                        texture2D(uTexSampler, uv - vec2(0.0, g.y)).rgb
                    ) * 0.25;
                    float luma = dot(b, vec3(0.299, 0.587, 0.114));
                    float mask = smoothstep(0.45, 0.95, luma);
                    col = clamp(col + b * mask * (uGlow * 0.65), 0.0, 1.0);
                }

                // Color wash tint
                if (uColorWash > 0.005) {
                    col = mix(col, col * mix(vec3(1.0), uWashColor * 1.15, 0.65) + uWashColor * 0.08, clamp(uColorWash * 0.65, 0.0, 0.75));
                }

                // Vibrance boosts muted tones more strongly than already-saturated colors
                if (abs(uVibrance) > 0.005) {
                    float maxC = max(col.r, max(col.g, col.b));
                    float avgC = (col.r + col.g + col.b) / 3.0;
                    float amt = (maxC - avgC) * (-uVibrance * 2.2);
                    col = clamp(mix(col, vec3(maxC), amt), 0.0, 1.0);
                }

                // Gamma correction curve
                if (abs(uGamma - 1.0) > 0.005) {
                    float invGamma = 1.0 / clamp(uGamma, 0.4, 2.2);
                    col = pow(max(col, vec3(0.0)), vec3(invGamma));
                }

                // Radial vignette falloff
                if (uVignette > 0.005) {
                    float dist = distance(uv, vec2(0.5, 0.5));
                    float vig = smoothstep(0.35, 0.88, dist);
                    col *= (1.0 - vig * clamp(uVignette * 0.85, 0.0, 0.9));
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), baseSample.a);
            }
        """

        fun hexToNormalizedRgb(hex: Long): FloatArray {
            val c = hex.toInt()
            return floatArrayOf(
                Color.red(c) / 255f,
                Color.green(c) / 255f,
                Color.blue(c) / 255f
            )
        }
    }
}

@OptIn(UnstableApi::class)
private class AdvancedEffectsShaderProgram(
    private val gaussianBlur: Float,
    private val motionBlur: Float,
    private val sharpen: Float,
    private val vignette: Float,
    private val glow: Float,
    private val colorWash: Float,
    colorWashHex: Long,
    private val vibrance: Float,
    private val gamma: Float,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram = try {
        GlProgram(AdvancedEffectsGlEffect.VERTEX_SHADER, AdvancedEffectsGlEffect.FRAGMENT_SHADER).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            setFloatsUniform("uTexelSize", floatArrayOf(1f / 1080f, 1f / 1920f))
            setFloatUniform("uGaussianBlur", gaussianBlur)
            setFloatUniform("uMotionBlur", motionBlur)
            setFloatUniform("uSharpen", sharpen)
            setFloatUniform("uVignette", vignette)
            setFloatUniform("uGlow", glow)
            setFloatUniform("uColorWash", colorWash)
            setFloatsUniform("uWashColor", AdvancedEffectsGlEffect.hexToNormalizedRgb(colorWashHex))
            setFloatUniform("uVibrance", vibrance)
            setFloatUniform("uGamma", gamma)
        }
    } catch (e: Exception) {
        throw VideoFrameProcessingException("Failed to initialize AdvancedEffects GPU shader", e)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        val tw = 1f / inputWidth.coerceAtLeast(1).toFloat()
        val th = 1f / inputHeight.coerceAtLeast(1).toFloat()
        glProgram.setFloatsUniform("uTexelSize", floatArrayOf(tw, th))
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }
}
