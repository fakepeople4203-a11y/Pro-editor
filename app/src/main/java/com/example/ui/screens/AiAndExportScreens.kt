package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.ExportHistoryRecord
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.PhotoProcessingEngine
import com.example.engine.VideoExportEngine
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.ExportUiState
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHigh
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.data.ImportedFontRecord
import com.example.model.StudioLayer
import com.example.viewmodel.AiBgRemovalUiState
import com.example.viewmodel.AiCaptionsUiState
import com.example.viewmodel.AiEnhanceUiState
import com.example.viewmodel.AiGradeUiState
import com.example.viewmodel.AiImageUiState
import com.example.viewmodel.AiTextUiState
import com.example.viewmodel.AiToolsViewModel
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatDuration
import java.io.File

@Composable
fun AiToolsCenterScreen(
    aiCredits: Long,
    textState: AiTextUiState,
    gradeState: AiGradeUiState,
    imageState: AiImageUiState,
    aiViewModel: AiToolsViewModel,
    onConsumeCredit: () -> Unit,
    onApplySuggestedGrade: (ColorGradeState) -> Unit,
    onLoadGeneratedBitmapToPhotoStudio: (Bitmap) -> Unit,
    onBack: () -> Unit,
    enhanceState: AiEnhanceUiState = AiEnhanceUiState.Idle,
    bgRemovalState: AiBgRemovalUiState = AiBgRemovalUiState.Idle,
    captionsState: AiCaptionsUiState = AiCaptionsUiState.Idle,
    importedFonts: List<ImportedFontRecord> = emptyList(),
    onAddCaptionLayersToTimeline: (List<StudioLayer>) -> Unit = {},
    onOpenEditDoctor: () -> Unit = {},
    onOpenStyleDna: () -> Unit = {},
    onOpenEmotionSync: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf("ENHANCER") }
    var promptInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(
            title = "AI Lab Studio",
            subtitle = "On-Device Engines + Gemini AI • $aiCredits credits",
            onBack = onBack
        )

        val tabs = listOf(
            "ENHANCER" to "Enhancer",
            "BG_REMOVE" to "BG Remover",
            "COLOR" to "Color AI",
            "CAPTIONS" to "Urdu Captions",
            "CREATIVE" to "Creative AI"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { (key, label) ->
                FilterChip(
                    selected = selectedTab == key,
                    onClick = { selectedTab = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = ObsidianBlack
                    ),
                    modifier = Modifier.testTag("ai_tab_${key.lowercase()}")
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                    Text("Signature Studios", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onOpenEditDoctor,
                                label = { Text("AI Edit Doctor") },
                                modifier = Modifier.testTag("ailab_open_doctor_button")
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onOpenStyleDna,
                                label = { Text("Style DNA") },
                                modifier = Modifier.testTag("ailab_open_style_dna_button")
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = onOpenEmotionSync,
                                label = { Text("Emotion Sync") },
                                modifier = Modifier.testTag("ailab_open_emotion_sync_button")
                            )
                        }
                    }
                }
            }
            when (selectedTab) {
                "ENHANCER" -> {
                    item {
                        AiEnhancerSection(
                            enhanceState = enhanceState,
                            aiViewModel = aiViewModel,
                            onOpenInPhotoStudio = onLoadGeneratedBitmapToPhotoStudio
                        )
                    }
                }

                "BG_REMOVE" -> {
                    item {
                        AiBgRemoverSection(
                            bgState = bgRemovalState,
                            aiViewModel = aiViewModel,
                            onOpenInPhotoStudio = onLoadGeneratedBitmapToPhotoStudio
                        )
                    }
                }

                "COLOR" -> {
                    item {
                        AiColorLabSection(
                            gradeState = gradeState,
                            aiViewModel = aiViewModel,
                            onConsumeCredit = onConsumeCredit,
                            onApplySuggestedGrade = onApplySuggestedGrade
                        )
                    }
                }

                "CAPTIONS" -> {
                    item {
                        AiUrduCaptionsSection(
                            captionsState = captionsState,
                            aiViewModel = aiViewModel,
                            importedFonts = importedFonts,
                            onConsumeCredit = onConsumeCredit,
                            onAddCaptionLayersToTimeline = onAddCaptionLayersToTimeline
                        )
                    }
                }

                "CREATIVE" -> {
                    item {
                        StudioCard(modifier = Modifier.fillMaxWidth()) {
                            Text("AI Editing Advisor, Captions & Translator", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Ask for hook scripts, auto-caption lines, viral hashtags, or translate captions into Urdu (اردو), Arabic (العربية), or English.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(false, { promptInput = "Write 5 punchy cinematic reel caption hooks for a rainy night street edit." }, { Text("Reel Hooks") }, leadingIcon = { Icon(Icons.Default.Subtitles, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    FilterChip(false, { promptInput = "Translate this video subtitle into poetic Urdu and Arabic: 'Chase the light beyond the shadows.'" }, { Text("Urdu/Arabic") }, leadingIcon = { Icon(Icons.Default.Translate, null, Modifier.size(16.dp)) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                label = { Text("Describe your edit or caption request") },
                                modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
                                minLines = 2
                            )
                            Spacer(Modifier.height(12.dp))
                            GradientActionButton(
                                text = "Run Gemini AI",
                                icon = Icons.Default.AutoAwesome,
                                enabled = promptInput.isNotBlank() && textState !is AiTextUiState.Loading,
                                onClick = { aiViewModel.runAiTextTool(promptInput, onConsumeCredit) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "ai_run_button"
                            )
                        }
                    }

                    item {
                        when (textState) {
                            is AiTextUiState.Idle -> Unit
                            is AiTextUiState.Loading -> StudioCard(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(color = SkyCyan, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text("Gemini is crafting your edit plan...", color = TextPrimary)
                                }
                            }
                            is AiTextUiState.Streaming -> StudioCard(Modifier.fillMaxWidth(), borderColor = SkyCyan.copy(0.5f)) {
                                Text("LIVE OUTPUT", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                                Spacer(Modifier.height(6.dp))
                                Text(textState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            is AiTextUiState.Success -> StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.5f)) {
                                Text("AI RESPONSE", style = MaterialTheme.typography.labelSmall, color = SuccessEmerald)
                                Spacer(Modifier.height(6.dp))
                                Text(textState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            is AiTextUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ErrorOutline, null, tint = ErrorRose)
                                    Spacer(Modifier.width(8.dp))
                                    Text(textState.message, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                                }
                            }
                        }
                    }
                    item {
                        StudioCard(modifier = Modifier.fillMaxWidth()) {
                            Text("AI Image Generation & Photo Editing", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Uses Gemini Nano Banana (gemini-nano-banana-2.1). Note: Runtime image generation requires a Firebase Blaze billing plan on the backend project.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                label = { Text("Describe background/image or edit instruction") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GradientActionButton(
                                    text = "Generate Image",
                                    icon = Icons.Default.Image,
                                    enabled = promptInput.isNotBlank() && imageState !is AiImageUiState.Loading,
                                    onClick = { aiViewModel.generateAiImage(promptInput, onConsumeCredit) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Features like on-device video super-resolution, object removal masking, and live speech-to-text transcription require dedicated native ML/external cloud APIs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    item {
                        when (imageState) {
                            is AiImageUiState.Idle -> Unit
                            is AiImageUiState.Loading -> StudioCard(Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    CircularProgressIndicator(color = GoldCreator)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Generating image with Nano Banana (30–60s)...", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is AiImageUiState.Success -> StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.5f)) {
                                Image(
                                    bitmap = imageState.bitmap.asImageBitmap(),
                                    contentDescription = "AI generated artwork",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(10.dp))
                                GradientActionButton(
                                    text = "Open in Photo Studio",
                                    icon = Icons.Default.ColorLens,
                                    onClick = { onLoadGeneratedBitmapToPhotoStudio(imageState.bitmap) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is AiImageUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                                Text("Error: ${imageState.message}", style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

@Composable
fun ExportScreen(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onExportSuccessNotify: (String) -> Unit,
    onBack: () -> Unit,
    onExportRecorded: (ExportHistoryRecord) -> Unit = {},
    onOpenEditDoctor: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings = state.exportSettings
    val exportState = state.exportState

    LaunchedEffect(exportState) {
        if (exportState is ExportUiState.Success) {
            val outFile = File(exportState.outputPath)
            onExportRecorded(
                ExportHistoryRecord(
                    fileName = outFile.name,
                    filePath = exportState.outputPath,
                    mediaType = if (settings.format == "MP4") "VIDEO" else "PHOTO",
                    mimeType = exportState.mimeType,
                    resolutionLabel = "${settings.resolutionHeight}p",
                    fps = if (settings.format == "MP4") settings.fps else 0,
                    codec = if (settings.format == "MP4") (if (settings.videoCodec == "H265") "HEVC" else "H.264") else settings.format,
                    sizeBytes = outFile.length().coerceAtLeast(0L)
                )
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        StudioTopBar(
            title = "Export Engine",
            subtitle = "${state.customCanvas.label(state.aspectRatio)} • ${state.layers.count { it.visible }} layers • ${state.layers.sumOf { it.keyframes.size }} KF",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f).navigationBarsPadding()
        ) {
            item {
                val durationSec = (state.totalDurationMs.coerceAtLeast(1000L)) / 1000.0
                val estSizeMb = ((settings.videoBitrateMbps + settings.audioBitrateKbps / 1000.0) * durationSec) / 8.0
                val codecLabel = if (settings.videoCodec == "H265") "HEVC" else "H.264"
                StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = SkyCyan.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(state.projectTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                if (settings.format == "MP4") {
                                    "${settings.resolutionHeight}p • ${settings.fps} FPS • $codecLabel • ${formatDuration(state.totalDurationMs)}"
                                } else {
                                    "${settings.format} Image • ${settings.resolutionHeight}p • ${settings.qualityPercent}% quality"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyCyan
                            )
                        }
                        if (settings.format == "MP4") {
                            StatusPill(
                                label = "~${"%.1f".format(estSizeMb.coerceAtLeast(0.1))} MB",
                                accent = ElectricViolet,
                                testTag = "export_estimated_size_pill"
                            )
                        }
                    }
                }
            }
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Output Format", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MP4", "PNG", "JPEG").forEach { fmt ->
                            FilterChip(
                                selected = settings.format == fmt,
                                onClick = { editorViewModel.updateExportSettings(settings.copy(format = fmt), context) },
                                label = { Text(fmt) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricViolet,
                                    selectedLabelColor = ObsidianBlack
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val capabilities = remember(settings.videoCodec) {
                        com.example.engine.ExportCodecSupport.queryCapabilities(preferHevc = settings.videoCodec == "H265")
                    }
                    Text("Resolution", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                480 to "480p SD",
                                720 to "720p HD",
                                1080 to "1080p FHD",
                                1440 to "1440p QHD",
                                2160 to "4K UHD"
                            )
                        ) { (h, label) ->
                            val supported = settings.format != "MP4" || capabilities.isResolutionSupported(h)
                            FilterChip(
                                selected = settings.resolutionHeight == h,
                                enabled = supported,
                                onClick = { editorViewModel.updateExportSettings(settings.copy(resolutionHeight = h), context) },
                                label = { Text(if (supported) label else "$label (N/A)") },
                                modifier = Modifier.testTag("export_res_$h")
                            )
                        }
                    }
                    if (settings.format == "MP4") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (capabilities.isFallbackEstimate) {
                                "Hardware encoder limits couldn't be queried; safe 1080p / 30 FPS defaults active with automatic fallback."
                            } else {
                                "Device encoder supports up to ${capabilities.maxSupportedHeight}p" +
                                    if (capabilities.supports60FpsAt1080p) " • 60 FPS ready" else " • up to 30 FPS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyCyan
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("Frame Rate (Target FPS)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(24, 30, 60).forEach { fps ->
                                val fpsSupported = fps <= 30 || capabilities.isFpsSupported(settings.resolutionHeight, fps)
                                FilterChip(
                                    selected = settings.fps == fps,
                                    enabled = fpsSupported,
                                    onClick = { editorViewModel.updateExportSettings(settings.copy(fps = fps)) },
                                    label = { Text(if (fpsSupported) "$fps FPS" else "$fps FPS (N/A)") },
                                    modifier = Modifier.testTag("export_fps_$fps")
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        val hevcSupported = capabilities.hevcSupported
                        Text("Video Codec", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.videoCodec != "H265",
                                onClick = { editorViewModel.updateExportSettings(settings.copy(videoCodec = "H264")) },
                                label = { Text("H.264 (AVC)") },
                                modifier = Modifier.testTag("export_codec_h264")
                            )
                            FilterChip(
                                selected = settings.videoCodec == "H265",
                                enabled = hevcSupported,
                                onClick = { editorViewModel.updateExportSettings(settings.copy(videoCodec = "H265")) },
                                label = { Text(if (hevcSupported) "H.265 (HEVC)" else "H.265 (Unsupported)") },
                                modifier = Modifier.testTag("export_codec_h265")
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Include Audio Track", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    if (state.removeVideoAudio) "Muted export — video track only" else "Export original clip & added audio tracks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = !state.removeVideoAudio,
                                onCheckedChange = { includeAudio -> editorViewModel.setRemoveVideoAudio(!includeAudio) },
                                modifier = Modifier.testTag("export_include_audio_switch")
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        EditorSliderRow(
                            label = "Video Bitrate",
                            value = settings.videoBitrateMbps.toFloat().coerceIn(2f, 30f),
                            valueRange = 2f..30f,
                            valueLabel = "${settings.videoBitrateMbps} Mbps",
                            onValueChange = { editorViewModel.updateExportSettings(settings.copy(videoBitrateMbps = it.toInt())) }
                        )

                        Spacer(Modifier.height(10.dp))
                        Text("Audio Quality (Target)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(64, 96, 128, 192, 256)) { kbps ->
                                FilterChip(
                                    selected = settings.audioBitrateKbps == kbps,
                                    enabled = !state.removeVideoAudio,
                                    onClick = { editorViewModel.updateExportSettings(settings.copy(audioBitrateKbps = kbps)) },
                                    label = { Text("${kbps} kbps") },
                                    modifier = Modifier.testTag("export_audio_kbps_$kbps")
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Note: Audio bitrate estimates output size; Media3 Transformer selects the device AAC encoder bitrate automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    EditorSliderRow(
                        label = "Output Quality",
                        value = settings.qualityPercent.toFloat(),
                        valueRange = 50f..100f,
                        valueLabel = "${settings.qualityPercent}%",
                        onValueChange = { editorViewModel.updateExportSettings(settings.copy(qualityPercent = it.toInt())) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Yaseen EditX Creator Watermark", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Toggle brand badge baked onto exported media", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.includeCreatorWatermark,
                            onCheckedChange = {
                                editorViewModel.updateExportSettings(settings.copy(includeCreatorWatermark = it), context)
                            },
                            modifier = Modifier.testTag("export_watermark_switch")
                        )
                    }
                }
            }

            item {
                when (exportState) {
                    is ExportUiState.Idle -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenEditDoctor,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CharcoalElevated,
                                    contentColor = SkyCyan
                                ),
                                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("export_run_doctor_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Run AI Edit Doctor Before Export")
                            }
                            GradientActionButton(
                                text = if (settings.format == "MP4") "Render & Save Real MP4" else "Render & Save ${settings.format}",
                                icon = Icons.Default.FileDownload,
                                onClick = { editorViewModel.startExport(context, onExportSuccessNotify) },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "start_real_export_button"
                            )
                        }
                    }
                    is ExportUiState.Exporting -> StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = SkyCyan.copy(0.5f)) {
                        Text(exportState.stage, style = MaterialTheme.typography.titleSmall, color = SkyCyan)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = ElectricViolet
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${exportState.progressPercent}% complete", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            Button(
                                onClick = { editorViewModel.cancelExport() },
                                colors = ButtonDefaults.textButtonColors(contentColor = ErrorRose)
                            ) {
                                Icon(Icons.Default.Cancel, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cancel")
                            }
                        }
                    }
                    is ExportUiState.Success -> StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.6f)) {
                        val outFile = remember(exportState.outputPath) { File(exportState.outputPath) }
                        val sizeMb = remember(exportState.fileSizeBytes) {
                            "%.2f MB".format(exportState.fileSizeBytes / (1024f * 1024f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = SuccessEmerald, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Export Verified on Disk", style = MaterialTheme.typography.titleMedium, color = SuccessEmerald)
                                Text(exportState.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text("${outFile.name} • $sizeMb", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (exportState.mimeType.startsWith("video/")) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        VideoExportEngine.openExportedVideoPreview(
                                            context = context,
                                            file = outFile,
                                            galleryUri = exportState.galleryUri
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalElevated, contentColor = SkyCyan),
                                    border = BorderStroke(1.dp, SkyCyan.copy(0.45f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("preview_exported_video_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Preview Video")
                                }
                                if (exportState.galleryUri != null) {
                                    Button(
                                        onClick = { VideoExportEngine.openInGallery(context, exportState.galleryUri) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CharcoalElevated, contentColor = GoldCreator),
                                        border = BorderStroke(1.dp, GoldCreator.copy(0.45f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_in_gallery_button")
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Gallery")
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GradientActionButton(
                                text = "Share Media",
                                icon = Icons.Default.Share,
                                onClick = {
                                    PhotoProcessingEngine.shareExportedFile(
                                        context,
                                        outFile,
                                        exportState.mimeType
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "share_exported_media_button"
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CharcoalElevated,
                                border = BorderStroke(1.dp, SkyCyan.copy(0.4f)),
                                modifier = Modifier.height(52.dp).clip(RoundedCornerShape(14.dp))
                            ) {
                                Button(
                                    onClick = { editorViewModel.resetExportState() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary),
                                    modifier = Modifier.testTag("export_done_button")
                                ) { Text("Done") }
                            }
                        }
                    }
                    is ExportUiState.Error -> StudioCard(modifier = Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.55f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, null, tint = ErrorRose)
                            Spacer(Modifier.width(8.dp))
                            Text(exportState.message, style = MaterialTheme.typography.bodySmall, color = ErrorRose, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Tip: Try 480p/720p H.264, disable extra audio if muted, and ensure free storage is available.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { editorViewModel.resetExportState() },
                                colors = ButtonDefaults.textButtonColors(contentColor = SkyCyan),
                                modifier = Modifier.weight(1f).testTag("export_dismiss_error_button")
                            ) { Text("Adjust Settings") }
                            Button(
                                onClick = {
                                    editorViewModel.resetExportState()
                                    editorViewModel.startExport(context, onExportSuccessNotify)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet, contentColor = ObsidianBlack),
                                modifier = Modifier.weight(1f).testTag("export_retry_button")
                            ) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }
}
