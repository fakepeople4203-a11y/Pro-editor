package com.example.ui.editor

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ImportedFontRecord
import com.example.engine.FontFileValidator
import com.example.engine.KeyframeEngine
import com.example.engine.LayerCompositor
import com.example.model.BuiltInFontCatalog
import com.example.model.BuiltInFontEntry
import com.example.model.BuiltInTextPresets
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.ui.theme.ArabicCairoFontFamily
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalOutline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryBackground
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.data.CustomEmojiStore
import com.example.ui.components.glassTextFieldColors
import com.example.ui.screens.CustomEmojiPickerSheet
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.UrduNastaliqFontFamily
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class TextWorkspaceTab(val label: String, val icon: ImageVector) {
    TEXT("Text", Icons.Default.TextFields),
    FONTS("Fonts", Icons.Default.FontDownload),
    EMOJI("Emoji", Icons.Default.SentimentSatisfiedAlt),
    STYLE("Style", Icons.Default.Palette),
    ANIMATION("Animation", Icons.Default.Animation),
    EFFECTS("Effects", Icons.Default.AutoAwesome)
}

private enum class AnimationDashboardTab(val label: String) {
    IN("IN"),
    OUT("OUT"),
    LOOP("LOOP")
}

/**
 * Full-screen InShot-inspired mobile text editing workspace.
 * Supports creating new text layers AND editing existing text layers with live preview,
 * drag/resize/rotate gestures, Urdu/Arabic RTL typography, validated custom fonts & favourites,
 * full color/gradient/outline/shadow/background styling, and a separate IN/OUT/LOOP animation dashboard.
 */
@Composable
fun TextEditorWorkspace(
    initialLayer: StudioLayer?,
    playheadMs: Long,
    totalDurationMs: Long,
    importedFonts: List<ImportedFontRecord>,
    favoriteFontIds: Set<String>,
    onToggleFavoriteFont: (String) -> Unit,
    onImportCustomFont: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (StudioLayer, Boolean) -> Unit,
    emojiStore: CustomEmojiStore? = CustomEmojiStore.getActiveOrNull(),
    onOpenEmojiStudio: (() -> Unit)? = null,
    defaultEmojiStyle: String = "ANDROID",
    onChangeEmojiStyle: (String) -> Unit = {}
) {
    val studioPalette = LocalStudioPalette.current
    val isEditing = initialLayer != null
    val initialDuration = remember(initialLayer, totalDurationMs) {
        if (initialLayer != null) {
            (initialLayer.endMs - initialLayer.startMs).coerceAtLeast(1500L)
        } else {
            minOf(4_500L, totalDurationMs.coerceAtLeast(4_500L))
        }
    }

    var draft by remember(initialLayer) {
        mutableStateOf(
            initialLayer?.copy() ?: StudioLayer(
                name = "Text",
                type = LayerType.TEXT,
                text = "",
                startMs = playheadMs.coerceAtLeast(0L),
                endMs = playheadMs.coerceAtLeast(0L) + initialDuration,
                posX = 0.5f,
                posY = 0.72f,
                fontSizeSp = 28f,
                colorHex = 0xFFF2EEE7,
                outlineEnabled = false,
                shadowEnabled = true,
                shadowOpacity = 0.72f,
                shadowBlurRadius = 12f,
                shadowOffsetY = 5f,
                backgroundPill = false,
                backgroundColorHex = 0xFF171717,
                backgroundOpacity = 0.80f,
                animation = TextAnimationStyle.NONE,
                inAnimation = TextInAnimation.FADE_IN,
                inDurationMs = 500L,
                outAnimation = TextOutAnimation.FADE_OUT,
                outDurationMs = 450L,
                loopAnimation = TextLoopAnimation.NONE,
                emojiStyle = defaultEmojiStyle
            )
        )
    }

    var activeTab by remember { mutableStateOf(TextWorkspaceTab.TEXT) }
    var animSubTab by remember { mutableStateOf(AnimationDashboardTab.IN) }
    var previewTick by remember { mutableIntStateOf(0) }
    var previewTimeMs by remember { mutableLongStateOf(draft.startMs + 800L) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    // Live animation preview loop when on Animation tab or triggered by Replay
    LaunchedEffect(activeTab, previewTick, isPreviewPlaying, draft.startMs, draft.endMs, draft.inAnimation, draft.outAnimation, draft.loopAnimation) {
        if (activeTab == TextWorkspaceTab.ANIMATION || isPreviewPlaying) {
            val dur = (draft.endMs - draft.startMs).coerceAtLeast(1500L)
            val loopCap = minOf(dur, 3800L)
            var elapsed = 0L
            while (true) {
                previewTimeMs = draft.startMs + when {
                    animSubTab == AnimationDashboardTab.OUT && activeTab == TextWorkspaceTab.ANIMATION && !isPreviewPlaying -> {
                        val outStart = (dur - draft.outDurationMs.coerceIn(200L, dur) - 250L).coerceAtLeast(0L)
                        outStart + (elapsed % (draft.outDurationMs + 550L))
                    }
                    animSubTab == AnimationDashboardTab.IN && activeTab == TextWorkspaceTab.ANIMATION && !isPreviewPlaying -> {
                        elapsed % (draft.inDurationMs + draft.animationDelayMs + 750L)
                    }
                    else -> elapsed % loopCap
                }
                delay(32L)
                elapsed += 32L
            }
        } else {
            previewTimeMs = draft.startMs + ((draft.endMs - draft.startMs) / 2L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(studioPalette.secondaryBackground)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar: Cancel / Title / Apply
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(studioPalette.background)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("text_editor_cancel_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel text edit", tint = studioPalette.textPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (isEditing) "Edit Text" else "Text Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = studioPalette.textPrimary
                    )
                    Text(
                        when (activeTab) {
                            TextWorkspaceTab.TEXT -> "Typography & BiDi"
                            TextWorkspaceTab.FONTS -> "Font Library & Import"
                            TextWorkspaceTab.EMOJI -> "Custom Emoji Library"
                            TextWorkspaceTab.STYLE -> "Color, Stroke & Shadow"
                            TextWorkspaceTab.ANIMATION -> "IN / OUT / LOOP Motion"
                            TextWorkspaceTab.EFFECTS -> "Curated Presets"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = studioPalette.textSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = studioPalette.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("text_editor_apply_button")
                        .clickable {
                            val cleanText = draft.text.trim().ifBlank { "Studio Text" }
                            val rtl = FontFileValidator.resolveIsRtl(cleanText, draft.textDirection, draft.isRtl)
                            val finalLayer = draft.copy(
                                name = cleanText.lineSequence().firstOrNull()?.take(20).orEmpty().ifBlank { "Text" },
                                text = cleanText,
                                isRtl = rtl,
                                letterSpacingEm = FontFileValidator.safeLetterSpacing(cleanText, draft.letterSpacingEm, rtl),
                                animation = mapLegacyAnimationFallback(draft)
                            )
                            onApply(finalLayer, isEditing)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Apply text", tint = studioPalette.onPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply", style = MaterialTheme.typography.labelLarge, color = studioPalette.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Live interactive preview canvas (upper section)
            TextLivePreviewStage(
                draft = draft,
                previewTimeMs = previewTimeMs,
                isAnimating = activeTab == TextWorkspaceTab.ANIMATION || isPreviewPlaying,
                onTransformChange = { updater -> draft = updater(draft) },
                onReplayClick = {
                    isPreviewPlaying = true
                    previewTick++
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.38f)
            )

            // Inline clean keyboard input row
            val isRtlInput = FontFileValidator.resolveIsRtl(draft.text, draft.textDirection, draft.isRtl)
            OutlinedTextField(
                value = draft.text,
                onValueChange = { updated ->
                    draft = draft.copy(
                        text = updated,
                        isRtl = FontFileValidator.resolveIsRtl(updated, draft.textDirection, draft.isRtl)
                    )
                },
                placeholder = {
                    Text(
                        "Type English, اردو or العربية...",
                        color = TextSecondary.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                },
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 15.sp,
                    textDirection = when (draft.textDirection) {
                        TextDirectionMode.RTL -> TextDirection.Rtl
                        TextDirectionMode.LTR -> TextDirection.Ltr
                        TextDirectionMode.AUTO -> if (isRtlInput) TextDirection.Rtl else TextDirection.Content
                    }
                ),
                minLines = 1,
                maxLines = 3,
                colors = glassTextFieldColors(),
                trailingIcon = {
                    if (draft.text.isNotEmpty()) {
                        IconButton(onClick = { draft = draft.copy(text = "") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear text", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("text_editor_input")
            )

            // Dedicated tab content area
            Surface(
                color = studioPalette.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.62f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Tool panel content
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        when (activeTab) {
                            TextWorkspaceTab.TEXT -> TextControlsTab(
                                draft = draft,
                                onUpdate = { draft = it }
                            )
                            TextWorkspaceTab.FONTS -> FontsBrowserTab(
                                draft = draft,
                                importedFonts = importedFonts,
                                favoriteFontIds = favoriteFontIds,
                                onToggleFavorite = onToggleFavoriteFont,
                                onImportFont = onImportCustomFont,
                                onUpdate = { draft = it }
                            )
                            TextWorkspaceTab.EMOJI -> {
                                val resolvedStore = emojiStore
                                if (resolvedStore != null) {
                                    CustomEmojiPickerSheet(
                                        store = resolvedStore,
                                        selectedStyleMode = com.example.data.EmojiStyleMode.fromId(draft.emojiStyle),
                                        onSelectStyleMode = { mode ->
                                            draft = draft.copy(emojiStyle = mode.id)
                                            onChangeEmojiStyle(mode.id)
                                        },
                                        onInsertInline = { token ->
                                            val updated = if (draft.text.isEmpty() || draft.text.endsWith(" ")) {
                                                draft.text + token
                                            } else {
                                                "${draft.text} $token"
                                            }
                                            draft = draft.copy(text = updated)
                                        },
                                        onOpenFullStudio = onOpenEmojiStudio
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "Open Custom Emoji Studio from Home or Profile to manage custom packs.",
                                            color = studioPalette.textSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            TextWorkspaceTab.STYLE -> StyleControlsTab(
                                draft = draft,
                                onUpdate = { draft = it }
                            )
                            TextWorkspaceTab.ANIMATION -> AnimationDashboardTabContent(
                                draft = draft,
                                activeSubTab = animSubTab,
                                onSubTabSelected = {
                                    animSubTab = it
                                    isPreviewPlaying = false
                                    previewTick++
                                },
                                onReplay = {
                                    isPreviewPlaying = true
                                    previewTick++
                                },
                                onUpdate = {
                                    draft = it
                                    previewTick++
                                }
                            )
                            TextWorkspaceTab.EFFECTS -> TextEffectsPresetsTab(
                                draft = draft,
                                onUpdate = { draft = it }
                            )
                        }
                    }

                    // Bottom category toolbar (6 distinct tabs)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(studioPalette.secondaryBackground)
                            .border(width = 0.5.dp, color = studioPalette.border)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextWorkspaceTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) studioPalette.cardSurfaceSolid else Color.Transparent)
                                    .clickable {
                                        activeTab = tab
                                        if (tab == TextWorkspaceTab.ANIMATION) {
                                            isPreviewPlaying = false
                                            previewTick++
                                        } else {
                                            isPreviewPlaying = false
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                                    .testTag("text_tab_${tab.name.lowercase()}")
                            ) {
                                Icon(
                                    tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) studioPalette.primary else studioPalette.textSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) studioPalette.textPrimary else studioPalette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextLivePreviewStage(
    draft: StudioLayer,
    previewTimeMs: Long,
    isAnimating: Boolean,
    onTransformChange: ((StudioLayer) -> StudioLayer) -> Unit,
    onReplayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var snapX by remember { mutableStateOf(false) }
    var snapY by remember { mutableStateOf(false) }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF121110), Color(0xFF1C1A18), Color(0xFF121110))
                )
            )
    ) {
        val density = LocalDensity.current
        val stageW = with(density) { maxWidth.toPx().coerceAtLeast(100f) }
        val stageH = with(density) { maxHeight.toPx().coerceAtLeast(100f) }

        val previewLayer = remember(draft) {
            draft.copy(text = draft.text.ifBlank { "Preview Text" })
        }
        val eval = if (isAnimating) {
            KeyframeEngine.evaluateLayerAt(previewLayer, previewTimeMs)
        } else {
            KeyframeEngine.evaluateLayerAt(previewLayer.copy(inAnimation = TextInAnimation.NONE, outAnimation = TextOutAnimation.NONE, loopAnimation = TextLoopAnimation.NONE, animation = TextAnimationStyle.NONE), previewTimeMs)
        }

        // Subtle alignment guide lines when dragging near center
        if (snapX || snapY) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (snapX) {
                    drawLine(PrimaryAccent.copy(alpha = 0.7f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.5f, pathEffect = dash)
                }
                if (snapY) {
                    drawLine(PrimaryAccent.copy(alpha = 0.7f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.5f, pathEffect = dash)
                }
            }
        }

        // Subtle top-right Replay button
        Surface(
            shape = CircleShape,
            color = CharcoalElevated.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, CharcoalOutline),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .minimumInteractiveComponentSize()
                .clickable(onClick = onReplayClick)
                .testTag("text_preview_replay_button")
        ) {
            Icon(
                Icons.Default.Replay,
                contentDescription = "Replay text animation",
                tint = PrimaryAccent,
                modifier = Modifier.padding(10.dp).size(18.dp)
            )
        }

        // Draggable/resizable/rotatable live text node
        val centerX = stageW * (eval.posX + eval.extraTranslateXFraction)
        val centerY = stageH * (eval.posY + eval.extraTranslateYFraction)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (centerX - stageW / 2f).roundToInt(),
                        (centerY - stageH / 2f).roundToInt()
                    )
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin.Center
                    scaleX = eval.scale
                    scaleY = eval.scale
                    rotationZ = eval.rotationDegrees
                    alpha = eval.opacity
                }
                .border(1.dp, PrimaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { snapX = false; snapY = false },
                        onDragCancel = { snapX = false; snapY = false }
                    ) { change, drag ->
                        change.consume()
                        onTransformChange { cur ->
                            val rawX = (cur.posX + drag.x / stageW).coerceIn(0.05f, 0.95f)
                            val rawY = (cur.posY + drag.y / stageH).coerceIn(0.08f, 0.92f)
                            val res = KeyframeEngine.applySnapGuides(rawX, rawY, enabled = true, threshold = 0.03f)
                            snapX = res.snapVerticalCenter
                            snapY = res.snapHorizontalCenter
                            cur.copy(posX = res.posX, posY = res.posY)
                        }
                    }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            StudioTextVisual(
                layer = previewLayer,
                visibleChars = eval.typewriterVisibleChars,
                glowPulseFactor = eval.glowPulseFactor
            )
        }

        // Quick drag hint
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Icon(Icons.Default.OpenWith, contentDescription = null, tint = TextSecondary.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                "Drag to position",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun TextControlsTab(
    draft: StudioLayer,
    onUpdate: (StudioLayer) -> Unit
) {
    val hasArabic = FontFileValidator.containsArabicOrUrdu(draft.text)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick script samples for easy testing of Urdu / Arabic / English BiDi
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Samples:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            val samples = listOf(
                "English" to "CINEMA STUDIO",
                "اردو" to "خاموشی کی آواز",
                "العربية" to "إبداع بلا حدود",
                "Mixed" to "Pro خاموشی Studio"
            )
            samples.forEach { (label, sample) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CharcoalElevated,
                    border = BorderStroke(1.dp, CharcoalOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val rtl = FontFileValidator.containsArabicOrUrdu(sample)
                            onUpdate(
                                draft.copy(
                                    text = sample,
                                    isRtl = rtl,
                                    letterSpacingEm = if (rtl) 0f else draft.letterSpacingEm,
                                    font = when {
                                        label == "اردو" -> TextScriptFont.URDU
                                        label == "العربية" -> TextScriptFont.ARABIC
                                        else -> draft.font
                                    }
                                )
                            )
                        }
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
            }
        }

        // Alignment & Direction row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Alignment", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        StudioTextAlign.START to Icons.AutoMirrored.Filled.FormatAlignLeft,
                        StudioTextAlign.CENTER to Icons.Default.FormatAlignCenter,
                        StudioTextAlign.END to Icons.AutoMirrored.Filled.FormatAlignRight
                    ).forEach { (align, icon) ->
                        val sel = draft.textAlign == align
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) PrimaryAccent else CharcoalElevated,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onUpdate(draft.copy(textAlign = align)) }
                        ) {
                            Icon(
                                icon,
                                contentDescription = align.label,
                                tint = if (sel) ObsidianBlack else TextPrimary,
                                modifier = Modifier.padding(10.dp).size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (draft.fontWeightBold) PrimaryAccent else CharcoalElevated,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onUpdate(draft.copy(fontWeightBold = !draft.fontWeightBold)) }
                    ) {
                        Icon(
                            Icons.Default.FormatBold,
                            contentDescription = "Bold toggle",
                            tint = if (draft.fontWeightBold) ObsidianBlack else TextPrimary,
                            modifier = Modifier.padding(10.dp).size(18.dp)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text("Direction", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextDirectionMode.entries.forEach { mode ->
                        val sel = draft.textDirection == mode
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) PrimaryAccent else CharcoalElevated,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onUpdate(
                                        draft.copy(
                                            textDirection = mode,
                                            isRtl = FontFileValidator.resolveIsRtl(draft.text, mode, draft.isRtl)
                                        )
                                    )
                                }
                        ) {
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) ObsidianBlack else TextPrimary,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // Size, Line height, Letter spacing, Opacity
        LabeledSliderRow(
            label = "Size",
            valueText = "${draft.fontSizeSp.toInt()} sp",
            value = draft.fontSizeSp,
            range = 12f..64f,
            onValueChange = { onUpdate(draft.copy(fontSizeSp = it)) }
        )
        LabeledSliderRow(
            label = "Line Spacing",
            valueText = "${"%.2f".format(draft.lineHeightMultiplier)}×",
            value = draft.lineHeightMultiplier,
            range = 0.9f..2.2f,
            onValueChange = { onUpdate(draft.copy(lineHeightMultiplier = it)) }
        )
        if (hasArabic) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Letter spacing is locked to 0 for Urdu/Arabic so script ligatures remain connected.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else {
            LabeledSliderRow(
                label = "Letter Spacing",
                valueText = "${"%.2f".format(draft.letterSpacingEm)} em",
                value = draft.letterSpacingEm,
                range = -0.04f..0.4f,
                onValueChange = { onUpdate(draft.copy(letterSpacingEm = it)) }
            )
        }
        LabeledSliderRow(
            label = "Opacity",
            valueText = "${(draft.opacity * 100).toInt()}%",
            value = draft.opacity,
            range = 0.1f..1f,
            onValueChange = { onUpdate(draft.copy(opacity = it)) }
        )
        LabeledSliderRow(
            label = "Rotation",
            valueText = "${draft.rotationDegrees.toInt()}°",
            value = draft.rotationDegrees,
            range = -180f..180f,
            onValueChange = { onUpdate(draft.copy(rotationDegrees = it)) }
        )
    }
}

@Composable
private fun FontsBrowserTab(
    draft: StudioLayer,
    importedFonts: List<ImportedFontRecord>,
    favoriteFontIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onImportFont: () -> Unit,
    onUpdate: (StudioLayer) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    val categories = listOf("All", "Favourites", "Latin", "Urdu/Arabic", "My Fonts")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Search + Import custom TTF/OTF row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search fonts...", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                colors = glassTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PrimaryAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("text_import_font_button")
                    .clickable(onClick = onImportFont)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import TTF or OTF font", tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", style = MaterialTheme.typography.labelLarge, color = ObsidianBlack)
                }
            }
        }

        // Category chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val sel = category == cat
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (sel) PrimaryAccent else CharcoalElevated,
                    border = BorderStroke(1.dp, if (sel) PrimaryAccent else CharcoalOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { category = cat }
                ) {
                    Text(
                        cat,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sel) ObsidianBlack else TextPrimary,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Built-in fonts filtered
        val filteredBuiltIn = BuiltInFontCatalog.entries.filter { entry ->
            val matchesSearch = search.isBlank() || entry.displayName.contains(search, ignoreCase = true) || entry.category.contains(search, ignoreCase = true)
            val isFav = entry.id in favoriteFontIds
            val matchesCat = when (category) {
                "All" -> true
                "Favourites" -> isFav
                "Urdu/Arabic" -> entry.category == "Urdu/Arabic"
                "Latin" -> entry.category != "Urdu/Arabic"
                else -> false
            }
            matchesSearch && matchesCat
        }

        val filteredCustom = importedFonts.filter { rec ->
            val matchesSearch = search.isBlank() || rec.displayName.contains(search, ignoreCase = true) || rec.category.contains(search, ignoreCase = true)
            val isFav = rec.isFavorite || rec.id in favoriteFontIds
            val matchesCat = when (category) {
                "All", "My Fonts" -> true
                "Favourites" -> isFav
                "Urdu/Arabic" -> rec.supportsArabicUrdu || rec.category.equals("Urdu/Arabic", ignoreCase = true)
                "Latin" -> !rec.supportsArabicUrdu
                else -> true
            }
            matchesSearch && matchesCat
        }

        if (filteredBuiltIn.isNotEmpty()) {
            Text("Studio Fonts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            filteredBuiltIn.forEach { entry ->
                BuiltInFontCard(
                    entry = entry,
                    selected = draft.font == entry.scriptFont && draft.customFontPath == null,
                    isFavorite = entry.id in favoriteFontIds,
                    previewSample = draft.text.ifBlank { entry.previewSample },
                    onSelect = {
                        onUpdate(
                            draft.copy(
                                font = entry.scriptFont,
                                customFontPath = null,
                                isRtl = if (entry.category == "Urdu/Arabic") true else draft.isRtl
                            )
                        )
                    },
                    onToggleFav = { onToggleFavorite(entry.id) }
                )
            }
        }

        if (filteredCustom.isNotEmpty()) {
            Text("My Imported Fonts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            filteredCustom.forEach { rec ->
                val available = rec.isFileAvailable()
                val customFamily = remember(rec.filePath, available) {
                    if (available) {
                        runCatching { FontFamily(Typeface.createFromFile(rec.filePath)) }.getOrNull()
                    } else null
                }
                val isSelected = draft.font == TextScriptFont.CUSTOM && draft.customFontPath == rec.filePath
                val isFav = rec.isFavorite || rec.id in favoriteFontIds

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) PrimaryAccent.copy(alpha = 0.14f) else CharcoalElevated,
                    border = BorderStroke(1.dp, if (isSelected) PrimaryAccent else if (!available) WarningAmber else CharcoalOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = available) {
                            onUpdate(draft.copy(font = TextScriptFont.CUSTOM, customFontPath = rec.filePath))
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    rec.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (available) TextPrimary else WarningAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (rec.supportsArabicUrdu) "${rec.extension} • RTL" else rec.extension,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            if (!available) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, null, tint = WarningAmber, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Font file missing on device — please re-import", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                                }
                            } else {
                                Text(
                                    draft.text.ifBlank { if (rec.supportsArabicUrdu) "خاموشی • Aa" else "The quick studio fox" },
                                    fontFamily = customFamily ?: SpaceGroteskFontFamily,
                                    fontSize = 15.sp,
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onToggleFavorite(rec.id) }) {
                            Icon(
                                if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Toggle favourite font",
                                tint = if (isFav) PrimaryAccent else TextSecondary
                            )
                        }
                    }
                }
            }
        } else if (category == "My Fonts") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("No custom fonts imported yet", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Text(
                        "Tap Import above to add real .ttf or .otf fonts (including full Jameel Noori Nastaleeq or Cairo files) saved permanently across projects.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Honest font glyph note
        Text(
            "Tip: Built-in Urdu/Arabic fonts use your device's system HarfBuzz shaping when bundled glyphs are Latin-only. Import any full .ttf/.otf font above for custom Nastaleeq or calligraphy.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary.copy(alpha = 0.8f)
        )
        // Ensure LayerCompositor lookup stays warm if needed
        remember(context) { LayerCompositor.resolveTypeface(context, TextScriptFont.DISPLAY, null, false) }
    }
}

@Composable
private fun BuiltInFontCard(
    entry: BuiltInFontEntry,
    selected: Boolean,
    isFavorite: Boolean,
    previewSample: String,
    onSelect: () -> Unit,
    onToggleFav: () -> Unit
) {
    val context = LocalContext.current
    val family = remember(entry.scriptFont) {
        when (entry.scriptFont) {
            TextScriptFont.DISPLAY -> SpaceGroteskFontFamily
            TextScriptFont.CLEAN -> PlusJakartaSansFontFamily
            TextScriptFont.MONO -> JetBrainsMonoFontFamily
            TextScriptFont.URDU -> FontFamily(LayerCompositor.resolveTypeface(context, TextScriptFont.URDU, null, false, entry.previewSample))
            TextScriptFont.ARABIC -> FontFamily(LayerCompositor.resolveTypeface(context, TextScriptFont.ARABIC, null, false, entry.previewSample))
            TextScriptFont.CUSTOM -> SpaceGroteskFontFamily
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PrimaryAccent.copy(alpha = 0.14f) else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) PrimaryAccent else CharcoalOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.displayName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(entry.category, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Text(
                    previewSample,
                    fontFamily = family,
                    fontSize = 15.sp,
                    color = TextPrimary.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.usesSystemArabicFallbackNote) {
                    Text(
                        "Uses system Urdu/Arabic shaping fallback",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary.copy(alpha = 0.72f)
                    )
                }
            }
            IconButton(onClick = onToggleFav) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favourite ${entry.displayName}",
                    tint = if (isFavorite) PrimaryAccent else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun StyleControlsTab(
    draft: StudioLayer,
    onUpdate: (StudioLayer) -> Unit
) {
    val isGradient = draft.gradientEndHex != null
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Fill mode toggle: Solid / Gradient
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Solid Fill", true to "Gradient Fill").forEach { (grad, label) ->
                val sel = isGradient == grad
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) PrimaryAccent else CharcoalElevated,
                    border = BorderStroke(1.dp, if (sel) PrimaryAccent else CharcoalOutline),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onUpdate(
                                draft.copy(
                                    gradientEndHex = if (grad) (draft.gradientEndHex ?: 0xFFD58B72) else null
                                )
                            )
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (sel) ObsidianBlack else TextPrimary)
                    }
                }
            }
        }

        StudioColorPicker(
            label = if (isGradient) "Gradient Start" else "Text Color",
            selectedHex = draft.colorHex,
            onColorSelected = { onUpdate(draft.copy(colorHex = it)) }
        )

        if (isGradient) {
            StudioColorPicker(
                label = "Gradient End",
                selectedHex = draft.gradientEndHex ?: 0xFFD58B72,
                onColorSelected = { onUpdate(draft.copy(gradientEndHex = it)) }
            )
        }

        // Outline section
        StyleToggleCard(
            title = "Outline / Stroke",
            checked = draft.outlineEnabled,
            onCheckedChange = { onUpdate(draft.copy(outlineEnabled = it)) }
        ) {
            LabeledSliderRow(
                label = "Thickness",
                valueText = "${"%.1f".format(if (draft.strokeWidthDp > 0f) draft.strokeWidthDp else 2.5f)} dp",
                value = if (draft.strokeWidthDp > 0f) draft.strokeWidthDp else 2.5f,
                range = 0.5f..8f,
                onValueChange = { onUpdate(draft.copy(strokeWidthDp = it)) }
            )
            StudioColorPicker(
                label = "Outline Color",
                selectedHex = draft.strokeColorHex,
                onColorSelected = { onUpdate(draft.copy(strokeColorHex = it)) }
            )
        }

        // Shadow & Glow section
        StyleToggleCard(
            title = "Drop Shadow",
            checked = draft.shadowEnabled,
            onCheckedChange = { onUpdate(draft.copy(shadowEnabled = it)) }
        ) {
            LabeledSliderRow(
                label = "Opacity",
                valueText = "${(draft.shadowOpacity * 100).toInt()}%",
                value = draft.shadowOpacity,
                range = 0.1f..1f,
                onValueChange = { onUpdate(draft.copy(shadowOpacity = it)) }
            )
            LabeledSliderRow(
                label = "Blur",
                valueText = "${draft.shadowBlurRadius.toInt()}",
                value = draft.shadowBlurRadius,
                range = 0f..32f,
                onValueChange = { onUpdate(draft.copy(shadowBlurRadius = it)) }
            )
            LabeledSliderRow(
                label = "Offset Y",
                valueText = "${draft.shadowOffsetY.toInt()}",
                value = draft.shadowOffsetY,
                range = -16f..16f,
                onValueChange = { onUpdate(draft.copy(shadowOffsetY = it)) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Soft Color Glow", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Switch(
                    checked = draft.glowEnabled,
                    onCheckedChange = { onUpdate(draft.copy(glowEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = PrimaryAccent, checkedThumbColor = ObsidianBlack)
                )
            }
        }

        // Background pill section
        StyleToggleCard(
            title = "Rounded Background",
            checked = draft.backgroundPill,
            onCheckedChange = { onUpdate(draft.copy(backgroundPill = it)) }
        ) {
            StudioColorPicker(
                label = "Background Color",
                selectedHex = draft.backgroundColorHex,
                onColorSelected = { onUpdate(draft.copy(backgroundColorHex = it)) }
            )
            LabeledSliderRow(
                label = "Opacity",
                valueText = "${(draft.backgroundOpacity * 100).toInt()}%",
                value = draft.backgroundOpacity,
                range = 0.1f..1f,
                onValueChange = { onUpdate(draft.copy(backgroundOpacity = it)) }
            )
            LabeledSliderRow(
                label = "Corner Radius",
                valueText = "${draft.cornerRadiusDp.toInt()} dp",
                value = draft.cornerRadiusDp,
                range = 0f..36f,
                onValueChange = { onUpdate(draft.copy(cornerRadiusDp = it)) }
            )
        }
    }
}

@Composable
private fun AnimationDashboardTabContent(
    draft: StudioLayer,
    activeSubTab: AnimationDashboardTab,
    onSubTabSelected: (AnimationDashboardTab) -> Unit,
    onReplay: () -> Unit,
    onUpdate: (StudioLayer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-tab selector: IN / OUT / LOOP + Replay
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimationDashboardTab.entries.forEach { tab ->
                val sel = activeSubTab == tab
                val badge = when (tab) {
                    AnimationDashboardTab.IN -> draft.inAnimation != TextInAnimation.NONE
                    AnimationDashboardTab.OUT -> draft.outAnimation != TextOutAnimation.NONE
                    AnimationDashboardTab.LOOP -> draft.loopAnimation != TextLoopAnimation.NONE
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) PrimaryAccent else CharcoalElevated,
                    border = BorderStroke(1.dp, if (sel) PrimaryAccent else CharcoalOutline),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("anim_subtab_${tab.name.lowercase()}")
                        .clickable { onSubTabSelected(tab) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelLarge, color = if (sel) ObsidianBlack else TextPrimary, fontWeight = FontWeight.SemiBold)
                        if (badge) {
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) ObsidianBlack else PrimaryAccent)
                            )
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CharcoalElevated,
                border = BorderStroke(1.dp, CharcoalOutline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onReplay)
            ) {
                Icon(Icons.Default.Replay, contentDescription = "Replay animation", tint = PrimaryAccent, modifier = Modifier.padding(11.dp).size(18.dp))
            }
        }

        when (activeSubTab) {
            AnimationDashboardTab.IN -> {
                Text("Entrance Animation (IN)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                AnimationChipGrid(
                    items = TextInAnimation.entries.map { it to it.label },
                    selected = draft.inAnimation,
                    onSelect = { onUpdate(draft.copy(inAnimation = it)) }
                )
                LabeledSliderRow(
                    label = "IN Duration",
                    valueText = "${draft.inDurationMs} ms",
                    value = draft.inDurationMs.toFloat(),
                    range = 150f..2000f,
                    onValueChange = { onUpdate(draft.copy(inDurationMs = it.toLong())) }
                )
                LabeledSliderRow(
                    label = "Start Delay",
                    valueText = "${draft.animationDelayMs} ms",
                    value = draft.animationDelayMs.toFloat(),
                    range = 0f..1500f,
                    onValueChange = { onUpdate(draft.copy(animationDelayMs = it.toLong())) }
                )
            }
            AnimationDashboardTab.OUT -> {
                Text("Exit Animation (OUT)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                AnimationChipGrid(
                    items = TextOutAnimation.entries.map { it to it.label },
                    selected = draft.outAnimation,
                    onSelect = { onUpdate(draft.copy(outAnimation = it)) }
                )
                LabeledSliderRow(
                    label = "OUT Duration",
                    valueText = "${draft.outDurationMs} ms",
                    value = draft.outDurationMs.toFloat(),
                    range = 150f..2000f,
                    onValueChange = { onUpdate(draft.copy(outDurationMs = it.toLong())) }
                )
            }
            AnimationDashboardTab.LOOP -> {
                Text("Continuous Motion (LOOP)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                AnimationChipGrid(
                    items = TextLoopAnimation.entries.map { it to it.label },
                    selected = draft.loopAnimation,
                    onSelect = { onUpdate(draft.copy(loopAnimation = it)) }
                )
                LabeledSliderRow(
                    label = "Loop Speed",
                    valueText = "${"%.2f".format(draft.loopSpeed)}×",
                    value = draft.loopSpeed,
                    range = 0.3f..2.5f,
                    onValueChange = { onUpdate(draft.copy(loopSpeed = it)) }
                )
            }
        }

        // Summary of combined motion
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = CharcoalElevated,
            border = BorderStroke(1.dp, CharcoalOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "IN: ${draft.inAnimation.label}  •  LOOP: ${draft.loopAnimation.label}  •  OUT: ${draft.outAnimation.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun <T> AnimationChipGrid(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (value, label) ->
                    val isSelected = value == selected
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) PrimaryAccent.copy(alpha = 0.2f) else CharcoalElevated,
                        border = BorderStroke(1.dp, if (isSelected) PrimaryAccent else CharcoalOutline),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable { onSelect(value) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) PrimaryAccent else TextPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TextEffectsPresetsTab(
    draft: StudioLayer,
    onUpdate: (StudioLayer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("One-Tap Typography Effects", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        BuiltInTextPresets.presets.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { preset ->
                    val previewLayer = draft.copy(
                        text = if (preset.category == "Urdu/Arabic" && draft.text.isBlank()) {
                            if (preset.font == TextScriptFont.URDU) "شاعری" else "إبداع"
                        } else {
                            draft.text.ifBlank { preset.name }
                        },
                        fontSizeSp = 17f,
                        colorHex = preset.colorHex,
                        gradientEndHex = preset.gradientEndHex,
                        outlineEnabled = preset.outlineEnabled,
                        strokeColorHex = preset.strokeColorHex,
                        strokeWidthDp = preset.strokeWidthDp,
                        shadowEnabled = preset.shadowEnabled,
                        shadowOpacity = preset.shadowOpacity,
                        shadowBlurRadius = preset.shadowBlurRadius,
                        shadowOffsetY = preset.shadowOffsetY,
                        glowEnabled = preset.glowEnabled,
                        backgroundPill = preset.backgroundPill,
                        backgroundColorHex = preset.backgroundColorHex,
                        backgroundOpacity = preset.backgroundOpacity,
                        cornerRadiusDp = preset.cornerRadiusDp,
                        font = preset.font,
                        customFontPath = null,
                        fontWeightBold = preset.fontWeightBold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1A1917),
                        border = BorderStroke(1.dp, CharcoalOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(78.dp)
                            .clickable {
                                onUpdate(
                                    draft.copy(
                                        colorHex = preset.colorHex,
                                        gradientEndHex = preset.gradientEndHex,
                                        outlineEnabled = preset.outlineEnabled,
                                        strokeColorHex = preset.strokeColorHex,
                                        strokeWidthDp = preset.strokeWidthDp,
                                        shadowEnabled = preset.shadowEnabled,
                                        shadowOpacity = preset.shadowOpacity,
                                        shadowBlurRadius = preset.shadowBlurRadius,
                                        shadowOffsetY = preset.shadowOffsetY,
                                        glowEnabled = preset.glowEnabled,
                                        backgroundPill = preset.backgroundPill,
                                        backgroundColorHex = preset.backgroundColorHex,
                                        backgroundOpacity = preset.backgroundOpacity,
                                        cornerRadiusDp = preset.cornerRadiusDp,
                                        font = if (draft.font == TextScriptFont.CUSTOM) TextScriptFont.CUSTOM else preset.font,
                                        fontWeightBold = preset.fontWeightBold
                                    )
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                StudioTextVisual(layer = previewLayer)
                            }
                            Text(
                                preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StyleToggleCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CharcoalBase,
        border = BorderStroke(1.dp, if (checked) PrimaryAccent.copy(alpha = 0.5f) else CharcoalOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = PrimaryAccent, checkedThumbColor = ObsidianBlack)
                )
            }
            if (checked) {
                content()
            }
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PrimaryAccent,
                activeTrackColor = PrimaryAccent,
                inactiveTrackColor = CharcoalOutline
            )
        )
    }
}

private fun mapLegacyAnimationFallback(layer: StudioLayer): TextAnimationStyle {
    return when {
        layer.inAnimation == TextInAnimation.FADE_IN -> TextAnimationStyle.FADE
        layer.inAnimation == TextInAnimation.SLIDE_UP -> TextAnimationStyle.SLIDE_UP
        layer.inAnimation == TextInAnimation.TYPEWRITER -> TextAnimationStyle.TYPEWRITER
        layer.inAnimation == TextInAnimation.ZOOM_IN || layer.inAnimation == TextInAnimation.POP -> TextAnimationStyle.ZOOM_POP
        layer.loopAnimation == TextLoopAnimation.PULSE -> TextAnimationStyle.PULSE
        else -> TextAnimationStyle.NONE
    }
}
