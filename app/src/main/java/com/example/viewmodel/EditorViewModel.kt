package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomTransformPreset
import com.example.data.HistoryEntry
import com.example.data.LocalProjectRecord
import com.example.data.ProjectXmlCodec
import com.example.data.TimelineTimeMachineStore
import com.example.engine.KeyframeEngine
import com.example.engine.MotionTrackerEngine
import com.example.engine.PhotoProcessingEngine
import com.example.engine.SnapGuideResult
import com.example.engine.SpeedRampEngine
import com.example.engine.VideoExportEngine
import com.example.engine.VideoReverseEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.BlendModeType
import com.example.model.BuiltInFilter
import com.example.model.ColorGradeState
import com.example.model.CreativeTemplate
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
import com.example.model.ExportSettings
import com.example.model.ExportUiState
import com.example.model.KeyframePoint
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.MaskItem
import com.example.model.MaskKeyframe
import com.example.model.MaskShape
import com.example.model.MaskType
import com.example.model.ShapeKind
import com.example.model.SpeedRampPoint
import com.example.model.StudioLayer
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextOverlayLayer
import com.example.model.TextScriptFont
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class EditorSnapshot(
    val clips: List<VideoClipItem>,
    val selectedClipId: String?,
    val grade: ColorGradeState,
    val aspectRatio: AspectRatioOption,
    val customCanvas: CustomCanvasSize,
    val textLayers: List<TextOverlayLayer>,
    val layers: List<StudioLayer>,
    val selectedLayerId: String?,
    val audioTracks: List<AudioTrackLayer>,
    val selectedAudioId: String?,
    val tracksMeta: TracksMeta,
    val photoRotation: Int,
    val photoFlipH: Boolean,
    val exportSettings: ExportSettings = ExportSettings(),
    val historyEntryId: String = "hist_${UUID.randomUUID()}",
    val historyLabel: String = "Edit Checkpoint",
    val historyCategory: String = "EDIT",
    val historyTimestampMs: Long = System.currentTimeMillis()
)

enum class TimelineTarget { VIDEO, AUDIO, LAYER }

data class EditorStudioUiState(
    val projectId: String? = null,
    val projectTitle: String = "Untitled Edit",
    val projectType: String = "VIDEO",
    val clips: List<VideoClipItem> = emptyList(),
    val selectedClipId: String? = null,
    val grade: ColorGradeState = ColorGradeState(),
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val customCanvas: CustomCanvasSize = CustomCanvasSize(),
    val snapGuidesEnabled: Boolean = true,
    // Legacy text list kept synchronized with StudioLayers of type TEXT for Photo Studio & backward compatibility
    val textLayers: List<TextOverlayLayer> = emptyList(),
    // Unified independent multi-layer stack (Text, Image/PNG, Sticker, Shape, PiP)
    val layers: List<StudioLayer> = emptyList(),
    val selectedLayerId: String? = null,
    val clipboardKeyframe: LayerKeyframe? = null,
    val audioTracks: List<AudioTrackLayer> = emptyList(),
    val selectedAudioId: String? = null,
    val activeTimelineTarget: TimelineTarget = TimelineTarget.VIDEO,
    val keyframes: List<KeyframePoint> = emptyList(),
    val tracksMeta: TracksMeta = TracksMeta(),
    val playheadMs: Long = 0L,
    val pendingSeekMs: Long? = null,
    val playing: Boolean = false,
    val timelineZoom: Float = 1f,
    val isReversingClip: Boolean = false,
    val reverseProgressPercent: Int = 0,
    val reverseStage: String = "",
    val isTrackingMotion: Boolean = false,
    val trackingProgress: Float = 0f,
    val trackingStatus: String? = null,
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
    // Undo / Redo, Time Machine & UX indicators
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val timeMachineEntries: List<HistoryEntry> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val isImportingMedia: Boolean = false,
    val importProgressCurrent: Int = 0,
    val importProgressTotal: Int = 0,
    val importProgressLabel: String = "",
    val lastSavedAtMs: Long? = null,
    // Export
    val exportSettings: ExportSettings = ExportSettings(),
    val exportState: ExportUiState = ExportUiState.Idle,
    val statusMessage: String? = null
) {
    val totalDurationMs: Long
        get() {
            val clipsEnd = clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            val layersEnd = layers.maxOfOrNull { it.endMs } ?: 0L
            val audioEnd = audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            return maxOf(clipsEnd, layersEnd, audioEnd).coerceAtLeast(0L)
        }

    val selectedClip: VideoClipItem?
        get() = clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()

    val activeV1ClipAtPlayhead: VideoClipItem?
        get() = clips
            .filter { it.trackIndex == 0 && playheadMs >= it.startOffsetMs && playheadMs < it.startOffsetMs + it.trimmedDurationMs }
            .maxByOrNull { it.zIndex }

    val activeV2ClipAtPlayhead: VideoClipItem?
        get() = clips
            .filter { it.trackIndex >= 1 && playheadMs >= it.startOffsetMs && playheadMs < it.startOffsetMs + it.trimmedDurationMs }
            .maxByOrNull { it.zIndex }

    val activeVideoClipAtPlayhead: VideoClipItem?
        get() = activeV2ClipAtPlayhead
            ?: activeV1ClipAtPlayhead
            ?: selectedClip

    val selectedLayer: StudioLayer?
        get() = layers.firstOrNull { it.id == selectedLayerId }

    val selectedAudioTrack: AudioTrackLayer?
        get() = audioTracks.firstOrNull { it.id == selectedAudioId } ?: audioTracks.firstOrNull()
}

class EditorViewModel : ViewModel() {
    private val _state = MutableStateFlow(EditorStudioUiState())
    val state: StateFlow<EditorStudioUiState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private var reverseJob: Job? = null
    private var trackingJob: Job? = null

    private var timeMachineStore: TimelineTimeMachineStore? = null

    fun attachTimeMachineStore(store: TimelineTimeMachineStore) {
        timeMachineStore = store
        val pid = _state.value.projectId
        if (!pid.isNullOrBlank()) {
            hydrateHistoryEntries(pid)
        }
    }

    private fun captureSnapshot(
        s: EditorStudioUiState,
        label: String = "Edit Checkpoint",
        category: String = "EDIT"
    ): EditorSnapshot = EditorSnapshot(
        clips = s.clips,
        selectedClipId = s.selectedClipId,
        grade = s.grade,
        aspectRatio = s.aspectRatio,
        customCanvas = s.customCanvas,
        textLayers = s.textLayers,
        layers = s.layers,
        selectedLayerId = s.selectedLayerId,
        audioTracks = s.audioTracks,
        selectedAudioId = s.selectedAudioId,
        tracksMeta = s.tracksMeta,
        photoRotation = s.photoRotation,
        photoFlipH = s.photoFlipH,
        exportSettings = s.exportSettings,
        historyEntryId = "hist_${UUID.randomUUID()}",
        historyLabel = label,
        historyCategory = category,
        historyTimestampMs = System.currentTimeMillis()
    )

    private fun buildHistoryEntryFromState(
        s: EditorStudioUiState,
        snap: EditorSnapshot
    ): HistoryEntry {
        val pid = s.projectId?.takeIf { it.isNotBlank() } ?: "draft_session"
        return HistoryEntry(
            id = snap.historyEntryId,
            projectId = pid,
            label = snap.historyLabel,
            category = snap.historyCategory,
            timestampMs = snap.historyTimestampMs,
            clipCount = snap.clips.size,
            layerCount = snap.layers.size,
            audioCount = snap.audioTracks.size,
            durationMs = maxOf(
                snap.clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L,
                snap.layers.maxOfOrNull { it.endMs } ?: 0L,
                snap.audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            ),
            aspectRatioLabel = snap.aspectRatio.label,
            gradePreset = snap.grade.presetName,
            snapshot = buildLocalProjectRecordFromSnapshot(pid, s, snap)
        )
    }

    private fun buildLocalProjectRecordFromSnapshot(
        pid: String,
        s: EditorStudioUiState,
        snap: EditorSnapshot
    ): LocalProjectRecord {
        return LocalProjectRecord(
            id = pid,
            title = s.projectTitle.trim().ifBlank { "Untitled Edit" },
            projectType = s.projectType,
            aspectRatio = snap.aspectRatio.label,
            durationMs = maxOf(
                snap.clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L,
                snap.layers.maxOfOrNull { it.endMs } ?: 0L,
                snap.audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            ),
            clipCount = snap.clips.size.toLong(),
            mediaUri = snap.clips.firstOrNull { it.id == snap.selectedClipId }?.uri?.toString()
                ?: snap.clips.firstOrNull()?.uri?.toString()
                ?: s.photoUri?.toString().orEmpty(),
            accentHex = if (s.projectType == "PHOTO") "#67DCEB" else "#A78BFA",
            adjustmentsSummary = snap.grade.summary(),
            watermarkEnabled = snap.exportSettings.includeCreatorWatermark,
            clips = snap.clips,
            grade = snap.grade,
            textLayers = snap.textLayers,
            audioTracks = snap.audioTracks,
            keyframes = s.keyframes,
            photoUri = s.photoUri?.toString().orEmpty(),
            photoRotation = snap.photoRotation,
            photoFlipH = snap.photoFlipH,
            pipOverlayUri = s.pipOverlayUri?.toString().orEmpty(),
            selectedSticker = s.selectedSticker,
            removeVideoAudio = s.removeVideoAudio,
            exportSettings = snap.exportSettings,
            layers = snap.layers,
            tracksMeta = snap.tracksMeta,
            customCanvas = snap.customCanvas
        )
    }

    private fun pushUndoSnapshot(label: String = "Edit Checkpoint", category: String = "EDIT") {
        val current = _state.value
        val snap = captureSnapshot(current, label = label, category = category)
        undoStack.addLast(snap)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        val entry = buildHistoryEntryFromState(current, snap)
        val mergedHistory = (listOf(entry) + current.timeMachineEntries.filterNot { it.id == entry.id })
            .take(TimelineTimeMachineStore.MAX_ENTRIES_PER_PROJECT)
        val store = timeMachineStore
        if (store != null && !current.projectId.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { store.appendEntry(entry) }
            }
        }
        _state.update {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                hasUnsavedChanges = true,
                timeMachineEntries = mergedHistory
            )
        }
    }

    /** Public labeled checkpoint helper for Timeline Time Machine and manual save points. */
    fun recordTimeMachineCheckpoint(
        label: String,
        category: String = "MANUAL",
        persistImmediately: Boolean = true
    ): HistoryEntry {
        val cur = _state.value
        val resolvedProjectId = cur.projectId?.takeIf { it.isNotBlank() } ?: "local_${UUID.randomUUID()}"
        if (cur.projectId != resolvedProjectId) {
            _state.update { it.copy(projectId = resolvedProjectId) }
        }
        val stateWithId = _state.value
        val snap = captureSnapshot(stateWithId, label = label.trim().ifBlank { "Manual Checkpoint" }, category = category)
        undoStack.addLast(snap)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        val entry = buildHistoryEntryFromState(stateWithId, snap)
        val merged = (listOf(entry) + stateWithId.timeMachineEntries.filterNot { it.id == entry.id })
            .take(TimelineTimeMachineStore.MAX_ENTRIES_PER_PROJECT)
        if (persistImmediately) {
            runCatching { timeMachineStore?.appendEntry(entry) }
        }
        _state.update {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = false,
                timeMachineEntries = merged,
                statusMessage = "Saved checkpoint: ${entry.label}"
            )
        }
        return entry
    }

    fun hydrateHistoryEntries(projectId: String) {
        val store = timeMachineStore ?: return
        val loaded = runCatching { store.listEntries(projectId) }.getOrDefault(emptyList())
        _state.update { it.copy(timeMachineEntries = loaded) }
    }

    /**
     * Safely restores a Timeline Time Machine entry by ID.
     * Pushes the current state onto the undo stack first so restoring is itself 100% undoable.
     */
    fun restoreHistoryEntry(entryId: String, context: Context? = null): Boolean {
        val current = _state.value
        val entry = current.timeMachineEntries.firstOrNull { it.id == entryId } ?: run {
            _state.update { it.copy(statusMessage = "History entry could not be found.") }
            return false
        }
        val inMemorySnap = undoStack.firstOrNull { it.historyEntryId == entryId }
            ?: redoStack.firstOrNull { it.historyEntryId == entryId }
        val persistedSnap = entry.snapshot

        if (inMemorySnap == null && persistedSnap == null) {
            _state.update { it.copy(statusMessage = "This checkpoint is corrupted or missing snapshot data.") }
            return false
        }

        // Save active state first so the user can always Undo back from a Time Machine jump.
        pushUndoSnapshot(label = "Before Restoring \"${entry.label.take(24)}\"", category = "RESTORE")

        if (inMemorySnap != null) {
            _state.update {
                it.copy(
                    clips = inMemorySnap.clips,
                    selectedClipId = inMemorySnap.selectedClipId ?: inMemorySnap.clips.firstOrNull()?.id,
                    grade = inMemorySnap.grade,
                    aspectRatio = inMemorySnap.aspectRatio,
                    customCanvas = inMemorySnap.customCanvas,
                    textLayers = inMemorySnap.textLayers,
                    layers = inMemorySnap.layers,
                    selectedLayerId = inMemorySnap.selectedLayerId ?: inMemorySnap.layers.lastOrNull()?.id,
                    audioTracks = inMemorySnap.audioTracks,
                    selectedAudioId = inMemorySnap.selectedAudioId ?: inMemorySnap.audioTracks.firstOrNull()?.id,
                    tracksMeta = inMemorySnap.tracksMeta,
                    photoRotation = inMemorySnap.photoRotation,
                    photoFlipH = inMemorySnap.photoFlipH,
                    exportSettings = inMemorySnap.exportSettings,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = true,
                    statusMessage = "Restored \"${entry.label}\" (Undo available)"
                )
            }
        } else if (persistedSnap != null) {
            val parsedRatio = AspectRatioOption.entries.firstOrNull { it.label == persistedSnap.aspectRatio }
                ?: AspectRatioOption.PORTRAIT_9_16
            _state.update {
                it.copy(
                    clips = persistedSnap.clips,
                    selectedClipId = persistedSnap.clips.firstOrNull()?.id,
                    grade = persistedSnap.grade,
                    aspectRatio = parsedRatio,
                    customCanvas = persistedSnap.customCanvas,
                    textLayers = persistedSnap.textLayers.ifEmpty { syncLegacyTextLayers(persistedSnap.layers) },
                    layers = persistedSnap.layers,
                    selectedLayerId = persistedSnap.layers.lastOrNull()?.id,
                    audioTracks = persistedSnap.audioTracks,
                    selectedAudioId = persistedSnap.audioTracks.firstOrNull()?.id,
                    tracksMeta = persistedSnap.tracksMeta,
                    photoRotation = persistedSnap.photoRotation,
                    photoFlipH = persistedSnap.photoFlipH,
                    exportSettings = persistedSnap.exportSettings,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = true,
                    statusMessage = "Restored \"${entry.label}\" (Undo available)"
                )
            }
        }
        if (context != null) rerenderPhotoPreview(context)
        return true
    }

    fun deleteHistoryEntry(entryId: String) {
        val pid = _state.value.projectId
        if (!pid.isNullOrBlank()) {
            runCatching { timeMachineStore?.deleteEntry(pid, entryId) }
        }
        _state.update { cur ->
            cur.copy(
                timeMachineEntries = cur.timeMachineEntries.filterNot { it.id == entryId },
                statusMessage = "Removed history checkpoint"
            )
        }
    }

    fun clearProjectHistory() {
        val pid = _state.value.projectId
        if (!pid.isNullOrBlank()) {
            runCatching { timeMachineStore?.clearProjectHistory(pid) }
        }
        _state.update {
            it.copy(
                timeMachineEntries = emptyList(),
                statusMessage = "Cleared Time Machine history"
            )
        }
    }

    /** Marks the active project as saved on device (resets the unsaved-changes badge). */
    fun markProjectSaved(timestampMs: Long = System.currentTimeMillis(), message: String? = null) {
        _state.update {
            it.copy(
                hasUnsavedChanges = false,
                lastSavedAtMs = timestampMs,
                statusMessage = message ?: it.statusMessage
            )
        }
    }

    /** Applies user-configured workspace defaults (snap guides, zoom, export defaults) when no edit overrides them. */
    fun applyStudioPreferences(
        snapGuides: Boolean,
        timelineZoom: Float,
        resolutionHeight: Int,
        fps: Int,
        videoCodec: String,
        videoBitrateMbps: Int,
        watermarkEnabled: Boolean
    ) {
        _state.update { cur ->
            val updatedExport = cur.exportSettings.copy(
                resolutionHeight = if (cur.hasUnsavedChanges) cur.exportSettings.resolutionHeight else resolutionHeight,
                fps = if (cur.hasUnsavedChanges) cur.exportSettings.fps else fps,
                videoCodec = if (cur.hasUnsavedChanges) cur.exportSettings.videoCodec else videoCodec,
                videoBitrateMbps = if (cur.hasUnsavedChanges) cur.exportSettings.videoBitrateMbps else videoBitrateMbps.coerceIn(2, 30),
                includeCreatorWatermark = watermarkEnabled
            )
            cur.copy(
                snapGuidesEnabled = if (cur.hasUnsavedChanges) cur.snapGuidesEnabled else snapGuides,
                timelineZoom = if (cur.hasUnsavedChanges) cur.timelineZoom else timelineZoom.coerceIn(0.5f, 3f),
                exportSettings = updatedExport
            )
        }
    }

    /** Public checkpoint hook for continuous gestures (canvas drag, resize, rotate, timeline trim/move). */
    fun recordUndoCheckpoint() {
        pushUndoSnapshot()
    }

    private fun syncLegacyTextLayers(layers: List<StudioLayer>): List<TextOverlayLayer> {
        return layers.filter { it.type == LayerType.TEXT && it.visible }.sortedBy { it.zIndex }.map { it.toTextOverlayLayer() }
    }

    private fun nextZIndex(layers: List<StudioLayer>): Int = (layers.maxOfOrNull { it.zIndex } ?: -1) + 1

    fun undo(context: Context? = null) {
        if (undoStack.isEmpty()) return
        redoStack.addLast(captureSnapshot(_state.value))
        val prev = undoStack.removeLast()
        _state.update {
            it.copy(
                clips = prev.clips,
                selectedClipId = prev.selectedClipId ?: prev.clips.firstOrNull()?.id,
                grade = prev.grade,
                aspectRatio = prev.aspectRatio,
                customCanvas = prev.customCanvas,
                textLayers = prev.textLayers,
                layers = prev.layers,
                selectedLayerId = prev.selectedLayerId ?: prev.layers.lastOrNull()?.id,
                audioTracks = prev.audioTracks,
                selectedAudioId = prev.selectedAudioId ?: prev.audioTracks.firstOrNull()?.id,
                tracksMeta = prev.tracksMeta,
                photoRotation = prev.photoRotation,
                photoFlipH = prev.photoFlipH,
                exportSettings = prev.exportSettings,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Undid last change"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun redo(context: Context? = null) {
        if (redoStack.isEmpty()) return
        undoStack.addLast(captureSnapshot(_state.value))
        val next = redoStack.removeLast()
        _state.update {
            it.copy(
                clips = next.clips,
                selectedClipId = next.selectedClipId ?: next.clips.firstOrNull()?.id,
                grade = next.grade,
                aspectRatio = next.aspectRatio,
                customCanvas = next.customCanvas,
                textLayers = next.textLayers,
                layers = next.layers,
                selectedLayerId = next.selectedLayerId ?: next.layers.lastOrNull()?.id,
                audioTracks = next.audioTracks,
                selectedAudioId = next.selectedAudioId ?: next.audioTracks.firstOrNull()?.id,
                tracksMeta = next.tracksMeta,
                photoRotation = next.photoRotation,
                photoFlipH = next.photoFlipH,
                exportSettings = next.exportSettings,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusMessage = "Redid change"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun postStatusMessage(message: String) {
        _state.update { it.copy(statusMessage = message) }
    }

    fun setProjectTitle(title: String) {
        _state.update { it.copy(projectTitle = title.take(100)) }
    }

    fun setProjectMode(type: String) {
        _state.update { it.copy(projectType = if (type == "PHOTO") "PHOTO" else "VIDEO") }
    }

    // ────────────── Multi-Layer Management ──────────────

    fun selectLayer(layerId: String?) {
        _state.update {
            it.copy(
                selectedLayerId = layerId,
                activeTimelineTarget = if (layerId != null) TimelineTarget.LAYER else it.activeTimelineTarget
            )
        }
    }

    fun addStudioLayer(layer: StudioLayer, context: Context? = null) {
        pushUndoSnapshot()
        _state.update { s ->
            val maxDur = s.totalDurationMs.coerceAtLeast(10_000L)
            val newLayer = layer.copy(
                zIndex = nextZIndex(s.layers),
                startMs = s.playheadMs.coerceIn(0L, maxDur),
                endMs = (s.playheadMs + 6_000L).coerceAtLeast(s.playheadMs + 1_000L).coerceAtMost(maxOf(maxDur, s.playheadMs + 6_000L))
            )
            val updated = s.layers + newLayer
            s.copy(
                layers = updated,
                textLayers = syncLegacyTextLayers(updated),
                selectedLayerId = newLayer.id,
                activeTimelineTarget = TimelineTarget.LAYER,
                statusMessage = "Added ${newLayer.type.label}: ${newLayer.name}"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun addImageOverlayLayer(uri: Uri, label: String = "Image Overlay") {
        addStudioLayer(
            StudioLayer(
                name = label,
                type = LayerType.IMAGE,
                imageUri = uri,
                posX = 0.5f,
                posY = 0.5f,
                widthFraction = 0.42f,
                heightFraction = 0.28f
            )
        )
    }

    fun addStickerLayer(stickerText: String) {
        val isEmoji = stickerText.length <= 4 && stickerText.any { it.code > 255 }
        addStudioLayer(
            StudioLayer(
                name = stickerText.take(16),
                type = LayerType.STICKER,
                stickerText = stickerText,
                posX = 0.5f,
                posY = 0.35f,
                fontSizeSp = if (isEmoji) 44f else 22f,
                backgroundPill = !isEmoji,
                strokeWidthDp = if (isEmoji) 0f else 1.5f,
                strokeColorHex = 0xFFFFFFFF
            )
        )
    }

    fun addCustomEmojiStickerLayer(asset: com.example.data.CustomEmojiAsset) {
        val localUri = asset.filePath.takeIf { it.isNotBlank() && java.io.File(it).exists() }?.let {
            Uri.fromFile(java.io.File(it))
        }
        val glyphFallback = asset.unicodeGlyph.ifBlank { asset.name }
        addStudioLayer(
            StudioLayer(
                name = asset.name.take(18),
                type = LayerType.STICKER,
                stickerText = glyphFallback,
                imageUri = localUri,
                posX = 0.5f,
                posY = 0.36f,
                fontSizeSp = if (localUri != null) 56f else 44f,
                backgroundPill = localUri == null && asset.unicodeGlyph.isBlank(),
                strokeWidthDp = 0f,
                strokeColorHex = 0xFFFFFFFF
            )
        )
    }

    fun addIosEmojiStickerLayer(context: Context, entry: com.example.data.IosEmojiEntry) {
        val pngFile = com.example.engine.IosStyleEmojiRenderer.exportToLocalPng(context, entry, 192)
        addStudioLayer(
            StudioLayer(
                name = entry.name.take(18),
                type = LayerType.STICKER,
                stickerText = entry.unicodeGlyph,
                imageUri = Uri.fromFile(pngFile),
                posX = 0.5f,
                posY = 0.36f,
                fontSizeSp = 56f,
                backgroundPill = false,
                strokeWidthDp = 0f,
                emojiStyle = "IOS_INSPIRED"
            )
        )
    }

    fun addShapeLayer(kind: ShapeKind, colorHex: Long = 0xFFA78BFA) {
        addStudioLayer(
            StudioLayer(
                name = kind.label,
                type = LayerType.SHAPE,
                shapeKind = kind,
                colorHex = colorHex,
                gradientEndHex = if (kind == ShapeKind.ARROW || kind == ShapeKind.PILL) 0xFF67DCEB else null,
                widthFraction = if (kind == ShapeKind.LINE) 0.6f else 0.3f,
                heightFraction = if (kind == ShapeKind.LINE) 0.04f else 0.16f,
                posX = 0.5f,
                posY = 0.5f,
                strokeWidthDp = if (kind == ShapeKind.FRAME) 4f else 0f
            )
        )
    }

    fun updateLayer(layerId: String, recordUndo: Boolean = false, context: Context? = null, transform: (StudioLayer) -> StudioLayer) {
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        if (recordUndo) pushUndoSnapshot()
        _state.update { s ->
            val updated = s.layers.map { l -> if (l.id == target.id) transform(l) else l }
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated))
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun moveSelectedLayerBy(deltaX: Float, deltaY: Float, snapEnabled: Boolean = _state.value.snapGuidesEnabled): SnapGuideResult {
        val layer = _state.value.selectedLayer ?: return SnapGuideResult(0.5f, 0.5f)
        if (layer.locked) return SnapGuideResult(layer.posX, layer.posY)
        val groupId = layer.groupId
        val targetRawX = (layer.posX + deltaX).coerceIn(-0.45f, 1.45f)
        val targetRawY = (layer.posY + deltaY).coerceIn(-0.45f, 1.45f)
        val snap = KeyframeEngine.applySnapGuides(targetRawX, targetRawY, snapEnabled)
        val dx = snap.posX - layer.posX
        val dy = snap.posY - layer.posY
        _state.update { s ->
            val updated = s.layers.map { l ->
                if (l.id == layer.id || (groupId != null && l.groupId == groupId && !l.locked)) {
                    l.copy(
                        posX = (l.posX + dx).coerceIn(-0.45f, 1.45f),
                        posY = (l.posY + dy).coerceIn(-0.45f, 1.45f)
                    )
                } else l
            }
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated))
        }
        return snap
    }

    fun moveLayerTiming(layerId: String, deltaMs: Long) {
        if (_state.value.tracksMeta.overlayLocked) return
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        if (target.locked) return
        val dur = (target.endMs - target.startMs).coerceAtLeast(300L)
        val newStart = (target.startMs + deltaMs).coerceAtLeast(0L)
        val shift = newStart - target.startMs
        if (shift == 0L) return
        _state.update { s ->
            val updated = s.layers.map { l ->
                if (l.id == layerId) {
                    l.copy(
                        startMs = newStart,
                        endMs = newStart + dur,
                        keyframes = l.keyframes.map { k -> k.copy(timeMs = (k.timeMs + shift).coerceAtLeast(newStart)) }
                    )
                } else l
            }
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated))
        }
    }

    fun trimLayerTiming(layerId: String, newStartMs: Long, newEndMs: Long) {
        if (_state.value.tracksMeta.overlayLocked) return
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        if (target.locked) return
        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = newEndMs.coerceAtLeast(safeStart + 350L)
        _state.update { s ->
            val updated = s.layers.map { l ->
                if (l.id == layerId) {
                    l.copy(
                        startMs = safeStart,
                        endMs = safeEnd,
                        keyframes = l.keyframes.map { k -> k.copy(timeMs = k.timeMs.coerceIn(safeStart, safeEnd)) }
                    )
                } else l
            }
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated))
        }
    }

    fun transformSelectedLayerGesture(zoomDelta: Float, rotateDeltaDeg: Float, panX: Float, panY: Float) {
        val layer = _state.value.selectedLayer ?: return
        if (layer.locked) return
        val groupId = layer.groupId
        val snap = KeyframeEngine.applySnapGuides(layer.posX + panX, layer.posY + panY, _state.value.snapGuidesEnabled)
        val dx = snap.posX - layer.posX
        val dy = snap.posY - layer.posY
        _state.update { s ->
            val updated = s.layers.map { l ->
                if (l.id == layer.id || (groupId != null && l.groupId == groupId && !l.locked)) {
                    l.copy(
                        posX = l.posX + dx,
                        posY = l.posY + dy,
                        scale = (l.scale * zoomDelta).coerceIn(0.15f, 5f),
                        rotationDegrees = (l.rotationDegrees + rotateDeltaDeg) % 360f
                    )
                } else l
            }
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated))
        }
    }

    fun duplicateLayer(layerId: String) {
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        pushUndoSnapshot()
        val copy = target.copy(
            id = UUID.randomUUID().toString(),
            name = "${target.name} Copy",
            posX = target.posX + 0.04f,
            posY = target.posY + 0.04f,
            zIndex = nextZIndex(_state.value.layers),
            locked = false
        )
        _state.update { s ->
            val updated = s.layers + copy
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated), selectedLayerId = copy.id, statusMessage = "Duplicated ${target.name}")
        }
    }

    fun deleteLayer(layerId: String) {
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        pushUndoSnapshot()
        _state.update { s ->
            val updated = s.layers.filterNot { it.id == layerId }
            val nextSel = if (s.selectedLayerId == layerId) updated.lastOrNull()?.id else s.selectedLayerId
            s.copy(layers = updated, textLayers = syncLegacyTextLayers(updated), selectedLayerId = nextSel, statusMessage = "Deleted ${target.name}")
        }
    }

    fun moveLayerZOrder(layerId: String, bringForward: Boolean) {
        val sorted = _state.value.layers.sortedBy { it.zIndex }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == layerId }
        if (idx == -1) return
        val swapIdx = if (bringForward) idx + 1 else idx - 1
        if (swapIdx !in sorted.indices) return
        pushUndoSnapshot()
        val tmp = sorted[idx]
        sorted[idx] = sorted[swapIdx]
        sorted[swapIdx] = tmp
        val normalized = sorted.mapIndexed { i, l -> l.copy(zIndex = i) }
        _state.update { s -> s.copy(layers = normalized, textLayers = syncLegacyTextLayers(normalized)) }
    }

    fun toggleGroupWithPrevious(layerId: String) {
        val sorted = _state.value.layers.sortedBy { it.zIndex }
        val idx = sorted.indexOfFirst { it.id == layerId }
        if (idx == -1) return
        val target = sorted[idx]
        pushUndoSnapshot()
        if (target.groupId != null) {
            updateLayer(layerId) { it.copy(groupId = null) }
            _state.update { it.copy(statusMessage = "Ungrouped ${target.name}") }
        } else if (idx > 0) {
            val prev = sorted[idx - 1]
            val gid = prev.groupId ?: "grp_${UUID.randomUUID().toString().take(6)}"
            _state.update { s ->
                val updated = s.layers.map { l ->
                    if (l.id == target.id || l.id == prev.id) l.copy(groupId = gid) else l
                }
                s.copy(layers = updated, statusMessage = "Grouped ${prev.name} + ${target.name}")
            }
        }
    }

    fun centerSelectedLayer() {
        val layer = _state.value.selectedLayer ?: return
        if (layer.locked) return
        updateLayer(layer.id, recordUndo = true) { it.copy(posX = 0.5f, posY = 0.5f) }
    }

    fun toggleSnapGuides() {
        _state.update { it.copy(snapGuidesEnabled = !it.snapGuidesEnabled) }
    }

    fun setSnapGuidesEnabled(enabled: Boolean) {
        _state.update { it.copy(snapGuidesEnabled = enabled) }
    }

    fun setCustomCanvasSize(width: Int, height: Int, enabled: Boolean) {
        pushUndoSnapshot()
        _state.update {
            it.copy(
                customCanvas = CustomCanvasSize(width.coerceIn(240, 3840), height.coerceIn(240, 3840), enabled),
                statusMessage = if (enabled) "Custom canvas ${width}×${height}" else "Using preset ${it.aspectRatio.label}"
            )
        }
    }

    // ────────────── Keyframe Animation Engine ──────────────

    fun addOrUpdateKeyframeOnSelectedLayer(easing: EasingType = EasingType.EASE_IN_OUT) {
        val layer = _state.value.selectedLayer ?: run {
            addKeyframeAtCurrentTime()
            return
        }
        val t = _state.value.playheadMs.coerceIn(layer.startMs, maxOf(layer.startMs, layer.endMs))
        pushUndoSnapshot()
        val existing = layer.keyframes.firstOrNull { kotlin.math.abs(it.timeMs - t) < 120L }
        val newKf = LayerKeyframe(
            id = existing?.id ?: UUID.randomUUID().toString(),
            timeMs = t,
            posX = layer.posX,
            posY = layer.posY,
            scale = layer.scale,
            rotationDegrees = layer.rotationDegrees,
            opacity = layer.opacity,
            easing = easing
        )
        updateLayer(layer.id) { l ->
            val updated = (l.keyframes.filterNot { it.id == newKf.id } + newKf).sortedBy { it.timeMs }
            l.copy(keyframes = updated)
        }
        _state.update { it.copy(statusMessage = "Keyframe set at ${formatDuration(t)} on ${layer.name}") }
    }

    fun updateKeyframeEasing(layerId: String, keyframeId: String, easing: EasingType, bx1: Float, by1: Float, bx2: Float, by2: Float) {
        updateLayer(layerId) { l ->
            l.copy(
                keyframes = l.keyframes.map { k ->
                    if (k.id == keyframeId) {
                        k.copy(
                            easing = easing,
                            bezierX1 = bx1.coerceIn(0f, 1f),
                            bezierY1 = by1.coerceIn(-0.4f, 1.4f),
                            bezierX2 = bx2.coerceIn(0f, 1f),
                            bezierY2 = by2.coerceIn(-0.4f, 1.4f)
                        )
                    } else k
                }
            )
        }
    }

    fun updateKeyframeProperties(
        layerId: String,
        keyframeId: String,
        timeMs: Long? = null,
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDegrees: Float? = null,
        opacity: Float? = null,
        recordUndo: Boolean = false
    ) {
        updateLayer(layerId, recordUndo = recordUndo) { l ->
            val updated = l.keyframes.map { k ->
                if (k.id == keyframeId) {
                    k.copy(
                        timeMs = (timeMs ?: k.timeMs).coerceIn(l.startMs, l.endMs.coerceAtLeast(l.startMs + 250L)),
                        posX = (posX ?: k.posX).coerceIn(-0.5f, 1.5f),
                        posY = (posY ?: k.posY).coerceIn(-0.5f, 1.5f),
                        scale = (scale ?: k.scale).coerceIn(0.15f, 5f),
                        rotationDegrees = ((rotationDegrees ?: k.rotationDegrees) % 360f),
                        opacity = (opacity ?: k.opacity).coerceIn(0f, 1f)
                    )
                } else k
            }.sortedBy { it.timeMs }
            l.copy(keyframes = updated)
        }
    }

    fun toggleLayerFlip(layerId: String, horizontal: Boolean) {
        updateLayer(layerId, recordUndo = true) { l ->
            if (horizontal) l.copy(flipHorizontal = !l.flipHorizontal) else l.copy(flipVertical = !l.flipVertical)
        }
    }

    fun resetLayerTransform(layerId: String) {
        updateLayer(layerId, recordUndo = true) { l ->
            l.copy(
                posX = 0.5f,
                posY = 0.5f,
                scale = 1f,
                rotationDegrees = 0f,
                opacity = 1f,
                anchorX = 0.5f,
                anchorY = 0.5f,
                flipHorizontal = false,
                flipVertical = false
            )
        }
    }

    fun copyKeyframe(kf: LayerKeyframe) {
        _state.update { it.copy(clipboardKeyframe = kf, statusMessage = "Copied keyframe from ${formatDuration(kf.timeMs)}") }
    }

    fun pasteKeyframeAtPlayhead(layerId: String) {
        val clip = _state.value.clipboardKeyframe ?: return
        val t = _state.value.playheadMs
        pushUndoSnapshot()
        val pasted = KeyframeEngine.copyKeyframeToTime(clip, t, UUID.randomUUID().toString())
        updateLayer(layerId) { l ->
            val updated = (l.keyframes.filterNot { kotlin.math.abs(it.timeMs - t) < 100L } + pasted).sortedBy { it.timeMs }
            l.copy(keyframes = updated)
        }
        _state.update { it.copy(statusMessage = "Pasted keyframe at ${formatDuration(t)}") }
    }

    fun deleteKeyframe(layerId: String, keyframeId: String) {
        pushUndoSnapshot()
        updateLayer(layerId) { l -> l.copy(keyframes = l.keyframes.filterNot { it.id == keyframeId }) }
    }

    // ────────────── Tracks Meta & Timeline ──────────────

    fun updateTracksMeta(transform: (TracksMeta) -> TracksMeta) {
        _state.update { it.copy(tracksMeta = transform(it.tracksMeta)) }
    }

    fun setTimelineZoom(zoom: Float) {
        _state.update { it.copy(timelineZoom = zoom.coerceIn(0.5f, 4f)) }
    }

    fun stepPlayheadByFrames(frames: Int) {
        val fps = _state.value.exportSettings.fps.coerceIn(24, 60)
        val frameMs = (1000f / fps).toLong().coerceAtLeast(16L)
        seekPlayheadTo(_state.value.playheadMs + frames * frameMs)
    }

    fun seekPlayheadTo(ms: Long) {
        val clamped = ms.coerceIn(0L, _state.value.totalDurationMs.coerceAtLeast(1000L))
        _state.update { it.copy(playheadMs = clamped, pendingSeekMs = clamped) }
    }

    fun consumePendingSeek() {
        _state.update { it.copy(pendingSeekMs = null) }
    }

    fun importVideoUri(context: Context, uri: Uri) {
        importVideoUris(context, listOf(uri))
    }

    fun importVideoUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val total = uris.size
            val importedClips = mutableListOf<VideoClipItem>()
            val failedNames = mutableListOf<String>()
            var runningOffset = _state.value.clips.sumOf { it.trimmedDurationMs }
            val startIndex = _state.value.clips.size

            _state.update {
                it.copy(
                    isImportingMedia = true,
                    importProgressCurrent = 0,
                    importProgressTotal = total,
                    importProgressLabel = if (total == 1) "Reading clip metadata..." else "Preparing $total videos...",
                    statusMessage = null
                )
            }

            uris.forEachIndexed { idx, uri ->
                val displayName = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    queryDisplayName(context, uri).ifBlank { "Clip ${startIndex + importedClips.size + 1}" }
                }
                _state.update {
                    it.copy(
                        importProgressCurrent = idx + 1,
                        importProgressTotal = total,
                        importProgressLabel = "Importing ${idx + 1}/$total: ${displayName.take(26)}"
                    )
                }
                val probe = withContext(Dispatchers.IO) {
                    VideoExportEngine.probeVideoMetadata(context, uri)
                }
                probe.fold(
                    onSuccess = { meta ->
                        val cleanLabel = displayName.substringBeforeLast('.').take(28).ifBlank { "Clip ${startIndex + importedClips.size + 1}" }
                        val clip = VideoClipItem(
                            uri = uri,
                            label = cleanLabel,
                            originalDurationMs = meta.durationMs,
                            trimStartMs = 0L,
                            trimEndMs = meta.durationMs,
                            startOffsetMs = runningOffset,
                            rotationDegrees = 0
                        )
                        runningOffset += clip.trimmedDurationMs
                        importedClips.add(clip)
                    },
                    onFailure = {
                        failedNames.add(displayName.take(20))
                    }
                )
            }

            if (importedClips.isNotEmpty()) {
                pushUndoSnapshot()
            }
            val msg = when {
                importedClips.isEmpty() ->
                    "No videos imported. Unsupported or unreadable file(s): ${failedNames.joinToString(", ")}"
                failedNames.isEmpty() && importedClips.size == 1 ->
                    "Imported ${importedClips.first().label} (${formatDuration(importedClips.first().originalDurationMs)})"
                failedNames.isEmpty() ->
                    "Imported ${importedClips.size} videos (${formatDuration(importedClips.sumOf { it.trimmedDurationMs })} added)"
                else ->
                    "Imported ${importedClips.size} video(s); skipped ${failedNames.size} unsupported: ${failedNames.joinToString(", ")}"
            }
            _state.update {
                it.copy(
                    projectType = if (importedClips.isNotEmpty()) "VIDEO" else it.projectType,
                    clips = if (importedClips.isNotEmpty()) it.clips + importedClips else it.clips,
                    selectedClipId = importedClips.firstOrNull()?.id ?: it.selectedClipId,
                    isImportingMedia = false,
                    importProgressCurrent = 0,
                    importProgressTotal = 0,
                    importProgressLabel = "",
                    hasUnsavedChanges = it.hasUnsavedChanges || importedClips.isNotEmpty(),
                    statusMessage = msg
                )
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        var name = ""
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = cursor.getString(idx).orEmpty()
                }
            }
        }
        return name.ifBlank { uri.lastPathSegment?.substringAfterLast('/').orEmpty() }
    }

    private fun timelineSnapCandidates(excludeId: String): List<Long> {
        val s = _state.value
        val targets = mutableListOf<Long>(0L, s.playheadMs)
        s.clips.filter { it.id != excludeId }.forEach { c ->
            targets.add(c.startOffsetMs)
            targets.add(c.startOffsetMs + c.trimmedDurationMs)
        }
        s.audioTracks.filter { it.id != excludeId }.forEach { a ->
            targets.add(a.startOffsetMs)
            targets.add(a.startOffsetMs + a.trimmedDurationMs)
        }
        s.layers.filter { it.id != excludeId }.forEach { l ->
            targets.add(l.startMs)
            targets.add(l.endMs)
        }
        return targets
    }

    private fun snapTimelineRange(
        proposedStartMs: Long,
        durationMs: Long,
        excludeId: String,
        snapEnabled: Boolean,
        thresholdMs: Long
    ): Pair<Long, Long?> {
        val safeStart = proposedStartMs.coerceAtLeast(0L)
        if (!snapEnabled) return safeStart to null
        val candidates = timelineSnapCandidates(excludeId)
        var bestDist = thresholdMs + 1L
        var bestStart = safeStart
        var guideMs: Long? = null
        val proposedEnd = safeStart + durationMs

        for (target in candidates) {
            val dStart = kotlin.math.abs(safeStart - target)
            if (dStart < bestDist) {
                bestDist = dStart
                bestStart = target.coerceAtLeast(0L)
                guideMs = target
            }
            val dEnd = kotlin.math.abs(proposedEnd - target)
            if (dEnd < bestDist && target - durationMs >= 0L) {
                bestDist = dEnd
                bestStart = (target - durationMs).coerceAtLeast(0L)
                guideMs = target
            }
        }
        return bestStart to guideMs
    }

    private fun snapTimelinePoint(
        proposedMs: Long,
        excludeId: String,
        snapEnabled: Boolean,
        thresholdMs: Long
    ): Pair<Long, Long?> {
        val safeMs = proposedMs.coerceAtLeast(0L)
        if (!snapEnabled) return safeMs to null
        var bestDist = thresholdMs + 1L
        var bestVal = safeMs
        var guideMs: Long? = null
        for (target in timelineSnapCandidates(excludeId)) {
            val d = kotlin.math.abs(safeMs - target)
            if (d < bestDist) {
                bestDist = d
                bestVal = target
                guideMs = target
            }
        }
        return bestVal to guideMs
    }

    fun selectClip(clipId: String) {
        _state.update { it.copy(selectedClipId = clipId, activeTimelineTarget = TimelineTarget.VIDEO) }
    }

    fun updateSelectedClipTrim(startMs: Long, endMs: Long) {
        val target = _state.value.selectedClip ?: return
        trimVideoClipEdge(target.id, startMs, endMs, anchorRightEdge = false)
    }

    /**
     * Non-destructive video clip edge trimming.
     * - When [anchorRightEdge] is true (dragging left trim handle), shifts [VideoClipItem.startOffsetMs]
     *   by the trimmed duration delta so the clip's right edge stays locked in place on the timeline.
     * - Preserves originalDurationMs and original source URI so trimmed footage can be extended back out.
     */
    fun trimVideoClipEdge(
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long,
        anchorRightEdge: Boolean,
        snapEnabled: Boolean = false,
        thresholdMs: Long = 160L
    ): Long? {
        if (_state.value.tracksMeta.videoLocked) return null
        val target = _state.value.clips.firstOrNull { it.id == clipId } ?: return null
        if (target.locked) return null

        val minSourceSpan = 300L
        val safeOrig = target.originalDurationMs.coerceAtLeast(minSourceSpan)
        val rightEdgeTimelineMs = target.startOffsetMs + target.trimmedDurationMs
        var guideMs: Long? = null

        val updated = if (anchorRightEdge) {
            var candidateStart = newTrimStartMs.coerceIn(0L, (target.trimEndMs - minSourceSpan).coerceAtLeast(0L))
            if (snapEnabled) {
                val tentativeDur = ((target.trimEndMs - candidateStart) / target.speed.coerceIn(0.25f, 4f)).toLong()
                val tentativeTimelineStart = (rightEdgeTimelineMs - tentativeDur).coerceAtLeast(0L)
                val (snappedStart, guide) = snapTimelinePoint(tentativeTimelineStart, clipId, true, thresholdMs)
                if (guide != null) {
                    val snappedDur = (rightEdgeTimelineMs - snappedStart).coerceAtLeast(100L)
                    val snappedSourceStart = (target.trimEndMs - (snappedDur * target.speed).toLong())
                        .coerceIn(0L, (target.trimEndMs - minSourceSpan).coerceAtLeast(0L))
                    candidateStart = snappedSourceStart
                    guideMs = guide
                }
            }
            val newDur = ((target.trimEndMs - candidateStart) / target.speed.coerceIn(0.25f, 4f)).toLong()
            val newOffset = (rightEdgeTimelineMs - newDur).coerceAtLeast(0L)
            target.copy(trimStartMs = candidateStart, startOffsetMs = newOffset)
        } else {
            var candidateEnd = newTrimEndMs.coerceIn((target.trimStartMs + minSourceSpan).coerceAtMost(safeOrig), safeOrig)
            if (snapEnabled) {
                val tentativeDur = ((candidateEnd - target.trimStartMs) / target.speed.coerceIn(0.25f, 4f)).toLong()
                val tentativeEnd = target.startOffsetMs + tentativeDur
                val (snappedEnd, guide) = snapTimelinePoint(tentativeEnd, clipId, true, thresholdMs)
                if (guide != null) {
                    val snappedDur = (snappedEnd - target.startOffsetMs).coerceAtLeast(100L)
                    candidateEnd = (target.trimStartMs + (snappedDur * target.speed).toLong())
                        .coerceIn((target.trimStartMs + minSourceSpan).coerceAtMost(safeOrig), safeOrig)
                    guideMs = guide
                }
            }
            target.copy(trimEndMs = candidateEnd)
        }

        _state.update { s ->
            s.copy(
                clips = s.clips.map { if (it.id == clipId) updated else it },
                selectedClipId = clipId,
                activeTimelineTarget = TimelineTarget.VIDEO
            )
        }
        return guideMs
    }

    /**
     * Moves a video clip horizontally along the timeline and optionally between compatible
     * video tracks (0 = V1 Main, 1 = V2 Overlay/B-Roll). Returns snapped alignment guide ms if snapped.
     */
    fun moveVideoClipTiming(
        clipId: String,
        deltaMs: Long,
        targetTrackIndex: Int? = null,
        snapEnabled: Boolean = _state.value.snapGuidesEnabled,
        thresholdMs: Long = 180L
    ): Long? {
        if (_state.value.tracksMeta.videoLocked) return null
        val target = _state.value.clips.firstOrNull { it.id == clipId } ?: return null
        if (target.locked) return null

        val rawStart = (target.startOffsetMs + deltaMs).coerceAtLeast(0L)
        val (snappedStart, guideMs) = snapTimelineRange(rawStart, target.trimmedDurationMs, clipId, snapEnabled, thresholdMs)
        val nextTrack = targetTrackIndex?.coerceIn(0, 1) ?: target.trackIndex

        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == clipId) c.copy(startOffsetMs = snappedStart, trackIndex = nextTrack) else c
                },
                selectedClipId = clipId,
                activeTimelineTarget = TimelineTarget.VIDEO
            )
        }
        return guideMs
    }

    fun splitSelectedClipAtPlayheadOrMidpoint() {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return

        val clipStart = target.startOffsetMs
        val localPlayhead = ((_state.value.playheadMs - clipStart) * target.speed).toLong() + target.trimStartMs
        val splitPoint = if (localPlayhead in (target.trimStartMs + 300L)..(target.trimEndMs - 300L)) {
            localPlayhead
        } else {
            target.trimStartMs + (target.trimEndMs - target.trimStartMs) / 2L
        }

        if (splitPoint - target.trimStartMs < 300L || target.trimEndMs - splitPoint < 300L) {
            _state.update { it.copy(statusMessage = "Clip is too short to split further.") }
            return
        }
        pushUndoSnapshot()
        val firstHalf = target.copy(trimEndMs = splitPoint, label = "${target.label} A")
        val secondHalf = target.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = splitPoint,
            startOffsetMs = target.startOffsetMs + firstHalf.trimmedDurationMs,
            trackIndex = target.trackIndex,
            label = "${target.label} B"
        )
        _state.update { s ->
            val updated = s.clips.flatMap { c -> if (c.id == target.id) listOf(firstHalf, secondHalf) else listOf(c) }
            s.copy(
                clips = updated,
                selectedClipId = secondHalf.id,
                activeTimelineTarget = TimelineTarget.VIDEO,
                statusMessage = "Split clip at ${formatDuration(splitPoint)}"
            )
        }
    }

    fun splitSelectedClipAtMidpoint() = splitSelectedClipAtPlayheadOrMidpoint()

    fun splitLayerAtPlayhead(layerId: String) {
        if (_state.value.tracksMeta.overlayLocked) return
        val target = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        if (target.locked) return
        val playhead = _state.value.playheadMs
        val splitMs = if (playhead in (target.startMs + 350L)..(target.endMs - 350L)) {
            playhead
        } else {
            target.startMs + (target.endMs - target.startMs) / 2L
        }
        if (splitMs - target.startMs < 350L || target.endMs - splitMs < 350L) {
            _state.update { it.copy(statusMessage = "Layer is too short to split further.") }
            return
        }
        pushUndoSnapshot()
        val first = target.copy(
            name = "${target.name} A",
            endMs = splitMs,
            keyframes = target.keyframes.filter { it.timeMs <= splitMs }
        )
        val second = target.copy(
            id = UUID.randomUUID().toString(),
            name = "${target.name} B",
            startMs = splitMs,
            zIndex = nextZIndex(_state.value.layers),
            keyframes = target.keyframes.filter { it.timeMs >= splitMs }
        )
        _state.update { s ->
            val updated = s.layers.flatMap { if (it.id == target.id) listOf(first, second) else listOf(it) }
            s.copy(
                layers = updated,
                textLayers = syncLegacyTextLayers(updated),
                selectedLayerId = second.id,
                activeTimelineTarget = TimelineTarget.LAYER,
                statusMessage = "Split layer at ${formatDuration(splitMs)}"
            )
        }
    }

    fun splitActiveTimelineItemAtPlayhead() {
        val s = _state.value
        when (s.activeTimelineTarget) {
            TimelineTarget.VIDEO -> if (s.selectedClip != null) splitSelectedClipAtPlayheadOrMidpoint()
            TimelineTarget.AUDIO -> s.selectedAudioTrack?.let { splitAudioTrackAtPlayhead(it.id) }
            TimelineTarget.LAYER -> s.selectedLayer?.let { splitLayerAtPlayhead(it.id) }
        }
    }

    fun duplicateActiveTimelineItem() {
        val s = _state.value
        when (s.activeTimelineTarget) {
            TimelineTarget.VIDEO -> if (s.selectedClip != null) duplicateSelectedClip()
            TimelineTarget.AUDIO -> s.selectedAudioTrack?.let { target ->
                pushUndoSnapshot()
                val copy = target.copy(
                    id = UUID.randomUUID().toString(),
                    title = "${target.title} Copy",
                    startOffsetMs = target.startOffsetMs + target.trimmedDurationMs,
                    locked = false
                )
                _state.update { cur ->
                    cur.copy(
                        audioTracks = cur.audioTracks + copy,
                        selectedAudioId = copy.id,
                        activeTimelineTarget = TimelineTarget.AUDIO,
                        statusMessage = "Duplicated ${target.title}"
                    )
                }
            }
            TimelineTarget.LAYER -> s.selectedLayer?.let { duplicateLayer(it.id) }
        }
    }

    fun deleteActiveTimelineItem() {
        val s = _state.value
        when (s.activeTimelineTarget) {
            TimelineTarget.VIDEO -> if (s.selectedClip != null) deleteSelectedClip()
            TimelineTarget.AUDIO -> s.selectedAudioTrack?.let {
                if (!it.locked && !s.tracksMeta.audioLocked) removeAudioTrack(it.id)
            }
            TimelineTarget.LAYER -> s.selectedLayer?.let {
                if (!it.locked && !s.tracksMeta.overlayLocked) deleteLayer(it.id)
            }
        }
    }

    fun moveSelectedClipOrder(moveRight: Boolean) {
        val target = _state.value.selectedClip ?: return
        if (_state.value.tracksMeta.videoLocked) return
        val list = _state.value.clips.toMutableList()
        val idx = list.indexOfFirst { it.id == target.id }
        val swap = if (moveRight) idx + 1 else idx - 1
        if (idx == -1 || swap !in list.indices) return
        pushUndoSnapshot()
        val tmp = list[idx]
        list[idx] = list[swap]
        list[swap] = tmp
        _state.update { it.copy(clips = list, statusMessage = "Reordered ${target.label}") }
    }

    fun insertFreezeFrameOnSelectedClip() {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return
        pushUndoSnapshot()
        val freezePos = target.trimStartMs + (target.trimEndMs - target.trimStartMs) / 2L
        val freezeClip = target.copy(
            id = UUID.randomUUID().toString(),
            label = "${target.label} Freeze",
            trimStartMs = freezePos,
            trimEndMs = (freezePos + 600L).coerceAtMost(target.originalDurationMs),
            speed = 0.25f,
            muted = true,
            freezeFrameMs = freezePos
        )
        _state.update { s ->
            val updated = s.clips.flatMap { c -> if (c.id == target.id) listOf(c, freezeClip) else listOf(c) }
            s.copy(clips = updated, selectedClipId = freezeClip.id, statusMessage = "Inserted freeze-frame segment (2.4s hold)")
        }
    }

    fun reverseSelectedClip(context: Context) {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return
        if (target.reversed) {
            pushUndoSnapshot()
            _state.update { s ->
                s.copy(
                    clips = s.clips.map { c -> if (c.id == target.id) c.copy(reversed = false, reversedUri = null) else c },
                    statusMessage = "Restored forward playback for ${target.label}"
                )
            }
            return
        }
        reverseJob?.cancel()
        _state.update {
            it.copy(
                isReversingClip = true,
                reverseProgressPercent = 0,
                reverseStage = "Starting reverse encoder...",
                playing = false
            )
        }
        reverseJob = viewModelScope.launch {
            val res = VideoReverseEngine.reverseClipToMp4(
                context = context,
                sourceUri = target.uri,
                trimStartMs = target.trimStartMs,
                trimEndMs = target.trimEndMs,
                onProgress = { pct, stage ->
                    _state.update {
                        it.copy(reverseProgressPercent = pct, reverseStage = stage)
                    }
                }
            )
            res.onSuccess { rev ->
                pushUndoSnapshot()
                _state.update { s ->
                    s.copy(
                        isReversingClip = false,
                        reverseProgressPercent = 100,
                        reverseStage = "",
                        clips = s.clips.map { c ->
                            if (c.id == target.id) {
                                c.copy(reversed = true, reversedUri = rev.outputUri)
                            } else c
                        },
                        statusMessage = "Reversed ${target.label} (${rev.framesEncoded} frames)"
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isReversingClip = false,
                        reverseProgressPercent = 0,
                        reverseStage = "",
                        statusMessage = err.localizedMessage ?: "Reverse failed on this codec."
                    )
                }
            }
        }
    }

    fun cancelReverseProcessing() {
        reverseJob?.cancel()
        reverseJob = null
        _state.update { it.copy(isReversingClip = false, reverseProgressPercent = 0, reverseStage = "", statusMessage = "Reverse cancelled") }
    }

    fun toggleSelectedClipReverse() {
        val target = _state.value.selectedClip ?: return
        if (target.reversed) {
            pushUndoSnapshot()
            _state.update { s ->
                s.copy(
                    clips = s.clips.map { c -> if (c.id == target.id) c.copy(reversed = false, reversedUri = null) else c },
                    statusMessage = "Restored forward playback"
                )
            }
        } else {
            _state.update { it.copy(statusMessage = "Use Reverse Video button to render reversed frames.") }
        }
    }

    fun toggleSelectedClipStabilization() {
        _state.update {
            it.copy(statusMessage = "Optical stabilization is not yet implemented in the rendering engine.")
        }
    }

    fun setSelectedClipCropScale(scale: Float) {
        setSelectedClipTransform(cropScale = scale)
    }

    fun setSelectedClipTransform(
        posX: Float? = null,
        posY: Float? = null,
        cropScale: Float? = null,
        rotationDegrees: Int? = null,
        opacity: Float? = null,
        anchorX: Float? = null,
        anchorY: Float? = null,
        flipHorizontal: Boolean? = null,
        flipVertical: Boolean? = null,
        recordUndo: Boolean = false
    ) {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return
        if (recordUndo) pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) {
                        c.copy(
                            posX = (posX ?: c.posX).coerceIn(-0.5f, 1.5f),
                            posY = (posY ?: c.posY).coerceIn(-0.5f, 1.5f),
                            cropScale = (cropScale ?: c.cropScale).coerceIn(0.25f, 3f),
                            rotationDegrees = (rotationDegrees ?: c.rotationDegrees) % 360,
                            opacity = (opacity ?: c.opacity).coerceIn(0f, 1f),
                            anchorX = (anchorX ?: c.anchorX).coerceIn(0f, 1f),
                            anchorY = (anchorY ?: c.anchorY).coerceIn(0f, 1f),
                            flipHorizontal = flipHorizontal ?: c.flipHorizontal,
                            flipVertical = flipVertical ?: c.flipVertical
                        )
                    } else c
                }
            )
        }
    }

    fun toggleSelectedClipFlip(horizontal: Boolean) {
        val target = _state.value.selectedClip ?: return
        setSelectedClipTransform(
            flipHorizontal = if (horizontal) !target.flipHorizontal else target.flipHorizontal,
            flipVertical = if (!horizontal) !target.flipVertical else target.flipVertical,
            recordUndo = true
        )
    }

    fun setSelectedClipTrack(trackIndex: Int) {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return
        val next = trackIndex.coerceIn(0, 1)
        if (next == target.trackIndex) return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == target.id) c.copy(trackIndex = next) else c },
                statusMessage = if (next == 1) "Moved clip to V2 Overlay" else "Moved clip to V1 Base"
            )
        }
    }

    fun resetSelectedClipTransform() {
        setSelectedClipTransform(
            posX = 0.5f,
            posY = 0.5f,
            cropScale = 1f,
            rotationDegrees = 0,
            opacity = 1f,
            anchorX = 0.5f,
            anchorY = 0.5f,
            flipHorizontal = false,
            flipVertical = false,
            recordUndo = true
        )
    }

    fun setSelectedClipMask(mask: MaskShape) {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(clips = s.clips.map { c -> if (c.id == target.id) c.copy(maskShape = mask) else c })
        }
    }

    fun deleteSelectedClip() {
        val target = _state.value.selectedClip ?: return
        if (target.locked || _state.value.tracksMeta.videoLocked) return
        pushUndoSnapshot()
        _state.update { s ->
            val updated = s.clips.filterNot { it.id == target.id }
            s.copy(clips = updated, selectedClipId = updated.firstOrNull()?.id, statusMessage = "Removed ${target.label}")
        }
    }

    fun duplicateSelectedClip() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        val copyClip = target.copy(
            id = UUID.randomUUID().toString(),
            label = "${target.label} Copy",
            startOffsetMs = target.startOffsetMs + target.trimmedDurationMs,
            locked = false
        )
        _state.update { s ->
            s.copy(
                clips = s.clips + copyClip,
                selectedClipId = copyClip.id,
                activeTimelineTarget = TimelineTarget.VIDEO,
                statusMessage = "Duplicated ${target.label}"
            )
        }
    }

    fun setSelectedClipSpeed(speed: Float) {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == target.id) c.copy(speed = speed.coerceIn(0.25f, 4f)) else c },
                statusMessage = "Speed set to ${"%.2f".format(speed)}x"
            )
        }
    }

    fun rotateSelectedClip() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(clips = s.clips.map { c -> if (c.id == target.id) c.copy(rotationDegrees = (c.rotationDegrees + 90) % 360) else c })
        }
    }

    fun toggleSelectedClipMute() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(clips = s.clips.map { c -> if (c.id == target.id) c.copy(muted = !c.muted) else c })
        }
    }

    fun setSelectedClipVolume(volume: Float, recordUndo: Boolean = false) {
        val target = _state.value.selectedClip ?: return
        if (recordUndo) pushUndoSnapshot()
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) c.copy(volume = clamped, muted = clamped <= 0.001f) else c
                }
            )
        }
    }

    fun setSelectedClipTransition(transition: TransitionStyle) {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == target.id) c.copy(transition = transition) else c },
                statusMessage = "Transition: ${transition.label}"
            )
        }
    }

    fun setSelectedClipTransitionDuration(durationMs: Long) {
        val target = _state.value.selectedClip ?: return
        val clamped = durationMs.coerceIn(150L, 2000L)
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == target.id) c.copy(transitionDurationMs = clamped) else c }
            )
        }
    }

    fun updateAudioTrackFade(trackId: String, fadeInMs: Long? = null, fadeOutMs: Long? = null) {
        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.map { t ->
                    if (t.id == trackId) {
                        val maxFade = (t.trimmedDurationMs).coerceAtLeast(500L)
                        t.copy(
                            fadeInMs = (fadeInMs ?: t.fadeInMs).coerceIn(0L, maxFade),
                            fadeOutMs = (fadeOutMs ?: t.fadeOutMs).coerceIn(0L, maxFade)
                        )
                    } else t
                }
            )
        }
    }

    fun toggleSelectedClipChromaKey() {
        val target = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == target.id) c.copy(chromaKeyEnabled = !c.chromaKeyEnabled) else c },
                statusMessage = if (!target.chromaKeyEnabled) "GPU Chroma Key enabled (exported in MP4)" else "Chroma Key disabled"
            )
        }
    }

    fun setSelectedClipChromaKeyParams(colorHex: Long? = null, similarity: Float? = null, smoothness: Float? = null) {
        val target = _state.value.selectedClip ?: return
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == target.id) {
                        c.copy(
                            chromaKeyColorHex = colorHex ?: c.chromaKeyColorHex,
                            chromaKeySimilarity = (similarity ?: c.chromaKeySimilarity).coerceIn(0.05f, 0.7f),
                            chromaKeySmoothness = (smoothness ?: c.chromaKeySmoothness).coerceIn(0.01f, 0.4f)
                        )
                    } else c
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
            it.copy(keyframes = it.keyframes + kf, statusMessage = "Keyframe added at ${formatDuration(kf.timeMs)}")
        }
    }

    fun setAspectRatio(ratio: AspectRatioOption, context: Context? = null) {
        pushUndoSnapshot()
        _state.update {
            it.copy(
                aspectRatio = ratio,
                customCanvas = it.customCanvas.copy(enabled = false),
                statusMessage = "Canvas: ${ratio.label}"
            )
        }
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
            template.title.contains("Arabic", true) -> TextScriptFont.ARABIC
            isRtl || template.title.contains("Urdu", true) || template.title.contains("Punjabi", true) -> TextScriptFont.URDU
            else -> TextScriptFont.DISPLAY
        }
        val transitionStyle = when (template.category) {
            "Dark", "Poetry", "Nostalgic" -> TransitionStyle.FADE_BLACK
            "Music Video", "TikTok" -> TransitionStyle.ZOOM_IN
            else -> TransitionStyle.CROSS_DISSOLVE
        }
        val inAnim = when (template.category) {
            "Poetry", "Nostalgic", "Dark" -> TextInAnimation.BLUR_REVEAL
            "Music Video", "TikTok" -> TextInAnimation.POP
            else -> TextInAnimation.SLIDE_UP
        }
        _state.update { current ->
            val maxDur = current.totalDurationMs.coerceAtLeast(8_000L)
            val studioLayer = StudioLayer(
                name = template.defaultCaption.take(18),
                type = LayerType.TEXT,
                text = template.defaultCaption,
                font = font,
                animation = TextAnimationStyle.SLIDE_UP,
                inAnimation = inAnim,
                outAnimation = TextOutAnimation.FADE_OUT,
                loopAnimation = if (template.category == "Poetry") TextLoopAnimation.FLOAT else TextLoopAnimation.NONE,
                isRtl = isRtl,
                textDirection = if (isRtl) TextDirectionMode.RTL else TextDirectionMode.AUTO,
                colorHex = 0xFFF2EEE7,
                gradientEndHex = 0xFFD58B72,
                outlineEnabled = true,
                shadowEnabled = true,
                startMs = 0L,
                endMs = maxDur,
                posX = 0.5f,
                posY = 0.72f,
                zIndex = nextZIndex(current.layers)
            )
            val updatedClips = current.clips.mapIndexed { idx, clip ->
                if (idx == 0) clip else clip.copy(
                    transition = transitionStyle,
                    transitionDurationMs = 450L
                )
            }
            val updatedLayers = current.layers.filterNot { it.type == LayerType.TEXT && it.name.startsWith("Cap ") } + studioLayer
            val finalLayers = if (current.clips.isEmpty()) listOf(studioLayer) else updatedLayers
            current.copy(
                projectTitle = if (current.clips.isEmpty()) template.title else current.projectTitle,
                aspectRatio = template.aspectRatio,
                grade = template.filterPreset.grade,
                clips = updatedClips,
                layers = finalLayers,
                selectedLayerId = studioLayer.id,
                textLayers = syncLegacyTextLayers(finalLayers),
                statusMessage = if (current.clips.isNotEmpty()) {
                    "Applied ${template.title} (preserved ${current.clips.size} clip(s))"
                } else {
                    "Loaded template: ${template.title}"
                }
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun addStudioLayersBatch(newLayers: List<StudioLayer>, context: Context? = null) {
        if (newLayers.isEmpty()) return
        pushUndoSnapshot()
        _state.update { current ->
            val maxZ = nextZIndex(current.layers)
            val reindexed = newLayers.mapIndexed { idx, layer -> layer.copy(zIndex = maxZ + idx) }
            val updated = current.layers + reindexed
            current.copy(
                layers = updated,
                textLayers = syncLegacyTextLayers(updated),
                selectedLayerId = reindexed.last().id,
                statusMessage = "Added ${reindexed.size} caption layers to timeline"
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
        context: Context? = null,
        customFontPath: String? = null
    ) {
        if (text.isBlank()) return
        pushUndoSnapshot()
        val isRtl = font == TextScriptFont.URDU || font == TextScriptFont.ARABIC || text.any { it in '\u0600'..'\u06FF' }
        val maxDur = _state.value.totalDurationMs.coerceAtLeast(10_000L)
        val newLayer = StudioLayer(
            name = text.trim().take(18),
            type = LayerType.TEXT,
            zIndex = nextZIndex(_state.value.layers),
            startMs = _state.value.playheadMs.coerceIn(0L, maxDur),
            endMs = maxOf(maxDur, _state.value.playheadMs + 5_000L),
            posX = 0.5f,
            posY = 0.75f,
            text = text.trim(),
            font = font,
            customFontPath = customFontPath,
            colorHex = colorHex,
            gradientEndHex = gradientEndHex,
            outlineEnabled = outline,
            shadowEnabled = shadow,
            backgroundPill = pill,
            animation = animation,
            isRtl = isRtl
        )
        _state.update {
            val updated = it.layers + newLayer
            it.copy(
                layers = updated,
                textLayers = syncLegacyTextLayers(updated),
                selectedLayerId = newLayer.id,
                statusMessage = "Added text layer"
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun removeTextLayer(id: String, context: Context? = null) {
        pushUndoSnapshot()
        _state.update { s ->
            val updatedLayers = s.layers.filterNot { it.id == id }
            s.copy(
                layers = updatedLayers,
                textLayers = syncLegacyTextLayers(updatedLayers).ifEmpty { s.textLayers.filterNot { it.id == id } },
                selectedLayerId = if (s.selectedLayerId == id) updatedLayers.lastOrNull()?.id else s.selectedLayerId
            )
        }
        if (context != null) rerenderPhotoPreview(context)
    }

    // ────────────── Audio Studio ──────────────

    fun addAudioTrack(track: AudioTrackLayer) {
        pushUndoSnapshot()
        _state.update {
            it.copy(
                audioTracks = it.audioTracks + track,
                selectedAudioId = track.id,
                activeTimelineTarget = TimelineTarget.AUDIO,
                statusMessage = "Added audio: ${track.title}"
            )
        }
    }

    fun selectAudioTrack(trackId: String) {
        _state.update { it.copy(selectedAudioId = trackId, activeTimelineTarget = TimelineTarget.AUDIO) }
    }

    fun updateAudioTrack(trackId: String, transform: (AudioTrackLayer) -> AudioTrackLayer) {
        _state.update { s ->
            s.copy(audioTracks = s.audioTracks.map { t -> if (t.id == trackId) transform(t) else t })
        }
    }

    fun updateAudioTrackVolume(trackId: String, volume: Float) {
        updateAudioTrack(trackId) { it.copy(volume = volume.coerceIn(0f, 1f)) }
    }

    fun moveAudioTrackTiming(
        trackId: String,
        deltaMs: Long,
        targetTrackIndex: Int? = null,
        snapEnabled: Boolean = _state.value.snapGuidesEnabled,
        thresholdMs: Long = 180L
    ): Long? {
        if (_state.value.tracksMeta.audioLocked) return null
        val target = _state.value.audioTracks.firstOrNull { it.id == trackId } ?: return null
        if (target.locked) return null
        val rawOffset = (target.startOffsetMs + deltaMs).coerceAtLeast(0L)
        val (snappedOffset, guideMs) = snapTimelineRange(rawOffset, target.trimmedDurationMs, trackId, snapEnabled, thresholdMs)
        val nextTrack = targetTrackIndex?.coerceIn(0, 1) ?: target.trackIndex
        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.map { t ->
                    if (t.id == trackId) t.copy(startOffsetMs = snappedOffset, trackIndex = nextTrack) else t
                },
                selectedAudioId = trackId,
                activeTimelineTarget = TimelineTarget.AUDIO
            )
        }
        return guideMs
    }

    fun trimAudioTrack(trackId: String, newStartMs: Long, newEndMs: Long) {
        if (_state.value.tracksMeta.audioLocked) return
        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.map { t ->
                    if (t.id == trackId && !t.locked) {
                        val safeDur = t.durationMs.coerceAtLeast(250L)
                        val clampedStart = newStartMs.coerceIn(0L, (safeDur - 250L).coerceAtLeast(0L))
                        val clampedEnd = newEndMs.coerceIn(clampedStart + 250L, safeDur)
                        t.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd)
                    } else t
                },
                selectedAudioId = trackId,
                activeTimelineTarget = TimelineTarget.AUDIO
            )
        }
    }

    fun trimAudioClipEdge(
        trackId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long,
        anchorRightEdge: Boolean,
        snapEnabled: Boolean = false,
        thresholdMs: Long = 160L
    ): Long? {
        if (_state.value.tracksMeta.audioLocked) return null
        val target = _state.value.audioTracks.firstOrNull { it.id == trackId } ?: return null
        if (target.locked) return null

        val minSpan = 250L
        val safeOrig = target.durationMs.coerceAtLeast(minSpan)
        val rightEdgeTimelineMs = target.startOffsetMs + target.trimmedDurationMs
        var guideMs: Long? = null

        val updated = if (anchorRightEdge) {
            var candidateStart = newTrimStartMs.coerceIn(0L, (target.trimEndMs - minSpan).coerceAtLeast(0L))
            if (snapEnabled) {
                val tentativeDur = ((target.trimEndMs - candidateStart) / target.speed.coerceIn(0.5f, 2f)).toLong()
                val tentativeStart = (rightEdgeTimelineMs - tentativeDur).coerceAtLeast(0L)
                val (snappedStart, guide) = snapTimelinePoint(tentativeStart, trackId, true, thresholdMs)
                if (guide != null) {
                    val snappedDur = (rightEdgeTimelineMs - snappedStart).coerceAtLeast(100L)
                    candidateStart = (target.trimEndMs - (snappedDur * target.speed).toLong())
                        .coerceIn(0L, (target.trimEndMs - minSpan).coerceAtLeast(0L))
                    guideMs = guide
                }
            }
            val newDur = ((target.trimEndMs - candidateStart) / target.speed.coerceIn(0.5f, 2f)).toLong()
            val newOffset = (rightEdgeTimelineMs - newDur).coerceAtLeast(0L)
            target.copy(trimStartMs = candidateStart, startOffsetMs = newOffset)
        } else {
            var candidateEnd = newTrimEndMs.coerceIn((target.trimStartMs + minSpan).coerceAtMost(safeOrig), safeOrig)
            if (snapEnabled) {
                val tentativeDur = ((candidateEnd - target.trimStartMs) / target.speed.coerceIn(0.5f, 2f)).toLong()
                val tentativeEnd = target.startOffsetMs + tentativeDur
                val (snappedEnd, guide) = snapTimelinePoint(tentativeEnd, trackId, true, thresholdMs)
                if (guide != null) {
                    val snappedDur = (snappedEnd - target.startOffsetMs).coerceAtLeast(100L)
                    candidateEnd = (target.trimStartMs + (snappedDur * target.speed).toLong())
                        .coerceIn((target.trimStartMs + minSpan).coerceAtMost(safeOrig), safeOrig)
                    guideMs = guide
                }
            }
            target.copy(trimEndMs = candidateEnd)
        }

        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.map { if (it.id == trackId) updated else it },
                selectedAudioId = trackId,
                activeTimelineTarget = TimelineTarget.AUDIO
            )
        }
        return guideMs
    }

    fun splitAudioTrackAtPlayhead(trackId: String) {
        if (_state.value.tracksMeta.audioLocked) return
        val target = _state.value.audioTracks.firstOrNull { it.id == trackId } ?: return
        if (target.locked) return
        val localPlayhead = ((_state.value.playheadMs - target.startOffsetMs) * target.speed).toLong() + target.trimStartMs
        val splitPoint = if (localPlayhead in (target.trimStartMs + 250L)..(target.trimEndMs - 250L)) {
            localPlayhead
        } else {
            target.trimStartMs + (target.trimEndMs - target.trimStartMs) / 2L
        }
        if (splitPoint - target.trimStartMs < 250L || target.trimEndMs - splitPoint < 250L) {
            _state.update { it.copy(statusMessage = "Audio clip is too short to split further.") }
            return
        }
        pushUndoSnapshot()
        val first = target.copy(trimEndMs = splitPoint, title = "${target.title} A")
        val second = target.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = splitPoint,
            startOffsetMs = target.startOffsetMs + first.trimmedDurationMs,
            trackIndex = target.trackIndex,
            title = "${target.title} B"
        )
        _state.update { s ->
            s.copy(
                audioTracks = s.audioTracks.flatMap { if (it.id == trackId) listOf(first, second) else listOf(it) },
                selectedAudioId = second.id,
                activeTimelineTarget = TimelineTarget.AUDIO,
                statusMessage = "Split audio at ${formatDuration(splitPoint)}"
            )
        }
    }

    fun splitAudioTrackAtMidpoint(trackId: String) = splitAudioTrackAtPlayhead(trackId)

    fun removeAudioTrack(trackId: String) {
        pushUndoSnapshot()
        _state.update { s ->
            val updated = s.audioTracks.filterNot { it.id == trackId }
            s.copy(audioTracks = updated, selectedAudioId = updated.firstOrNull()?.id)
        }
    }

    fun setPipOverlayUri(uri: Uri?) {
        _state.update { it.copy(pipOverlayUri = uri, statusMessage = if (uri != null) "PiP overlay added" else null) }
        if (uri != null) {
            addStudioLayer(
                StudioLayer(
                    name = "PiP Overlay",
                    type = LayerType.VIDEO_PIP,
                    imageUri = uri,
                    posX = 0.72f,
                    posY = 0.25f,
                    widthFraction = 0.34f,
                    heightFraction = 0.22f,
                    strokeWidthDp = 2f,
                    strokeColorHex = 0xFFD58B72,
                    cornerRadiusDp = 12f
                )
            )
        }
    }

    fun setSticker(label: String?, context: Context? = null) {
        _state.update { it.copy(selectedSticker = label) }
        if (context != null) rerenderPhotoPreview(context)
    }

    fun toggleRemoveVideoAudio() {
        _state.update { it.copy(removeVideoAudio = !it.removeVideoAudio) }
    }

    fun setRemoveVideoAudio(remove: Boolean) {
        _state.update { it.copy(removeVideoAudio = remove) }
    }

    fun setPlayheadMs(ms: Long) {
        _state.update { it.copy(playheadMs = ms.coerceIn(0L, it.totalDurationMs.coerceAtLeast(1000L))) }
    }

    fun setPlaying(playing: Boolean) {
        _state.update { it.copy(playing = playing) }
    }

    // ────────────── Photo Studio ──────────────

    fun loadPhotoUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { PhotoProcessingEngine.loadBitmapSafely(context, uri, 1920) }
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
            val bmps = withContext(Dispatchers.IO) { uris.take(4).mapNotNull { PhotoProcessingEngine.loadBitmapSafely(context, it, 900) } }
            val collage = withContext(Dispatchers.Default) { PhotoProcessingEngine.renderCollageBitmap(bmps, 1200) }
            _state.update { it.copy(collageBitmaps = bmps, collagePreview = collage, statusMessage = "Collage created with ${bmps.size} photos") }
        }
    }

    // ────────────── Export ──────────────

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
        if (s.exportState is ExportUiState.Exporting) return
        if (s.exportSettings.format == "MP4") {
            if (s.clips.isEmpty()) {
                _state.update { it.copy(exportState = ExportUiState.Error("Import a video clip before exporting MP4.")) }
                return
            }
            _state.update { it.copy(exportState = ExportUiState.Exporting(1, "Initializing Media3 compositor...")) }
            VideoExportEngine.startRealExport(
                context = context,
                clips = s.clips,
                grade = s.grade,
                aspectRatio = s.aspectRatio,
                exportSettings = s.exportSettings,
                removeAudio = s.removeVideoAudio,
                layers = s.layers,
                audioTracks = s.audioTracks,
                customCanvas = s.customCanvas,
                tracksMeta = s.tracksMeta,
                onProgress = { pct, stage -> _state.update { it.copy(exportState = ExportUiState.Exporting(pct, stage)) } },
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
                onError = { err -> _state.update { it.copy(exportState = ExportUiState.Error(err)) } }
            )
        } else {
            val baseBmp = s.collagePreview ?: s.photoSourceBitmap
            if (baseBmp == null) {
                _state.update { it.copy(exportState = ExportUiState.Error("Load or create a photo first before exporting.")) }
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
                            1440 -> 1440
                            720 -> 1080
                            480 -> 720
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
                    _state.update { it.copy(exportState = ExportUiState.Error(err.localizedMessage ?: "Export failed.")) }
                }
            }
        }
    }

    // ────────────── Local Persistence & Crash Recovery ──────────────

    fun assignProjectId(projectId: String) {
        _state.update { it.copy(projectId = projectId) }
    }

    fun hasEditableContent(): Boolean {
        val s = _state.value
        return s.clips.isNotEmpty() ||
            s.layers.isNotEmpty() ||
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
            accentHex = if (s.projectType == "PHOTO") "#67DCEB" else "#A78BFA",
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
            exportSettings = s.exportSettings,
            layers = s.layers,
            tracksMeta = s.tracksMeta,
            customCanvas = s.customCanvas
        )
    }

    fun loadLocalProject(context: Context, record: LocalProjectRecord) {
        undoStack.clear()
        redoStack.clear()
        val parsedRatio = AspectRatioOption.entries.firstOrNull { it.label == record.aspectRatio }
            ?: AspectRatioOption.PORTRAIT_9_16
        val parsedPhotoUri = record.photoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        val parsedPipUri = record.pipOverlayUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }

        // Migrate legacy textLayers into unified StudioLayer stack cleanly if project predates multi-layer upgrade
        val hydratedLayers = if (record.layers.isNotEmpty()) {
            record.layers
        } else {
            record.textLayers.mapIndexed { idx, t ->
                StudioLayer(
                    id = t.id,
                    name = t.text.take(18),
                    type = LayerType.TEXT,
                    zIndex = idx,
                    posX = t.offsetXFraction,
                    posY = t.offsetYFraction,
                    text = t.text,
                    font = t.font,
                    colorHex = t.colorHex,
                    gradientEndHex = t.gradientEndHex,
                    outlineEnabled = t.outlineEnabled,
                    shadowEnabled = t.shadowEnabled,
                    backgroundPill = t.backgroundPill,
                    fontSizeSp = t.fontSizeSp,
                    animation = t.animation,
                    startMs = t.startMs,
                    endMs = t.endMs,
                    isRtl = t.isRtl
                )
            }
        }

        // Normalize legacy multi-clip projects per track only, so simultaneous V1+V2 clips both
        // starting at 0ms keep their overlap intact when reopened from JSON/XML.
        val normalizedClips = record.clips
            .groupBy { it.trackIndex }
            .values
            .flatMap { trackClips ->
                if (trackClips.size > 1 && trackClips.all { it.startOffsetMs == 0L }) {
                    var cursor = 0L
                    trackClips.map { c ->
                        val positioned = c.copy(startOffsetMs = cursor)
                        cursor += c.trimmedDurationMs
                        positioned
                    }
                } else {
                    trackClips
                }
            }

        _state.update {
            EditorStudioUiState(
                projectId = record.id,
                projectTitle = record.title,
                projectType = record.projectType,
                clips = normalizedClips,
                selectedClipId = normalizedClips.firstOrNull()?.id,
                grade = record.grade,
                aspectRatio = parsedRatio,
                customCanvas = record.customCanvas,
                textLayers = record.textLayers.ifEmpty { syncLegacyTextLayers(hydratedLayers) },
                layers = hydratedLayers,
                selectedLayerId = hydratedLayers.lastOrNull()?.id,
                audioTracks = record.audioTracks,
                selectedAudioId = record.audioTracks.firstOrNull()?.id,
                keyframes = record.keyframes,
                tracksMeta = record.tracksMeta,
                pipOverlayUri = parsedPipUri,
                selectedSticker = record.selectedSticker,
                removeVideoAudio = record.removeVideoAudio,
                photoUri = parsedPhotoUri,
                photoRotation = record.photoRotation,
                photoFlipH = record.photoFlipH,
                exportSettings = record.exportSettings,
                hasUnsavedChanges = false,
                lastSavedAtMs = record.updatedAtMs,
                timeMachineEntries = runCatching { timeMachineStore?.listEntries(record.id) }.getOrNull().orEmpty(),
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

    fun exportProjectXml(): String = ProjectXmlCodec.exportToXml(buildLocalProjectRecord())

    fun importProjectXml(context: Context, xmlText: String): Result<LocalProjectRecord> {
        val result = ProjectXmlCodec.importFromXml(xmlText)
        result.onSuccess { record ->
            loadLocalProject(context, record)
            _state.update { it.copy(statusMessage = "Imported XML: \"${record.title}\" (${record.layers.size} layers)") }
        }.onFailure { err ->
            _state.update { it.copy(statusMessage = err.localizedMessage ?: "Invalid XML file.") }
        }
        return result
    }

    // ────────────── Phase 6: Masks, Speed Ramp, Effects Stack, Motion Tracking, Presets ──────────────

    fun addMaskToSelectedTarget(
        type: MaskType,
        isClip: Boolean,
        freehandPoints: List<Pair<Float, Float>> = emptyList()
    ) {
        val newMask = MaskItem(
            type = type,
            points = if (type == MaskType.FREEHAND) freehandPoints else emptyList()
        )
        if (isClip) {
            val clip = _state.value.selectedClip ?: return
            pushUndoSnapshot()
            _state.update { s ->
                s.copy(
                    clips = s.clips.map { c -> if (c.id == clip.id) c.copy(masks = c.masks + newMask) else c },
                    statusMessage = "Added ${type.label} mask to ${clip.label}"
                )
            }
        } else {
            val layer = _state.value.selectedLayer ?: return
            updateLayer(layer.id, recordUndo = true) { l -> l.copy(masks = l.masks + newMask) }
            _state.update { it.copy(statusMessage = "Added ${type.label} mask to ${layer.name}") }
        }
    }

    fun updateMask(
        isClip: Boolean,
        maskId: String,
        transform: (MaskItem) -> MaskItem
    ) {
        if (isClip) {
            val clip = _state.value.selectedClip ?: return
            _state.update { s ->
                s.copy(
                    clips = s.clips.map { c ->
                        if (c.id == clip.id) c.copy(masks = c.masks.map { m -> if (m.id == maskId) transform(m) else m }) else c
                    }
                )
            }
        } else {
            val layer = _state.value.selectedLayer ?: return
            updateLayer(layer.id) { l ->
                l.copy(masks = l.masks.map { m -> if (m.id == maskId) transform(m) else m })
            }
        }
    }

    fun addMaskKeyframeAtPlayhead(isClip: Boolean, maskId: String) {
        val t = _state.value.playheadMs
        pushUndoSnapshot()
        updateMask(isClip, maskId) { m ->
            val kf = MaskKeyframe(
                timeMs = t,
                centerX = m.centerX,
                centerY = m.centerY,
                width = m.width,
                height = m.height,
                opacity = m.opacity
            )
            val next = (m.keyframes.filterNot { kotlin.math.abs(it.timeMs - t) < 120L } + kf).sortedBy { it.timeMs }
            m.copy(keyframes = next)
        }
        _state.update { it.copy(statusMessage = "Mask keyframe set at ${formatDuration(t)}") }
    }

    fun deleteMask(isClip: Boolean, maskId: String) {
        pushUndoSnapshot()
        if (isClip) {
            val clip = _state.value.selectedClip ?: return
            _state.update { s ->
                s.copy(
                    clips = s.clips.map { c ->
                        if (c.id == clip.id) c.copy(masks = c.masks.filterNot { it.id == maskId }) else c
                    },
                    statusMessage = "Removed mask"
                )
            }
        } else {
            val layer = _state.value.selectedLayer ?: return
            updateLayer(layer.id) { l -> l.copy(masks = l.masks.filterNot { it.id == maskId }) }
            _state.update { it.copy(statusMessage = "Removed mask") }
        }
    }

    fun setSelectedClipSpeedRamp(points: List<SpeedRampPoint>, recordUndo: Boolean = true) {
        val clip = _state.value.selectedClip ?: return
        if (recordUndo) pushUndoSnapshot()
        val normalized = SpeedRampEngine.normalizePoints(points)
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == clip.id) c.copy(speedRamp = normalized) else c },
                statusMessage = if (normalized.isEmpty()) "Cleared speed ramp" else "Updated speed ramp (${normalized.size} pts)"
            )
        }
    }

    fun applySelectedClipSpeedRampPreset(presetName: String) {
        val pts = SpeedRampEngine.presetPoints(presetName)
        setSelectedClipSpeedRamp(pts, recordUndo = true)
        _state.update { it.copy(statusMessage = "Applied speed ramp: $presetName") }
    }

    fun addSpeedRampPoint(progress: Float, speed: Float) {
        val clip = _state.value.selectedClip ?: return
        val next = clip.speedRamp + SpeedRampPoint(progress.coerceIn(0f, 1f), speed.coerceIn(0.25f, 4f))
        setSelectedClipSpeedRamp(next, recordUndo = true)
    }

    fun updateSpeedRampPoint(index: Int, progress: Float? = null, speed: Float? = null) {
        val clip = _state.value.selectedClip ?: return
        if (index !in clip.speedRamp.indices) return
        val updated = clip.speedRamp.mapIndexed { i, pt ->
            if (i == index) {
                pt.copy(
                    progress = (progress ?: pt.progress).coerceIn(0f, 1f),
                    speed = (speed ?: pt.speed).coerceIn(0.25f, 4f)
                )
            } else pt
        }
        setSelectedClipSpeedRamp(updated, recordUndo = false)
    }

    fun removeSpeedRampPoint(index: Int) {
        val clip = _state.value.selectedClip ?: return
        if (index !in clip.speedRamp.indices) return
        val updated = clip.speedRamp.filterIndexed { i, _ -> i != index }
        setSelectedClipSpeedRamp(updated, recordUndo = true)
    }

    fun addEffectToSelectedClip(type: VideoEffectType, intensity: Float = 0.5f, paramHex: Long = 0xFFD58B72) {
        val clip = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        val nextOrder = (clip.effects.maxOfOrNull { it.order } ?: -1) + 1
        val item = VideoEffectItem(
            type = type,
            intensity = intensity.coerceIn(0f, 1f),
            enabled = true,
            order = nextOrder,
            paramHex = paramHex
        )
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == clip.id) c.copy(effects = c.effects + item) else c },
                statusMessage = "Added ${type.label} effect"
            )
        }
    }

    fun updateClipEffect(effectId: String, intensity: Float? = null, enabled: Boolean? = null, paramHex: Long? = null) {
        val clip = _state.value.selectedClip ?: return
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == clip.id) {
                        c.copy(
                            effects = c.effects.map { fx ->
                                if (fx.id == effectId) {
                                    fx.copy(
                                        intensity = (intensity ?: fx.intensity).coerceIn(0f, 1f),
                                        enabled = enabled ?: fx.enabled,
                                        paramHex = paramHex ?: fx.paramHex
                                    )
                                } else fx
                            }
                        )
                    } else c
                }
            )
        }
    }

    fun moveClipEffectOrder(effectId: String, moveUp: Boolean) {
        val clip = _state.value.selectedClip ?: return
        val sorted = clip.effects.sortedBy { it.order }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == effectId }
        if (idx == -1) return
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in sorted.indices) return
        pushUndoSnapshot()
        val tmp = sorted[idx]
        sorted[idx] = sorted[swapIdx]
        sorted[swapIdx] = tmp
        val normalized = sorted.mapIndexed { i, fx -> fx.copy(order = i) }
        _state.update { s ->
            s.copy(clips = s.clips.map { c -> if (c.id == clip.id) c.copy(effects = normalized) else c })
        }
    }

    fun removeClipEffect(effectId: String) {
        val clip = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c ->
                    if (c.id == clip.id) {
                        val rem = c.effects.filterNot { it.id == effectId }.sortedBy { it.order }
                            .mapIndexed { i, fx -> fx.copy(order = i) }
                        c.copy(effects = rem)
                    } else c
                },
                statusMessage = "Removed effect"
            )
        }
    }

    fun applyEffectPresetToSelectedClip(effects: List<VideoEffectItem>) {
        val clip = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        val copied = effects.sortedBy { it.order }.mapIndexed { idx, fx ->
            fx.copy(id = UUID.randomUUID().toString(), order = idx)
        }
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == clip.id) c.copy(effects = copied) else c },
                statusMessage = "Applied FX preset (${copied.size} effects)"
            )
        }
    }

    fun startMotionTracking(context: Context, targetX: Float, targetY: Float) {
        val clip = _state.value.selectedClip ?: return
        trackingJob?.cancel()
        _state.update {
            it.copy(
                isTrackingMotion = true,
                trackingProgress = 0f,
                trackingStatus = "Decoding frames for real SAD tracking...",
                playing = false
            )
        }
        trackingJob = viewModelScope.launch {
            val result = MotionTrackerEngine.trackClipTarget(
                context = context,
                clip = clip,
                targetX = targetX,
                targetY = targetY,
                onProgress = { pct ->
                    _state.update {
                        it.copy(
                            trackingProgress = pct,
                            trackingStatus = "Tracking object ${(pct * 100).toInt()}%"
                        )
                    }
                }
            )
            result.onSuccess { track ->
                pushUndoSnapshot()
                val avgPct = (track.averageConfidence * 100).toInt()
                val summary = "Tracked ${track.points.size} pts (avg $avgPct%, lost ${track.lostFrameCount})"
                _state.update { s ->
                    s.copy(
                        isTrackingMotion = false,
                        trackingProgress = 1f,
                        trackingStatus = summary,
                        clips = s.clips.map { c -> if (c.id == clip.id) c.copy(motionTrack = track) else c },
                        statusMessage = summary
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isTrackingMotion = false,
                        trackingProgress = 0f,
                        trackingStatus = err.localizedMessage ?: "Tracking failed on this clip.",
                        statusMessage = err.localizedMessage ?: "Motion tracking failed"
                    )
                }
            }
        }
    }

    fun cancelMotionTracking() {
        trackingJob?.cancel()
        trackingJob = null
        _state.update {
            it.copy(isTrackingMotion = false, trackingProgress = 0f, trackingStatus = "Tracking cancelled")
        }
    }

    fun applyMotionTrackToLayer(layerId: String) {
        val clip = _state.value.selectedClip ?: return
        val track = clip.motionTrack ?: return
        val layer = _state.value.layers.firstOrNull { it.id == layerId } ?: return
        pushUndoSnapshot()
        val kfs = MotionTrackerEngine.toLayerKeyframes(
            track = track,
            baseScale = layer.scale,
            baseRotation = layer.rotationDegrees,
            baseOpacity = layer.opacity
        )
        updateLayer(layerId) { l ->
            l.copy(
                keyframes = kfs,
                posX = kfs.firstOrNull()?.posX ?: l.posX,
                posY = kfs.firstOrNull()?.posY ?: l.posY
            )
        }
        _state.update { it.copy(statusMessage = "Applied ${kfs.size} track keyframes to ${layer.name}") }
    }

    fun clearSelectedClipMotionTrack() {
        val clip = _state.value.selectedClip ?: return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = s.clips.map { c -> if (c.id == clip.id) c.copy(motionTrack = null) else c },
                trackingStatus = null,
                statusMessage = "Cleared motion track"
            )
        }
    }

    fun applyTransformPreset(preset: CustomTransformPreset) {
        val layer = _state.value.selectedLayer
        if (layer != null) {
            updateLayer(layer.id, recordUndo = true) { l ->
                l.copy(
                    posX = preset.posX,
                    posY = preset.posY,
                    scale = preset.scale.coerceIn(0.15f, 5f),
                    rotationDegrees = preset.rotationDegrees % 360f,
                    opacity = preset.opacity.coerceIn(0f, 1f),
                    anchorX = preset.anchorX.coerceIn(0f, 1f),
                    anchorY = preset.anchorY.coerceIn(0f, 1f),
                    flipHorizontal = preset.flipHorizontal,
                    flipVertical = preset.flipVertical
                )
            }
            _state.update { it.copy(statusMessage = "Applied transform \"${preset.name}\" to ${layer.name}") }
        } else {
            setSelectedClipTransform(
                posX = preset.posX,
                posY = preset.posY,
                cropScale = preset.scale.coerceIn(0.25f, 3f),
                rotationDegrees = preset.rotationDegrees.toInt(),
                opacity = preset.opacity.coerceIn(0f, 1f),
                anchorX = preset.anchorX.coerceIn(0f, 1f),
                anchorY = preset.anchorY.coerceIn(0f, 1f),
                flipHorizontal = preset.flipHorizontal,
                flipVertical = preset.flipVertical,
                recordUndo = true
            )
            _state.update { it.copy(statusMessage = "Applied transform \"${preset.name}\" to clip") }
        }
    }

    /** Applies a safe AI Edit Doctor fix inside an undo snapshot so nothing is ever destructive. */
    fun applyDoctorFix(result: com.example.engine.DoctorFixResult) {
        if (!result.applied) return
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = result.clips,
                layers = result.layers,
                textLayers = syncLegacyTextLayers(result.layers),
                audioTracks = result.audioTracks,
                exportSettings = result.exportSettings,
                statusMessage = result.summary
            )
        }
    }

    /** Applies selected Style DNA properties compatibly inside an undo snapshot. */
    fun applyStyleDna(
        profile: com.example.data.StyleDnaProfile,
        options: com.example.data.StyleDnaApplicationOptions
    ): com.example.data.StyleDnaApplyResult {
        val cur = _state.value
        val result = com.example.data.StyleDnaAnalyzer.applyStyle(
            profile = profile,
            options = options,
            clips = cur.clips,
            layers = cur.layers,
            audioTracks = cur.audioTracks,
            currentGrade = cur.grade,
            currentAspectRatio = cur.aspectRatio
        )
        pushUndoSnapshot()
        _state.update { s ->
            s.copy(
                clips = result.clips,
                layers = result.layers,
                textLayers = syncLegacyTextLayers(result.layers),
                audioTracks = result.audioTracks,
                grade = result.grade,
                aspectRatio = result.aspectRatio,
                statusMessage = result.appliedSummary
            )
        }
        return result
    }

    /** Adds selected Emotion Sync caption layers (and optional mood grade / transitions) inside an undo snapshot. */
    fun applyEmotionSyncPlan(
        plan: com.example.engine.EmotionSyncPlan,
        selectedIds: Set<String>,
        applyGrade: Boolean,
        applyTransitions: Boolean
    ) {
        val newLayers = com.example.engine.EmotionSyncEngine.buildLayersFromPlan(plan, selectedIds)
        if (newLayers.isEmpty() && !applyGrade && !applyTransitions) return
        pushUndoSnapshot()
        _state.update { s ->
            val baseZ = (s.layers.maxOfOrNull { it.zIndex } ?: 0) + 1
            val indexed = newLayers.mapIndexed { idx, l -> l.copy(zIndex = baseZ + idx) }
            val mergedLayers = s.layers + indexed
            val updatedClips = if (applyTransitions) {
                s.clips.map { c ->
                    c.copy(
                        transition = plan.suggestedTransition,
                        transitionDurationMs = plan.suggestedTransitionDurationMs
                    )
                }
            } else s.clips
            s.copy(
                layers = mergedLayers,
                textLayers = syncLegacyTextLayers(mergedLayers),
                clips = updatedClips,
                grade = if (applyGrade) plan.suggestedGrade else s.grade,
                statusMessage = "Emotion Sync applied ${indexed.size} timed caption layer(s)"
            )
        }
    }

    fun seekToPosition(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.totalDurationMs.coerceAtLeast(0L))
        _state.update { it.copy(playheadMs = clamped, pendingSeekMs = clamped) }
    }

    override fun onCleared() {
        reverseJob?.cancel()
        trackingJob?.cancel()
        VideoExportEngine.cancelActiveExport()
        super.onCleared()
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

fun formatTimecode(ms: Long, fps: Int = 30): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSec = clamped / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val frame = (((clamped % 1000L) / 1000f) * fps.coerceIn(24, 60)).toInt()
    return "%02d:%02d.%02d".format(mins, secs, frame)
}
