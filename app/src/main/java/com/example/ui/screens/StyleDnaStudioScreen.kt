package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StyleDnaAnalysisResult
import com.example.data.StyleDnaAnalyzer
import com.example.data.StyleDnaApplicationOptions
import com.example.data.StyleDnaApplyResult
import com.example.data.StyleDnaProfile
import com.example.data.StyleDnaStore
import com.example.model.AspectRatioOption
import com.example.model.TextInAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.EditorStudioUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StyleDnaStudioScreen(
    store: StyleDnaStore,
    editorState: EditorStudioUiState,
    defaultStyleId: String = "",
    onSetDefaultStyle: (String) -> Unit = {},
    onApplyStyle: (StyleDnaProfile, StyleDnaApplicationOptions) -> StyleDnaApplyResult,
    onUndo: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiles by store.profiles.collectAsStateWithLifecycle()

    var analyzing by remember { mutableStateOf(false) }
    var lastAnalysis by remember { mutableStateOf<StyleDnaAnalysisResult?>(null) }
    var statusMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    var editingProfile by remember { mutableStateOf<StyleDnaProfile?>(null) }
    var applyingProfile by remember { mutableStateOf<StyleDnaProfile?>(null) }
    var deletingProfile by remember { mutableStateOf<StyleDnaProfile?>(null) }

    val refVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                analyzing = true
                statusMessage = null
                val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Reference Video"
                val result = withContext(Dispatchers.IO) {
                    StyleDnaAnalyzer.analyzeReferenceVideo(context, uri, label, "Ref: ${label.substringBeforeLast('.').take(18)}")
                }
                result.fold(
                    onSuccess = { analysis ->
                        lastAnalysis = analysis
                        statusMessage = "Analyzed ${analysis.frameSampleCount} video frames. Review & save below." to false
                    },
                    onFailure = { err ->
                        statusMessage = (err.message ?: "Could not analyze reference video") to true
                    }
                )
                analyzing = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Style DNA Studio",
            subtitle = "Save & reuse your signature editing style",
            onBack = onBack,
            actions = {
                if (editorState.canUndo) {
                    IconButton(
                        onClick = {
                            onUndo()
                            statusMessage = "Reverted last Style DNA apply." to false
                        },
                        modifier = Modifier.testTag("style_dna_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Undo style apply", tint = palette.secondary)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero / Analyze Reference Card
            item {
                StudioCard(borderColor = palette.primary.copy(alpha = 0.45f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, null, tint = palette.primary, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Analyze Reference",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Extract real colors, grade & layout from your current project or a reference video.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradientActionButton(
                            text = "From Project",
                            icon = Icons.Default.Layers,
                            enabled = !analyzing,
                            onClick = {
                                val analysis = StyleDnaAnalyzer.extractFromProject(
                                    profileName = "${editorState.projectTitle} DNA",
                                    projectTitle = editorState.projectTitle,
                                    clips = editorState.clips,
                                    layers = editorState.layers,
                                    audioTracks = editorState.audioTracks,
                                    grade = editorState.grade,
                                    aspectRatio = editorState.aspectRatio
                                )
                                lastAnalysis = analysis
                                statusMessage = "Extracted ${analysis.extractedProperties.size} properties from active project." to false
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "style_dna_extract_project_button"
                        )
                        OutlinedButton(
                            onClick = {
                                refVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            enabled = !analyzing,
                            border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("style_dna_import_ref_button")
                        ) {
                            Icon(Icons.Default.VideoFile, null, tint = palette.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ref Video", color = palette.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            editingProfile = StyleDnaProfile(
                                name = "Custom Style ${profiles.size + 1}",
                                description = "Created manually",
                                sourceType = "MANUAL"
                            )
                        },
                        border = BorderStroke(1.dp, palette.border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("style_dna_create_new_button")
                    ) {
                        Icon(Icons.Default.Add, null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Style", color = palette.textPrimary)
                    }
                    if (analyzing) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), palette.primary, strokeWidth = 2.dp)
                            Text("Sampling reference video frames...", style = MaterialTheme.typography.bodySmall, color = palette.secondary)
                        }
                    }
                }
            }

            // Status Banner
            val banner = statusMessage
            if (banner != null) {
                item {
                    StatusPill(
                        label = banner.first,
                        accent = if (banner.second) ErrorRose else SuccessEmerald,
                        icon = if (banner.second) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        testTag = "style_dna_status_pill"
                    )
                }
            }

            // Reference / Project Analysis Preview Card
            val analysis = lastAnalysis
            if (analysis != null) {
                item {
                    StudioCard(borderColor = palette.primary.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Analysis Result", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            StatusPill(label = analysis.suggestedProfile.sourceType, accent = palette.secondary)
                        }
                        Spacer(Modifier.height(8.dp))
                        StyleSwatchBar(analysis.suggestedProfile.previewSwatches)
                        Spacer(Modifier.height(8.dp))
                        Text("Detected Properties", style = MaterialTheme.typography.labelMedium, color = SuccessEmerald)
                        analysis.extractedProperties.forEach { prop ->
                            Text("• $prop", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        if (analysis.unavailableProperties.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Not Detectable (editable manually)", style = MaterialTheme.typography.labelMedium, color = palette.gold)
                            analysis.unavailableProperties.forEach { prop ->
                                Text("• $prop", style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val saved = store.saveProfile(analysis.suggestedProfile)
                                        lastAnalysis = null
                                        statusMessage = "Saved \"${saved.name}\" to My Style Profiles." to false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("style_dna_save_analysis_button")
                            ) {
                                Text("Save Profile")
                            }
                            OutlinedButton(
                                onClick = { editingProfile = analysis.suggestedProfile },
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Edit First", color = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            // My Style Profiles Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "My Style Profiles (${profiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill(label = "LOCAL JSON", accent = palette.secondary)
                }
            }

            if (profiles.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Palette,
                        title = "No Style DNA profiles yet",
                        subtitle = "Create a custom style or analyze your project / reference video above."
                    )
                }
            } else {
                items(profiles, key = { it.id }) { profile ->
                    StyleDnaProfileCard(
                        profile = profile,
                        isDefault = profile.id == defaultStyleId,
                        onApply = { applyingProfile = profile },
                        onEdit = { editingProfile = profile },
                        onDuplicate = {
                            scope.launch {
                                val dup = store.duplicateProfile(profile.id)
                                if (dup != null) statusMessage = "Duplicated as \"${dup.name}\"." to false
                            }
                        },
                        onDelete = { deletingProfile = profile },
                        onSetDefault = {
                            onSetDefaultStyle(profile.id)
                            statusMessage = "\"${profile.name}\" set as default Style DNA." to false
                        }
                    )
                }
            }
        }
    }

    // Selective Apply Dialog
    val applyTarget = applyingProfile
    if (applyTarget != null) {
        ApplyStyleDialog(
            profile = applyTarget,
            onDismiss = { applyingProfile = null },
            onConfirm = { opts ->
                val result = onApplyStyle(applyTarget, opts)
                val warnSuffix = if (result.warnings.isNotEmpty()) " (${result.warnings.first()})" else ""
                statusMessage = "${result.appliedSummary}$warnSuffix" to false
                applyingProfile = null
            }
        )
    }

    // Full Edit / Create Dialog
    val editTarget = editingProfile
    if (editTarget != null) {
        EditStyleDnaDialog(
            initial = editTarget,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                scope.launch {
                    val saved = store.saveProfile(updated)
                    editingProfile = null
                    lastAnalysis = null
                    statusMessage = "Saved style \"${saved.name}\"." to false
                }
            }
        )
    }

    // Delete Confirmation Dialog
    val delTarget = deletingProfile
    if (delTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Delete Style Profile?", color = palette.textPrimary) },
            text = {
                Text(
                    "Remove \"${delTarget.name}\" from your Style DNA library? Existing projects remain untouched.",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            store.deleteProfile(delTarget.id)
                            deletingProfile = null
                            statusMessage = "Deleted \"${delTarget.name}\"." to false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRose, contentColor = Color.White),
                    modifier = Modifier.testTag("style_dna_confirm_delete_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }
}

@Composable
private fun StyleSwatchBar(swatches: List<Long>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(8.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val safe = swatches.ifEmpty { listOf(0xFF101426, 0xFF24233D, 0xFFA78BFA, 0xFF67DCEB) }
        safe.forEach { hex ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(Color(hex.toInt()))
            )
        }
    }
}

@Composable
private fun StyleDnaProfileCard(
    profile: StyleDnaProfile,
    isDefault: Boolean,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSetDefault: () -> Unit
) {
    val palette = LocalStudioPalette.current
    StudioCard {
        // Preview Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(profile.previewSwatches.firstOrNull()?.toInt() ?: 0xFF101426.toInt()),
                            Color(profile.previewSwatches.getOrNull(1)?.toInt() ?: 0xFF24233D.toInt())
                        )
                    )
                )
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(profile.typography.textColorHex.toInt()),
                        fontWeight = if (profile.typography.fontWeightBold) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = if (isDefault) "DEFAULT" else profile.aspectRatio.label,
                        accent = if (isDefault) palette.gold else palette.secondary
                    )
                }
                Text(
                    "${profile.typography.font.label} • ${profile.animations.inAnimation.label} • ${profile.transition.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        StyleSwatchBar(profile.previewSwatches)

        if (profile.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(profile.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onApply,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("style_dna_apply_${profile.id}")
            ) {
                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply Style", fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onEdit, modifier = Modifier.testTag("style_dna_edit_${profile.id}")) {
                Icon(Icons.Default.Edit, "Edit style", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDuplicate, modifier = Modifier.testTag("style_dna_dup_${profile.id}")) {
                Icon(Icons.Default.ContentCopy, "Duplicate style", tint = palette.secondary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("style_dna_delete_${profile.id}")) {
                Icon(Icons.Default.DeleteOutline, "Delete style", tint = ErrorRose, modifier = Modifier.size(20.dp))
            }
        }
        if (!isDefault) {
            Text(
                "Set as default Style DNA",
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary,
                modifier = Modifier
                    .clickable(onClick = onSetDefault)
                    .padding(top = 6.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun ApplyStyleDialog(
    profile: StyleDnaProfile,
    onDismiss: () -> Unit,
    onConfirm: (StyleDnaApplicationOptions) -> Unit
) {
    val palette = LocalStudioPalette.current
    var applyTypo by remember { mutableStateOf(true) }
    var applyGrade by remember { mutableStateOf(true) }
    var applyAnim by remember { mutableStateOf(true) }
    var applyTrans by remember { mutableStateOf(true) }
    var applyFx by remember { mutableStateOf(true) }
    var applyAudio by remember { mutableStateOf(true) }
    var applyLayout by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardSurfaceSolid,
        title = { Text("Apply \"${profile.name}\"", color = palette.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Original media, text content & project files are preserved. Choose which properties to apply (Undo supported):",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OptionCheckRow("Typography & Text Colors", applyTypo) { applyTypo = it }
                OptionCheckRow("Color Grade & Palette", applyGrade) { applyGrade = it }
                OptionCheckRow("Text Animations", applyAnim) { applyAnim = it }
                OptionCheckRow("Clip Transitions (${profile.transition.label})", applyTrans) { applyTrans = it }
                OptionCheckRow("Visual Effects (${profile.effects.size})", applyFx) { applyFx = it }
                OptionCheckRow("Audio Volume & Fades", applyAudio) { applyAudio = it }
                OptionCheckRow("Aspect Ratio (${profile.aspectRatio.label})", applyLayout) { applyLayout = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        StyleDnaApplicationOptions(
                            applyTypography = applyTypo,
                            applyColorsAndGrade = applyGrade,
                            applyAnimations = applyAnim,
                            applyTransitions = applyTrans,
                            applyEffects = applyFx,
                            applyAudio = applyAudio,
                            applyLayout = applyLayout
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                modifier = Modifier.testTag("style_dna_confirm_apply_button")
            ) { Text("Apply Selected") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}

@Composable
private fun OptionCheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalStudioPalette.current.textPrimary)
    }
}

@Composable
private fun EditStyleDnaDialog(
    initial: StyleDnaProfile,
    onDismiss: () -> Unit,
    onSave: (StyleDnaProfile) -> Unit
) {
    val palette = LocalStudioPalette.current
    var name by remember { mutableStateOf(initial.name) }
    var desc by remember { mutableStateOf(initial.description) }
    var font by remember { mutableStateOf(initial.typography.font) }
    var fontSize by remember { mutableStateOf(initial.typography.fontSizeSp) }
    var pillEnabled by remember { mutableStateOf(initial.typography.backgroundPill) }
    var inAnim by remember { mutableStateOf(initial.animations.inAnimation) }
    var outAnim by remember { mutableStateOf(initial.animations.outAnimation) }
    var transition by remember { mutableStateOf(initial.transition) }
    var ratio by remember { mutableStateOf(initial.aspectRatio) }
    var brightness by remember { mutableStateOf(initial.colorGrade.brightness) }
    var contrast by remember { mutableStateOf(initial.colorGrade.contrast) }
    var saturation by remember { mutableStateOf(initial.colorGrade.saturation) }
    var audioVol by remember { mutableStateOf(initial.audio.targetVolume) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.cardSurfaceSolid,
        title = { Text("Edit Style DNA", color = palette.textPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("style_dna_edit_name_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = palette.borderSubtle)
                Text("Font Family", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextScriptFont.entries.filter { it != TextScriptFont.CUSTOM }.forEach { f ->
                        FilterChip(
                            selected = font == f,
                            onClick = { font = f },
                            label = { Text(f.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary)
                        )
                    }
                }
                EditorSliderRow("Text Size", fontSize, 14f..54f, "${fontSize.toInt()}sp", { fontSize = it }, accent = palette.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Caption Background Pill", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    Switch(checked = pillEnabled, onCheckedChange = { pillEnabled = it })
                }
                Text("In / Out Animation", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TextInAnimation.FADE_IN, TextInAnimation.SLIDE_UP, TextInAnimation.POP, TextInAnimation.BLUR_REVEAL, TextInAnimation.TYPEWRITER).forEach { a ->
                        FilterChip(selected = inAnim == a, onClick = { inAnim = a }, label = { Text(a.label) })
                    }
                }
                Text("Transition", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransitionStyle.entries.forEach { t ->
                        FilterChip(selected = transition == t, onClick = { transition = t }, label = { Text(t.label) })
                    }
                }
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectRatioOption.entries.forEach { r ->
                        FilterChip(selected = ratio == r, onClick = { ratio = r }, label = { Text(r.label) })
                    }
                }
                EditorSliderRow("Brightness", brightness, -0.4f..0.4f, "${"%.2f".format(brightness)}", { brightness = it }, accent = palette.secondary)
                EditorSliderRow("Contrast", contrast, 0.6f..1.6f, "${"%.2f".format(contrast)}x", { contrast = it }, accent = palette.secondary)
                EditorSliderRow("Saturation", saturation, 0f..1.8f, "${"%.2f".format(saturation)}x", { saturation = it }, accent = palette.secondary)
                EditorSliderRow("Target Audio Volume", audioVol, 0.1f..1f, "${(audioVol * 100).toInt()}%", { audioVol = it }, accent = palette.gold)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim().ifBlank { "Custom Style" },
                            description = desc.trim(),
                            typography = initial.typography.copy(
                                font = font,
                                fontSizeSp = fontSize,
                                backgroundPill = pillEnabled
                            ),
                            animations = initial.animations.copy(
                                inAnimation = inAnim,
                                outAnimation = outAnim
                            ),
                            transition = transition,
                            aspectRatio = ratio,
                            colorGrade = initial.colorGrade.copy(
                                presetName = name.trim().ifBlank { "Custom Style" },
                                brightness = brightness,
                                contrast = contrast,
                                saturation = saturation
                            ),
                            audio = initial.audio.copy(targetVolume = audioVol)
                        )
                    )
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                modifier = Modifier.testTag("style_dna_save_dialog_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}
