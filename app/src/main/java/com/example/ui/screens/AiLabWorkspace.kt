package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ImportedFontRecord
import com.example.engine.BgReplaceMode
import com.example.engine.CaptionSegment
import com.example.engine.PhotoProcessingEngine
import com.example.engine.PremiumUrduCaptionPresets
import com.example.engine.UrduCaptionPreset
import com.example.engine.UrduCaptionsEngine
import com.example.model.ColorGradeState
import com.example.model.StudioLayer
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GoldCreator
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.StudioCoralPink
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.AiBgRemovalUiState
import com.example.viewmodel.AiCaptionsUiState
import com.example.viewmodel.AiEnhanceUiState
import com.example.viewmodel.AiGradeUiState
import com.example.viewmodel.AiToolsViewModel
import com.example.viewmodel.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

internal fun saveBitmapToAppPng(context: android.content.Context, bitmap: Bitmap, prefix: String): File {
    val dir = File(context.filesDir, "ai_lab_outputs").apply { mkdirs() }
    val out = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
    FileOutputStream(out).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
    }
    return out
}

/**
 * 1) Real on-device AI Photo Enhancer section (2x upscale, denoise, sharpen, auto-light, portrait warmth)
 */
@Composable
fun AiEnhancerSection(
    enhanceState: AiEnhanceUiState,
    aiViewModel: AiToolsViewModel,
    onOpenInPhotoStudio: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var upscale2x by remember { mutableStateOf(true) }
    var denoise by remember { mutableStateOf(true) }
    var sharpen by remember { mutableStateOf(true) }
    var autoLight by remember { mutableStateOf(true) }
    var portraitBoost by remember { mutableStateOf(false) }
    var showBefore by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedPhoto = PhotoProcessingEngine.loadBitmapSafely(context, uri, 1024)
            showBefore = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(Modifier.fillMaxWidth()) {
            Text("On-Device HD Photo Enhancer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Real pixel-level 2x upscale (max 2048px), edge-preserving noise smoothing, unsharp-mask sharpen, auto-levels lighting recovery & vibrance. Works offline.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))

            val displayBitmap = when {
                enhanceState is AiEnhanceUiState.Success && !showBefore -> enhanceState.enhanced
                enhanceState is AiEnhanceUiState.Success && showBefore -> enhanceState.original
                else -> pickedPhoto
            }

            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = if (showBefore) "Original photo" else "Enhanced photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBlack)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (enhanceState is AiEnhanceUiState.Success && !showBefore) {
                        "Enhanced: ${enhanceState.enhanced.width}×${enhanceState.enhanced.height}px"
                    } else {
                        "Original: ${displayBitmap.width}×${displayBitmap.height}px"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioCoralPink
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(upscale2x, { upscale2x = !upscale2x }, { Text("2× Upscale") })
                FilterChip(denoise, { denoise = !denoise }, { Text("Denoise") })
                FilterChip(sharpen, { sharpen = !sharpen }, { Text("Sharpen") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(autoLight, { autoLight = !autoLight }, { Text("Auto Light") })
                FilterChip(portraitBoost, { portraitBoost = !portraitBoost }, { Text("Portrait Warmth") })
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, CharcoalOutline),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary),
                        modifier = Modifier.testTag("enhancer_pick_photo")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
                GradientActionButton(
                    text = "Enhance Now",
                    icon = Icons.Default.AutoFixHigh,
                    enabled = pickedPhoto != null && enhanceState !is AiEnhanceUiState.Processing,
                    onClick = {
                        pickedPhoto?.let {
                            showBefore = false
                            aiViewModel.runPhotoEnhancer(it, upscale2x, denoise, sharpen, autoLight, portraitBoost)
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    testTag = "enhancer_run_button"
                )
            }
        }

        when (enhanceState) {
            is AiEnhanceUiState.Idle -> Unit
            is AiEnhanceUiState.Processing -> StudioCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = StudioCoralPink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Upscaling, smoothing noise & recovering detail...", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiEnhanceUiState.Success -> StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.5f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = showBefore,
                        onClick = { showBefore = !showBefore },
                        leadingIcon = { Icon(Icons.Default.Compare, null, Modifier.size(16.dp)) },
                        label = { Text(if (showBefore) "Showing Before" else "Before / After") },
                        modifier = Modifier.testTag("enhancer_before_after")
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    saveBitmapToAppPng(context, enhanceState.enhanced, "enhanced")
                                }
                                Toast.makeText(context, "Saved PNG: ${file.name}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Save, null, Modifier.size(16.dp)) },
                        label = { Text("Save PNG") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                GradientActionButton(
                    text = "Open in Photo Studio",
                    icon = Icons.Default.ColorLens,
                    onClick = { onOpenInPhotoStudio(enhanceState.enhanced) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "enhancer_open_studio"
                )
            }
            is AiEnhanceUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                Text(enhanceState.message, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * 2) Real on-device Background Remover (border-seeded flood-fill + chroma/luma mask + feathered alpha)
 */
@Composable
fun AiBgRemoverSection(
    bgState: AiBgRemovalUiState,
    aiViewModel: AiToolsViewModel,
    onOpenInPhotoStudio: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var customBgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var bgMode by remember { mutableStateOf(BgReplaceMode.TRANSPARENT) }
    var solidColorInt by remember { mutableIntStateOf(android.graphics.Color.parseColor("#292725")) }
    var tolerance by remember { mutableFloatStateOf(0.24f) }
    var showBefore by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedPhoto = PhotoProcessingEngine.loadBitmapSafely(context, uri, 900)
            showBefore = false
        }
    }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            customBgBitmap = PhotoProcessingEngine.loadBitmapSafely(context, uri, 900)
            bgMode = BgReplaceMode.CUSTOM_IMAGE
        }
    }

    val solidSwatches = listOf(
        "#171717" to Color(0xFF171717),
        "#292725" to Color(0xFF292725),
        "#F2EEE7" to Color(0xFFF2EEE7),
        "#D58B72" to Color(0xFFD58B72),
        "#386641" to Color(0xFF386641),
        "#1D4E89" to Color(0xFF1D4E89)
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(Modifier.fillMaxWidth()) {
            Text("Background Remover & Replacer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Uses adaptive border-seeded flood-fill & chroma/luma distance segmentation with feathered alpha edges. Works best on portraits/products with clear backdrop separation.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))

            val displayBitmap = when {
                bgState is AiBgRemovalUiState.Success && !showBefore -> bgState.result.previewBitmap
                bgState is AiBgRemovalUiState.Success && showBefore -> bgState.original
                else -> pickedPhoto
            }
            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = "Background removal preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBlack)
                )
                Spacer(Modifier.height(8.dp))
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BgReplaceMode.entries) { mode ->
                    FilterChip(
                        selected = bgMode == mode,
                        onClick = { bgMode = mode },
                        label = { Text(mode.label) }
                    )
                }
            }

            if (bgMode == BgReplaceMode.SOLID_COLOR) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(solidSwatches) { (_, composeCol) ->
                        val colInt = composeCol.toArgb()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = composeCol,
                            border = BorderStroke(
                                if (solidColorInt == colInt) 2.dp else 1.dp,
                                if (solidColorInt == colInt) StudioCoralPink else CharcoalOutline
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { solidColorInt = colInt }
                        ) {}
                    }
                }
            } else if (bgMode == BgReplaceMode.CUSTOM_IMAGE) {
                Spacer(Modifier.height(6.dp))
                FilterChip(
                    selected = customBgBitmap != null,
                    onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(16.dp)) },
                    label = { Text(if (customBgBitmap != null) "Change Background Photo" else "Pick Background Photo") }
                )
            }

            EditorSliderRow(
                label = "Edge Tolerance",
                value = tolerance,
                valueRange = 0.08f..0.55f,
                valueLabel = "${(tolerance * 100).toInt()}%",
                accent = StudioCoralPink,
                onValueChange = { tolerance = it }
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, CharcoalOutline),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Button(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary),
                        modifier = Modifier.testTag("bgremove_pick_photo")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
                GradientActionButton(
                    text = "Remove BG",
                    icon = Icons.Default.ContentCut,
                    enabled = pickedPhoto != null && bgState !is AiBgRemovalUiState.Processing,
                    onClick = {
                        pickedPhoto?.let {
                            showBefore = false
                            aiViewModel.runBackgroundRemoval(it, bgMode, solidColorInt, customBgBitmap, tolerance)
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    testTag = "bgremove_run_button"
                )
            }
        }

        when (bgState) {
            is AiBgRemovalUiState.Idle -> Unit
            is AiBgRemovalUiState.Processing -> StudioCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = StudioCoralPink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Segmenting foreground & feathering alpha...", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiBgRemovalUiState.Success -> StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.5f)) {
                Text(
                    "Foreground kept: ${bgState.result.foregroundCoveragePercent}% • Transparent cutout ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessEmerald
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showBefore,
                        onClick = { showBefore = !showBefore },
                        leadingIcon = { Icon(Icons.Default.Compare, null, Modifier.size(16.dp)) },
                        label = { Text(if (showBefore) "Before" else "Before / After") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    saveBitmapToAppPng(context, bgState.result.cutoutBitmap, "cutout_transparent")
                                }
                                Toast.makeText(context, "Saved transparent PNG: ${file.name}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Save, null, Modifier.size(16.dp)) },
                        label = { Text("Save PNG") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                GradientActionButton(
                    text = if (bgMode == BgReplaceMode.TRANSPARENT) "Open Cutout in Photo Studio" else "Open Result in Photo Studio",
                    icon = Icons.Default.ColorLens,
                    onClick = {
                        onOpenInPhotoStudio(
                            if (bgMode == BgReplaceMode.TRANSPARENT) bgState.result.cutoutBitmap else bgState.result.previewBitmap
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is AiBgRemovalUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                Text(bgState.message, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * 3) Hybrid AI Color Grading: On-device histogram analysis (instant/offline) + Cloud Gemini Vision
 * with editable sliders BEFORE applying!
 */
@Composable
fun AiColorLabSection(
    gradeState: AiGradeUiState,
    aiViewModel: AiToolsViewModel,
    onConsumeCredit: () -> Unit,
    onApplySuggestedGrade: (ColorGradeState) -> Unit
) {
    val context = LocalContext.current
    var pickedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var targetStyle by remember { mutableStateOf("Punjab Golden Hour Cinema") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedPhoto = PhotoProcessingEngine.loadBitmapSafely(context, uri, 1024)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(Modifier.fillMaxWidth()) {
            Text("AI Color Grading Studio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Choose instant On-Device Histogram Analysis (offline) or Cloud Gemini Vision analysis, then fine-tune the generated sliders before applying.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            if (pickedPhoto != null) {
                Image(
                    bitmap = pickedPhoto!!.asImageBitmap(),
                    contentDescription = "Selected photo for AI color grading",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(8.dp))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Punjab Golden Hour", "Dark Moody Cinema", "Green Fields HDR", "Soft Portrait").forEach { style ->
                    item {
                        FilterChip(targetStyle == style, { targetStyle = style }, { Text(style, fontSize = 11.sp) })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = targetStyle,
                onValueChange = { targetStyle = it },
                label = { Text("Target cinematic look") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, CharcoalOutline),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Button(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
                GradientActionButton(
                    text = "Local Analyze",
                    icon = Icons.Default.ColorLens,
                    enabled = pickedPhoto != null && gradeState !is AiGradeUiState.Loading,
                    onClick = { pickedPhoto?.let { aiViewModel.analyzePhotoLocallyForColorGrade(it, targetStyle) } },
                    modifier = Modifier.weight(1f).height(48.dp),
                    testTag = "ai_color_local_button"
                )
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, StudioCoralPink.copy(0.55f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Button(
                    onClick = { pickedPhoto?.let { aiViewModel.analyzePhotoForColorGrade(it, targetStyle, onConsumeCredit) } },
                    enabled = pickedPhoto != null && gradeState !is AiGradeUiState.Loading,
                    colors = ButtonDefaults.textButtonColors(contentColor = StudioCoralPink)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cloud Gemini Vision Grade")
                }
            }
        }

        when (gradeState) {
            is AiGradeUiState.Idle -> Unit
            is AiGradeUiState.Loading -> StudioCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = StudioCoralPink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Analyzing histogram, skin tones & mood...", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiGradeUiState.Success -> {
                val grade = gradeState.suggestion.grade
                StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.5f)) {
                    Text(gradeState.suggestion.presetName, style = MaterialTheme.typography.titleMedium, color = GoldCreator)
                    Text(gradeState.suggestion.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    EditorSliderRow("Exposure / Bright", grade.brightness, -0.5f..0.5f, "%.2f".format(grade.brightness), { aiViewModel.updateSuggestedGrade(grade.copy(brightness = it)) })
                    EditorSliderRow("Contrast", grade.contrast, 0.5f..1.8f, "%.2f".format(grade.contrast), { aiViewModel.updateSuggestedGrade(grade.copy(contrast = it)) })
                    EditorSliderRow("Saturation", grade.saturation, 0f..1.8f, "%.2f".format(grade.saturation), { aiViewModel.updateSuggestedGrade(grade.copy(saturation = it)) })
                    EditorSliderRow("Temperature", grade.temperature, -0.6f..0.6f, "%.2f".format(grade.temperature), { aiViewModel.updateSuggestedGrade(grade.copy(temperature = it)) })
                    EditorSliderRow("Vignette", grade.vignette, 0f..0.8f, "%.2f".format(grade.vignette), { aiViewModel.updateSuggestedGrade(grade.copy(vignette = it)) })
                    Spacer(Modifier.height(10.dp))
                    GradientActionButton(
                        text = "Apply Grade to Studio",
                        icon = Icons.Default.CheckCircle,
                        onClick = { onApplySuggestedGrade(grade) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_color_apply_button"
                    )
                }
            }
            is AiGradeUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                Text(gradeState.message, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
            }
        }
    }
}

/**
 * 4) AI Urdu Captions Generator + 9 Premium Urdu Caption Style Presets + SRT/VTT export + timeline push
 */
@Composable
fun AiUrduCaptionsSection(
    captionsState: AiCaptionsUiState,
    aiViewModel: AiToolsViewModel,
    importedFonts: List<ImportedFontRecord>,
    onConsumeCredit: () -> Unit,
    onAddCaptionLayersToTimeline: (List<StudioLayer>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var targetLanguage by remember { mutableStateOf("Urdu") }
    var selectedPreset by remember { mutableStateOf<UrduCaptionPreset>(PremiumUrduCaptionPresets.presets.first()) }
    var selectedFontPath by remember { mutableStateOf<String?>(null) }
    var useEnglishSubtitle by remember { mutableStateOf(false) }
    var selectedAudioLabel by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val mime = context.contentResolver.getType(uri) ?: "audio/mpeg"
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                    }
                    selectedAudioLabel = "${uri.lastPathSegment?.takeLast(24) ?: "Audio"} (${bytes.size / 1024} KB)"
                    aiViewModel.generateCaptionsFromAudio(bytes, mime, targetLanguage, onConsumeCredit)
                } catch (e: Exception) {
                    Toast.makeText(context, "Could not read audio: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val srtExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        val cur = captionsState as? AiCaptionsUiState.Success ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val srt = UrduCaptionsEngine.toSrt(cur.segments, useEnglishSubtitle)
                context.contentResolver.openOutputStream(uri)?.use { it.write(srt.toByteArray(Charsets.UTF_8)) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Exported SRT subtitles", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val vttExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/vtt")) { uri ->
        val cur = captionsState as? AiCaptionsUiState.Success ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val vtt = UrduCaptionsEngine.toVtt(cur.segments, useEnglishSubtitle)
                context.contentResolver.openOutputStream(uri)?.use { it.write(vtt.toByteArray(Charsets.UTF_8)) }
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Exported VTT subtitles", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard(Modifier.fillMaxWidth()) {
            Text("AI Urdu & Multilingual Captions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Transcribes audio (<20 MB) via Gemini into timestamped Urdu Nastaliq script (never Hindi/Devanagari) with optional English subtitles, editable lines, SRT/VTT export, and 1-tap timeline layers.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Urdu", "Punjabi (Urdu Script)", "Arabic", "English").forEach { lang ->
                    item {
                        FilterChip(
                            selected = targetLanguage == lang,
                            onClick = { targetLanguage = lang },
                            label = { Text(lang, fontSize = 11.sp) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (selectedAudioLabel != null) {
                Text("Source: $selectedAudioLabel", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                Spacer(Modifier.height(6.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientActionButton(
                    text = "Pick Audio & Transcribe",
                    icon = Icons.Default.AudioFile,
                    enabled = captionsState !is AiCaptionsUiState.Loading,
                    onClick = { audioPicker.launch(arrayOf("audio/*", "video/*")) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    testTag = "urdu_captions_pick_audio"
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, CharcoalOutline),
                    modifier = Modifier.height(48.dp)
                ) {
                    Button(
                        onClick = {
                            aiViewModel.addManualCaptionSegment(
                                text = if (targetLanguage == "English") "New Caption Line" else "خاموشی کی آواز",
                                isRtl = targetLanguage != "English"
                            )
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = TextPrimary),
                        modifier = Modifier.testTag("urdu_captions_add_manual")
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Manual")
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Note: Bundled TTF fonts are Latin-only subsets; Urdu/Arabic preview uses Android system HarfBuzz shaping. Import a full Nastaliq TTF in My Fonts for custom stylized rendering.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = WarningAmber
            )
        }

        // 9 Premium Urdu Caption Style Presets
        StudioCard(Modifier.fillMaxWidth()) {
            Text("Premium Urdu Caption Presets (9 Styles)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PremiumUrduCaptionPresets.presets, key = { it.id }) { preset ->
                    val isSel = selectedPreset.id == preset.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (preset.backgroundPill) Color(preset.backgroundColorHex) else CharcoalElevated,
                        border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) StudioCoralPink else CharcoalOutline),
                        modifier = Modifier
                            .width(138.dp)
                            .clickable { selectedPreset = preset }
                            .testTag("urdu_preset_${preset.id}")
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = "پاکستان سنیما",
                                    color = Color(preset.colorHex),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSel) StudioCoralPink else TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (importedFonts.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Custom Imported Font", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selectedFontPath == null, { selectedFontPath = null }, { Text("System Urdu/Sans") })
                    }
                    items(importedFonts, key = { it.id }) { f ->
                        FilterChip(selectedFontPath == f.filePath, { selectedFontPath = f.filePath }, { Text(f.displayName) })
                    }
                }
            }
        }

        when (captionsState) {
            is AiCaptionsUiState.Idle -> Unit
            is AiCaptionsUiState.Loading -> StudioCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = StudioCoralPink, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Transcribing audio into timestamped captions...", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiCaptionsUiState.Error -> StudioCard(Modifier.fillMaxWidth(), borderColor = ErrorRose.copy(0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ErrorOutline, null, tint = ErrorRose)
                    Spacer(Modifier.width(8.dp))
                    Text(captionsState.message, color = ErrorRose, style = MaterialTheme.typography.bodySmall)
                }
            }
            is AiCaptionsUiState.Success -> {
                StudioCard(Modifier.fillMaxWidth(), borderColor = SuccessEmerald.copy(0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${captionsState.segments.size} segments • ${captionsState.detectedLanguage}",
                                style = MaterialTheme.typography.titleSmall,
                                color = SuccessEmerald
                            )
                            Text("Edit lines or timing below, export SRT/VTT, or add directly to timeline.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    if (!captionsState.warning.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(captionsState.warning, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use English subtitle translation", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Switch(checked = useEnglishSubtitle, onCheckedChange = { useEnglishSubtitle = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = { srtExporter.launch("captions_${System.currentTimeMillis()}.srt") },
                            leadingIcon = { Icon(Icons.Default.Download, null, Modifier.size(16.dp)) },
                            label = { Text("Export SRT") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { vttExporter.launch("captions_${System.currentTimeMillis()}.vtt") },
                            leadingIcon = { Icon(Icons.Default.Download, null, Modifier.size(16.dp)) },
                            label = { Text("Export VTT") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GradientActionButton(
                        text = "Add ${captionsState.segments.size} Captions to Timeline",
                        icon = Icons.Default.Subtitles,
                        onClick = {
                            val layers = UrduCaptionsEngine.toStudioLayers(
                                segments = captionsState.segments,
                                preset = selectedPreset,
                                customFontPath = selectedFontPath,
                                useEnglish = useEnglishSubtitle
                            )
                            onAddCaptionLayersToTimeline(layers)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "urdu_captions_apply_timeline"
                    )
                }

                captionsState.segments.forEachIndexed { idx, seg ->
                    StudioCard(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "#${idx + 1} • ${formatDuration(seg.startMs)} → ${formatDuration(seg.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCoralPink
                            )
                            IconButton(onClick = { aiViewModel.removeCaptionSegment(seg.id) }) {
                                Icon(Icons.Default.Delete, "Delete segment", tint = ErrorRose, modifier = Modifier.size(18.dp))
                            }
                        }
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (seg.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        ) {
                            OutlinedTextField(
                                value = seg.text,
                                onValueChange = { updated ->
                                    aiViewModel.updateCaptionSegment(seg.id) { it.copy(text = updated) }
                                },
                                label = { Text("Caption Text") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (seg.englishText.isNotBlank() || useEnglishSubtitle) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = seg.englishText,
                                onValueChange = { updated ->
                                    aiViewModel.updateCaptionSegment(seg.id) { it.copy(englishText = updated) }
                                },
                                label = { Text("English Subtitle") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    aiViewModel.updateCaptionSegment(seg.id) {
                                        it.copy(startMs = (it.startMs - 500L).coerceAtLeast(0L))
                                    }
                                },
                                label = { Text("-0.5s start", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    aiViewModel.updateCaptionSegment(seg.id) {
                                        it.copy(endMs = (it.endMs + 500L).coerceAtLeast(it.startMs + 400L))
                                    }
                                },
                                label = { Text("+0.5s end", fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        }
    }
}
