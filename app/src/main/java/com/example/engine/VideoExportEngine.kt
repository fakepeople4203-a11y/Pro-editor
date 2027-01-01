package com.example.engine

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.CustomCanvasSize
import com.example.model.ExportSettings
import com.example.model.StudioLayer
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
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
    private var activeOutputFile: File? = null
    private val exportGeneration = AtomicLong(0L)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var progressRunnable: Runnable? = null

    // Tracked bitmap buffers recycled safely (deferred) on completion, error, OR mid-export cancel (4GB RAM safety)
    private var activeLayerBitmaps: Map<String, Bitmap> = emptyMap()
    private var activeReusableOverlayBitmap: Bitmap? = null

    /**
     * Verifies that an exported MP4 file exists, is non-empty, contains a real video track,
     * and reports a positive playable duration using [MediaMetadataRetriever].
     */
    fun verifyPlayableVideo(context: Context, file: File): Result<VideoMetadataInfo> {
        if (!file.exists()) {
            return Result.failure(IllegalStateException("Exported MP4 file does not exist on disk."))
        }
        if (file.length() <= 1024L) {
            return Result.failure(IllegalStateException("Exported MP4 file is empty or incomplete (${file.length()} bytes)."))
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (hasVideo == "no" || hasVideo == null && durationMs <= 0L) {
                return Result.failure(IllegalStateException("Exported MP4 does not contain a playable video track."))
            }
            if (durationMs <= 0L) {
                return Result.failure(IllegalStateException("Exported MP4 has invalid duration (0 ms)."))
            }
            Result.success(
                VideoMetadataInfo(
                    durationMs = durationMs,
                    width = width.coerceAtLeast(1),
                    height = height.coerceAtLeast(1),
                    rotationDegrees = rotation
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Exported MP4 failed playability verification: ${e.localizedMessage ?: e.javaClass.simpleName}", e)
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    internal fun buildPlaybackPreviewIntent(context: Context, file: File, galleryUri: Uri?): Intent {
        val uri = galleryUri ?: FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openExportedVideoPreview(context: Context, file: File, galleryUri: Uri?): Result<Unit> {
        return runCatching {
            val intent = buildPlaybackPreviewIntent(context, file, galleryUri)
            context.startActivity(Intent.createChooser(intent, "Preview Exported Video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openInGallery(context: Context, galleryUri: Uri): Result<Unit> {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(galleryUri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    internal fun shouldIncludeAudioTrack(
        segments: List<ClipTrackSegment>,
        removeAudio: Boolean
    ): Boolean {
        if (removeAudio) return false
        return segments.any { seg ->
            val useReversed = seg.clip.reversed && seg.clip.reversedUri != null
            !seg.clip.muted && !useReversed
        }
    }

    fun probeVideoMetadata(context: Context, uri: Uri): Result<VideoMetadataInfo> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationRaw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (hasVideo == "no") {
                return Result.failure(IllegalArgumentException("Selected file does not contain a video track."))
            }
            if (durationRaw == null || durationRaw <= 0L) {
                return Result.failure(IllegalArgumentException("Could not read valid video duration (unsupported or corrupt file)."))
            }
            Result.success(
                VideoMetadataInfo(
                    durationMs = durationRaw.coerceAtLeast(300L),
                    width = if (width > 0) width else 1080,
                    height = if (height > 0) height else 1920,
                    rotationDegrees = rot
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Unsupported or unreadable video file: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun extractVideoMetadata(context: Context, uri: Uri): VideoMetadataInfo {
        return probeVideoMetadata(context, uri).getOrElse {
            VideoMetadataInfo(10_000L, 1080, 1920, 0)
        }
    }

    internal fun evenDimension(value: Int, minVal: Int = 360, maxVal: Int = 3840): Int {
        val clamped = value.coerceIn(minVal, maxVal)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }

    internal fun createConstantSpeedProvider(speed: Float): SpeedProvider {
        val safeSpeed = speed.coerceIn(0.25f, 4f)
        return object : SpeedProvider {
            override fun getSpeed(timeUs: Long): Float = safeSpeed
            override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
        }
    }

    /**
     * Caps the reusable ARGB_8888 overlay bitmap width to 720px on 4GB RAM / low-RAM Android
     * devices (saving ~55% overlay RAM and GPU texture upload bandwidth during dual-track export).
     */
    internal fun resolveOverlayWidthCap(context: Context, targetWidth: Int): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isConstrained = if (am != null) {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            am.isLowRamDevice || (info.totalMem > 0L && info.totalMem <= 4_800L * 1024L * 1024L)
        } else {
            false
        }
        val cap = if (isConstrained) 720 else 1080
        return targetWidth.coerceAtMost(cap).coerceAtLeast(360)
    }

    @OptIn(UnstableApi::class)
    internal fun mapExportErrorMessage(errorCode: Int, errorCodeName: String, localizedMessage: String?): String {
        val base = when (errorCode) {
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            ExportException.ERROR_CODE_ENCODING_FAILED ->
                "Hardware encoder failed to initialize or encode. Try lowering resolution to 720p or closing background apps."
            ExportException.ERROR_CODE_DECODER_INIT_FAILED,
            ExportException.ERROR_CODE_DECODING_FAILED ->
                "Unable to decode one of the video clips. Re-check clip format or trim out corrupted frames."
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
            ExportException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            ExportException.ERROR_CODE_IO_UNSPECIFIED ->
                "Source media could not be read. Make sure the clip has not been moved or deleted."
            ExportException.ERROR_CODE_MUXING_FAILED ->
                "Failed while muxing audio and video tracks into MP4. Verify free storage and retry."
            else ->
                localizedMessage ?: "Video encoding failed ($errorCodeName). Try 720p or another clip."
        }
        return base
    }

    /**
     * Real Media3 H.264/AAC export pipeline with frame-accurate multi-layer compositing:
     * - Composites all visible StudioLayers (Text, Stickers, Shapes, Image/PNG overlays) with
     *   KeyframeEngine interpolation (position, scale, rotation, opacity, Cubic Bezier easing).
     * - Applies GPU ChromaKeyGlEffect when enabled on a clip, plus real color grading
     *   (brightness, contrast, exposure, highlights, shadows, saturation, temperature, tint, RGB gains).
     * - Uses Media3 EditedMediaItem.Builder.setSpeed(SpeedProvider) for synchronized A/V speed retiming.
     * - Uses clip.effectiveUri when a reversed MP4 has been generated via VideoReverseEngine.
     * - Schedules each extra audio track on its own EditedMediaItemSequence with an exact silent
     *   lead-in gap matching startOffsetMs so exported A/V sync matches the editor timeline.
     */
    @OptIn(UnstableApi::class)
    fun startRealExport(
        context: Context,
        clips: List<VideoClipItem>,
        grade: ColorGradeState,
        aspectRatio: AspectRatioOption,
        exportSettings: ExportSettings,
        removeAudio: Boolean,
        layers: List<StudioLayer> = emptyList(),
        audioTracks: List<AudioTrackLayer> = emptyList(),
        customCanvas: CustomCanvasSize = CustomCanvasSize(),
        tracksMeta: TracksMeta = TracksMeta(),
        onProgress: (Int, String) -> Unit,
        onSuccess: (SavedMediaResult) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("Import at least one video clip before exporting.")
            return
        }
        val unrenderedReverse = clips.firstOrNull { it.reversed && it.reversedUri == null }
        if (unrenderedReverse != null) {
            onError("Clip \"${unrenderedReverse.label}\" is marked reversed but hasn't finished reverse rendering. Run Reverse first.")
            return
        }

        val appContext = context.applicationContext
        val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        if (!PhotoProcessingEngine.hasEnoughStorage(exportDir, minBytes = 15L * 1024L * 1024L)) {
            onError("Insufficient device storage. Free at least 15 MB and try again.")
            return
        }

        cancelActiveExport()
        val generation = exportGeneration.incrementAndGet()

        val outputFile = File(exportDir, "ProEditor_${System.currentTimeMillis()}.mp4")
        activeOutputFile = outputFile
        val targetRatio = customCanvas.toFloatRatio(aspectRatio)
        val rawHeight = exportSettings.resolutionHeight.coerceIn(480, 2160)
        val targetHeight = evenDimension(rawHeight, 480, 2160)
        val targetWidth = evenDimension((targetHeight * targetRatio).toInt(), 360, 3840)

        // Pre-decode overlay bitmaps once, capped at 720px on 4GB RAM devices (960px otherwise)
        val overlayBmpCap = resolveOverlayWidthCap(appContext, 960)
        val activeOverlayLayers = if (tracksMeta.overlayVisible) {
            layers.filter { it.visible }
        } else {
            emptyList()
        }
        val layerBitmaps = if (activeOverlayLayers.isNotEmpty()) {
            LayerCompositor.loadLayerBitmaps(appContext, activeOverlayLayers, maxDim = overlayBmpCap)
        } else {
            emptyMap()
        }
        activeLayerBitmaps = layerBitmaps

        val baseVideoEffects = mutableListOf<Effect>()
        baseVideoEffects.add(
            Presentation.createForWidthAndHeight(
                targetWidth,
                targetHeight,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        val combinedBrightness = (grade.brightness + grade.exposure * 0.45f + grade.shadows * 0.25f + grade.highlights * 0.15f)
            .coerceIn(-1f, 1f)
        if (combinedBrightness != 0f) {
            baseVideoEffects.add(Brightness(combinedBrightness))
        }
        if (grade.contrast != 1f || grade.highlights != 0f || grade.shadows != 0f) {
            val mappedContrast = (grade.contrast - 1f + grade.highlights * 0.12f - grade.shadows * 0.12f).coerceIn(-0.9f, 0.9f)
            if (mappedContrast != 0f) {
                baseVideoEffects.add(Contrast(mappedContrast))
            }
        }
        if (grade.saturation != 1f) {
            val mappedSat = ((grade.saturation - 1f) * 100f).coerceIn(-100f, 100f)
            baseVideoEffects.add(HslAdjustment.Builder().adjustSaturation(mappedSat).build())
        }
        val rScale = (grade.redGain + grade.temperature * 0.2f).coerceIn(0.4f, 1.8f)
        val gScale = (grade.greenGain - grade.tint * 0.12f).coerceIn(0.4f, 1.8f)
        val bScale = (grade.blueGain - grade.temperature * 0.2f).coerceIn(0.4f, 1.8f)
        if (rScale != 1f || gScale != 1f || bScale != 1f) {
            baseVideoEffects.add(
                RgbAdjustment.Builder()
                    .setRedScale(rScale)
                    .setGreenScale(gScale)
                    .setBlueScale(bScale)
                    .build()
            )
        }

        // Build genuine dual-track V1 (base) + V2 (overlay) compositing plan (max 2 hardware decoders for 4GB RAM)
        val plan = VideoCompositorEngine.buildCompositorPlan(clips, activeOverlayLayers, audioTracks)
        val transitionWindows = VideoCompositorEngine.collectTransitionWindows(plan)

        // Single reusable ARGB_8888 overlay buffer composited at COMPOSITION level above BOTH V1 and V2
        val needsDynamicOverlay = activeOverlayLayers.isNotEmpty() ||
            transitionWindows.isNotEmpty() ||
            exportSettings.includeCreatorWatermark

        val overlayEffect: OverlayEffect? = if (needsDynamicOverlay) {
            val overlayW = evenDimension(resolveOverlayWidthCap(appContext, targetWidth), 360, 1080)
            val overlayH = evenDimension((overlayW / targetRatio).toInt(), 360, 1920)
            val reusableBitmap = Bitmap.createBitmap(overlayW, overlayH, Bitmap.Config.ARGB_8888)
            val reusableCanvas = Canvas(reusableBitmap)
            activeReusableOverlayBitmap = reusableBitmap

            val dynamicOverlay = object : BitmapOverlay() {
                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    if (reusableBitmap.isRecycled) {
                        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                    }
                    val timeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                    reusableCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

                    for (tw in transitionWindows) {
                        if (timeMs >= tw.startMs && timeMs < tw.startMs + tw.durationMs) {
                            LayerCompositor.renderTransitionOverlayOnCanvas(
                                canvas = reusableCanvas,
                                width = overlayW,
                                height = overlayH,
                                transition = tw.transition,
                                clipLocalTimeMs = timeMs - tw.startMs,
                                clipDurationMs = tw.durationMs,
                                transitionDurationMs = tw.transitionDurationMs
                            )
                            break
                        }
                    }

                    LayerCompositor.renderAllLayersOnCanvas(
                        context = appContext,
                        canvas = reusableCanvas,
                        width = overlayW,
                        height = overlayH,
                        layers = activeOverlayLayers,
                        layerBitmaps = layerBitmaps,
                        timeMs = timeMs,
                        includeWatermark = exportSettings.includeCreatorWatermark
                    )
                    return reusableBitmap
                }
            }
            OverlayEffect(ImmutableList.of<TextureOverlay>(dynamicOverlay))
        } else null

        val useDualTrackCompositor = plan.isDualTrack

        fun buildVideoSequence(segments: List<ClipTrackSegment>): EditedMediaItemSequence {
            val trackTypes = if (shouldIncludeAudioTrack(segments, removeAudio)) {
                setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
            } else {
                setOf(C.TRACK_TYPE_VIDEO)
            }
            val seqBuilder = EditedMediaItemSequence.Builder(trackTypes)
            segments.forEach { segment ->
                if (segment.gapMs > 0L) {
                    seqBuilder.addGap(segment.gapMs * 1000L)
                }
                val clip = segment.clip
                val useReversed = clip.reversed && clip.reversedUri != null
                val mediaBuilder = MediaItem.Builder().setUri(clip.effectiveUri)

                if (!useReversed) {
                    val probedDurMs = probeVideoMetadata(appContext, clip.effectiveUri).getOrNull()?.durationMs
                    val safeStartMs = clip.trimStartMs.coerceAtLeast(0L)
                    val rawEndMs = clip.trimEndMs.coerceAtLeast(safeStartMs + 300L)
                    val safeEndMs = if (probedDurMs != null && probedDurMs > 300L) {
                        rawEndMs.coerceAtMost(probedDurMs)
                    } else {
                        rawEndMs
                    }
                    val clampedStartMs = if (safeEndMs > safeStartMs + 100L) safeStartMs else 0L
                    val clipConfig = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clampedStartMs)
                        .setEndPositionMs(safeEndMs.coerceAtLeast(clampedStartMs + 100L))
                        .build()
                    mediaBuilder.setClippingConfiguration(clipConfig)
                }

                val itemEffects = mutableListOf<Effect>()
                // GPU Chroma Key runs first so keyed green-screen matte cleanly reveals V1 below
                if (clip.chromaKeyEnabled) {
                    itemEffects.add(
                        ChromaKeyGlEffect(
                            keyColorHex = clip.chromaKeyColorHex,
                            similarity = clip.chromaKeySimilarity,
                            smoothness = clip.chromaKeySmoothness
                        )
                    )
                }
                itemEffects.addAll(baseVideoEffects)
                val advancedFx = AdvancedEffectsGlEffect(
                    effects = clip.effects,
                    vibrance = grade.vibrance,
                    gamma = grade.gamma,
                    globalBlurRadius = grade.blurRadius,
                    globalVignette = grade.vignette,
                    globalSharpen = grade.sharpen,
                    globalGrain = grade.grain,
                    globalFade = grade.fade
                )
                if (!advancedFx.isNoOp(targetWidth, targetHeight)) {
                    itemEffects.add(advancedFx)
                }
                // In dual-track mode, VideoCompositorSettings owns posX/posY/scale/rotation/opacity
                // per frame to avoid double-transforming clips. In single-track mode, apply directly.
                if (!useDualTrackCompositor && (clip.rotationDegrees % 360 != 0 || clip.cropScale != 1f || clip.flipHorizontal || clip.flipVertical)) {
                    val sx = clip.cropScale.coerceIn(0.25f, 3f) * if (clip.flipHorizontal) -1f else 1f
                    val sy = clip.cropScale.coerceIn(0.25f, 3f) * if (clip.flipVertical) -1f else 1f
                    itemEffects.add(
                        ScaleAndRotateTransformation.Builder()
                            .setRotationDegrees(singleTrackRotationDegrees(clip.rotationDegrees))
                            .setScale(sx, sy)
                            .build()
                    )
                }

                val itemBuilder = EditedMediaItem.Builder(mediaBuilder.build())
                    .setRemoveAudio(removeAudio || clip.muted || useReversed)
                    .setEffects(Effects(emptyList(), itemEffects))

                val rawClipDurMs = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(300L)
                if (clip.speedRamp.isNotEmpty() || clip.speed != 1f) {
                    itemBuilder.setSpeed(
                        SpeedRampEngine.createMedia3SpeedProvider(
                            rawDurationMs = rawClipDurMs,
                            fallbackSpeed = clip.speed,
                            rampPoints = clip.speedRamp
                        )
                    )
                }
                seqBuilder.addItem(itemBuilder.build())
            }
            return seqBuilder.build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        if (plan.v1Segments.isNotEmpty()) {
            sequences.add(buildVideoSequence(plan.v1Segments))
        }
        if (plan.v2Segments.isNotEmpty()) {
            sequences.add(buildVideoSequence(plan.v2Segments))
        }

        // Each extra audio track gets its OWN sequence with an exact silent lead-in gap matching startOffsetMs
        if (tracksMeta.audioVisible && !removeAudio) {
            val usableAudio = audioTracks.filter { track ->
                if (track.muted || track.uri == null) return@filter false
                // Gracefully skip unreadable/missing extra audio tracks rather than failing the video render
                runCatching {
                    appContext.contentResolver.openAssetFileDescriptor(track.uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
            }
            usableAudio.forEach { track ->
                val audioMedia = MediaItem.Builder()
                    .setUri(track.uri!!)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(track.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(track.trimEndMs.coerceAtLeast(track.trimStartMs + 250L))
                            .build()
                    )
                    .build()

                val audioBuilder = EditedMediaItem.Builder(audioMedia)
                    .setRemoveVideo(true)
                if (track.volume < 0.999f || track.fadeInMs > 0L || track.fadeOutMs > 0L) {
                    val fadeProcessor = AudioFadeProcessor(
                        totalDurationMs = track.trimmedDurationMs,
                        volume = track.volume,
                        fadeInMs = track.fadeInMs,
                        fadeOutMs = track.fadeOutMs
                    )
                    audioBuilder.setEffects(Effects(listOf(fadeProcessor), emptyList()))
                }
                if (track.speed != 1f) {
                    audioBuilder.setSpeed(createConstantSpeedProvider(track.speed.coerceIn(0.5f, 2f)))
                }

                val seqBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                if (track.startOffsetMs > 0L) {
                    seqBuilder.addGap(track.startOffsetMs * 1000L)
                }
                seqBuilder.addItem(audioBuilder.build())
                sequences.add(seqBuilder.build())
            }
        }

        val compositionBuilder = Composition.Builder(sequences)
        if (useDualTrackCompositor) {
            compositionBuilder.setVideoCompositorSettings(
                VideoCompositorEngine.createVideoCompositorSettings(plan, targetWidth, targetHeight)
            )
        }
        if (overlayEffect != null) {
            compositionBuilder.setEffects(Effects(emptyList(), listOf(overlayEffect)))
        }
        val composition = compositionBuilder.build()

        val callbackFired = AtomicBoolean(false)
        val useHevc = exportSettings.videoCodec == "H265" && ExportCodecSupport.isHevcEncodingSupported()
        val chosenVideoMime = if (useHevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
        val codecLabel = if (useHevc) "H.265/HEVC" else "H.264"
        val targetBitrateBps = (exportSettings.videoBitrateMbps.coerceIn(2, 30)) * 1_000_000
        val encoderFactory = DefaultEncoderFactory.Builder(appContext)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(targetBitrateBps)
                    .build()
            )
            .setEnableFallback(true)
            .build()

        val transformer = Transformer.Builder(appContext)
            .setVideoMimeType(chosenVideoMime)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (!callbackFired.compareAndSet(false, true)) return
                    stopProgressPolling()
                    activeTransformer = null
                    activeOutputFile = null
                    scheduleDeferredBufferRecycle(generation, layerBitmaps, activeReusableOverlayBitmap)
                    val verifyResult = verifyPlayableVideo(appContext, outputFile)
                    if (verifyResult.isFailure) {
                        runCatching { outputFile.delete() }
                        onError(
                            verifyResult.exceptionOrNull()?.message
                                ?: "Render finished but the MP4 failed playability verification."
                        )
                        return
                    }
                    val galleryUri = saveVideoToMediaStore(appContext, outputFile, outputFile.name)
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
                    if (!callbackFired.compareAndSet(false, true)) return
                    stopProgressPolling()
                    activeTransformer = null
                    activeOutputFile = null
                    scheduleDeferredBufferRecycle(generation, layerBitmaps, activeReusableOverlayBitmap)
                    runCatching { outputFile.delete() }
                    onError(
                        mapExportErrorMessage(
                            errorCode = exportException.errorCode,
                            errorCodeName = exportException.errorCodeName,
                            localizedMessage = exportException.localizedMessage
                        )
                    )
                }
            })
            .build()

        activeTransformer = transformer
        onProgress(2, "Preparing Media3 $codecLabel compositor (${targetWidth}×${targetHeight} @ ${exportSettings.videoBitrateMbps} Mbps)...")

        try {
            transformer.start(composition, outputFile.absolutePath)
            startProgressPolling(transformer, codecLabel, onProgress)
        } catch (e: OutOfMemoryError) {
            if (callbackFired.compareAndSet(false, true)) {
                stopProgressPolling()
                activeTransformer = null
                activeOutputFile = null
                scheduleDeferredBufferRecycle(generation, layerBitmaps, activeReusableOverlayBitmap)
                runCatching { outputFile.delete() }
                onError("Out of memory starting export. Lower resolution to 720p or 480p and close background apps.")
            }
        } catch (e: Exception) {
            if (callbackFired.compareAndSet(false, true)) {
                stopProgressPolling()
                activeTransformer = null
                activeOutputFile = null
                scheduleDeferredBufferRecycle(generation, layerBitmaps, activeReusableOverlayBitmap)
                runCatching { outputFile.delete() }
                onError(e.localizedMessage ?: "Unable to start export engine.")
            }
        }
    }

    internal fun singleTrackRotationDegrees(rotationDegrees: Int): Float =
        (-(rotationDegrees % 360)).toFloat()

    internal fun encodingProgressStage(pct: Int, codecLabel: String): String = when {
        pct < 35 -> "Compositing multi-layer frames & keyframes..."
        pct < 82 -> "Encoding $codecLabel frames, shaders & grade..."
        else -> "Muxing synchronized audio & MP4..."
    }

    @OptIn(UnstableApi::class)
    private fun startProgressPolling(transformer: Transformer, codecLabel: String, onProgress: (Int, String) -> Unit) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer == null) return
                val state = transformer.getProgress(holder)
                when (state) {
                    Transformer.PROGRESS_STATE_AVAILABLE -> {
                        val pct = holder.progress.coerceIn(0, 99)
                        onProgress(pct, encodingProgressStage(pct, codecLabel))
                    }
                    Transformer.PROGRESS_STATE_WAITING_FOR_AVAILABILITY -> {
                        onProgress(5, "Analyzing media tracks & codecs...")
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
        val gen = exportGeneration.incrementAndGet()
        stopProgressPolling()
        try {
            activeTransformer?.cancel()
        } catch (_: Exception) {
        }
        activeTransformer = null
        activeOutputFile?.let { partial ->
            runCatching {
                if (partial.exists()) partial.delete()
            }
        }
        activeOutputFile = null
        val bitmapsToFree = activeLayerBitmaps
        val overlayToFree = activeReusableOverlayBitmap
        activeLayerBitmaps = emptyMap()
        activeReusableOverlayBitmap = null
        scheduleDeferredBufferRecycle(gen, bitmapsToFree, overlayToFree)
    }

    internal fun setActiveOutputFileForTest(file: File?) {
        activeOutputFile = file
    }

    private fun scheduleDeferredBufferRecycle(
        generation: Long,
        layerBitmaps: Map<String, Bitmap>,
        overlayBitmap: Bitmap?
    ) {
        if (layerBitmaps.isEmpty() && overlayBitmap == null) return
        activeLayerBitmaps = emptyMap()
        activeReusableOverlayBitmap = null
        // Defer recycling briefly so Media3's GL thread finishes any in-flight texture upload safely
        mainHandler.postDelayed({
            if (exportGeneration.get() == generation || activeTransformer == null) {
                layerBitmaps.values.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
                overlayBitmap?.let { runCatching { if (!it.isRecycled) it.recycle() } }
            }
        }, 600L)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun saveVideoToMediaStore(context: Context, sourceFile: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ProEditor")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            insertedUri = uri
            val outStream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("MediaStore returned null output stream.")
            outStream.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            insertedUri?.let { orphan ->
                runCatching { resolver.delete(orphan, null, null) }
            }
            null
        }
    }

    /**
     * Sorts clips chronologically by [VideoClipItem.startOffsetMs] and computes the silent/black
     * lead-in gap duration (in ms) before each clip for Media3 `EditedMediaItemSequence.addGap(...)`.
     */
    internal fun computeVideoTrackSchedule(clips: List<VideoClipItem>): List<Pair<Long, VideoClipItem>> {
        val sorted = clips.sortedWith(compareBy<VideoClipItem> { it.startOffsetMs }.thenBy { it.id })
        var cursorMs = 0L
        return sorted.map { clip ->
            val start = clip.startOffsetMs.coerceAtLeast(0L)
            val gapMs = (start - cursorMs).coerceAtLeast(0L)
            val dur = clip.trimmedDurationMs.coerceAtLeast(300L)
            cursorMs = maxOf(cursorMs, start + dur)
            gapMs to clip
        }
    }
}
