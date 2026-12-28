package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.ShapeLine
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vignette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.LocalProjectStore
import com.example.data.StudioPresetStore
import com.example.engine.AudioEnvelopeEngine
import com.example.engine.AudioRecorderEngine
import com.example.engine.LayerCompositor
import com.example.engine.SpeedRampEngine
import com.example.model.AudioTrackLayer
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorGradeState
import com.example.model.MaskShape
import com.example.model.TextAnimationStyle
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.StudioTopBar
import com.example.ui.editor.CanvasAndRatioPanel
import com.example.ui.editor.EffectsStackPanel
import com.example.ui.editor.InteractiveLayerCanvas
import com.example.ui.editor.KeyframeToolPanel
import com.example.ui.editor.LayerManagerPanel
import com.example.ui.editor.MaskToolPanel
import com.example.ui.editor.MultiTrackTimeline
import com.example.ui.editor.NumericTransformDialog
import com.example.ui.editor.NumericTransformValues
import com.example.ui.editor.PresetsManagerPanel
import com.example.ui.editor.SpeedAndTrackingPanel
import com.example.ui.editor.StickerAndShapeToolPanel
import com.example.ui.editor.TimelineWaveformBars
import com.example.ui.editor.TypographyToolPanel
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import com.example.ui.components.UnsavedChangesPill
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalOutlineSubtle
import com.example.ui.theme.TrackOverlay
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatDuration
import com.example.viewmodel.formatTimecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onSaveProject: () -> Unit,
    onSaveCustomPreset: (String, ColorGradeState) -> Unit,
    onOpenExport: () -> Unit,
    previewMaxDecodePx: Int = 720,
    defaultAudioVolume: Float = 1f,
    defaultAudioFadeMs: Long = 400L
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTool by remember { mutableStateOf("EDIT") }
    var timelineExpanded by remember { mutableStateOf(true) }
    var toolPanelExpanded by remember { mutableStateOf(true) }
    // Workspace portrait preset: 0 = Balanced, 1 = Max Preview, 2 = Tall Tools
    var workspacePreset by remember { mutableStateOf(0) }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showXmlDialog by remember { mutableStateOf(false) }
    var showClipNumericDialog by remember { mutableStateOf(false) }
    var customImportedFontPath by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val appContext = remember(context) { context.applicationContext }
    val recoveryStore = remember(appContext) { LocalProjectStore(appContext) }
    val presetStore = remember(appContext) { StudioPresetStore(appContext) }

    // Real voice recorder engine (uses applicationContext to avoid holding Activity ref)
    val recorderEngine = remember(appContext) { AudioRecorderEngine(appContext) }
    var recordingVoice by remember { mutableStateOf(false) }
    val liveWaveform = remember { mutableStateListOf<Float>() }

    // Primary Media3 ExoPlayer for V1 base video track (decoder #1)
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }

    // Secondary Media3 ExoPlayer for V2 overlay video track (decoder #2 — capped for 4GB RAM safety)
    val v2Player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }

    // Dedicated audio player for synchronized imported music / voice-over preview
    val audioPreviewPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }

    val activeV1 = state.activeV1ClipAtPlayhead
    val activeV2 = state.activeV2ClipAtPlayhead
    val selectedClip = state.selectedClip
    val selectedAudio = state.selectedAudioTrack

    var loadedV1Key by remember { mutableStateOf<String?>(null) }
    var loadedV2Key by remember { mutableStateOf<String?>(null) }
    var loadedAudioKey by remember { mutableStateOf<String?>(null) }

    // Prepare V1 only when the active V1 clip or its trim/source actually changes (avoids redundant decoding)
    val v1Key = activeV1?.let { "${it.id}|${it.effectiveUri}|${it.trimStartMs}|${it.trimEndMs}|${it.reversed}" }
    LaunchedEffect(v1Key) {
        if (activeV1 != null && v1Key != loadedV1Key) {
            val itemBuilder = MediaItem.Builder().setUri(activeV1.effectiveUri)
            if (!(activeV1.reversed && activeV1.reversedUri != null)) {
                itemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(activeV1.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(activeV1.trimEndMs.coerceAtLeast(activeV1.trimStartMs + 300L))
                        .build()
                )
            }
            exoPlayer.setMediaItem(itemBuilder.build())
            exoPlayer.prepare()
            val localSeek = (state.playheadMs - activeV1.startOffsetMs).coerceIn(0L, activeV1.trimmedDurationMs)
            exoPlayer.seekTo(localSeek)
            exoPlayer.playWhenReady = state.playing
            loadedV1Key = v1Key
        } else if (activeV1 == null) {
            if (exoPlayer.isPlaying) exoPlayer.pause()
            if (loadedV1Key != null && state.clips.none { it.trackIndex == 0 && loadedV1Key?.startsWith("${it.id}|") == true }) {
                loadedV1Key = null
            }
        }
    }

    // Prepare V2 only when the active V2 clip or its trim/source actually changes
    val v2Key = activeV2?.let { "${it.id}|${it.effectiveUri}|${it.trimStartMs}|${it.trimEndMs}|${it.reversed}" }
    LaunchedEffect(v2Key) {
        if (activeV2 != null && v2Key != loadedV2Key) {
            val itemBuilder = MediaItem.Builder().setUri(activeV2.effectiveUri)
            if (!(activeV2.reversed && activeV2.reversedUri != null)) {
                itemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(activeV2.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(activeV2.trimEndMs.coerceAtLeast(activeV2.trimStartMs + 300L))
                        .build()
                )
            }
            v2Player.setMediaItem(itemBuilder.build())
            v2Player.prepare()
            val localSeek = (state.playheadMs - activeV2.startOffsetMs).coerceIn(0L, activeV2.trimmedDurationMs)
            v2Player.seekTo(localSeek)
            v2Player.playWhenReady = state.playing
            loadedV2Key = v2Key
        } else if (activeV2 == null) {
            if (v2Player.isPlaying) v2Player.pause()
            if (loadedV2Key != null && state.clips.none { it.trackIndex == 1 && loadedV2Key?.startsWith("${it.id}|") == true }) {
                loadedV2Key = null
            }
        }
    }

    LaunchedEffect(activeV1?.speed, activeV1?.muted, activeV1?.volume, state.removeVideoAudio) {
        exoPlayer.playbackParameters = PlaybackParameters((activeV1?.speed ?: 1f).coerceIn(0.25f, 4f))
        exoPlayer.volume = if (state.removeVideoAudio || activeV1?.muted == true) 0f else (activeV1?.volume ?: 1f)
    }

    LaunchedEffect(activeV2?.speed, activeV2?.muted, activeV2?.volume, state.removeVideoAudio) {
        v2Player.playbackParameters = PlaybackParameters((activeV2?.speed ?: 1f).coerceIn(0.25f, 4f))
        v2Player.volume = if (state.removeVideoAudio || activeV2?.muted == true) 0f else (activeV2?.volume ?: 1f)
    }

    // Apply explicit user scrub / frame-step / ruler-tap seeks cleanly to V1, V2, and Audio
    LaunchedEffect(state.pendingSeekMs) {
        val seekTarget = state.pendingSeekMs ?: return@LaunchedEffect
        if (activeV1 != null) {
            val localV1 = (seekTarget - activeV1.startOffsetMs).coerceIn(0L, activeV1.trimmedDurationMs)
            exoPlayer.seekTo(localV1)
        } else {
            exoPlayer.pause()
        }
        if (activeV2 != null) {
            val localV2 = (seekTarget - activeV2.startOffsetMs).coerceIn(0L, activeV2.trimmedDurationMs)
            v2Player.seekTo(localV2)
        } else {
            v2Player.pause()
        }
        if (selectedAudio?.uri != null) {
            val audioLocal = seekTarget - selectedAudio.startOffsetMs
            if (audioLocal in 0L..selectedAudio.trimmedDurationMs) {
                audioPreviewPlayer.seekTo(audioLocal)
            } else {
                audioPreviewPlayer.pause()
            }
        }
        editorViewModel.consumePendingSeek()
    }

    val audioKey = selectedAudio?.let { "${it.id}|${it.uri}|${it.trimStartMs}|${it.trimEndMs}" }
    LaunchedEffect(audioKey) {
        val uri = selectedAudio?.uri
        if (uri != null && audioKey != loadedAudioKey) {
            val item = MediaItem.Builder()
                .setUri(uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(selectedAudio.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(selectedAudio.trimEndMs.coerceAtLeast(selectedAudio.trimStartMs + 250L))
                        .build()
                )
                .build()
            audioPreviewPlayer.setMediaItem(item)
            audioPreviewPlayer.prepare()
            audioPreviewPlayer.playWhenReady = false
            loadedAudioKey = audioKey
        }
    }

    LaunchedEffect(selectedAudio?.volume, selectedAudio?.speed, selectedAudio?.muted, state.tracksMeta.audioVisible) {
        if (selectedAudio != null) {
            audioPreviewPlayer.volume = if (selectedAudio.muted || !state.tracksMeta.audioVisible) 0f else selectedAudio.volume
            audioPreviewPlayer.playbackParameters = PlaybackParameters(selectedAudio.speed.coerceIn(0.5f, 2f))
        }
    }

    val latestState by rememberUpdatedState(state)
    LaunchedEffect(state.playing) {
        if (state.playing) {
            while (latestState.playing) {
                val cur = latestState
                val curV1 = cur.activeV1ClipAtPlayhead
                val curV2 = cur.activeV2ClipAtPlayhead
                val totalDur = cur.totalDurationMs.coerceAtLeast(1000L)

                // Drive V1 and V2 playback states precisely across gaps and overlapping spans
                if (curV1 != null && !exoPlayer.isPlaying && exoPlayer.playbackState != androidx.media3.common.Player.STATE_ENDED) {
                    exoPlayer.play()
                } else if (curV1 == null && exoPlayer.isPlaying) {
                    exoPlayer.pause()
                }
                if (curV2 != null && !v2Player.isPlaying && v2Player.playbackState != androidx.media3.common.Player.STATE_ENDED) {
                    v2Player.play()
                } else if (curV2 == null && v2Player.isPlaying) {
                    v2Player.pause()
                }

                val nextPos = when {
                    curV1 != null -> curV1.startOffsetMs + exoPlayer.currentPosition.coerceAtLeast(0L)
                    curV2 != null -> curV2.startOffsetMs + v2Player.currentPosition.coerceAtLeast(0L)
                    else -> cur.playheadMs + 50L
                }
                // Live speed ramp playback rate sampling matching SpeedRampEngine integration
                if (curV1 != null && curV1.speedRamp.isNotEmpty()) {
                    val dur = curV1.trimmedDurationMs.coerceAtLeast(300L).toFloat()
                    val prog = ((exoPlayer.currentPosition.coerceAtLeast(0L)).toFloat() / dur).coerceIn(0f, 1f)
                    val targetSpd = SpeedRampEngine.sampleSpeedAtProgress(prog, curV1.speed, curV1.speedRamp)
                    if (abs(exoPlayer.playbackParameters.speed - targetSpd) > 0.04f) {
                        exoPlayer.playbackParameters = PlaybackParameters(targetSpd)
                    }
                }
                if (curV2 != null && curV2.speedRamp.isNotEmpty()) {
                    val dur = curV2.trimmedDurationMs.coerceAtLeast(300L).toFloat()
                    val prog = ((v2Player.currentPosition.coerceAtLeast(0L)).toFloat() / dur).coerceIn(0f, 1f)
                    val targetSpd = SpeedRampEngine.sampleSpeedAtProgress(prog, curV2.speed, curV2.speedRamp)
                    if (abs(v2Player.playbackParameters.speed - targetSpd) > 0.04f) {
                        v2Player.playbackParameters = PlaybackParameters(targetSpd)
                    }
                }
                // Correct V2 decoder drift relative to V1 master clock during overlapping playback
                if (curV1 != null && curV2 != null) {
                    val v2Expected = (nextPos - curV2.startOffsetMs).coerceIn(0L, curV2.trimmedDurationMs)
                    if (abs(v2Player.currentPosition.coerceAtLeast(0L) - v2Expected) > 180L) {
                        v2Player.seekTo(v2Expected)
                    }
                }
                if (nextPos >= totalDur) {
                    editorViewModel.seekPlayheadTo(0L)
                    editorViewModel.setPlaying(false)
                    break
                } else {
                    editorViewModel.setPlayheadMs(nextPos.coerceIn(0L, totalDur))
                }

                // Synchronize secondary audio player against its real startOffsetMs window + fade envelope
                val curAudio = cur.selectedAudioTrack
                if (curAudio?.uri != null && !curAudio.muted && cur.tracksMeta.audioVisible) {
                    val audioLocalMs = nextPos - curAudio.startOffsetMs
                    val inWindow = audioLocalMs >= 0L && audioLocalMs < curAudio.trimmedDurationMs
                    if (inWindow) {
                        audioPreviewPlayer.volume = AudioEnvelopeEngine.computeGain(
                            localTimeMs = audioLocalMs,
                            totalDurationMs = curAudio.trimmedDurationMs,
                            volume = curAudio.volume,
                            fadeInMs = curAudio.fadeInMs,
                            fadeOutMs = curAudio.fadeOutMs
                        )
                        if (!audioPreviewPlayer.isPlaying) {
                            audioPreviewPlayer.seekTo(audioLocalMs.coerceAtLeast(0L))
                            audioPreviewPlayer.play()
                        }
                    } else if (audioPreviewPlayer.isPlaying) {
                        audioPreviewPlayer.pause()
                    }
                } else if (audioPreviewPlayer.isPlaying) {
                    audioPreviewPlayer.pause()
                }
                delay(50L)
            }
        } else {
            exoPlayer.pause()
            v2Player.pause()
            audioPreviewPlayer.pause()
        }
    }

    LaunchedEffect(recordingVoice) {
        while (recordingVoice) {
            liveWaveform.add(recorderEngine.sampleNormalizedAmplitude())
            if (liveWaveform.size > 36) liveWaveform.removeAt(0)
            delay(120L)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                editorViewModel.setPlaying(false)
                exoPlayer.pause()
                v2Player.pause()
                audioPreviewPlayer.pause()
                if (recordingVoice) {
                    recordingVoice = false
                    val saved = recorderEngine.stopRecording()
                    if (saved != null) {
                        editorViewModel.addAudioTrack(
                            AudioTrackLayer(
                                title = "Voice-Over",
                                uri = saved.first,
                                durationMs = saved.second,
                                trimEndMs = saved.second,
                                isVoiceOver = true
                            )
                        )
                    }
                }
                if (editorViewModel.hasEditableContent()) {
                    val snapshot = editorViewModel.buildLocalProjectRecord()
                    scope.launch(Dispatchers.IO) {
                        recoveryStore.saveRecoverySnapshot(snapshot)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorderEngine.stopAndRelease()
            exoPlayer.release()
            v2Player.release()
            audioPreviewPlayer.release()
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) editorViewModel.importVideoUri(context, uri)
    }

    val imageOverlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) editorViewModel.addImageOverlayLayer(uri, "Overlay ${state.layers.size + 1}")
    }

    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) editorViewModel.setPipOverlayUri(uri)
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            editorViewModel.addAudioTrack(
                AudioTrackLayer(
                    title = uri.lastPathSegment?.substringAfterLast("/")?.take(22) ?: "Imported Audio",
                    uri = uri,
                    durationMs = 15_000L,
                    trimEndMs = 15_000L,
                    volume = defaultAudioVolume.coerceIn(0.1f, 1f),
                    fadeInMs = defaultAudioFadeMs.coerceIn(0L, 2000L),
                    fadeOutMs = defaultAudioFadeMs.coerceIn(0L, 2000L)
                )
            )
        }
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = LayerCompositor.copyCustomFontToAppStorage(context, uri)
            if (path != null) {
                customImportedFontPath = path
                val target = state.selectedLayer
                if (target != null && target.type.name == "TEXT") {
                    editorViewModel.updateLayer(target.id, recordUndo = true) {
                        it.copy(font = TextScriptFont.CUSTOM, customFontPath = path)
                    }
                }
            }
        }
    }

    val xmlExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val xml = editorViewModel.exportProjectXml()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(xml.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open destination XML file")
                    }.isSuccess
                }
                if (ok) showXmlDialog = false
            }
        }
    }

    val xmlImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (text != null) {
                    editorViewModel.importProjectXml(context, text)
                    showXmlDialog = false
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && recorderEngine.startRecording().isSuccess) {
            liveWaveform.clear()
            recordingVoice = true
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        // Top Toolbar with Unsaved Changes indicator & accessible action targets
        StudioTopBar(
            title = state.projectTitle,
            subtitle = "${state.customCanvas.label(state.aspectRatio)} • ${formatDuration(state.totalDurationMs)} • ${state.layers.size} layers",
            onBack = onBack,
            titleBadge = { UnsavedChangesPill(hasUnsavedChanges = state.hasUnsavedChanges) },
            actions = {
                IconButton(onClick = { editorViewModel.undo(context) }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = if (state.canUndo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = { editorViewModel.redo(context) }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, "Redo", tint = if (state.canRedo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = { showXmlDialog = true }, modifier = Modifier.testTag("video_xml_button")) {
                    Icon(Icons.Default.Code, "Import or export XML", tint = TextSecondary)
                }
                IconButton(onClick = onSaveProject, modifier = Modifier.testTag("video_save_button")) {
                    Icon(
                        Icons.Default.Save,
                        "Save project",
                        tint = if (state.hasUnsavedChanges) Color(0xFFF59E0B) else SkyCyan
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(SkyCyan, ElectricViolet)))
                        .testTag("video_export_button")
                        .clickable {
                            // Free active hardware video/audio decoders before launching Media3 Transformer (4GB RAM safety)
                            editorViewModel.setPlaying(false)
                            exoPlayer.pause()
                            v2Player.pause()
                            audioPreviewPlayer.pause()
                            editorViewModel.updateExportSettings(state.exportSettings.copy(format = "MP4"))
                            onOpenExport()
                        }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FileDownload, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        )

        // Real Media Import Progress Feedback Bar
        AnimatedVisibility(visible = state.isImportingMedia) {
            Column(modifier = Modifier.fillMaxWidth().background(CharcoalBase).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("Reading clip metadata...", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = SkyCyan,
                    trackColor = CharcoalOutline
                )
            }
        }

        // Interactive Multi-Layer Dual-Track Preview Canvas (V1 + V2 + Layers)
        InteractiveLayerCanvas(
            state = state,
            editorViewModel = editorViewModel,
            exoPlayer = exoPlayer,
            v2Player = v2Player,
            previewMaxDecodePx = previewMaxDecodePx,
            onImportVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            modifier = Modifier.weight(1f)
        )

        HorizontalDivider(thickness = 1.dp, color = CharcoalOutlineSubtle)

        // Professional Playback Transport & Workspace Layout Controls Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalBase)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { editorViewModel.stepPlayheadByFrames(-1) },
                    enabled = selectedClip != null || state.layers.isNotEmpty()
                ) {
                    Icon(Icons.Default.ChevronLeft, "Step back 1 frame", tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { editorViewModel.setPlaying(!state.playing) },
                    enabled = selectedClip != null || state.layers.isNotEmpty(),
                    modifier = Modifier.testTag("video_play_pause_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (state.playing) ElectricViolet else SkyCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.playing) "Pause" else "Play",
                            tint = if (state.playing) TextPrimary else ObsidianBlack,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { editorViewModel.stepPlayheadByFrames(1) },
                    enabled = selectedClip != null || state.layers.isNotEmpty()
                ) {
                    Icon(Icons.Default.ChevronRight, "Step forward 1 frame", tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "${formatTimecode(state.playheadMs, state.exportSettings.fps)} / ${formatDuration(state.totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyCyan,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    modifier = Modifier.testTag("video_add_clip_button")
                ) {
                    Icon(Icons.Default.Add, "Add clip", tint = SkyCyan)
                }
                IconButton(
                    onClick = {
                        workspacePreset = (workspacePreset + 1) % 3
                        when (workspacePreset) {
                            0 -> { timelineExpanded = true; toolPanelExpanded = true }
                            1 -> { timelineExpanded = false; toolPanelExpanded = false }
                            2 -> { timelineExpanded = true; toolPanelExpanded = true }
                        }
                    },
                    modifier = Modifier.testTag("video_workspace_preset_button")
                ) {
                    Icon(
                        Icons.Default.ViewAgenda,
                        contentDescription = "Cycle workspace layout",
                        tint = when (workspacePreset) {
                            1 -> SkyCyan
                            2 -> ElectricViolet
                            else -> TextSecondary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { timelineExpanded = !timelineExpanded }) {
                    Icon(if (timelineExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess, "Toggle timeline", tint = TextSecondary)
                }
                IconButton(onClick = { toolPanelExpanded = !toolPanelExpanded }) {
                    Icon(Icons.Default.Layers, "Toggle panel", tint = if (toolPanelExpanded) SkyCyan else TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Collapsible Multi-Track Timeline
        AnimatedVisibility(visible = timelineExpanded) {
            MultiTrackTimeline(
                state = state,
                editorViewModel = editorViewModel,
                onAddVideoClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
            )
        }

        // Organized Tool Categories Strip
        val tools = listOf(
            "EDIT" to Pair("Video", Icons.Default.ContentCut),
            "LAYERS" to Pair("Layers", Icons.Default.Layers),
            "KF" to Pair("Keyframes", Icons.Default.Diamond),
            "MASKS" to Pair("Masks", Icons.Default.Vignette),
            "SPEED" to Pair("Ramp/Track", Icons.Default.GpsFixed),
            "GRADE" to Pair("Color", Icons.Default.Tune),
            "FX_STACK" to Pair("Effects", Icons.Default.AutoFixHigh),
            "TEXT" to Pair("Text", Icons.Default.TextFields),
            "AUDIO" to Pair("Audio", Icons.Default.GraphicEq),
            "STICKERS" to Pair("Overlays", Icons.Default.ShapeLine),
            "FX" to Pair("Key / PiP", Icons.Default.AutoFixHigh),
            "PRESETS" to Pair("Presets", Icons.Default.Bookmark),
            "RATIO" to Pair("Canvas", Icons.Default.Crop)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().background(CharcoalElevated),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(tools) { (key, info) ->
                FilterChip(
                    selected = activeTool == key,
                    onClick = {
                        activeTool = key
                        toolPanelExpanded = true
                    },
                    leadingIcon = { Icon(info.second, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(info.first) },
                    modifier = Modifier.testTag("tool_tab_${key.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = TextPrimary,
                        selectedLeadingIconColor = TextPrimary
                    )
                )
            }
        }

        // Collapsible Active Tool Panel (adjustable height based on workspace preset)
        val panelHeightDp = if (workspacePreset == 2) 270.dp else 208.dp
        AnimatedVisibility(visible = toolPanelExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(panelHeightDp)
                    .background(ObsidianBlack)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                when (activeTool) {
                    "EDIT" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (selectedClip != null) {
                                item {
                                    Text(
                                        "Trim ${selectedClip.label}: ${formatDuration(selectedClip.trimStartMs)} – ${formatDuration(selectedClip.trimEndMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyCyan
                                    )
                                    val dur = selectedClip.originalDurationMs.toFloat().coerceAtLeast(1000f)
                                    RangeSlider(
                                        value = selectedClip.trimStartMs.toFloat()..selectedClip.trimEndMs.toFloat(),
                                        onValueChange = { r -> editorViewModel.updateSelectedClipTrim(r.start.toLong(), r.endInclusive.toLong()) },
                                        valueRange = 0f..dur,
                                        colors = SliderDefaults.colors(thumbColor = SkyCyan, activeTrackColor = ElectricViolet)
                                    )
                                }
                            }
                            if (state.isReversingClip) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text(state.reverseStage.ifBlank { "Reversing frames..." }, style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                                            TextButton(onClick = { editorViewModel.cancelReverseProcessing() }) { Text("Cancel", color = ErrorRose) }
                                        }
                                        LinearProgressIndicator(
                                            progress = { (state.reverseProgressPercent / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = ElectricViolet,
                                            trackColor = CharcoalOutline
                                        )
                                    }
                                }
                            }
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item { FilterChip(false, { editorViewModel.splitSelectedClipAtPlayheadOrMidpoint() }, { Text("Split") }, leadingIcon = { Icon(Icons.Default.ContentCut, null, Modifier.size(14.dp)) }) }
                                    item { FilterChip(false, { editorViewModel.duplicateSelectedClip() }, { Text("Copy") }, leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(14.dp)) }) }
                                    item { FilterChip(false, { editorViewModel.rotateSelectedClip() }, { Text("Rotate") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.RotateRight, null, Modifier.size(14.dp)) }) }
                                    item { FilterChip(false, { editorViewModel.insertFreezeFrameOnSelectedClip() }, { Text("Freeze") }, leadingIcon = { Icon(Icons.Default.AcUnit, null, Modifier.size(14.dp)) }) }
                                    item {
                                        FilterChip(
                                            selected = selectedClip?.reversed == true,
                                            enabled = !state.isReversingClip,
                                            onClick = { editorViewModel.reverseSelectedClip(context) },
                                            label = { Text(if (selectedClip?.reversed == true) "Unreverse" else "Reverse MP4") }
                                        )
                                    }
                                    item { FilterChip(false, { editorViewModel.moveSelectedClipOrder(false) }, { Text("Left") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(14.dp)) }) }
                                    item { FilterChip(false, { editorViewModel.moveSelectedClipOrder(true) }, { Text("Right") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(14.dp)) }) }
                                    item {
                                        FilterChip(
                                            selected = selectedClip?.muted == true,
                                            onClick = { editorViewModel.toggleSelectedClipMute() },
                                            label = { Text(if (selectedClip?.muted == true) "Muted" else "Mute") },
                                            leadingIcon = { Icon(if (selectedClip?.muted == true) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(14.dp)) }
                                        )
                                    }
                                    item { FilterChip(false, { editorViewModel.deleteSelectedClip() }, { Text("Delete", color = ErrorRose) }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = ErrorRose, modifier = Modifier.size(14.dp)) }) }
                                }
                            }
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Speed, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                    listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f).forEach { spd ->
                                        FilterChip(selected = selectedClip?.speed == spd, onClick = { editorViewModel.setSelectedClipSpeed(spd) }, label = { Text("${spd}x") })
                                    }
                                }
                            }
                            if (selectedClip != null) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedClip.trackIndex == 0,
                                            onClick = { editorViewModel.setSelectedClipTrack(0) },
                                            label = { Text("V1 Base") },
                                            modifier = Modifier.testTag("clip_track_v1_chip")
                                        )
                                        FilterChip(
                                            selected = selectedClip.trackIndex >= 1,
                                            onClick = { editorViewModel.setSelectedClipTrack(1) },
                                            label = { Text("V2 Overlay") },
                                            modifier = Modifier.testTag("clip_track_v2_chip")
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = { editorViewModel.resetSelectedClipTransform() },
                                            label = { Text("Reset") },
                                            modifier = Modifier.testTag("clip_reset_transform_chip")
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = selectedClip.flipHorizontal,
                                                onClick = { editorViewModel.toggleSelectedClipFlip(horizontal = true) },
                                                leadingIcon = { Icon(Icons.Default.Flip, null, modifier = Modifier.size(14.dp)) },
                                                label = { Text("Flip H") },
                                                modifier = Modifier.testTag("clip_flip_h_chip")
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = selectedClip.flipVertical,
                                                onClick = { editorViewModel.toggleSelectedClipFlip(horizontal = false) },
                                                leadingIcon = { Icon(Icons.Default.Flip, null, modifier = Modifier.size(14.dp)) },
                                                label = { Text("Flip V") },
                                                modifier = Modifier.testTag("clip_flip_v_chip")
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = false,
                                                onClick = { showClipNumericDialog = true },
                                                leadingIcon = { Icon(Icons.Default.Tune, null, modifier = Modifier.size(14.dp)) },
                                                label = { Text("Numeric") },
                                                modifier = Modifier.testTag("clip_numeric_transform_chip")
                                            )
                                        }
                                    }
                                    EditorSliderRow("Scale", selectedClip.cropScale, 0.25f..2.5f, "${"%.2f".format(selectedClip.cropScale)}x", { editorViewModel.setSelectedClipTransform(cropScale = it) })
                                    EditorSliderRow("Opacity", selectedClip.opacity, 0f..1f, "${(selectedClip.opacity * 100).toInt()}%", { editorViewModel.setSelectedClipTransform(opacity = it) }, accent = SkyCyan)
                                    EditorSliderRow("Pos X", selectedClip.posX, -0.2f..1.2f, "${(selectedClip.posX * 100).toInt()}%", { editorViewModel.setSelectedClipTransform(posX = it) })
                                    EditorSliderRow("Pos Y", selectedClip.posY, -0.2f..1.2f, "${(selectedClip.posY * 100).toInt()}%", { editorViewModel.setSelectedClipTransform(posY = it) })
                                    EditorSliderRow("Rotate", selectedClip.rotationDegrees.toFloat(), -180f..180f, "${selectedClip.rotationDegrees}°", { editorViewModel.setSelectedClipTransform(rotationDegrees = it.toInt()) }, accent = ElectricViolet)
                                    EditorSliderRow("Anchor X", selectedClip.anchorX, 0f..1f, "${(selectedClip.anchorX * 100).toInt()}%", { editorViewModel.setSelectedClipTransform(anchorX = it) }, accent = ElectricViolet)
                                    EditorSliderRow("Anchor Y", selectedClip.anchorY, 0f..1f, "${(selectedClip.anchorY * 100).toInt()}%", { editorViewModel.setSelectedClipTransform(anchorY = it) }, accent = ElectricViolet)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(MaskShape.entries) { mask ->
                                            FilterChip(selected = selectedClip.maskShape == mask, onClick = { editorViewModel.setSelectedClipMask(mask) }, label = { Text("Mask: ${mask.label}") })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "LAYERS" -> LayerManagerPanel(
                        state = state,
                        editorViewModel = editorViewModel,
                        onAddTextClick = { showAddTextDialog = true },
                        onAddImageClick = { imageOverlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onAddShapeClick = { activeTool = "STICKERS" }
                    )
                    "KF" -> KeyframeToolPanel(state, editorViewModel)
                    "MASKS" -> MaskToolPanel(state, editorViewModel)
                    "SPEED" -> SpeedAndTrackingPanel(state, editorViewModel)
                    "FX_STACK" -> EffectsStackPanel(state, editorViewModel)
                    "PRESETS" -> PresetsManagerPanel(state, editorViewModel, presetStore)
                    "GRADE" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BuiltInStudioCatalog.filters) { filter ->
                                        FilterChip(selected = state.grade.presetName == filter.name, onClick = { editorViewModel.applyFilter(filter) }, label = { Text(filter.name) })
                                    }
                                    item {
                                        FilterChip(false, { showSavePresetDialog = true }, { Text("Save LUT") }, leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, Modifier.size(14.dp)) })
                                    }
                                }
                            }
                            item { EditorSliderRow("Brightness", state.grade.brightness, -0.6f..0.6f, "%.2f".format(state.grade.brightness), { editorViewModel.setGrade(state.grade.copy(brightness = it)) }) }
                            item { EditorSliderRow("Contrast", state.grade.contrast, 0.4f..2.0f, "%.2f".format(state.grade.contrast), { editorViewModel.setGrade(state.grade.copy(contrast = it)) }) }
                            item { EditorSliderRow("Saturation", state.grade.saturation, 0f..2f, "%.2f".format(state.grade.saturation), { editorViewModel.setGrade(state.grade.copy(saturation = it)) }) }
                            item { EditorSliderRow("Vibrance", state.grade.vibrance, -1f..1f, "%.2f".format(state.grade.vibrance), { editorViewModel.setGrade(state.grade.copy(vibrance = it)) }, accent = ElectricViolet) }
                            item { EditorSliderRow("Exposure", state.grade.exposure, -1f..1f, "%.2f".format(state.grade.exposure), { editorViewModel.setGrade(state.grade.copy(exposure = it)) }) }
                            item { EditorSliderRow("Gamma", state.grade.gamma, 0.4f..2.2f, "%.2f".format(state.grade.gamma), { editorViewModel.setGrade(state.grade.copy(gamma = it)) }, accent = SkyCyan) }
                            item { EditorSliderRow("Highlights", state.grade.highlights, -1f..1f, "%.2f".format(state.grade.highlights), { editorViewModel.setGrade(state.grade.copy(highlights = it)) }, accent = SkyCyan) }
                            item { EditorSliderRow("Shadows", state.grade.shadows, -1f..1f, "%.2f".format(state.grade.shadows), { editorViewModel.setGrade(state.grade.copy(shadows = it)) }, accent = ElectricViolet) }
                            item { EditorSliderRow("Temp", state.grade.temperature, -1f..1f, "%.2f".format(state.grade.temperature), { editorViewModel.setGrade(state.grade.copy(temperature = it)) }, accent = SkyCyan) }
                            item { EditorSliderRow("Tint", state.grade.tint, -1f..1f, "%.2f".format(state.grade.tint), { editorViewModel.setGrade(state.grade.copy(tint = it)) }) }
                            item { EditorSliderRow("Red Gain", state.grade.redGain, 0.5f..1.5f, "%.2f".format(state.grade.redGain), { editorViewModel.setGrade(state.grade.copy(redGain = it)) }, accent = ErrorRose) }
                            item { EditorSliderRow("Green Gain", state.grade.greenGain, 0.5f..1.5f, "%.2f".format(state.grade.greenGain), { editorViewModel.setGrade(state.grade.copy(greenGain = it)) }, accent = SuccessEmerald) }
                            item { EditorSliderRow("Blue Gain", state.grade.blueGain, 0.5f..1.5f, "%.2f".format(state.grade.blueGain), { editorViewModel.setGrade(state.grade.copy(blueGain = it)) }, accent = SkyCyan) }
                            item { EditorSliderRow("Vignette", state.grade.vignette, 0f..1f, "%.2f".format(state.grade.vignette), { editorViewModel.setGrade(state.grade.copy(vignette = it)) }) }
                            item { EditorSliderRow("Fade", state.grade.fade, 0f..1f, "%.2f".format(state.grade.fade), { editorViewModel.setGrade(state.grade.copy(fade = it)) }) }
                            item { EditorSliderRow("Sharpness", state.grade.sharpen, 0f..1f, "%.2f".format(state.grade.sharpen), { editorViewModel.setGrade(state.grade.copy(sharpen = it)) }) }
                            item { EditorSliderRow("Blur (GPU)", state.grade.blurRadius, 0f..25f, "${state.grade.blurRadius.toInt()}px", { editorViewModel.setGrade(state.grade.copy(blurRadius = it)) }, accent = SkyCyan) }
                        }
                    }
                    "TEXT" -> TypographyToolPanel(
                        state = state,
                        editorViewModel = editorViewModel,
                        onAddTextDialog = { showAddTextDialog = true },
                        onImportCustomFont = { fontPicker.launch("*/*") }
                    )
                    "AUDIO" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (recordingVoice) ErrorRose else ElectricViolet,
                                        modifier = Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (recordingVoice) {
                                                    recordingVoice = false
                                                    recorderEngine.stopRecording()?.let { (uri, dur) ->
                                                        editorViewModel.addAudioTrack(
                                                            AudioTrackLayer(
                                                                title = "Voice Over",
                                                                uri = uri,
                                                                durationMs = dur,
                                                                trimEndMs = dur,
                                                                isVoiceOver = true,
                                                                waveform = liveWaveform.toList().ifEmpty { List(24) { 0.4f } }
                                                            )
                                                        )
                                                    }
                                                } else {
                                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                    if (granted) {
                                                        if (recorderEngine.startRecording().isSuccess) {
                                                            liveWaveform.clear()
                                                            recordingVoice = true
                                                        }
                                                    } else {
                                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                }
                                            }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Icon(if (recordingVoice) Icons.Default.Stop else Icons.Default.Mic, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (recordingVoice) "Stop" else "Voice", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CharcoalElevated,
                                        border = BorderStroke(1.dp, SkyCyan.copy(0.5f)),
                                        modifier = Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp))
                                            .clickable { audioPicker.launch("audio/*") }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Icon(Icons.Default.MusicNote, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Import Audio", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            if (recordingVoice) {
                                item { TimelineWaveformBars(liveWaveform, ErrorRose, Modifier.fillMaxWidth().height(32.dp)) }
                            }
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BuiltInStudioCatalog.soundEffects) { (sfx, dur) ->
                                        FilterChip(false, { editorViewModel.addAudioTrack(AudioTrackLayer(title = sfx, durationMs = dur, trimEndMs = dur)) }, { Text(sfx) })
                                    }
                                }
                            }
                            items(state.audioTracks, key = { it.id }) { track ->
                                Surface(shape = RoundedCornerShape(10.dp), color = CharcoalElevated, modifier = Modifier.fillMaxWidth().clickable { editorViewModel.selectAudioTrack(track.id) }) {
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(track.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(84.dp), maxLines = 1)
                                            Slider(value = track.volume, onValueChange = { editorViewModel.updateAudioTrackVolume(track.id, it) }, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { editorViewModel.splitAudioTrackAtMidpoint(track.id) }) {
                                                Icon(Icons.Default.ContentCut, "Split audio", tint = SkyCyan, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { editorViewModel.updateAudioTrack(track.id) { it.copy(muted = !it.muted) } }) {
                                                Icon(if (track.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, "Mute audio", tint = if (track.muted) ErrorRose else TextSecondary, modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { editorViewModel.removeAudioTrack(track.id) }) {
                                                Icon(Icons.Default.Delete, "Remove track", tint = ErrorRose, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Speed:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                            listOf(0.75f, 1f, 1.5f).forEach { sp ->
                                                FilterChip(track.speed == sp, { editorViewModel.updateAudioTrack(track.id) { it.copy(speed = sp) } }, { Text("${sp}x") })
                                            }
                                        }
                                        val maxFade = track.trimmedDurationMs.coerceAtLeast(500L).toFloat().coerceAtMost(4000f)
                                        EditorSliderRow("Fade In", track.fadeInMs.toFloat().coerceIn(0f, maxFade), 0f..maxFade, "${track.fadeInMs}ms", { v ->
                                            editorViewModel.updateAudioTrackFade(track.id, fadeInMs = v.toLong())
                                        }, accent = SkyCyan)
                                        EditorSliderRow("Fade Out", track.fadeOutMs.toFloat().coerceIn(0f, maxFade), 0f..maxFade, "${track.fadeOutMs}ms", { v ->
                                            editorViewModel.updateAudioTrackFade(track.id, fadeOutMs = v.toLong())
                                        }, accent = ElectricViolet)
                                    }
                                }
                            }
                        }
                    }
                    "STICKERS" -> StickerAndShapeToolPanel(
                        state = state,
                        editorViewModel = editorViewModel,
                        onImportImageOverlay = { imageOverlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                    "FX" -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Text("Clip Transitions (rendered in MP4 export)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(TransitionStyle.entries) { tr ->
                                        FilterChip(selected = selectedClip?.transition == tr, onClick = { editorViewModel.setSelectedClipTransition(tr) }, label = { Text(if (tr.isPremium) "${tr.label} ★" else tr.label) })
                                    }
                                }
                                if (selectedClip != null && selectedClip.transition != TransitionStyle.NONE) {
                                    EditorSliderRow(
                                        "Duration",
                                        selectedClip.transitionDurationMs.toFloat().coerceIn(150f, 2000f),
                                        150f..2000f,
                                        "${selectedClip.transitionDurationMs}ms",
                                        { editorViewModel.setSelectedClipTransitionDuration(it.toLong()) },
                                        accent = SkyCyan
                                    )
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CharcoalElevated,
                                        modifier = Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp))
                                            .clickable { pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Icon(Icons.Default.Layers, null, tint = TrackOverlay, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Add PiP Layer", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selectedClip?.chromaKeyEnabled == true) SuccessEmerald.copy(0.25f) else CharcoalElevated,
                                        modifier = Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp))
                                            .clickable { editorViewModel.toggleSelectedClipChromaKey() }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Icon(Icons.Default.AutoFixHigh, null, tint = SuccessEmerald, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Chroma Key", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            if (selectedClip?.chromaKeyEnabled == true) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = selectedClip.chromaKeyColorHex == 0xFF00D146,
                                            onClick = { editorViewModel.setSelectedClipChromaKeyParams(colorHex = 0xFF00D146) },
                                            label = { Text("Green Screen") }
                                        )
                                        FilterChip(
                                            selected = selectedClip.chromaKeyColorHex == 0xFF0047FF,
                                            onClick = { editorViewModel.setSelectedClipChromaKeyParams(colorHex = 0xFF0047FF) },
                                            label = { Text("Blue Screen") }
                                        )
                                    }
                                    EditorSliderRow(
                                        "Key Similarity",
                                        selectedClip.chromaKeySimilarity,
                                        0.05f..0.70f,
                                        "${(selectedClip.chromaKeySimilarity * 100).toInt()}%",
                                        { editorViewModel.setSelectedClipChromaKeyParams(similarity = it) },
                                        accent = SuccessEmerald
                                    )
                                    EditorSliderRow(
                                        "Edge Smoothness",
                                        selectedClip.chromaKeySmoothness,
                                        0.01f..0.40f,
                                        "${(selectedClip.chromaKeySmoothness * 100).toInt()}%",
                                        { editorViewModel.setSelectedClipChromaKeyParams(smoothness = it) },
                                        accent = SkyCyan
                                    )
                                }
                            }
                            item {
                                Text(
                                    "Stacked GPU effects (blur, motion blur, sharpen, vignette, glow, tint, vibrance, gamma) render via OpenGL ES 2.0 in MP4 export. Optical stabilization is not yet implemented.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary.copy(0.75f)
                                )
                            }
                        }
                    }
                    "RATIO" -> CanvasAndRatioPanel(state, editorViewModel)
                }
            }
        }
    }

    if (showAddTextDialog) {
        AddStyledTextDialog(
            onDismiss = { showAddTextDialog = false },
            onConfirm = { txt, font, anim, colorHex, gradEnd, outline, shadow, pill ->
                editorViewModel.addTextLayer(
                    text = txt,
                    font = font,
                    animation = anim,
                    colorHex = colorHex,
                    gradientEndHex = gradEnd,
                    outline = outline,
                    shadow = shadow,
                    pill = pill,
                    context = context,
                    customFontPath = if (font == TextScriptFont.CUSTOM) customImportedFontPath else null
                )
                showAddTextDialog = false
            }
        )
    }

    if (showClipNumericDialog && selectedClip != null) {
        NumericTransformDialog(
            title = "Clip: ${selectedClip.label.take(18)}",
            initial = NumericTransformValues(
                posX = selectedClip.posX,
                posY = selectedClip.posY,
                scale = selectedClip.cropScale,
                rotationDegrees = selectedClip.rotationDegrees.toFloat(),
                opacity = selectedClip.opacity,
                anchorX = selectedClip.anchorX,
                anchorY = selectedClip.anchorY
            ),
            onDismiss = { showClipNumericDialog = false },
            onApply = { v ->
                editorViewModel.setSelectedClipTransform(
                    posX = v.posX,
                    posY = v.posY,
                    cropScale = v.scale,
                    rotationDegrees = v.rotationDegrees.toInt(),
                    opacity = v.opacity,
                    anchorX = v.anchorX,
                    anchorY = v.anchorY,
                    recordUndo = true
                )
                showClipNumericDialog = false
            }
        )
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf(state.grade.presetName) }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Save Custom Color Preset", color = TextPrimary) },
            text = { OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (presetName.isNotBlank()) {
                        onSaveCustomPreset(presetName, state.grade)
                        showSavePresetDialog = false
                    }
                }) { Text("Save", color = SkyCyan) }
            },
            dismissButton = { TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (showXmlDialog) {
        AlertDialog(
            onDismissRequest = { showXmlDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Pro Editor XML Project", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Export or import this project as validated Pro Editor XML (Schema v1), including clips, layers, keyframes, audio timing, and color grade.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val safeName = state.projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "pro_editor_project" }
                                xmlExportLauncher.launch("${safeName}.xml")
                            },
                            leadingIcon = { Icon(Icons.Default.FileDownload, null, Modifier.size(16.dp)) },
                            label = { Text("Export XML") },
                            modifier = Modifier.testTag("xml_export_button")
                        )
                        FilterChip(
                            selected = false,
                            onClick = { xmlImportLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                            leadingIcon = { Icon(Icons.Default.FileUpload, null, Modifier.size(16.dp)) },
                            label = { Text("Import XML") },
                            modifier = Modifier.testTag("xml_import_button")
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showXmlDialog = false }) { Text("Close", color = SkyCyan) } }
        )
    }
}

@Composable
fun AddStyledTextDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, TextScriptFont, TextAnimationStyle, Long, Long?, Boolean, Boolean, Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var font by remember { mutableStateOf(TextScriptFont.DISPLAY) }
    var anim by remember { mutableStateOf(TextAnimationStyle.SLIDE_UP) }
    var colorHex by remember { mutableStateOf(0xFFFFFFFF) }
    var gradientOn by remember { mutableStateOf(true) }
    var outline by remember { mutableStateOf(true) }
    var shadow by remember { mutableStateOf(true) }
    var pill by remember { mutableStateOf(false) }

    val colorChoices = listOf(0xFFFFFFFF to "White", 0xFF8B6BFF to "Violet", 0xFF38BDF8 to "Cyan", 0xFFF59E0B to "Gold", 0xFFF43F5E to "Rose")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Add Styled Text Layer", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Text (Urdu / Arabic / English)") })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(TextScriptFont.entries) { f ->
                        FilterChip(font == f, { font = f }, { Text(f.label) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(TextAnimationStyle.entries) { a ->
                        FilterChip(anim == a, { anim = a }, { Text(a.label) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(colorChoices) { (hex, label) ->
                        FilterChip(colorHex == hex, { colorHex = hex }, { Text(label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(gradientOn, { gradientOn = !gradientOn }, { Text("Gradient") })
                    FilterChip(outline, { outline = !outline }, { Text("Outline") })
                    FilterChip(pill, { pill = !pill }, { Text("Pill") })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isNotBlank()) {
                    onConfirm(text, font, anim, colorHex, if (gradientOn) 0xFF38BDF8 else null, outline, shadow, pill)
                }
            }) { Text("Add Layer", color = SkyCyan) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}
