package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class ReverseVideoResult(
    val outputFile: File,
    val outputUri: Uri,
    val durationMs: Long,
    val framesEncoded: Int,
    val width: Int,
    val height: Int
)

/**
 * Low-RAM reverse video processor designed for 4GB RAM Android devices.
 *
 * Strategy:
 * - Uses [MediaMetadataRetriever] to fetch one frame at a time moving backwards from [trimEndMs]
 *   to [trimStartMs], scaling immediately down to a safe even dimension (max 720px on the long edge).
 * - Encodes each frame sequentially via hardware/software [MediaCodec] H.264 encoder into [MediaMuxer].
 * - Keeps at most a single working frame buffer in heap and recycles every bitmap immediately.
 * - Cleans up partial temp files and releases native codecs/retrievers in `finally`.
 */
object VideoReverseEngine {

    private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val MAX_LONG_EDGE_PX = 720
    private const val TARGET_FPS = 15 // Balanced smoothness vs RAM/speed on 4GB devices
    private const val MAX_REVERSE_DURATION_MS = 20_000L

    fun evenSize(value: Int): Int {
        val clamped = value.coerceIn(128, MAX_LONG_EDGE_PX)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }

    fun computeTargetDimensions(srcWidth: Int, srcHeight: Int): Pair<Int, Int> {
        val w = srcWidth.coerceAtLeast(16)
        val h = srcHeight.coerceAtLeast(16)
        val scale = if (maxOf(w, h) > MAX_LONG_EDGE_PX) {
            MAX_LONG_EDGE_PX.toFloat() / maxOf(w, h).toFloat()
        } else {
            1f
        }
        return evenSize((w * scale).toInt()) to evenSize((h * scale).toInt())
    }

    suspend fun reverseClipToMp4(
        context: Context,
        sourceUri: Uri,
        trimStartMs: Long,
        trimEndMs: Long,
        onProgress: (Int, String) -> Unit
    ): Result<ReverseVideoResult> = withContext(Dispatchers.IO) {
        val spanMs = (trimEndMs - trimStartMs).coerceAtLeast(400L)
        if (spanMs > MAX_REVERSE_DURATION_MS) {
            return@withContext Result.failure(
                IllegalArgumentException("Trim clip to 20s or less before reversing (4GB RAM protection).")
            )
        }

        val outDir = File(context.cacheDir, "reversed").apply { mkdirs() }
        // Reclaim stale reversed files if cache grows large
        cleanupOldReversedFiles(outDir, maxFiles = 6)

        val outFile = File(outDir, "rev_${System.currentTimeMillis()}.mp4")
        val retriever = MediaMetadataRetriever()
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress(2, "Inspecting clip for reverse pass...")
            retriever.setDataSource(context, sourceUri)

            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1280
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val displayW = if (rot == 90 || rot == 270) rawH else rawW
            val displayH = if (rot == 90 || rot == 270) rawW else rawH
            val (encW, encH) = computeTargetDimensions(displayW, displayH)

            val frameStepMs = (1000f / TARGET_FPS).toLong().coerceAtLeast(40L)
            val totalFrames = (spanMs / frameStepMs).toInt().coerceIn(2, 600)

            val format = MediaFormat.createVideoFormat(MIME_AVC, encW, encH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, (encW * encH * 3).coerceIn(800_000, 4_500_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MIME_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            var encodedFrames = 0

            val drawPaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

            for (idx in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val sourceTimeMs = (trimEndMs - idx * frameStepMs).coerceIn(trimStartMs, trimEndMs)
                val frameBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        sourceTimeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        encW,
                        encH
                    )
                } else {
                    retriever.getFrameAtTime(
                        sourceTimeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST
                    )?.let { raw ->
                        val scaled = Bitmap.createScaledBitmap(raw, encW, encH, true)
                        if (scaled !== raw) raw.recycle()
                        scaled
                    }
                } ?: continue

                val canvas: Canvas = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        inputSurface.lockHardwareCanvas()
                    } else {
                        inputSurface.lockCanvas(null)
                    }
                } catch (_: Exception) {
                    inputSurface.lockCanvas(null)
                }

                try {
                    val m = Matrix().apply {
                        setRectToRect(
                            android.graphics.RectF(0f, 0f, frameBmp.width.toFloat(), frameBmp.height.toFloat()),
                            android.graphics.RectF(0f, 0f, encW.toFloat(), encH.toFloat()),
                            Matrix.ScaleToFit.CENTER
                        )
                    }
                    canvas.drawColor(android.graphics.Color.BLACK)
                    canvas.drawBitmap(frameBmp, m, drawPaint)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                    if (!frameBmp.isRecycled) frameBmp.recycle()
                }

                drainEncoder(
                    encoder = encoder,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    trackIndexRef = trackIndex
                ) { started, newIdx ->
                    muxerStarted = started
                    trackIndex = newIdx
                }
                encodedFrames++

                val pct = (5 + (idx + 1) * 90 / totalFrames).coerceIn(5, 95)
                if (idx % 3 == 0 || idx == totalFrames - 1) {
                    onProgress(pct, "Reversing frame ${idx + 1}/$totalFrames (${encW}×${encH})...")
                }
            }

            encoder.signalEndOfInputStream()
            drainEncoder(
                encoder = encoder,
                muxer = muxer,
                bufferInfo = bufferInfo,
                endOfStream = true,
                trackIndexRef = trackIndex
            ) { started, newIdx ->
                muxerStarted = started
                trackIndex = newIdx
            }

            if (encodedFrames < 2 || !muxerStarted || !outFile.exists() || outFile.length() == 0L) {
                outFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Device codec could not produce a valid reversed MP4 for this clip.")
                )
            }

            onProgress(100, "Reversed clip ready ($encodedFrames frames)")
            Result.success(
                ReverseVideoResult(
                    outputFile = outFile,
                    outputUri = Uri.fromFile(outFile),
                    durationMs = encodedFrames * frameStepMs,
                    framesEncoded = encodedFrames,
                    width = encW,
                    height = encH
                )
            )
        } catch (ce: CancellationException) {
            outFile.delete()
            throw ce
        } catch (e: Exception) {
            outFile.delete()
            Result.failure(
                IllegalStateException(
                    "Reverse processing failed: ${e.localizedMessage ?: e.javaClass.simpleName}. Try a shorter H.264 clip.",
                    e
                )
            )
        } finally {
            runCatching { retriever.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        trackIndexRef: Int,
        onMuxerState: (Boolean, Int) -> Unit
    ) {
        var trackIndex = trackIndexRef
        var started = trackIndex >= 0
        var emptyLoops = 0
        while (true) {
            val idx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                idx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || ++emptyLoops > 25) break
                }
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!started) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        started = true
                        onMuxerState(true, trackIndex)
                    }
                }
                idx >= 0 -> {
                    emptyLoops = 0
                    val encodedData = encoder.getOutputBuffer(idx)
                    if (encodedData != null && bufferInfo.size > 0 && started &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(idx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun cleanupOldReversedFiles(dir: File, maxFiles: Int) {
        runCatching {
            val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
            if (files.size > maxFiles) {
                files.drop(maxFiles).forEach { it.delete() }
            }
        }
    }
}
