package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Psychology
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EmotionPresetStore
import com.example.data.EmotionSyncPreset
import com.example.engine.AudioAnalysisReport
import com.example.engine.EmotionCategory
import com.example.engine.EmotionContentType
import com.example.engine.EmotionSyncEngine
import com.example.engine.EmotionSyncPlan
import com.example.engine.EmotionTextAnalysisResult
import com.example.ui.components.EditorSliderRow
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.SuccessEmerald
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.formatTimecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

@Composable
fun EmotionSyncStudioScreen(
    presetStore: EmotionPresetStore,
    editorState: EditorStudioUiState,
    defaultEmotionId: String = EmotionCategory.CINEMATIC.id,
    autoAnalyzeText: Boolean = true,
    beatSyncEnabled: Boolean = true,
    defaultAnimationIntensity: Float = 1f,
    defaultApplyGrade: Boolean = true,
    onApplySuggestions: (EmotionSyncPlan, Set<String>, applyGrade: Boolean, applyTransitions: Boolean) -> Unit,
    onUndo: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val presets by presetStore.presets.collectAsStateWithLifecycle()

    var inputText by remember {
        mutableStateOf(
            editorState.layers
                .filter { it.type == com.example.model.LayerType.TEXT && it.text.isNotBlank() }
                .joinToString("\n") { it.text.trim() }
        )
    }
    var selectedEmotion by remember(defaultEmotionId) { mutableStateOf(EmotionCategory.fromId(defaultEmotionId)) }
    var contentType by remember { mutableStateOf(EmotionContentType.POETRY) }
    var animIntensity by remember(defaultAnimationIntensity) { mutableStateOf(defaultAnimationIntensity.coerceIn(0.4f, 1.4f)) }
    var useBeatSync by remember(beatSyncEnabled) { mutableStateOf(beatSyncEnabled) }
    var applyMoodGrade by remember(defaultApplyGrade) { mutableStateOf(defaultApplyGrade) }
    var applyTransitions by remember { mutableStateOf(false) }

    var textAnalysis by remember { mutableStateOf<EmotionTextAnalysisResult?>(null) }
    var audioReport by remember { mutableStateOf<AudioAnalysisReport?>(null) }
    var analyzingAudio by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<EmotionSyncPlan?>(null) }
    var selectedSuggestionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusMessage by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    fun rebuildPlan(targetEmotion: EmotionCategory = selectedEmotion) {
        val next = EmotionSyncEngine.generatePlan(
            rawText = inputText,
            emotion = targetEmotion,
            contentType = contentType,
            totalDurationMs = editorState.totalDurationMs,
            audioReport = audioReport,
            animationIntensity = animIntensity,
            beatSyncEnabled = useBeatSync
        )
        plan = next
        selectedSuggestionIds = next.lineSuggestions.map { it.id }.toSet()
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                analyzingAudio = true
                statusMessage = null
                val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected Audio"
                val report = withContext(Dispatchers.IO) {
                    EmotionSyncEngine.analyzeAudioUri(context, uri, label)
                }
                audioReport = report
                rebuildPlan()
                analyzingAudio = false
                statusMessage = if (report.available) {
                    report.note to false
                } else {
                    report.note to true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (autoAnalyzeText && inputText.isNotBlank()) {
            val res = EmotionSyncEngine.analyzeText(inputText, selectedEmotion)
            textAnalysis = res
            selectedEmotion = res.primaryEmotion
            rebuildPlan(res.primaryEmotion)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        StudioTopBar(
            title = "Emotion Sync Engine",
            subtitle = "Mood-driven pacing, text timing & beats",
            onBack = onBack,
            actions = {
                if (editorState.canUndo) {
                    IconButton(
                        onClick = {
                            onUndo()
                            statusMessage = "Undid last Emotion Sync changes." to false
                        },
                        modifier = Modifier.testTag("emotion_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Undo emotion sync", tint = palette.secondary)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Emotion Analysis Card
            item {
                StudioCard(borderColor = palette.primary.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Psychology, null, tint = palette.primary, modifier = Modifier.size(22.dp))
                        Text("Emotion Analysis", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Paste English, Urdu, Roman Urdu, or Arabic poetry / captions (one line per cue).",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("Poetry / Captions") },
                        placeholder = { Text("e.g. Never give up on your dream\nRise through every storm!") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emotion_text_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        GradientActionButton(
                            text = "Analyze Tone",
                            icon = Icons.Default.AutoAwesome,
                            onClick = {
                                val res = EmotionSyncEngine.analyzeText(inputText, selectedEmotion)
                                textAnalysis = res
                                selectedEmotion = res.primaryEmotion
                                rebuildPlan(res.primaryEmotion)
                                statusMessage = res.notes to false
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "emotion_analyze_button"
                        )
                        OutlinedButton(
                            onClick = { showSavePresetDialog = true },
                            border = BorderStroke(1.dp, palette.border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("emotion_save_preset_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, "Save preset", tint = palette.gold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Preset", color = palette.textPrimary)
                        }
                    }
                    val res = textAnalysis
                    if (res != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                label = "${res.primaryEmotion.label.uppercase()} ${(res.confidence * 100).toInt()}%",
                                accent = Color(res.primaryEmotion.defaultAccentHex.toInt())
                            )
                            if (res.secondaryEmotion != null) {
                                StatusPill(label = "+ ${res.secondaryEmotion.label}", accent = palette.secondary)
                            }
                            if (res.isRtlScript) {
                                StatusPill(label = "RTL", accent = palette.gold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(res.notes, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
            }

            // 2. All 9 Emotion Categories & Content Type
            item {
                StudioCard {
                    Text("Emotion Category", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EmotionCategory.entries.forEach { cat ->
                            val accent = Color(cat.defaultAccentHex.toInt())
                            FilterChip(
                                selected = selectedEmotion == cat,
                                onClick = {
                                    selectedEmotion = cat
                                    rebuildPlan(cat)
                                },
                                label = { Text(cat.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("emotion_cat_${cat.id.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.25f),
                                    selectedLabelColor = accent
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Content Type", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EmotionContentType.entries.forEach { ct ->
                            FilterChip(
                                selected = contentType == ct,
                                onClick = {
                                    contentType = ct
                                    rebuildPlan()
                                },
                                label = { Text(ct.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("emotion_type_${ct.id.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    EditorSliderRow(
                        label = "Animation Intensity",
                        value = animIntensity,
                        valueRange = 0.4f..1.4f,
                        valueLabel = "${(animIntensity * 100).toInt()}%",
                        onValueChange = {
                            animIntensity = it
                            rebuildPlan()
                        },
                        accent = palette.primary
                    )
                }
            }

            // 3. Music Analysis Card (real MediaCodec PCM analysis or honest fallback)
            item {
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.GraphicEq, null, tint = palette.secondary, modifier = Modifier.size(20.dp))
                        Text("Music Analysis", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    val activeAudio = editorState.audioTracks.firstOrNull()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { audioPicker.launch("audio/*") },
                            enabled = !analyzingAudio,
                            border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("emotion_import_audio_button")
                        ) {
                            Icon(Icons.Default.AudioFile, null, tint = palette.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze File", color = palette.textPrimary)
                        }
                        if (activeAudio != null) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        analyzingAudio = true
                                        val report = withContext(Dispatchers.IO) {
                                            val u = activeAudio.uri
                                            if (u != null) EmotionSyncEngine.analyzeAudioUri(context, u, activeAudio.title)
                                            else EmotionSyncEngine.analyzeAudioTrackFallback(activeAudio)
                                        }
                                        audioReport = report
                                        rebuildPlan()
                                        analyzingAudio = false
                                        statusMessage = report.note to !report.available
                                    }
                                },
                                enabled = !analyzingAudio,
                                border = BorderStroke(1.dp, palette.border),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("emotion_analyze_project_audio_button")
                            ) {
                                Text("Project Track", color = palette.textPrimary, maxLines = 1)
                            }
                        }
                    }
                    if (analyzingAudio) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(16.dp), palette.secondary, strokeWidth = 2.dp)
                            Text("Decoding audio samples & measuring peaks...", style = MaterialTheme.typography.bodySmall, color = palette.secondary)
                        }
                    }
                    val ar = audioReport
                    if (ar != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (ar.estimatedBpm != null) StatusPill(label = "~${ar.estimatedBpm} BPM", accent = palette.secondary)
                            StatusPill(label = "${ar.beatTimestampsMs.size} Beats", accent = palette.primary)
                            StatusPill(label = "${ar.silenceSegments.size} Pauses", accent = palette.gold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(ar.note, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "No audio analyzed yet. Without audio, suggestions use balanced reading cadence.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Snap captions to detected beats", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = useBeatSync, onCheckedChange = { useBeatSync = it; rebuildPlan() })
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
                        testTag = "emotion_status_pill"
                    )
                }
            }

            // 4. Timeline Preview & Review Suggestions
            val activePlan = plan
            if (activePlan != null) {
                item {
                    StudioCard(borderColor = palette.primary.copy(alpha = 0.45f)) {
                        Text("Timeline Preview", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        EmotionTimelinePreviewBar(
                            plan = activePlan,
                            audioReport = audioReport
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Visual Suggestions", style = MaterialTheme.typography.labelLarge, color = palette.gold)
                        Text(activePlan.visualNotes, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text(
                            "Recommended transition: ${activePlan.suggestedTransition.label} (${activePlan.suggestedTransitionDurationMs}ms)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Also apply mood color grade", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Switch(checked = applyMoodGrade, onCheckedChange = { applyMoodGrade = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Also apply clip transitions", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Switch(checked = applyTransitions, onCheckedChange = { applyTransitions = it })
                        }
                    }
                }

                item {
                    Text(
                        "Text Timing Suggestions (${selectedSuggestionIds.size}/${activePlan.lineSuggestions.size} selected)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                items(activePlan.lineSuggestions, key = { it.id }) { s ->
                    val checked = s.id in selectedSuggestionIds
                    StudioCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSuggestionIds = if (checked) selectedSuggestionIds - s.id else selectedSuggestionIds + s.id
                                },
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    selectedSuggestionIds = if (on) selectedSuggestionIds + s.id else selectedSuggestionIds - s.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(s.text, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(label = "${formatTimecode(s.startMs)} → ${formatTimecode(s.endMs)}", accent = palette.secondary)
                                    if (s.syncedToBeat) StatusPill(label = "BEAT SYNC", accent = palette.gold)
                                }
                                Text(s.rationale, style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                            }
                        }
                    }
                }

                item {
                    GradientActionButton(
                        text = "Apply ${selectedSuggestionIds.size} Suggestions to Timeline",
                        icon = Icons.Default.AutoAwesome,
                        enabled = selectedSuggestionIds.isNotEmpty(),
                        onClick = {
                            onApplySuggestions(activePlan, selectedSuggestionIds, applyMoodGrade, applyTransitions)
                            statusMessage = "Added ${selectedSuggestionIds.size} timed caption layer(s) to timeline (Undo available)." to false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "emotion_apply_button"
                    )
                }
            }

            // 5. Saved Editable Emotion Presets
            if (presets.isNotEmpty()) {
                item {
                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                    Text("Emotion Presets (${presets.size})", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                }
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.cardSurfaceSolid,
                                border = BorderStroke(1.dp, Color(preset.emotion.defaultAccentHex.toInt()).copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    selectedEmotion = preset.emotion
                                    animIntensity = preset.animationIntensity
                                    applyMoodGrade = preset.applyGrade
                                    rebuildPlan(preset.emotion)
                                    statusMessage = "Loaded preset \"${preset.name}\"." to false
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    Column {
                                        Text(preset.name, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                        Text("${preset.emotion.label} • ${preset.inAnimation.label}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                    }
                                    if (!preset.isBuiltIn) {
                                        IconButton(onClick = { scope.launch { presetStore.deletePreset(preset.id) } }) {
                                            Icon(Icons.Default.DeleteOutline, "Delete preset", tint = ErrorRose, modifier = Modifier.size(16.dp))
                                        }
                                    } else {
                                        Spacer(Modifier.width(8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("${selectedEmotion.label} ${contentType.label}") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = palette.cardSurfaceSolid,
            title = { Text("Save Emotion Preset", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emotion_preset_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            presetStore.savePreset(
                                EmotionSyncPreset(
                                    name = presetName.trim().ifBlank { "${selectedEmotion.label} Custom" },
                                    emotion = selectedEmotion,
                                    animationIntensity = animIntensity,
                                    applyGrade = applyMoodGrade
                                )
                            )
                            showSavePresetDialog = false
                            statusMessage = "Saved custom preset \"$presetName\"." to false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                    modifier = Modifier.testTag("emotion_preset_save_confirm")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        )
    }
}

@Composable
private fun EmotionTimelinePreviewBar(
    plan: EmotionSyncPlan,
    audioReport: AudioAnalysisReport?
) {
    val palette = LocalStudioPalette.current
    val totalMs = max(
        audioReport?.durationMs ?: 0L,
        plan.lineSuggestions.maxOfOrNull { it.endMs } ?: 6_000L
    ).coerceAtLeast(1_000L)
    val accent = Color(plan.emotion.defaultAccentHex.toInt())

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(palette.secondaryBackground, RoundedCornerShape(10.dp))
            .padding(6.dp)
    ) {
        val w = size.width
        val h = size.height

        // Audio envelope bars
        val env = audioReport?.energyEnvelope.orEmpty()
        if (env.isNotEmpty()) {
            val barW = w / env.size.toFloat()
            env.forEachIndexed { idx, v ->
                val bh = (v * h * 0.45f).coerceAtLeast(3f)
                drawRoundRect(
                    color = palette.secondary.copy(alpha = 0.35f),
                    topLeft = Offset(idx * barW + 1f, h - bh),
                    size = Size(max(1f, barW - 2f), bh),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        // Silence segments
        audioReport?.silenceSegments.orEmpty().forEach { seg ->
            val x1 = (seg.startMs.toFloat() / totalMs) * w
            val x2 = (seg.endMs.toFloat() / totalMs) * w
            drawRect(
                color = palette.borderSubtle.copy(alpha = 0.6f),
                topLeft = Offset(x1, h * 0.55f),
                size = Size(max(2f, x2 - x1), h * 0.45f)
            )
        }

        // Proposed text caption blocks
        plan.lineSuggestions.forEach { s ->
            val x1 = (s.startMs.toFloat() / totalMs) * w
            val x2 = (s.endMs.toFloat() / totalMs) * w
            drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset(x1, 4f),
                size = Size(max(6f, x2 - x1), h * 0.34f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }

        // Detected beat peak ticks
        audioReport?.beatTimestampsMs.orEmpty().forEach { bMs ->
            val bx = (bMs.toFloat() / totalMs) * w
            drawLine(
                color = palette.gold,
                start = Offset(bx, h * 0.42f),
                end = Offset(bx, h),
                strokeWidth = 2f
            )
        }
    }
}
