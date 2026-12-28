package com.example.engine

import android.content.Context
import android.graphics.Color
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

/**
 * Real OpenGL ES 2.0 chroma key (green/blue/custom color screen) Media3 GlEffect.
 * Runs directly on the GPU inside Media3 Transformer / preview effect graphs:
 * - Converts RGB to perceptual chroma distance against [keyColorHex].
 * - Applies smoothstep edge feathering using [similarity] and [smoothness].
 * - Performs green/key color spill suppression along semi-transparent edges.
 */
@OptIn(UnstableApi::class)
class ChromaKeyGlEffect(
    val keyColorHex: Long = 0xFF00D146,
    val similarity: Float = 0.28f,
    val smoothness: Float = 0.12f,
    val backgroundHex: Long = 0xFF07080D
) : GlEffect {

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = similarity <= 0.001f

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(
            keyColorHex = keyColorHex,
            similarity = similarity.coerceIn(0.01f, 0.85f),
            smoothness = smoothness.coerceIn(0.01f, 0.45f),
            backgroundHex = backgroundHex,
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
            uniform vec3 uKeyColor;
            uniform vec3 uBgColor;
            uniform float uSimilarity;
            uniform float uSmoothness;
            varying vec2 vTexSamplingCoord;

            vec2 rgbToChroma(vec3 rgb) {
                float cb = 0.5 + -0.168736 * rgb.r - 0.331264 * rgb.g + 0.5 * rgb.b;
                float cr = 0.5 + 0.5 * rgb.r - 0.418688 * rgb.g - 0.081312 * rgb.b;
                return vec2(cb, cr);
            }

            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                vec2 srcChroma = rgbToChroma(src.rgb);
                vec2 keyChroma = rgbToChroma(uKeyColor);
                float dist = distance(srcChroma, keyChroma);

                float mask = smoothstep(uSimilarity, uSimilarity + uSmoothness, dist);

                // Despill along transition edge to suppress green/blue fringe
                float spill = (1.0 - mask) * 0.65;
                vec3 despilled = src.rgb;
                if (uKeyColor.g >= uKeyColor.r && uKeyColor.g >= uKeyColor.b) {
                    float maxRb = max(despilled.r, despilled.b);
                    despilled.g = mix(despilled.g, min(despilled.g, maxRb), spill);
                } else if (uKeyColor.b >= uKeyColor.r && uKeyColor.b >= uKeyColor.g) {
                    float maxRg = max(despilled.r, despilled.g);
                    despilled.b = mix(despilled.b, min(despilled.b, maxRg), spill);
                }

                vec3 outRgb = mix(uBgColor, despilled, mask);
                gl_FragColor = vec4(outRgb, src.a);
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
private class ChromaKeyShaderProgram(
    keyColorHex: Long,
    private val similarity: Float,
    private val smoothness: Float,
    backgroundHex: Long,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram = try {
        GlProgram(ChromaKeyGlEffect.VERTEX_SHADER, ChromaKeyGlEffect.FRAGMENT_SHADER).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            setFloatsUniform("uKeyColor", ChromaKeyGlEffect.hexToNormalizedRgb(keyColorHex))
            setFloatsUniform("uBgColor", ChromaKeyGlEffect.hexToNormalizedRgb(backgroundHex))
            setFloatUniform("uSimilarity", similarity)
            setFloatUniform("uSmoothness", smoothness)
        }
    } catch (e: Exception) {
        throw VideoFrameProcessingException("Failed to initialize ChromaKey GPU shader", e)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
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
