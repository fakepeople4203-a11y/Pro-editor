package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LocalProjectRecord
import com.example.engine.PhotoProcessingEngine
import com.example.engine.VideoExportEngine
import java.util.UUID
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.BuiltInFilter
import com.example.model.ColorGradeState
import com.example.model.CreativeTemplate
import com.example.model.ExportSettings
import com.example.model.ExportUiState
import com.example.model.KeyframePoint
import com.example.model.TextAnimationStyle
import com.example.model.TextOverlayLayer
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorSnapshot(
    val clips: List<VideoClipItem>,
    val grade: ColorGradeState,
    val aspectRatio: AspectRatioOption,
    val textLayers: List<TextOverlayLayer>,
    val audioTracks: List<AudioTrackLayer>,
    val photoRotation: Int,
    val photoFlipH: Boolean
)

data class EditorStudioUiState(
    val projectId: String? = null,
    val projectTitle: String = "Untitled Edit",
    val projectType: String = "VIDEO",
    val clips: List<VideoClipItem> = emptyList(),
    val selectedClipId: String? = null,
    val grade: ColorGradeState = ColorGradeState(),
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val textLayers: List<TextOverlayLayer> = emptyList(),
    val audioTracks: List<AudioTrackLayer> = emptyList(),
    val keyframes: List<KeyframePoint> = emptyList(),
    val playheadMs: Long = 0L,
    val playing: Boolean = false,
    val pipOverlayUri: Uri? = null,
    val selectedSticker: String? = null,
    val removeVideoAudio: Boolean = false,
    // Photo studio
    val photoUri: Uri? = null,
    val photoSourceBitmap: Bitmap? = null,
    val photoPreviewBitmap: Bitmap? = null,
    val photoRotation: Int = 0,
    val photoFlipH: Boolean = false,
    val collageBitmaps: List<Bitmap> = emptyList(),
    val collagePreview: Bitmap? = null,
    // Undo / Redo
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    // Export
    val exportSettings: ExportSettings = ExportSettings(),
    val exportState: ExportUiState = ExportUiState.Idle,
    val statusMessage: String? = null
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.trimmedDurationMs }.coerceAtLeast(0L)

    val selectedClip: VideoClipItem?
        get() = clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()
}

class EditorViewModel : ViewModel() {
    private val _state = MutableStateFlow(EditorStudioUiState())
    val state: StateFlow<EditorStudioUiState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    private fun pushUndoSnapshot() {
        val s = _state.value
        undoStack.addLast(
            EditorSnapshot(
                clips = s.clips,
                grade = s.grade,
                aspectRatio = s.aspectRatio,
                textLayers = s.textLayers,
                audioTracks = s.audioTracks,
                photoRotation = s.photoRotation,
                photoFlipH = s.photoFlipH
            )
        )
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
        _state.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun undo(context: Context) {
        if (undoStack.isEmpty()) return
        val cur = _state.value
        redoStack.addLast(
            EditorSnapshot(
                cur.clips, cur.grade, cur.aspectRatio, cur.textLayers,
                cur.audioTracks, cur.photoRotation, cur.photoFlipH
            )
        )
        val prev = undoStack.removeLast()
        _state.update {
            it.copy(
                clips = prev.clips,
                grade = prev.grade,
                aspectRatio = prev.aspectRatio,
                textLayers = prev.textLayers,
                audioTracks = prev.audioTracks,
                photoRotation = prev.photoRotation,
                photoFlipH = prev.photoFlipH,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Undid last change"
            )
        }
        rerenderPhotoPreview(context)
    }

    fun redo(context: Context) {
        if (redoStack.isEmpty()) return
        val cur = _state.value
        undoStack.addLast(
            EditorSnapshot(
                cur.clips, cur.grade, cur.aspectRatio, cur.textLayers,
                cur.audioTracks, cur.photoRotation, cur.photoFlipH
            )
        )
        val next = redoStack.removeLast()
        _state.update {
            it.copy(
                clips = next.clips,
                grade = next.grade,
                aspectRatio = next.aspectRatio,
                textLayers = next.textLayers,
                audioTracks = next.audioTracks,
                photoRotation = next.photoRotation,
                photoFlipH = next.photoFlipH,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Redid change"
            )
        }
        rerenderPhotoPreview(context)
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun setProjectTitle(title: String) {
        _state.update { it.copy(projectTitle = title.take(100)) }
    }

    fun setProjectMode(type: String) {
        _state.update { it.copy(projectType = if (type == "PHOTO") "PHOTO" else "VIDEO") }
    }

    fun importVideoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) {
                VideoExportEngine.extractVideoMetadata(context, uri)
            }
            pushUndoSnapshot()
            val clipNum = _state.value.clips.size + 1
            val newClip = VideoClipItem(
                uri = uri,
                label = "Clip $clipNum",
                originalDurationMs = meta.durationMs,
                trimStartMs = 0L,
                trimEndMs = meta.durationMs,
                rotationDegrees = 0
            )
            _state.update {
                it.copy(
                    projectType = "VIDEO",
                    clips = it.clips + newClip,
                    selectedClipId = newClip.id,
                    statusMessage = "Imported ${newClip.label} (${formatDuration(meta.durationMs)})"
                )
            }
        }
    }

    fun selectClip(clipId: String) {
        _state.update { it.copy(selectedClipId = clipId) }
    }

    fun updateSelectedClipTrim(startMs: Long, endMs: Long) {
        val target = _state.value.selectedClip ?: return
        val safeStart = startMs.coerceIn(0L, (target.originalDurationMs - 400L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn(safeStart + 300L, target.originalDurationMs)
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(trimStartMs = safeStart, trimEndMs = safeEnd) else c
                }
            )
        }
    }

    fun splitSelectedClipAtMidpoint() {
        val target = _state.value.selectedClip ?: return
        val mid = target.trimStartMs + (target.trimEndMs - target.trimStartMs) / 2L
        if (mid - target.trimStartMs < 300L || target.trimEndMs - mid < 300L) {
            _state.update { it.copy(statusMessage = "Clip is too short to split further.") }
            return
        }
        pushUndoSnapshot()
        val firstHalf = target.copy(trimEndMs = mid, label = "${target.label} A")
        val secondHalf = target.copy(
            id = java.util.UUID.randomUUID().toString(),
            trimStartMs = mid,
            label = "${target.label} B"
        )
        _state.update { s ->
            val updated = s.clips.flatMap { c ->
                if (c.id == target.id) listOf(firstHalf, secondHalf) else listOf(c)
            }
            s.copy(clips = updated, selectedClipId = secondHalf.id, statusMessage = "Clip split cleanly")
        }
    }

    fun deleteSelectedClip() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            val updated = s.clips.filterNot { it.id == target.id }
            s.copy(
                clips = updated,
                selectedClipId = updated.firstOrNull()?.id,
                statusMessage = "Removed ${target.label}"
            )
        }
    }

    fun duplicateSelectedClip() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        val copyClip = target.copy(
            id = java.util.UUID.randomUUID().toString(),
            label = "${target.label} Copy"
        )
        _state.update { s ->
            s.copy(
                clips = s.clips + copyClip,
                selectedClipId = copyClip.id,
                statusMessage = "Duplicated ${target.label}"
            )
        }
    }

    fun setSelectedClipSpeed(speed: Float) {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(speed = speed.coerceIn(0.25f, 4f)) else c
                },
                statusMessage = "Speed set to ${"%.2f".format(speed)}x"
            )
        }
    }

    fun rotateSelectedClip() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(rotationDegrees = (c.rotationDegrees + 90) % 360) else c
                }
            )
        }
    }

    fun toggleSelectedClipMute() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(muted = !c.muted) else c
                }
            )
        }
    }

    fun setSelectedClipTransition(transition: TransitionStyle) {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(transition = transition) else c
                },
                statusMessage = "Transition: ${transition.label}"
            )
        }
    }

    fun toggleSelectedClipChromaKey() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(chromaKeyEnabled = !c.chromaKeyEnabled) else c
                }
            )
        }
    }

    fun addKeyframeAtCurrentTime() {
        val kf = KeyframePoint(
            timeMs = _state.value.playheadMs,
            scale = 1.0f + (_state.value.keyframes.size % 3) * 0.1f,
            opacity = 1f
        )
        _state.update {
            it.copy(
                keyframes = it.keyframes + kf,
                statusMessage = "Keyframe added at ${formatDuration(kf.timeMs)}"
            )
        }
    }

    fun setAspectRatio(ratio: AspectRatioOption, context: Context? = null) {
        pushUndoSnapshot()
        _state.update { it.copy(aspectRatio = ratio, statusMessage = "Canvas: ${ratio.label}") }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun setGrade(grade: ColorGradeState, context: Context? = null, recordUndo: Boolean = false) {
        if (recordUndo) pushUndoSnapshot()
        _state.update { it.copy(grade = grade) }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun applyFilter(filter: BuiltInFilter, context: Context? = null) {
        pushUndoSnapshot()
        _state.update { it.copy(grade = filter.grade, statusMessage = "Applied ${filter.name}") }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun applyTemplate(template: CreativeTemplate, context: Context? = null) {
        pushUndoSnapshot()
        val isRtl = template.defaultCaption.any { it in '\u0600'..'\u06FF' }
        val font = when {
            template.title.contains("Urdu", true) -> TextScriptFont.URDU
            template.title.contains("Arabic", true) -> TextScriptFont.ARABIC
            else -> TextScriptFont.DISPLAY
        }
        val textLayer = TextOverlayLayer(
            text = template.defaultCaption,
            font = font,
            animation = TextAnimationStyle.SLIDE_UP,
            isRtl = isRtl,
            gradientEndHex = 0xFF38BDF8
        )
        _state.update {
            it.copy(
                projectTitle = template.title,
                aspectRatio = template.aspectRatio,
                grade = template.filterPreset.grade,
                textLayers = listOf(textLayer),
                statusMessage = "Loaded template: ${template.title}"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun addTextLayer(
        text: String,
        font: TextScriptFont,
        animation: TextAnimationStyle,
        colorHex: Long,
        gradientEndHex: Long?,
        outline: Boolean,
        shadow: Boolean,
        pill: Boolean,
        context: Context? = null
    ) {
        if (text.isBlank()) return
        pushUndoSnapshot()
        val isRtl = font == TextScriptFont.URDU || font == TextScriptFont.ARABIC ||
            text.any { it in '\u0600'..'\u06FF' }
        val layer = TextOverlayLayer(
            text = text.trim(),
            font = font,
            colorHex = colorHex,
            gradientEndHex = gradientEndHex,
            outlineEnabled = outline,
            shadowEnabled = shadow,
            backgroundPill = pill,
            animation = animation,
            isRtl = isRtl
        )
        _state.update {
            it.copy(
                textLayers = it.textLayers + layer,
                statusMessage = "Added text layer"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun removeTextLayer(id: String, context: Context? = null) {
        pushUndoSnapshot()
        _state.update { s -> s.copy(textLayers = s.textLayers.filterNot { it.id == id }) }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun addAudioTrack(track: AudioTrackLayer) {
        pushUndoSnapshot()
        _state.update {
            it.copy(
                audioTracks = it.audioTracks + track,
                statusMessage = "Added audio: ${track.title}"
            )
        }
    }

    fun updateAudioTrackVolume(trackId: String, volume: Float) {
        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.map { t ->
                    if (t.id == trackId) t.copy(volume = volume.coerceIn(0f, 1f)) else t
                }
            )
        }
    }

    fun removeAudioTrack(trackId: String) {
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(audioTracks = s.audioTracks.filterNot { it.id == trackId })
        }
    }

    fun setPipOverlayUri(uri: Uri?) {
        _state.update { it.copy(pipOverlayUri = uri, statusMessage = if (uri != null) "PiP overlay added" else null) }
    }

    fun setSticker(label: String?, context: Context? = null) {
        _state.update { it.copy(selectedSticker = label) }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun toggleRemoveVideoAudio() {
        _state.update { it.copy(removeVideoAudio = !it.removeVideoAudio) }
    }

    fun setPlayheadMs(ms: Long) {
        _state.update { it.copy(playheadMs = ms.coerceIn(0L, it.totalDurationMs.coerceAtLeast(1000L))) }
    }

    fun setPlaying(playing: Boolean) {
        _state.update { it.copy(playing = playing) }
    }

    // Photo Studio
    fun loadPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                PhotoProcessingEngine.loadBitmapSafely(context, uri, 1920)
            }
            if (bmp == null) {
                _state.update { it.copy(statusMessage = "Could not load selected image.") }
                return@launch
            }
            pushUndoSnapshot()
            _state.update {
                it.copy(
                    projectType = "PHOTO",
                    photoUri = uri,
                    photoSourceBitmap = bmp,
                    photoRotation = 0,
                    photoFlipH = false,
                    statusMessage = "Loaded photo (${bmp.width}×${bmp.height})"
                )
            }
            rerenderPhotoPreview(context)
        }
    }

    fun setDirectPhotoBitmap(context: Context, bitmap: Bitmap, label: String = "AI Generated") {
        pushUndoSnapshot()
        _state.update {
            it.copy(
                projectType = "PHOTO",
                photoSourceBitmap = bitmap,
                photoRotation = 0,
                photoFlipH = false,
                statusMessage = "$label loaded into Photo Studio"
            )
        }
        rerenderPhotoPreview(context)
    }

    fun rotatePhoto(context: Context) {
        pushUndoSnapshot()
        _state.update { it.copy(photoRotation = (it.photoRotation + 90) % 360) }
        rerenderPhotoPreview(context)
    }

    fun flipPhotoHorizontal(context: Context) {
        pushUndoSnapshot()
        _state.update { it.copy(photoFlipH = !it.photoFlipH) }
        rerenderPhotoPreview(context)
    }

    fun rerenderPhotoPreview(context: Context) {
        val s = _state.value
        val src = s.photoSourceBitmap ?: return
        viewModelScope.launch {
            val rendered = withContext(Dispatchers.Default) {
                PhotoProcessingEngine.renderEditedBitmap(
                    context = context,
                    source = src,
                    grade = s.grade,
                    aspectRatio = s.aspectRatio,
                    rotationDegrees = s.photoRotation,
                    flipHorizontal = s.photoFlipH,
                    textLayers = s.textLayers,
                    stickerLabel = s.selectedSticker,
                    includeWatermark = s.exportSettings.includeCreatorWatermark,
                    targetMaxWidth = 1080
                )
            }
            _state.update { it.copy(photoPreviewBitmap = rendered) }
        }
    }

    fun loadCollagePhotos(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val bmps = withContext(Dispatchers.IO) {
                uris.take(4).mapNotNull { PhotoProcessingEngine.loadBitmapSafely(context, it, 900) }
            }
            val collage = withContext(Dispatchers.Default) {
                PhotoProcessingEngine.renderCollageBitmap(bmps, 1200)
            }
            _state.update {
                it.copy(
                    collageBitmaps = bmps,
                    collagePreview = collage,
                    statusMessage = "Collage created with ${bmps.size} photos"
                )
            }
        }
    }

    fun updateExportSettings(settings: ExportSettings, context: Context? = null) {
        _state.update { it.copy(exportSettings = settings) }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun resetExportState() {
        _state.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun cancelExport() {
        VideoExportEngine.cancelActiveExport()
        _state.update { it.copy(exportState = ExportUiState.Idle, statusMessage = "Export cancelled") }
    }

    fun startExport(context: Context, onSuccessNotify: (String) -> Unit = {}) {
        val s = _state.value
        if (s.exportSettings.format == "MP4") {
            if (s.clips.isEmpty()) {
                _state.update {
                    it.copy(exportState = ExportUiState.Error("Import a video clip before exporting MP4."))
                }
                return
            }
            _state.update { it.copy(exportState = ExportUiState.Exporting(1, "Initializing encoder...")) }
            VideoExportEngine.startRealExport(
                context = context,
                clips = s.clips,
                grade = s.grade,
                aspectRatio = s.aspectRatio,
                exportSettings = s.exportSettings,
                removeAudio = s.removeVideoAudio,
                onProgress = { pct, stage ->
                    _state.update { it.copy(exportState = ExportUiState.Exporting(pct, stage)) }
                },
                onSuccess = { res ->
                    val mb = "%.2f MB".format(res.fileSizeBytes / (1024f * 1024f))
                    val msg = "Saved real MP4 ($mb) to Movies/ProEditor"
                    _state.update {
                        it.copy(
                            exportState = ExportUiState.Success(
                                outputPath = res.outputFile.absolutePath,
                                fileSizeBytes = res.fileSizeBytes,
                                galleryUri = res.galleryUri,
                                mimeType = res.mimeType,
                                message = msg
                            )
                        )
                    }
                    onSuccessNotify(msg)
                },
                onError = { err ->
                    _state.update { it.copy(exportState = ExportUiState.Error(err)) }
                }
            )
        } else {
            // Photo PNG or JPEG real export
            val baseBmp = s.collagePreview ?: s.photoSourceBitmap
            if (baseBmp == null) {
                _state.update {
                    it.copy(exportState = ExportUiState.Error("Load or create a photo first before exporting."))
                }
                return
            }
            viewModelScope.launch {
                _state.update { it.copy(exportState = ExportUiState.Exporting(30, "Rendering high-res layers...")) }
                val finalBmp = withContext(Dispatchers.Default) {
                    if (s.collagePreview != null && s.projectType == "PHOTO" && s.photoSourceBitmap == null) {
                        s.collagePreview
                    } else {
                        val maxW = when (s.exportSettings.resolutionHeight) {
                            2160 -> 2160
                            720 -> 1080
                            else -> 1440
                        }
                        PhotoProcessingEngine.renderEditedBitmap(
                            context = context,
                            source = baseBmp,
                            grade = s.grade,
                            aspectRatio = s.aspectRatio,
                            rotationDegrees = s.photoRotation,
                            flipHorizontal = s.photoFlipH,
                            textLayers = s.textLayers,
                            stickerLabel = s.selectedSticker,
                            includeWatermark = s.exportSettings.includeCreatorWatermark,
                            targetMaxWidth = maxW
                        )
                    }
                }
                _state.update { it.copy(exportState = ExportUiState.Exporting(75, "Encoding ${s.exportSettings.format}...")) }
                val res = PhotoProcessingEngine.exportBitmapToFileAndGallery(
                    context = context,
                    bitmap = finalBmp,
                    format = s.exportSettings.format,
                    qualityPercent = s.exportSettings.qualityPercent
                )
                res.onSuccess { saved ->
                    val kb = "%.0f KB".format(saved.fileSizeBytes / 1024f)
                    val msg = "Saved ${s.exportSettings.format} ($kb) to Pictures/ProEditor"
                    _state.update {
                        it.copy(
                            exportState = ExportUiState.Success(
                                outputPath = saved.outputFile.absolutePath,
                                fileSizeBytes = saved.fileSizeBytes,
                                galleryUri = saved.galleryUri,
                                mimeType = saved.mimeType,
                                message = msg
                            )
                        )
                    }
                    onSuccessNotify(msg)
                }.onFailure { err ->
                    _state.update {
                        it.copy(exportState = ExportUiState.Error(err.localizedMessage ?: "Export failed."))
                    }
                }
            }
        }
    }

    fun assignProjectId(projectId: String) {
        _state.update { it.copy(projectId = projectId) }
    }

    fun hasEditableContent(): Boolean {
        val s = _state.value
        return s.clips.isNotEmpty() ||
            s.textLayers.isNotEmpty() ||
            s.audioTracks.isNotEmpty() ||
            s.keyframes.isNotEmpty() ||
            s.photoUri != null ||
            s.photoSourceBitmap != null ||
            s.collagePreview != null ||
            !s.grade.isDefault() ||
            s.projectTitle != "Untitled Edit"
    }

    fun buildLocalProjectRecord(): LocalProjectRecord {
        val s = _state.value
        val resolvedId = s.projectId?.takeIf { it.isNotBlank() } ?: "local_${UUID.randomUUID()}"
        if (s.projectId != resolvedId) {
            _state.update { it.copy(projectId = resolvedId) }
        }
        return LocalProjectRecord(
            id = resolvedId,
            title = s.projectTitle.trim().ifBlank { "Untitled Edit" },
            projectType = s.projectType,
            aspectRatio = s.aspectRatio.label,
            durationMs = s.totalDurationMs,
            clipCount = s.clips.size.toLong(),
            mediaUri = s.selectedClip?.uri?.toString() ?: s.photoUri?.toString().orEmpty(),
            accentHex = if (s.projectType == "PHOTO") "#38BDF8" else "#8B6BFF",
            adjustmentsSummary = s.grade.summary(),
            watermarkEnabled = s.exportSettings.includeCreatorWatermark,
            clips = s.clips,
            grade = s.grade,
            textLayers = s.textLayers,
            audioTracks = s.audioTracks,
            keyframes = s.keyframes,
            photoUri = s.photoUri?.toString().orEmpty(),
            photoRotation = s.photoRotation,
            photoFlipH = s.photoFlipH,
            pipOverlayUri = s.pipOverlayUri?.toString().orEmpty(),
            selectedSticker = s.selectedSticker,
            removeVideoAudio = s.removeVideoAudio,
            exportSettings = s.exportSettings
        )
    }

    fun loadLocalProject(context: Context, record: LocalProjectRecord) {
        undoStack.clear()
        redoStack.clear()
        val parsedRatio = AspectRatioOption.entries.firstOrNull { it.label == record.aspectRatio }
            ?: AspectRatioOption.PORTRAIT_9_16
        val parsedPhotoUri = record.photoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        val parsedPipUri = record.pipOverlayUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        _state.update {
            EditorStudioUiState(
                projectId = record.id,
                projectTitle = record.title,
                projectType = record.projectType,
                clips = record.clips,
                selectedClipId = record.clips.firstOrNull()?.id,
                grade = record.grade,
                aspectRatio = parsedRatio,
                textLayers = record.textLayers,
                audioTracks = record.audioTracks,
                keyframes = record.keyframes,
                pipOverlayUri = parsedPipUri,
                selectedSticker = record.selectedSticker,
                removeVideoAudio = record.removeVideoAudio,
                photoUri = parsedPhotoUri,
                photoRotation = record.photoRotation,
                photoFlipH = record.photoFlipH,
                exportSettings = record.exportSettings,
                statusMessage = "Opened \"${record.title}\""
            )
        }
        if (parsedPhotoUri != null && record.projectType == "PHOTO") {
            viewModelScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching { PhotoProcessingEngine.loadBitmapSafely(context, parsedPhotoUri, 1440) }.getOrNull()
                }
                if (bmp != null) {
                    _state.update { it.copy(photoSourceBitmap = bmp) }
                    rerenderPhotoPreview(context)
                } else {
                    _state.update {
                        it.copy(statusMessage = "Opened \"${record.title}\". Re-select the photo if system permissions expired.")
                    }
                }
            }
        }
    }

    override fun onCleared() {
        VideoExportEngine.cancelActiveExport()
        super.onCleared()
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
