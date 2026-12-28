package com.example.model

import android.net.Uri
import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class AspectRatioOption(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
    PORTRAIT_9_16("9:16", 9f, 16f),
    LANDSCAPE_16_9("16:9", 16f, 9f),
    SQUARE_1_1("1:1", 1f, 1f),
    SOCIAL_4_5("4:5", 4f, 5f),
    CLASSIC_3_4("3:4", 3f, 4f);

    fun toFloatRatio(): Float = ratioWidth / ratioHeight
}

data class CustomCanvasSize(
    val width: Int = 1080,
    val height: Int = 1920,
    val enabled: Boolean = false
) {
    fun toFloatRatio(fallback: AspectRatioOption): Float {
        return if (enabled && width >= 200 && height >= 200) {
            (width.toFloat() / height.toFloat()).coerceIn(0.25f, 4f)
        } else {
            fallback.toFloatRatio()
        }
    }

    fun label(fallback: AspectRatioOption): String = if (enabled) "${width}×${height}" else fallback.label
}

enum class LayerType(val label: String) {
    IMAGE("Image"),
    TEXT("Text"),
    STICKER("Sticker"),
    SHAPE("Shape"),
    VIDEO_PIP("PiP Video")
}

enum class BlendModeType(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    ADD("Add"),
    DARKEN("Darken"),
    LIGHTEN("Lighten")
}

enum class ShapeKind(val label: String) {
    RECTANGLE("Box"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle"),
    PILL("Pill"),
    ARROW("Arrow"),
    STAR("Star"),
    LINE("Line"),
    FRAME("Frame")
}

enum class MaskShape(val label: String) {
    NONE("None"),
    CIRCLE("Circle"),
    RECTANGLE("Box"),
    ROUNDED_RECT("Rounded"),
    HEART("Heart")
}

enum class MaskType(val label: String) {
    RECTANGLE("Rectangle"),
    ELLIPSE("Circle/Ellipse"),
    FREEHAND("Freehand")
}

data class MaskKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long = 0L,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.5f,
    val height: Float = 0.5f,
    val opacity: Float = 1f
)

data class MaskItem(
    val id: String = UUID.randomUUID().toString(),
    val type: MaskType = MaskType.RECTANGLE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.55f,
    val height: Float = 0.45f,
    val feather: Float = 0.08f,
    val opacity: Float = 1f,
    val inverted: Boolean = false,
    val points: List<Pair<Float, Float>> = emptyList(),
    val keyframes: List<MaskKeyframe> = emptyList()
)

data class SpeedRampPoint(
    val progress: Float,   // 0f..1f along raw trimmed clip
    val speed: Float       // 0.25f..4f
)

data class MotionTrackPoint(
    val timeMs: Long,
    val x: Float,
    val y: Float,
    val confidence: Float, // 0f..1f from real SAD template matching
    val isLost: Boolean = false
)

data class MotionTrackData(
    val id: String = UUID.randomUUID().toString(),
    val sourceClipId: String,
    val targetX: Float = 0.5f,
    val targetY: Float = 0.5f,
    val patchRadiusPx: Int = 10,
    val points: List<MotionTrackPoint> = emptyList()
) {
    val averageConfidence: Float
        get() = if (points.isEmpty()) 0f else points.map { it.confidence }.average().toFloat()
    val lostFrameCount: Int
        get() = points.count { it.isLost }
}

enum class VideoEffectType(val label: String) {
    GAUSSIAN_BLUR("Gaussian Blur"),
    MOTION_BLUR("Motion Blur"),
    SHARPEN("Sharpen"),
    VIGNETTE("Vignette"),
    GLOW("Glow"),
    COLOR_WASH("Color Tint"),
    VIBRANCE("Vibrance"),
    GAMMA("Gamma Lift")
}

data class VideoEffectItem(
    val id: String = UUID.randomUUID().toString(),
    val type: VideoEffectType,
    val intensity: Float = 0.5f,
    val enabled: Boolean = true,
    val order: Int = 0,
    val paramHex: Long = 0xFF8B6BFF
)

enum class StudioTextAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

enum class EasingType(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease I/O"),
    CUBIC_BEZIER("Bezier")
}

enum class TextScriptFont(val label: String) {
    DISPLAY("Space Grotesk"),
    CLEAN("Jakarta Sans"),
    MONO("JetBrains Mono"),
    URDU("Nastaliq Urdu"),
    ARABIC("Cairo Arabic"),
    CUSTOM("Custom Font")
}

enum class TextAnimationStyle(val label: String) {
    NONE("Static"),
    FADE("Fade In"),
    SLIDE_UP("Slide Up"),
    PULSE("Neon Pulse"),
    TYPEWRITER("Typewriter"),
    ZOOM_POP("Zoom Pop")
}

enum class TransitionStyle(val label: String, val isPremium: Boolean = false) {
    NONE("Cut"),
    CROSS_DISSOLVE("Dissolve"),
    FADE_BLACK("Fade Black"),
    ZOOM_IN("Zoom Punch", true),
    GLITCH_FLASH("Glitch Flash", true),
    WHIP_PAN("Whip Pan", true)
}

data class LayerKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long = 0L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val easing: EasingType = EasingType.EASE_IN_OUT,
    val bezierX1: Float = 0.42f,
    val bezierY1: Float = 0f,
    val bezierX2: Float = 0.58f,
    val bezierY2: Float = 1f
)

data class StudioLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Layer",
    val type: LayerType = LayerType.TEXT,
    val zIndex: Int = 0,
    val groupId: String? = null,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val startMs: Long = 0L,
    val endMs: Long = 10_000L,
    // Transform — unrestricted so layers can sit anywhere including off-center & near/past edges
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val maskShape: MaskShape = MaskShape.NONE,
    // Media / Sticker / Shape payload
    val imageUri: Uri? = null,
    val stickerText: String = "",
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val widthFraction: Float = 0.36f,
    val heightFraction: Float = 0.2f,
    val colorHex: Long = 0xFFFFFFFF,
    val gradientEndHex: Long? = null,
    val strokeColorHex: Long = 0xFF07080D,
    val strokeWidthDp: Float = 0f,
    val cornerRadiusDp: Float = 14f,
    val shadowEnabled: Boolean = true,
    val glowEnabled: Boolean = false,
    // Text & Typography payload
    val text: String = "",
    val font: TextScriptFont = TextScriptFont.DISPLAY,
    val customFontPath: String? = null,
    val fontSizeSp: Float = 26f,
    val fontWeightBold: Boolean = true,
    val letterSpacingEm: Float = 0f,
    val lineHeightMultiplier: Float = 1.2f,
    val textAlign: StudioTextAlign = StudioTextAlign.CENTER,
    val outlineEnabled: Boolean = true,
    val backgroundPill: Boolean = false,
    val backgroundOpacity: Float = 0.76f,
    val animation: TextAnimationStyle = TextAnimationStyle.FADE,
    val isRtl: Boolean = false,
    // Keyframe animation tracks on this exact layer
    val keyframes: List<LayerKeyframe> = emptyList(),
    // Multi-mask stack with optional keyframe animation
    val masks: List<MaskItem> = emptyList()
) {
    fun isActiveAt(timeMs: Long): Boolean = visible && timeMs >= startMs && timeMs <= endMs

    fun toTextOverlayLayer(): TextOverlayLayer = TextOverlayLayer(
        id = id,
        text = text.ifBlank { name },
        font = if (font == TextScriptFont.CUSTOM) TextScriptFont.DISPLAY else font,
        colorHex = colorHex,
        gradientEndHex = gradientEndHex,
        outlineEnabled = outlineEnabled,
        shadowEnabled = shadowEnabled,
        backgroundPill = backgroundPill,
        fontSizeSp = fontSizeSp,
        offsetXFraction = posX,
        offsetYFraction = posY,
        animation = animation,
        startMs = startMs,
        endMs = endMs,
        isRtl = isRtl
    )
}

data class TracksMeta(
    val videoLocked: Boolean = false,
    val videoVisible: Boolean = true,
    val overlayLocked: Boolean = false,
    val overlayVisible: Boolean = true,
    val audioLocked: Boolean = false,
    val audioVisible: Boolean = true
)

data class ColorGradeState(
    val presetName: String = "Natural",
    val brightness: Float = 0f,       // -1f..1f
    val contrast: Float = 1f,         // 0.2f..2.2f
    val saturation: Float = 1f,       // 0f..2f
    val exposure: Float = 0f,         // -1f..1f
    val highlights: Float = 0f,       // -1f..1f
    val shadows: Float = 0f,          // -1f..1f
    val temperature: Float = 0f,      // -1f..1f (cool..warm)
    val tint: Float = 0f,             // -1f..1f (green..magenta)
    val redGain: Float = 1f,          // 0.5f..1.5f
    val greenGain: Float = 1f,
    val blueGain: Float = 1f,
    val vignette: Float = 0f,         // 0f..1f
    val sharpen: Float = 0f,          // 0f..1f
    val fade: Float = 0f,             // 0f..1f
    val grain: Float = 0f,            // 0f..1f
    val blurRadius: Float = 0f,       // 0f..25f
    val vibrance: Float = 0f,         // -1f..1f
    val gamma: Float = 1f             // 0.4f..2.2f
) {
    fun summary(): String {
        return "$presetName • B:${"%.1f".format(brightness)} C:${"%.1f".format(contrast)} S:${"%.1f".format(saturation)}"
    }

    fun isDefault(): Boolean {
        return brightness == 0f && contrast == 1f && saturation == 1f &&
            exposure == 0f && highlights == 0f && shadows == 0f &&
            temperature == 0f && tint == 0f &&
            redGain == 1f && greenGain == 1f && blueGain == 1f &&
            vignette == 0f && sharpen == 0f && fade == 0f && grain == 0f &&
            blurRadius == 0f && vibrance == 0f && gamma == 1f
    }
}

data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val label: String,
    val originalDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val startOffsetMs: Long = 0L,
    val trackIndex: Int = 0,
    val speed: Float = 1f,
    val rotationDegrees: Int = 0,
    val cropScale: Float = 1f,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val opacity: Float = 1f,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val zIndex: Int = 0,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val locked: Boolean = false,
    val reversed: Boolean = false,
    val freezeFrameMs: Long? = null,
    val transition: TransitionStyle = TransitionStyle.NONE,
    val transitionDurationMs: Long = 450L,
    val maskShape: MaskShape = MaskShape.NONE,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: Long = 0xFF00D146,
    val chromaKeySimilarity: Float = 0.28f,
    val chromaKeySmoothness: Float = 0.12f,
    val reversedUri: Uri? = null,
    val stabilizationNote: Boolean = false,
    val masks: List<MaskItem> = emptyList(),
    val speedRamp: List<SpeedRampPoint> = emptyList(),
    val effects: List<VideoEffectItem> = emptyList(),
    val motionTrack: MotionTrackData? = null
) {
    val effectiveUri: Uri
        get() = if (reversed && reversedUri != null) reversedUri else uri

    val trimmedDurationMs: Long
        get() = com.example.engine.SpeedRampEngine.computeOutputDurationMs(
            rawDurationMs = (trimEndMs - trimStartMs).coerceAtLeast(300L),
            fallbackSpeed = speed,
            rampPoints = speedRamp
        )
}

data class TextOverlayLayer(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "PRO EDITOR",
    val font: TextScriptFont = TextScriptFont.DISPLAY,
    val colorHex: Long = 0xFFFFFFFF,
    val gradientEndHex: Long? = null,
    val outlineEnabled: Boolean = true,
    val shadowEnabled: Boolean = true,
    val backgroundPill: Boolean = false,
    val fontSizeSp: Float = 26f,
    val offsetXFraction: Float = 0.5f,
    val offsetYFraction: Float = 0.80f,
    val animation: TextAnimationStyle = TextAnimationStyle.FADE,
    val startMs: Long = 0L,
    val endMs: Long = 10_000L,
    val isRtl: Boolean = false
)

data class AudioTrackLayer(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uri: Uri? = null,
    val durationMs: Long = 8_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 8_000L,
    val startOffsetMs: Long = 0L,
    val speed: Float = 1f,
    val volume: Float = 0.9f,
    val muted: Boolean = false,
    val locked: Boolean = false,
    val trackIndex: Int = 0,
    val fadeInMs: Long = 500L,
    val fadeOutMs: Long = 500L,
    val isVoiceOver: Boolean = false,
    val waveform: List<Float> = List(28) { idx ->
        (0.2f + 0.7f * kotlin.math.abs(kotlin.math.sin(idx * 0.75f))).coerceIn(0.15f, 0.95f)
    }
) {
    val trimmedDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(250L) / speed.coerceIn(0.5f, 2f)).toLong()
}

data class KeyframePoint(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long = 0L,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val translateX: Float = 0f,
    val translateY: Float = 0f
)

data class BuiltInFilter(
    val id: String,
    val name: String,
    val category: String,
    val isPremium: Boolean,
    val grade: ColorGradeState,
    val swatchColors: List<Color>
)

data class CreativeTemplate(
    val id: String,
    val title: String,
    val category: String,
    val aspectRatio: AspectRatioOption,
    val durationLabel: String,
    val isPremium: Boolean,
    val filterPreset: BuiltInFilter,
    val defaultCaption: String,
    val accentColor: Color
)

data class ExportSettings(
    val resolutionHeight: Int = 1080,   // 720, 1080, 2160
    val fps: Int = 30,                  // 24, 30, 60
    val qualityPercent: Int = 85,       // 50..100
    val format: String = "MP4",         // MP4, PNG, JPEG
    val includeCreatorWatermark: Boolean = true,
    val videoCodec: String = "H264",    // H264, H265
    val videoBitrateMbps: Int = 8,      // 2..30 Mbps
    val audioBitrateKbps: Int = 128     // 64, 96, 128, 192, 256 kbps
)

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progressPercent: Int, val stage: String) : ExportUiState
    data class Success(
        val outputPath: String,
        val fileSizeBytes: Long,
        val galleryUri: Uri?,
        val mimeType: String,
        val message: String
    ) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

object BuiltInStudioCatalog {
    val filters: List<BuiltInFilter> = listOf(
        BuiltInFilter(
            id = "natural", name = "Natural", category = "Base", isPremium = false,
            grade = ColorGradeState(presetName = "Natural"),
            swatchColors = listOf(Color(0xFF475569), Color(0xFF94A3B8))
        ),
        BuiltInFilter(
            id = "obsidian_neon", name = "Obsidian Neon", category = "Cinema", isPremium = false,
            grade = ColorGradeState(
                presetName = "Obsidian Neon", brightness = -0.05f, contrast = 1.24f,
                saturation = 1.18f, highlights = 0.1f, shadows = -0.15f,
                temperature = -0.22f, tint = 0.25f, vignette = 0.38f, grain = 0.14f
            ),
            swatchColors = listOf(Color(0xFF6948F5), Color(0xFF38BDF8))
        ),
        BuiltInFilter(
            id = "golden_hour", name = "Golden Hour", category = "Warm", isPremium = false,
            grade = ColorGradeState(
                presetName = "Golden Hour", brightness = 0.08f, contrast = 1.12f,
                saturation = 1.22f, highlights = 0.18f, temperature = 0.36f, fade = 0.08f, vignette = 0.2f
            ),
            swatchColors = listOf(Color(0xFFF59E0B), Color(0xFFFB7185))
        ),
        BuiltInFilter(
            id = "teal_orange", name = "Teal & Amber", category = "Cinema", isPremium = true,
            grade = ColorGradeState(
                presetName = "Teal & Amber", contrast = 1.28f, saturation = 1.15f,
                highlights = 0.12f, shadows = -0.1f,
                redGain = 1.12f, blueGain = 1.18f, temperature = 0.1f, vignette = 0.42f
            ),
            swatchColors = listOf(Color(0xFF0EA5E9), Color(0xFFF97316))
        ),
        BuiltInFilter(
            id = "noir_35mm", name = "Noir 35mm", category = "Film", isPremium = false,
            grade = ColorGradeState(
                presetName = "Noir 35mm", brightness = -0.04f, contrast = 1.42f,
                saturation = 0f, grain = 0.32f, vignette = 0.52f, fade = 0.1f
            ),
            swatchColors = listOf(Color(0xFF1E293B), Color(0xFFE2E8F0))
        ),
        BuiltInFilter(
            id = "kodak_fade", name = "Vintage Film", category = "Film", isPremium = true,
            grade = ColorGradeState(
                presetName = "Vintage Film", brightness = 0.05f, contrast = 0.96f,
                saturation = 0.85f, temperature = 0.22f, fade = 0.28f, grain = 0.26f
            ),
            swatchColors = listOf(Color(0xFFA16207), Color(0xFFD6D3D1))
        ),
        BuiltInFilter(
            id = "crisp_studio", name = "Crisp Studio", category = "Portrait", isPremium = false,
            grade = ColorGradeState(
                presetName = "Crisp Studio", brightness = 0.06f, contrast = 1.16f,
                saturation = 1.06f, highlights = 0.08f, sharpen = 0.45f
            ),
            swatchColors = listOf(Color(0xFF334155), Color(0xFF38BDF8))
        ),
        BuiltInFilter(
            id = "velvet_dusk", name = "Velvet Dusk", category = "Moody", isPremium = true,
            grade = ColorGradeState(
                presetName = "Velvet Dusk", brightness = -0.08f, contrast = 1.22f,
                saturation = 0.92f, tint = 0.34f, vignette = 0.45f, fade = 0.16f
            ),
            swatchColors = listOf(Color(0xFF581C87), Color(0xFFEC4899))
        )
    )

    val templates: List<CreativeTemplate> = listOf(
        CreativeTemplate(
            id = "tmpl_neon_reel", title = "Midnight Tokyo Reel", category = "Reels",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16, durationLabel = "0:15", isPremium = false,
            filterPreset = filters[1], defaultCaption = "MIDNIGHT CITY", accentColor = Color(0xFF8B6BFF)
        ),
        CreativeTemplate(
            id = "tmpl_urdu_poetry", title = "Urdu Cinema Title", category = "Typography",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16, durationLabel = "0:12", isPremium = false,
            filterPreset = filters[4], defaultCaption = "خاموشی کی آواز", accentColor = Color(0xFF38BDF8)
        ),
        CreativeTemplate(
            id = "tmpl_intro_logo", title = "Yaseen Edits Intro", category = "Intros",
            aspectRatio = AspectRatioOption.LANDSCAPE_16_9, durationLabel = "0:06", isPremium = true,
            filterPreset = filters[3], defaultCaption = "YASEEN EDITS", accentColor = Color(0xFFEAB308)
        ),
        CreativeTemplate(
            id = "tmpl_arabic_promo", title = "Arabic Luxury Promo", category = "Typography",
            aspectRatio = AspectRatioOption.SOCIAL_4_5, durationLabel = "0:18", isPremium = true,
            filterPreset = filters[7], defaultCaption = "إبداع بلا حدود", accentColor = Color(0xFFEC4899)
        ),
        CreativeTemplate(
            id = "tmpl_travel_vlog", title = "Golden Travel Story", category = "Vlogs",
            aspectRatio = AspectRatioOption.LANDSCAPE_16_9, durationLabel = "0:30", isPremium = false,
            filterPreset = filters[2], defaultCaption = "GOLDEN HORIZON", accentColor = Color(0xFFF59E0B)
        ),
        CreativeTemplate(
            id = "tmpl_outro_card", title = "Creator Outro Card", category = "Outros",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16, durationLabel = "0:05", isPremium = false,
            filterPreset = filters[6], defaultCaption = "FOLLOW FOR MORE", accentColor = Color(0xFF10B981)
        )
    )

    val soundEffects: List<Pair<String, Long>> = listOf(
        "Cinematic Whoosh" to 900L,
        "Deep Bass Drop" to 1400L,
        "Camera Shutter" to 350L,
        "Vinyl Pop" to 500L,
        "Subtle Riser" to 2200L,
        "Glitch Burst" to 650L
    )

    val stickerLabels: List<String> = listOf(
        "4K UHD", "RAW", "REC ●", "PRO CUT", "NEW", "LIVE", "CINEMA", "24 FPS", "HDR+", "YE ★"
    )

    val emojiStickers: List<String> = listOf(
        "🔥", "✨", "🎬", "⚡", "💎", "🎯", "👑", "🚀", "❤️", "⭐", "🎵", "📸", "💥", "🌙", "🏆", "🔔"
    )
}
