package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.effect.BitmapOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.AspectRatioOption
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.VideoClipItem
import com.google.common.collect.ImmutableList
import java.io.File

data class VideoMetadataInfo(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int
)

object VideoExportEngine {

    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    fun extractVideoMetadata(context: Context, uri: Uri): VideoMetadataInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10_000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            VideoMetadataInfo(duration.coerceAtLeast(500L), width, height, rot)
        } catch (_: Exception) {
            VideoMetadataInfo(10_000L, 1080, 1920, 0)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun startRealExport(
        context: Context,
        clips: List<VideoClipItem>,
        grade: ColorGradeState,
        aspectRatio: AspectRatioOption,
        exportSettings: ExportSettings,
        removeAudio: Boolean,
        onProgress: (Int, String) -> Unit,
        onSuccess: (SavedMediaResult) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("Import at least one video clip before exporting.")
            return
        }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        if (!PhotoProcessingEngine.hasEnoughStorage(exportDir, minBytes = 15L * 1024L * 1024L)) {
            onError("Insufficient device storage. Free at least 15 MB and try again.")
            return
        }

        cancelActiveExport()

        val outputFile = File(exportDir, "ProEditor_${System.currentTimeMillis()}.mp4")
        val targetHeight = exportSettings.resolutionHeight.coerceIn(720, 2160)

        val videoEffects = mutableListOf<Effect>()
        videoEffects.add(Presentation.createForHeight(targetHeight))

        if (grade.brightness != 0f) {
            videoEffects.add(Brightness(grade.brightness.coerceIn(-1f, 1f)))
        }
        if (grade.contrast != 1f) {
            // Media3 Contrast takes -1..1 where 0 is unchanged
            val mappedContrast = (grade.contrast - 1f).coerceIn(-0.9f, 0.9f)
            videoEffects.add(Contrast(mappedContrast))
        }
        if (grade.saturation != 1f) {
            val mappedSat = ((grade.saturation - 1f) * 100f).coerceIn(-100f, 100f)
            videoEffects.add(HslAdjustment.Builder().adjustSaturation(mappedSat).build())
        }
        val rScale = (grade.redGain + grade.temperature * 0.2f).coerceIn(0.4f, 1.8f)
        val gScale = (grade.greenGain - grade.tint * 0.12f).coerceIn(0.4f, 1.8f)
        val bScale = (grade.blueGain - grade.temperature * 0.2f).coerceIn(0.4f, 1.8f)
        if (rScale != 1f || gScale != 1f || bScale != 1f) {
            videoEffects.add(
                RgbAdjustment.Builder()
                    .setRedScale(rScale)
                    .setGreenScale(gScale)
                    .setBlueScale(bScale)
                    .build()
            )
        }

        if (exportSettings.includeCreatorWatermark) {
            val wmWidth = (targetHeight * aspectRatio.toFloatRatio()).toInt().coerceIn(360, 2160)
            val watermarkBitmap = PhotoProcessingEngine.buildWatermarkOverlayBitmap(wmWidth, targetHeight)
            val overlays = ImmutableList.of<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(watermarkBitmap))
            videoEffects.add(OverlayEffect(overlays))
        }

        val editedItems = clips.map { clip ->
            val clipConfig = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(clip.uri)
                .setClippingConfiguration(clipConfig)
                .build()

            val itemEffects = videoEffects.toMutableList()
            if (clip.rotationDegrees % 360 != 0) {
                itemEffects.add(
                    ScaleAndRotateTransformation.Builder()
                        .setRotationDegrees((clip.rotationDegrees % 360).toFloat())
                        .build()
                )
            }

            EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(removeAudio || clip.muted)
                .setEffects(Effects(emptyList(), itemEffects))
                .build()
        }

        val sequence = EditedMediaItemSequence.Builder(editedItems).build()
        val composition = Composition.Builder(sequence).build()

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    stopProgressPolling()
                    activeTransformer = null
                    if (!outputFile.exists() || outputFile.length() == 0L) {
                        onError("Render finished but no valid MP4 file was written.")
                        return
                    }
                    val galleryUri = saveVideoToMediaStore(context, outputFile, outputFile.name)
                    onSuccess(
                        SavedMediaResult(
                            outputFile = outputFile,
                            fileSizeBytes = outputFile.length(),
                            galleryUri = galleryUri,
                            mimeType = "video/mp4"
                        )
                    )
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    stopProgressPolling()
                    activeTransformer = null
                    outputFile.delete()
                    onError(
                        exportException.localizedMessage
                            ?: "Video encoding failed (${exportException.errorCodeName}). Try 720p or another clip."
                    )
                }
            })
            .build()

        activeTransformer = transformer
        onProgress(2, "Preparing Media3 H.264 encoder...")

        try {
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer, onProgress)
        } catch (e: Exception) {
            stopProgressPolling()
            activeTransformer = null
            outputFile.delete()
            onError(e.localizedMessage ?: "Unable to start export engine.")
        }
    }

    @OptIn(UnstableApi::class)
    private fun startProgressPolling(transformer: Transformer, onProgress: (Int, String) -> Unit) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer == null) return
                val state = transformer.getProgress(holder)
                when (state) {
                    Transformer.PROGRESS_STATE_AVAILABLE -> {
                        val pct = holder.progress.coerceIn(0, 99)
                        val stage = if (pct < 80) "Rendering frames & color grade..." else "Muxing MP4 container..."
                        onProgress(pct, stage)
                    }
                    Transformer.PROGRESS_STATE_WAITING_FOR_AVAILABILITY -> {
                        onProgress(5, "Analyzing media tracks...")
                    }
                }
                mainHandler.postDelayed(this, 250L)
            }
        }
        progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    @OptIn(UnstableApi::class)
    fun cancelActiveExport() {
        stopProgressPolling()
        try {
            activeTransformer?.cancel()
        } catch (_: Exception) {
        }
        activeTransformer = null
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun saveVideoToMediaStore(context: Context, sourceFile: File, displayName: String): Uri? {
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ProEditor")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            null
        }
    }
}
