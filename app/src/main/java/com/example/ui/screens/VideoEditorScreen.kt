package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.LayoutInflater
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.engine.AudioRecorderEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorGradeState
import com.example.model.TransitionStyle
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ArabicCairoFontFamily
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrackAudio
import com.example.ui.theme.TrackOverlay
import com.example.ui.theme.TrackText
import com.example.ui.theme.TrackVideo
import com.example.ui.theme.UrduNastaliqFontFamily
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatDuration
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onSaveProject: () -> Unit,
    onSaveCustomPreset: (String, ColorGradeState) -> Unit,
    onOpenExport: () -> Unit
) {
    val context = LocalContext.current
    var activeTool by remember { mutableStateOf("EDIT") }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    // Real voice recorder engine
    val recorderEngine = remember(context) { AudioRecorderEngine(context) }
    var recordingVoice by remember { mutableStateOf(false) }
    val liveWaveform = remember { mutableStateListOf<Float>() }

    // Media3 ExoPlayer bound to selected clip
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_ALL
        }
    }

    val selectedClip = state.selectedClip
    LaunchedEffect(selectedClip?.uri, selectedClip?.trimStartMs, selectedClip?.trimEndMs) {
        if (selectedClip != null) {
            val item = MediaItem.Builder()
                .setUri(selectedClip.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(selectedClip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(selectedClip.trimEndMs.coerceAtLeast(selectedClip.trimStartMs + 300L))
                        .build()
                )
                .build()
            exoPlayer.setMediaItem(item)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = state.playing
        }
    }

    LaunchedEffect(selectedClip?.speed, selectedClip?.muted, state.removeVideoAudio) {
        exoPlayer.playbackParameters = PlaybackParameters((selectedClip?.speed ?: 1f).coerceIn(0.25f, 4f))
        exoPlayer.volume = if (state.removeVideoAudio || selectedClip?.muted == true) 0f else (selectedClip?.volume ?: 1f)
    }

    LaunchedEffect(state.playing) {
        if (state.playing && selectedClip != null) {
            exoPlayer.play()
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(recordingVoice) {
        while (recordingVoice) {
            liveWaveform.add(recorderEngine.sampleNormalizedAmplitude())
            if (liveWaveform.size > 36) liveWaveform.removeAt(0)
            delay(120L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorderEngine.stopAndRelease()
            exoPlayer.release()
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) editorViewModel.importVideoUri(context, uri)
    }

    val pipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) editorViewModel.setPipOverlayUri(uri)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            editorViewModel.addAudioTrack(
                AudioTrackLayer(
                    title = uri.lastPathSegment?.substringAfterLast("/")?.take(22) ?: "Imported Audio",
                    uri = uri,
                    durationMs = 15_000L
                )
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val started = recorderEngine.startRecording()
            if (started.isSuccess) {
                liveWaveform.clear()
                recordingVoice = true
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        // Top Toolbar
        StudioTopBar(
            title = state.projectTitle,
            subtitle = "${state.aspectRatio.label} • ${formatDuration(state.totalDurationMs)} • ${state.clips.size} clips",
            onBack = onBack,
            actions = {
                IconButton(onClick = { editorViewModel.undo(context) }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = if (state.canUndo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = { editorViewModel.redo(context) }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, "Redo", tint = if (state.canRedo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = onSaveProject, modifier = Modifier.testTag("video_save_button")) {
                    Icon(Icons.Default.Save, "Auto-save project", tint = SkyCyan)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElectricViolet,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("video_export_button")
                        .clickable {
                            editorViewModel.updateExportSettings(state.exportSettings.copy(format = "MP4"))
                            onOpenExport()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FileDownload, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        )

        // Video Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CharcoalBase)
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (selectedClip != null) {
                Box(
                    modifier = Modifier
                        .aspectRatio(state.aspectRatio.toFloatRatio())
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, CharcoalOutline, RoundedCornerShape(14.dp))
                        .background(ObsidianBlack)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(
                                R.layout.view_studio_player,
                                null,
                                false
                            ) as PlayerView).apply {
                                useController = false
                                player = exoPlayer
                            }
                        },
                        update = { view -> view.player = exoPlayer },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle visual grading wash reflecting selected look
                    if (!state.grade.isDefault()) {
                        val tintOverlay = when {
                            state.grade.temperature > 0.1f -> Color(0xFFF59E0B).copy(alpha = (state.grade.temperature * 0.22f).coerceIn(0f, 0.25f))
                            state.grade.temperature < -0.1f -> Color(0xFF38BDF8).copy(alpha = (-state.grade.temperature * 0.22f).coerceIn(0f, 0.25f))
                            state.grade.tint > 0.15f -> Color(0xFF8B6BFF).copy(alpha = (state.grade.tint * 0.2f).coerceIn(0f, 0.22f))
                            else -> Color.Transparent
                        }
                        if (tintOverlay != Color.Transparent) {
                            Box(Modifier.fillMaxSize().background(tintOverlay))
                        }
                    }

                    // Active Text Overlay Preview
                    state.textLayers.forEach { layer ->
                        val fontFamily = when (layer.font) {
                            com.example.model.TextScriptFont.DISPLAY -> SpaceGroteskFontFamily
                            com.example.model.TextScriptFont.CLEAN -> PlusJakartaSansFontFamily
                            com.example.model.TextScriptFont.MONO -> JetBrainsMonoFontFamily
                            com.example.model.TextScriptFont.URDU -> UrduNastaliqFontFamily
                            com.example.model.TextScriptFont.ARABIC -> ArabicCairoFontFamily
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                                .then(
                                    if (layer.backgroundPill) Modifier.background(ObsidianBlack.copy(0.75f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp)
                                    else Modifier
                                )
                        ) {
                            Text(
                                text = layer.text,
                                fontFamily = fontFamily,
                                color = Color(layer.colorHex),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Optional PiP indicator badge
                    if (state.pipOverlayUri != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TrackOverlay.copy(0.85f),
                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                        ) {
                            Text("PiP Layer", style = MaterialTheme.typography.labelSmall, color = ObsidianBlack, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    }

                    // Optional Yaseen Edits creator watermark preview
                    if (state.exportSettings.includeCreatorWatermark) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ObsidianBlack.copy(0.62f),
                            border = BorderStroke(1.dp, ElectricViolet.copy(0.6f)),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        ) {
                            Text(
                                "Yaseen Edits",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                StudioCard(modifier = Modifier.fillMaxWidth(0.92f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.VideoLibrary, null, tint = ElectricViolet, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Import Video Clip", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Multi-layer timeline with real Media3 ExoPlayer preview & H.264 MP4 export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        GradientActionButton(
                            text = "Select Video from Gallery",
                            icon = Icons.Default.Add,
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "video_import_button"
                        )
                    }
                }
            }
        }

        // Playback Controls Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CharcoalElevated)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(state.playheadMs),
                style = MaterialTheme.typography.labelSmall,
                color = SkyCyan
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { editorViewModel.setPlaying(!state.playing) },
                    enabled = selectedClip != null,
                    modifier = Modifier.testTag("video_play_pause_button")
                ) {
                    Icon(
                        if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.playing) "Pause" else "Play",
                        tint = if (selectedClip != null) TextPrimary else TextSecondary.copy(0.4f),
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.testTag("video_add_clip_button")
                ) {
                    Icon(Icons.Default.Add, "Add clip", tint = ElectricViolet)
                }
            }
            Text(
                text = formatDuration(state.totalDurationMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Multi-Layer Timeline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0C13))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Video Track
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MovieCreation, null, tint = TrackVideo, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    if (state.clips.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CharcoalHigh,
                                modifier = Modifier.height(34.dp).width(160.dp)
                                    .clickable { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("+ Add Video Track", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    } else {
                        items(state.clips, key = { it.id }) { clip ->
                            val isSel = clip.id == selectedClip?.id
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TrackVideo.copy(alpha = if (isSel) 0.9f else 0.45f),
                                border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) SkyCyan else CharcoalOutline),
                                modifier = Modifier
                                    .height(36.dp)
                                    .width((clip.trimmedDurationMs / 100L).coerceIn(72L, 180L).toInt().dp)
                                    .clickable { editorViewModel.selectClip(clip.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(clip.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${clip.speed}x", style = MaterialTheme.typography.labelSmall, color = TextPrimary.copy(0.8f))
                                }
                            }
                        }
                    }
                }
            }

            // Text Track
            if (state.textLayers.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TextFields, null, tint = TrackText, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.textLayers, key = { it.id }) { layer ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = TrackText.copy(0.35f),
                                border = BorderStroke(1.dp, TrackText.copy(0.7f)),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(
                                    layer.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Audio Waveform Track
            if (state.audioTracks.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, null, tint = TrackAudio, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.audioTracks, key = { it.id }) { track ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = TrackAudio.copy(0.28f),
                                border = BorderStroke(1.dp, TrackAudio.copy(0.7f)),
                                modifier = Modifier.height(26.dp).width(140.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(track.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                                    WaveformMiniCanvas(track.waveform, TrackAudio, Modifier.width(42.dp).height(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tool Tabs
        val tools = listOf(
            "EDIT" to Pair("Edit", Icons.Default.ContentCut),
            "GRADE" to Pair("Color", Icons.Default.Tune),
            "TEXT" to Pair("Text", Icons.Default.TextFields),
            "AUDIO" to Pair("Audio", Icons.Default.GraphicEq),
            "FX" to Pair("FX / PiP", Icons.Default.Layers),
            "RATIO" to Pair("Canvas", Icons.Default.Crop)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().background(CharcoalElevated),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(tools) { (key, info) ->
                FilterChip(
                    selected = activeTool == key,
                    onClick = { activeTool = key },
                    leadingIcon = { Icon(info.second, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(info.first) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = TextPrimary,
                        selectedLeadingIconColor = TextPrimary
                    )
                )
            }
        }

        // Active Tool Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .background(ObsidianBlack)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            when (activeTool) {
                "EDIT" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedClip != null) {
                            Text(
                                "Trim ${selectedClip.label}: ${formatDuration(selectedClip.trimStartMs)} – ${formatDuration(selectedClip.trimEndMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyCyan
                            )
                            val dur = selectedClip.originalDurationMs.toFloat().coerceAtLeast(1000f)
                            RangeSlider(
                                value = selectedClip.trimStartMs.toFloat()..selectedClip.trimEndMs.toFloat(),
                                onValueChange = { range ->
                                    editorViewModel.updateSelectedClipTrim(range.start.toLong(), range.endInclusive.toLong())
                                },
                                valueRange = 0f..dur,
                                colors = SliderDefaults.colors(thumbColor = SkyCyan, activeTrackColor = ElectricViolet)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                SmallToolAction(Icons.Default.ContentCut, "Split") { editorViewModel.splitSelectedClipAtMidpoint() }
                            }
                            item {
                                SmallToolAction(Icons.Default.ContentCopy, "Duplicate") { editorViewModel.duplicateSelectedClip() }
                            }
                            item {
                                SmallToolAction(Icons.AutoMirrored.Filled.RotateRight, "Rotate") { editorViewModel.rotateSelectedClip() }
                            }
                            item {
                                SmallToolAction(
                                    if (selectedClip?.muted == true) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    if (selectedClip?.muted == true) "Unmute" else "Mute"
                                ) { editorViewModel.toggleSelectedClipMute() }
                            }
                            item {
                                SmallToolAction(Icons.Default.Diamond, "Keyframe") { editorViewModel.addKeyframeAtCurrentTime() }
                            }
                            item {
                                SmallToolAction(Icons.Default.Delete, "Delete", ErrorRose) { editorViewModel.deleteSelectedClip() }
                            }
                        }
                        // Speed chips
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Speed, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            listOf(0.5f, 1f, 1.5f, 2f).forEach { spd ->
                                FilterChip(
                                    selected = selectedClip?.speed == spd,
                                    onClick = { editorViewModel.setSelectedClipSpeed(spd) },
                                    label = { Text("${spd}x") }
                                )
                            }
                        }
                    }
                }
                "GRADE" -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BuiltInStudioCatalog.filters) { filter ->
                                    FilterChip(
                                        selected = state.grade.presetName == filter.name,
                                        onClick = { editorViewModel.applyFilter(filter) },
                                        label = { Text(filter.name) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showSavePresetDialog = true },
                                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Save LUT") }
                                    )
                                }
                            }
                        }
                        item { EditorSliderRow("Brightness", state.grade.brightness, -0.6f..0.6f, "%.2f".format(state.grade.brightness), { editorViewModel.setGrade(state.grade.copy(brightness = it)) }) }
                        item { EditorSliderRow("Contrast", state.grade.contrast, 0.4f..2.0f, "%.2f".format(state.grade.contrast), { editorViewModel.setGrade(state.grade.copy(contrast = it)) }) }
                        item { EditorSliderRow("Saturation", state.grade.saturation, 0f..2f, "%.2f".format(state.grade.saturation), { editorViewModel.setGrade(state.grade.copy(saturation = it)) }) }
                        item { EditorSliderRow("Temperature", state.grade.temperature, -1f..1f, "%.2f".format(state.grade.temperature), { editorViewModel.setGrade(state.grade.copy(temperature = it)) }, accent = SkyCyan) }
                        item { EditorSliderRow("Tint", state.grade.tint, -1f..1f, "%.2f".format(state.grade.tint), { editorViewModel.setGrade(state.grade.copy(tint = it)) }) }
                        item { EditorSliderRow("Red Gain", state.grade.redGain, 0.5f..1.5f, "%.2f".format(state.grade.redGain), { editorViewModel.setGrade(state.grade.copy(redGain = it)) }, accent = ErrorRose) }
                        item { EditorSliderRow("Blue Gain", state.grade.blueGain, 0.5f..1.5f, "%.2f".format(state.grade.blueGain), { editorViewModel.setGrade(state.grade.copy(blueGain = it)) }, accent = SkyCyan) }
                    }
                }
                "TEXT" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientActionButton(
                            text = "Add Urdu / Arabic / English Text",
                            icon = Icons.Default.TextFields,
                            onClick = { showAddTextDialog = true },
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.textLayers, key = { it.id }) { layer ->
                                Surface(shape = RoundedCornerShape(10.dp), color = CharcoalElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${layer.text} • ${layer.font.label}", color = TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { editorViewModel.removeTextLayer(layer.id) }) {
                                            Text("Delete", color = ErrorRose)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "AUDIO" -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (recordingVoice) ErrorRose else ElectricViolet,
                                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (recordingVoice) {
                                                recordingVoice = false
                                                val rec = recorderEngine.stopRecording()
                                                if (rec != null) {
                                                    editorViewModel.addAudioTrack(
                                                        AudioTrackLayer(
                                                            title = "Voice Over",
                                                            uri = rec.first,
                                                            durationMs = rec.second,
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
                                        Text(if (recordingVoice) "Stop Voice" else "Record Voice", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CharcoalElevated,
                                    border = BorderStroke(1.dp, SkyCyan.copy(0.5f)),
                                    modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                        .clickable { audioPicker.launch("audio/*") }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Default.MusicNote, null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import Music", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        if (recordingVoice) {
                            item {
                                WaveformMiniCanvas(liveWaveform, ErrorRose, Modifier.fillMaxWidth().height(34.dp))
                            }
                        }
                        item {
                            Text("Built-in Sound Effects", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(BuiltInStudioCatalog.soundEffects) { (sfx, dur) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { editorViewModel.addAudioTrack(AudioTrackLayer(title = sfx, durationMs = dur)) },
                                        label = { Text(sfx) }
                                    )
                                }
                            }
                        }
                        items(state.audioTracks, key = { it.id }) { track ->
                            Surface(shape = RoundedCornerShape(10.dp), color = CharcoalElevated, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(track.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(88.dp), maxLines = 1)
                                    Slider(
                                        value = track.volume,
                                        onValueChange = { editorViewModel.updateAudioTrackVolume(track.id, it) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { editorViewModel.removeAudioTrack(track.id) }) {
                                        Icon(Icons.Default.Delete, "Remove track", tint = ErrorRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                "FX" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Transitions", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TransitionStyle.entries) { tr ->
                                FilterChip(
                                    selected = selectedClip?.transition == tr,
                                    onClick = { editorViewModel.setSelectedClipTransition(tr) },
                                    label = { Text(if (tr.isPremium) "${tr.label} ★" else tr.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                    .clickable { pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Layers, null, tint = TrackOverlay, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (state.pipOverlayUri != null) "PiP Active" else "Add PiP", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedClip?.chromaKeyEnabled == true) SuccessEmerald.copy(0.25f) else CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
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
                }
                "RATIO" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Canvas Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AspectRatioOption.entries) { ratio ->
                                FilterChip(
                                    selected = state.aspectRatio == ratio,
                                    onClick = { editorViewModel.setAspectRatio(ratio) },
                                    label = { Text(ratio.label) }
                                )
                            }
                        }
                        FilterChip(
                            selected = state.exportSettings.includeCreatorWatermark,
                            onClick = {
                                editorViewModel.updateExportSettings(
                                    state.exportSettings.copy(includeCreatorWatermark = !state.exportSettings.includeCreatorWatermark)
                                )
                            },
                            label = { Text("Yaseen Edits Export Watermark: ${if (state.exportSettings.includeCreatorWatermark) "ON" else "OFF"}") }
                        )
                    }
                }
            }
        }
    }

    if (showAddTextDialog) {
        AddTypographyDialog(
            onDismiss = { showAddTextDialog = false },
            onAdd = { text, font, anim, colorHex, gradHex, outline, shadow, pill ->
                editorViewModel.addTextLayer(text, font, anim, colorHex, gradHex, outline, shadow, pill)
                showAddTextDialog = false
            }
        )
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = CharcoalElevated,
            title = { Text("Save Custom LUT Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (presetName.isNotBlank()) {
                        onSaveCustomPreset(presetName.trim(), state.grade)
                        showSavePresetDialog = false
                    }
                }) { Text("Save", color = SkyCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun SmallToolAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, CharcoalOutline),
        modifier = Modifier
            .height(56.dp)
            .width(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun WaveformMiniCanvas(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val count = values.size
        val step = size.width / count
        val barW = (step * 0.55f).coerceAtLeast(2f)
        values.forEachIndexed { idx, v ->
            val bh = (v.coerceIn(0.1f, 1f) * size.height).coerceAtLeast(3f)
            val x = idx * step + (step - barW) / 2f
            val y = (size.height - bh) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
