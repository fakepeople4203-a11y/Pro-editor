package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AspectRatioOption
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.TextAnimationStyle
import com.example.model.TextScriptFont
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel

@Composable
fun PhotoEditorScreen(
    state: EditorStudioUiState,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onSaveProject: () -> Unit,
    onSaveCustomPreset: (String, ColorGradeState) -> Unit,
    onOpenExport: () -> Unit,
    onOpenAiTools: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("FILTERS") }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) editorViewModel.loadPhotoUri(context, uri)
    }

    val collagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) editorViewModel.loadCollagePhotos(context, uris)
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        StudioTopBar(
            title = "Photo Studio",
            subtitle = "${state.aspectRatio.label} • ${state.grade.presetName}",
            onBack = onBack,
            actions = {
                IconButton(onClick = { editorViewModel.undo(context) }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = if (state.canUndo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = { editorViewModel.redo(context) }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Filled.Redo, "Redo", tint = if (state.canRedo) TextPrimary else TextSecondary.copy(0.3f))
                }
                IconButton(onClick = onSaveProject, modifier = Modifier.testTag("photo_save_button")) {
                    Icon(Icons.Default.Save, "Save project", tint = SkyCyan)
                }
                IconButton(
                    onClick = {
                        editorViewModel.updateExportSettings(
                            state.exportSettings.copy(format = if (state.exportSettings.format == "MP4") "PNG" else state.exportSettings.format),
                            context
                        )
                        onOpenExport()
                    },
                    modifier = Modifier.testTag("photo_export_button")
                ) {
                    Icon(Icons.Default.FileDownload, "Export photo", tint = ElectricViolet)
                }
            }
        )

        // Canvas Preview Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CharcoalBase)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val preview = if (activeTab == "COLLAGE" && state.collagePreview != null) {
                state.collagePreview
            } else {
                state.photoPreviewBitmap ?: state.collagePreview
            }

            if (preview != null) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Live edited photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                )
            } else {
                StudioCard(modifier = Modifier.fillMaxWidth(0.92f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AddPhotoAlternate, null, tint = SkyCyan, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Import a photo to start editing", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Zero-permission Android Photo Picker • Supports high-res PNG & JPEG export",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        GradientActionButton(
                            text = "Pick Photo",
                            icon = Icons.Default.AddPhotoAlternate,
                            onClick = {
                                singlePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "photo_pick_button"
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, ElectricViolet.copy(0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    collagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    activeTab = "COLLAGE"
                                }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                Icon(Icons.Default.GridView, null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Build 2–4 Photo Collage", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Status Feedback Strip
        if (state.statusMessage != null) {
            Surface(color = ElectricViolet.copy(0.18f), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Tool Tab Bar
        val tabs = listOf(
            "FILTERS" to Pair("Filters", Icons.Default.FilterVintage),
            "ADJUST" to Pair("Grade", Icons.Default.Tune),
            "CROP" to Pair("Crop", Icons.Default.Crop),
            "TEXT" to Pair("Text", Icons.Default.TextFields),
            "STICKERS" to Pair("Stickers", Icons.AutoMirrored.Filled.Label),
            "COLLAGE" to Pair("Collage", Icons.Default.GridView)
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().background(CharcoalElevated),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs) { (key, info) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    leadingIcon = { Icon(info.second, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(info.first) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = ObsidianBlack,
                        selectedLeadingIconColor = ObsidianBlack
                    )
                )
            }
        }

        // Tool Panel Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
                .background(ObsidianBlack)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            when (activeTab) {
                "FILTERS" -> {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Cinematic Filters", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            TextButton(onClick = {
                                singlePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text("Replace Photo", color = SkyCyan) }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(BuiltInStudioCatalog.filters) { filter ->
                                val selected = state.grade.presetName == filter.name
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CharcoalElevated,
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ElectricViolet else CharcoalOutline),
                                    modifier = Modifier.width(96.dp).clip(RoundedCornerShape(14.dp))
                                        .clickable { editorViewModel.applyFilter(filter, context) }
                                ) {
                                    Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Brush.linearGradient(filter.swatchColors))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(filter.name, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenAiTools() }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = SkyCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI Color Match", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable { showSavePresetDialog = true }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.BookmarkAdd, null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save LUT", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
                "ADJUST" -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        item {
                            EditorSliderRow("Brightness", state.grade.brightness, -0.6f..0.6f, "%.2f".format(state.grade.brightness),
                                { editorViewModel.setGrade(state.grade.copy(brightness = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Contrast", state.grade.contrast, 0.4f..2.0f, "%.2f".format(state.grade.contrast),
                                { editorViewModel.setGrade(state.grade.copy(contrast = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Saturation", state.grade.saturation, 0f..2f, "%.2f".format(state.grade.saturation),
                                { editorViewModel.setGrade(state.grade.copy(saturation = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Exposure", state.grade.exposure, -1f..1f, "%.2f".format(state.grade.exposure),
                                { editorViewModel.setGrade(state.grade.copy(exposure = it)) }, { editorViewModel.rerenderPhotoPreview(context) }, SkyCyan)
                        }
                        item {
                            EditorSliderRow("Temperature", state.grade.temperature, -1f..1f, "%.2f".format(state.grade.temperature),
                                { editorViewModel.setGrade(state.grade.copy(temperature = it)) }, { editorViewModel.rerenderPhotoPreview(context) }, SkyCyan)
                        }
                        item {
                            EditorSliderRow("Tint", state.grade.tint, -1f..1f, "%.2f".format(state.grade.tint),
                                { editorViewModel.setGrade(state.grade.copy(tint = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Vignette", state.grade.vignette, 0f..1f, "${(state.grade.vignette * 100).toInt()}%",
                                { editorViewModel.setGrade(state.grade.copy(vignette = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Sharpen", state.grade.sharpen, 0f..1f, "${(state.grade.sharpen * 100).toInt()}%",
                                { editorViewModel.setGrade(state.grade.copy(sharpen = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Fade", state.grade.fade, 0f..1f, "${(state.grade.fade * 100).toInt()}%",
                                { editorViewModel.setGrade(state.grade.copy(fade = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Film Grain", state.grade.grain, 0f..1f, "${(state.grade.grain * 100).toInt()}%",
                                { editorViewModel.setGrade(state.grade.copy(grain = it)) }, { editorViewModel.rerenderPhotoPreview(context) })
                        }
                        item {
                            EditorSliderRow("Blur Bokeh", state.grade.blurRadius, 0f..20f, "${state.grade.blurRadius.toInt()} px",
                                { editorViewModel.setGrade(state.grade.copy(blurRadius = it)) }, { editorViewModel.rerenderPhotoPreview(context) }, SkyCyan)
                        }
                    }
                }
                "CROP" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Aspect Ratio & Orientation", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AspectRatioOption.entries) { ratio ->
                                FilterChip(
                                    selected = state.aspectRatio == ratio,
                                    onClick = { editorViewModel.setAspectRatio(ratio, context) },
                                    label = { Text(ratio.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                    .clickable { editorViewModel.rotatePhoto(context) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.AutoMirrored.Filled.RotateRight, null, tint = SkyCyan)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Rotate 90°", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CharcoalElevated,
                                modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                                    .clickable { editorViewModel.flipPhotoHorizontal(context) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Flip, null, tint = ElectricViolet)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Flip Horizontal", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                "TEXT" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GradientActionButton(
                            text = "Add Urdu / Arabic / English Text",
                            icon = Icons.Default.TextFields,
                            onClick = { showAddTextDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.textLayers, key = { it.id }) { layer ->
                                Surface(shape = RoundedCornerShape(10.dp), color = CharcoalElevated, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${layer.text} (${layer.font.label})", color = TextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                                        TextButton(onClick = { editorViewModel.removeTextLayer(layer.id, context) }) {
                                            Text("Remove", color = SkyCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "STICKERS" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Badge Stickers", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            TextButton(onClick = { editorViewModel.setSticker(null, context) }) {
                                Text("Clear", color = SkyCyan)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BuiltInStudioCatalog.stickerLabels) { sticker ->
                                FilterChip(
                                    selected = state.selectedSticker == sticker,
                                    onClick = { editorViewModel.setSticker(sticker, context) },
                                    label = { Text(sticker) }
                                )
                            }
                        }
                    }
                }
                "COLLAGE" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Real 2–4 Photo Grid Collage", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "Select up to 4 photos to stitch into a high-resolution 1200×1200 square collage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        GradientActionButton(
                            text = if (state.collageBitmaps.isEmpty()) "Select 2–4 Photos" else "Replace Collage (${state.collageBitmaps.size})",
                            icon = Icons.Default.GridView,
                            onClick = {
                                collagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.fillMaxWidth()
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
                editorViewModel.addTextLayer(text, font, anim, colorHex, gradHex, outline, shadow, pill, context)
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
fun AddTypographyDialog(
    onDismiss: () -> Unit,
    onAdd: (String, TextScriptFont, TextAnimationStyle, Long, Long?, Boolean, Boolean, Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var selectedFont by remember { mutableStateOf(TextScriptFont.DISPLAY) }
    var selectedAnim by remember { mutableStateOf(TextAnimationStyle.FADE) }
    var useGradient by remember { mutableStateOf(true) }
    var outline by remember { mutableStateOf(true) }
    var pill by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        title = { Text("Add Text Layer", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("English / اردو / العربية") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Script & Font", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextScriptFont.entries) { font ->
                        FilterChip(
                            selected = selectedFont == font,
                            onClick = { selectedFont = font },
                            label = { Text(font.label) }
                        )
                    }
                }
                Text("Animation", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextAnimationStyle.entries) { anim ->
                        FilterChip(
                            selected = selectedAnim == anim,
                            onClick = { selectedAnim = anim },
                            label = { Text(anim.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = useGradient, onClick = { useGradient = !useGradient }, label = { Text("Gradient") })
                    FilterChip(selected = outline, onClick = { outline = !outline }, label = { Text("Outline") })
                    FilterChip(selected = pill, onClick = { pill = !pill }, label = { Text("Pill BG") })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onAdd(
                    text.ifBlank { "PRO EDITOR" },
                    selectedFont,
                    selectedAnim,
                    0xFFFFFFFF,
                    if (useGradient) 0xFFD58B72 else null,
                    outline,
                    true,
                    pill
                )
            }) { Text("Add Layer", color = SkyCyan) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
