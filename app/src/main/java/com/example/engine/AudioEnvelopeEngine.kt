package com.example.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Lightweight audio volume, fade-in, and fade-out envelope engine shared between
 * real-time ExoPlayer preview playback and Media3 Transformer MP4 export.
 */
object AudioEnvelopeEngine {

    /**
     * Computes the linear gain factor `[0f..1f]` at [localTimeMs] inside a trimmed audio clip.
     * Gracefully clamps fade windows when `fadeInMs + fadeOutMs > totalDurationMs`.
     */
    fun computeGain(
        localTimeMs: Long,
        totalDurationMs: Long,
        volume: Float,
        fadeInMs: Long,
        fadeOutMs: Long
    ): Float {
        val baseVol = volume.coerceIn(0f, 1f)
        if (baseVol <= 0f || totalDurationMs <= 0L) return 0f
        if (localTimeMs < 0L || localTimeMs > totalDurationMs) return 0f

        var safeFadeIn = fadeInMs.coerceIn(0L, totalDurationMs)
        var safeFadeOut = fadeOutMs.coerceIn(0L, totalDurationMs)
        if (safeFadeIn + safeFadeOut > totalDurationMs) {
            val scale = totalDurationMs.toFloat() / (safeFadeIn + safeFadeOut).toFloat()
            safeFadeIn = (safeFadeIn * scale).toLong()
            safeFadeOut = (safeFadeOut * scale).toLong()
        }

        val inGain = if (safeFadeIn > 0L && localTimeMs < safeFadeIn) {
            (localTimeMs.toFloat() / safeFadeIn.toFloat()).coerceIn(0f, 1f)
        } else 1f

        val remaining = (totalDurationMs - localTimeMs).coerceAtLeast(0L)
        val outGain = if (safeFadeOut > 0L && remaining < safeFadeOut) {
            (remaining.toFloat() / safeFadeOut.toFloat()).coerceIn(0f, 1f)
        } else 1f

        return (baseVol * minOf(inGain, outGain)).coerceIn(0f, 1f)
    }
}

/**
 * Real Media3 PCM-16 [AudioProcessor] that applies track volume, fade-in, and fade-out
 * sample-by-sample during MP4 export with zero extra heap allocations per frame.
 */
@OptIn(UnstableApi::class)
class AudioFadeProcessor(
    private val totalDurationMs: Long,
    private val volume: Float,
    private val fadeInMs: Long,
    private val fadeOutMs: Long
) : BaseAudioProcessor() {

    private var framesProcessed: Long = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
            inputAudioFormat.sampleRate > 0 &&
            inputAudioFormat.channelCount > 0
        ) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRate = inputAudioFormat.sampleRate
        val channels = inputAudioFormat.channelCount
        val bytesPerFrame = channels * 2
        if (bytesPerFrame <= 0 || sampleRate <= 0) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val frames = remaining / bytesPerFrame
        for (f in 0 until frames) {
            val localMs = (framesProcessed * 1000L) / sampleRate
            val gain = AudioEnvelopeEngine.computeGain(
                localTimeMs = localMs,
                totalDurationMs = totalDurationMs,
                volume = volume,
                fadeInMs = fadeInMs,
                fadeOutMs = fadeOutMs
            )
            for (c in 0 until channels) {
                val sample = inputBuffer.short
                val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out.putShort(scaled.toShort())
            }
            framesProcessed++
        }
        // Pass through any trailing odd bytes unchanged
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        super.onFlush(streamMetadata)
        framesProcessed = 0L
    }

    override fun onReset() {
        super.onReset()
        framesProcessed = 0L
    }
}
