package com.example.model

import android.net.Uri
import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class AspectRatioOption(val label: String, val ratioWidth: Float, val ratioHeight: Float) {
    PORTRAIT_9_16("9:16", 9f, 16f),
    LANDSCAPE_16_9("16:9", 16f, 9f),
    SQUARE_1_1("1:1", 1f, 1f),
    SOCIAL_4_5("4:5", 4f, 5f),
    CLASSIC_3_4("3:4", 3f, 4f),
    CLASSIC_4_3("4:3", 4f, 3f),
    CINEMA_21_9("21:9", 21f, 9f);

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
    val paramHex: Long = 0xFFD58B72
)

enum class StudioTextAlign(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

enum class TextDirectionMode(val label: String) {
    AUTO("Auto"),
    RTL("RTL"),
    LTR("LTR")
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
    PULSE("Pulse"),
    TYPEWRITER("Typewriter"),
    ZOOM_POP("Zoom Pop")
}

enum class TextInAnimation(val label: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    ZOOM_IN("Zoom In"),
    POP("Pop"),
    TYPEWRITER("Typewriter"),
    BLUR_REVEAL("Soft Reveal")
}

enum class TextOutAnimation(val label: String) {
    NONE("None"),
    FADE_OUT("Fade Out"),
    SLIDE_DOWN("Slide Down"),
    SLIDE_UP("Slide Up"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    ZOOM_OUT("Zoom Out"),
    SHRINK("Shrink")
}

enum class TextLoopAnimation(val label: String) {
    NONE("None"),
    PULSE("Pulse"),
    FLOAT("Float"),
    WIGGLE("Wiggle"),
    GLOW_PULSE("Soft Glow"),
    BOUNCE("Bounce"),
    WAVE("Drift")
}

data class BuiltInFontEntry(
    val id: String,
    val displayName: String,
    val scriptFont: TextScriptFont,
    val category: String, // Latin, Urdu/Arabic, Mono, Display
    val previewSample: String,
    val usesSystemArabicFallbackNote: Boolean = false
)

object BuiltInFontCatalog {
    val entries: List<BuiltInFontEntry> = listOf(
        BuiltInFontEntry("builtin_display", "Space Grotesk", TextScriptFont.DISPLAY, "Display", "STUDIO TITLE"),
        BuiltInFontEntry("builtin_clean", "Plus Jakarta Sans", TextScriptFont.CLEAN, "Latin", "Clean Editorial"),
        BuiltInFontEntry("builtin_mono", "JetBrains Mono", TextScriptFont.MONO, "Mono", "24 FPS • 4K RAW"),
        BuiltInFontEntry(
            id = "builtin_urdu",
            displayName = "Nastaliq Urdu",
            scriptFont = TextScriptFont.URDU,
            category = "Urdu/Arabic",
            previewSample = "خاموشی کی آواز",
            usesSystemArabicFallbackNote = true
        ),
        BuiltInFontEntry(
            id = "builtin_arabic",
            displayName = "Cairo Arabic",
            scriptFont = TextScriptFont.ARABIC,
            category = "Urdu/Arabic",
            previewSample = "إبداع بلا حدود",
            usesSystemArabicFallbackNote = true
        )
    )
}

data class TextStylePreset(
    val id: String,
    val name: String,
    val category: String,
    val colorHex: Long,
    val gradientEndHex: Long? = null,
    val outlineEnabled: Boolean = false,
    val strokeColorHex: Long = 0xFF171717,
    val strokeWidthDp: Float = 2f,
    val shadowEnabled: Boolean = true,
    val shadowOpacity: Float = 0.72f,
    val shadowBlurRadius: Float = 12f,
    val shadowOffsetY: Float = 5f,
    val glowEnabled: Boolean = false,
    val backgroundPill: Boolean = false,
    val backgroundColorHex: Long = 0xFF171717,
    val backgroundOpacity: Float = 0.78f,
    val cornerRadiusDp: Float = 14f,
    val font: TextScriptFont = TextScriptFont.DISPLAY,
    val fontWeightBold: Boolean = true
)

object BuiltInTextPresets {
    val presets: List<TextStylePreset> = listOf(
        TextStylePreset(
            id = "preset_clean_ivory",
            name = "Clean Ivory",
            category = "Minimal",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowOpacity = 0.65f,
            shadowBlurRadius = 10f
        ),
        TextStylePreset(
            id = "preset_terracotta",
            name = "Terracotta",
            category = "Warm",
            colorHex = 0xFFD58B72,
            gradientEndHex = 0xFFF2EEE7,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 2.5f,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "preset_bold_outline",
            name = "Bold Outline",
            category = "Cinema",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 4f,
            shadowEnabled = true,
            shadowOpacity = 0.85f
        ),
        TextStylePreset(
            id = "preset_minimal_pill",
            name = "Graphite Pill",
            category = "Caption",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = false,
            shadowEnabled = false,
            backgroundPill = true,
            backgroundColorHex = 0xFF171717,
            backgroundOpacity = 0.84f,
            cornerRadiusDp = 12f
        ),
        TextStylePreset(
            id = "preset_terracotta_pill",
            name = "Studio Badge",
            category = "Caption",
            colorHex = 0xFF171717,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowOpacity = 0.35f,
            backgroundPill = true,
            backgroundColorHex = 0xFFD58B72,
            backgroundOpacity = 0.96f,
            cornerRadiusDp = 18f
        ),
        TextStylePreset(
            id = "preset_urdu_poetry",
            name = "Urdu Poetry",
            category = "Urdu/Arabic",
            colorHex = 0xFFF2EEE7,
            gradientEndHex = 0xFFDDB692,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 2.2f,
            shadowEnabled = true,
            shadowOpacity = 0.88f,
            shadowBlurRadius = 16f,
            font = TextScriptFont.URDU,
            fontWeightBold = false
        ),
        TextStylePreset(
            id = "preset_arabic_editorial",
            name = "Arabic Card",
            category = "Urdu/Arabic",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = false,
            shadowEnabled = false,
            backgroundPill = true,
            backgroundColorHex = 0xFF292725,
            backgroundOpacity = 0.88f,
            cornerRadiusDp = 16f,
            font = TextScriptFont.ARABIC
        ),
        TextStylePreset(
            id = "preset_warm_glow",
            name = "Soft Glow",
            category = "Cinema",
            colorHex = 0xFFEBC3A2,
            outlineEnabled = false,
            shadowEnabled = true,
            glowEnabled = true,
            shadowOpacity = 0.7f,
            shadowBlurRadius = 18f
        ),
        TextStylePreset(
            id = "preset_bronze_title",
            name = "Bronze Cut",
            category = "Warm",
            colorHex = 0xFFD4B483,
            gradientEndHex = 0xFF9F6E51,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 2.5f,
            shadowEnabled = true
        ),
        TextStylePreset(
            id = "preset_noir_strip",
            name = "Noir Label",
            category = "Minimal",
            colorHex = 0xFFD58B72,
            outlineEnabled = false,
            shadowEnabled = false,
            backgroundPill = true,
            backgroundColorHex = 0xFF121110,
            backgroundOpacity = 0.9f,
            cornerRadiusDp = 8f,
            font = TextScriptFont.MONO
        )
    )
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
    val colorHex: Long = 0xFFF2EEE7,
    val gradientEndHex: Long? = null,
    val strokeColorHex: Long = 0xFF171717,
    val strokeWidthDp: Float = 0f,
    val cornerRadiusDp: Float = 14f,
    val shadowEnabled: Boolean = true,
    val shadowOpacity: Float = 0.76f,
    val shadowBlurRadius: Float = 12f,
    val shadowOffsetY: Float = 5f,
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
    val textDirection: TextDirectionMode = TextDirectionMode.AUTO,
    val outlineEnabled: Boolean = true,
    val backgroundPill: Boolean = false,
    val backgroundColorHex: Long = 0xFF171717,
    val backgroundOpacity: Float = 0.76f,
    val animation: TextAnimationStyle = TextAnimationStyle.FADE,
    // Independent IN / OUT / LOOP animation dashboard configuration
    val inAnimation: TextInAnimation = TextInAnimation.NONE,
    val inDurationMs: Long = 500L,
    val outAnimation: TextOutAnimation = TextOutAnimation.NONE,
    val outDurationMs: Long = 500L,
    val loopAnimation: TextLoopAnimation = TextLoopAnimation.NONE,
    val loopSpeed: Float = 1f,
    val animationDelayMs: Long = 0L,
    val isRtl: Boolean = false,
    val emojiStyle: String = "ANDROID",
    // Keyframe animation tracks on this exact layer
    val keyframes: List<LayerKeyframe> = emptyList(),
    // Multi-mask stack with optional keyframe animation
    val masks: List<MaskItem> = emptyList()
) {
    fun isActiveAt(timeMs: Long): Boolean = visible && timeMs >= startMs && timeMs <= endMs

    fun resolvedIsRtl(): Boolean = com.example.engine.FontFileValidator.resolveIsRtl(
        text = text.ifBlank { name },
        mode = textDirection,
        legacyIsRtl = isRtl
    )

    fun toTextOverlayLayer(): TextOverlayLayer = TextOverlayLayer(
        id = id,
        text = text.ifBlank { name },
        font = font,
        customFontPath = customFontPath,
        colorHex = colorHex,
        gradientEndHex = gradientEndHex,
        outlineEnabled = outlineEnabled,
        shadowEnabled = shadowEnabled,
        backgroundPill = backgroundPill,
        backgroundColorHex = backgroundColorHex,
        backgroundOpacity = backgroundOpacity,
        fontSizeSp = fontSizeSp,
        offsetXFraction = posX,
        offsetYFraction = posY,
        animation = animation,
        startMs = startMs,
        endMs = endMs,
        isRtl = resolvedIsRtl(),
        textDirection = textDirection,
        textAlign = textAlign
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

    /**
     * Smoothly blends this filter grade from neutral (0f) to full look (1f).
     */
    fun blendWithIntensity(intensity: Float): ColorGradeState {
        val t = intensity.coerceIn(0f, 1f)
        fun lerp(a: Float, b: Float) = a + (b - a) * t
        return ColorGradeState(
            presetName = presetName,
            brightness = lerp(0f, brightness),
            contrast = lerp(1f, contrast),
            saturation = lerp(1f, saturation),
            exposure = lerp(0f, exposure),
            highlights = lerp(0f, highlights),
            shadows = lerp(0f, shadows),
            temperature = lerp(0f, temperature),
            tint = lerp(0f, tint),
            redGain = lerp(1f, redGain),
            greenGain = lerp(1f, greenGain),
            blueGain = lerp(1f, blueGain),
            vignette = lerp(0f, vignette),
            sharpen = lerp(0f, sharpen),
            fade = lerp(0f, fade),
            grain = lerp(0f, grain),
            blurRadius = lerp(0f, blurRadius),
            vibrance = lerp(0f, vibrance),
            gamma = lerp(1f, gamma)
        )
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
    val customFontPath: String? = null,
    val colorHex: Long = 0xFFF2EEE7,
    val gradientEndHex: Long? = null,
    val outlineEnabled: Boolean = true,
    val shadowEnabled: Boolean = true,
    val backgroundPill: Boolean = false,
    val backgroundColorHex: Long = 0xFF171717,
    val backgroundOpacity: Float = 0.76f,
    val fontSizeSp: Float = 26f,
    val offsetXFraction: Float = 0.5f,
    val offsetYFraction: Float = 0.80f,
    val animation: TextAnimationStyle = TextAnimationStyle.FADE,
    val startMs: Long = 0L,
    val endMs: Long = 10_000L,
    val isRtl: Boolean = false,
    val textDirection: TextDirectionMode = TextDirectionMode.AUTO,
    val textAlign: StudioTextAlign = StudioTextAlign.CENTER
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

    val filterCategories: List<String> = listOf(
        "All", "Cinematic", "Dark", "Aesthetic", "HDR", "Punjab", "Nature", "Sky"
    )

    val filters: List<BuiltInFilter> = listOf(
        BuiltInFilter("natural", "Natural", "All", false, ColorGradeState(presetName = "Natural"), listOf(Color(0xFF4A4641), Color(0xFFA9A39A))),

        // 1. Cinematic / Movie (10)
        BuiltInFilter("cinema_pro", "Cinema Pro", "Cinematic", false, ColorGradeState("Cinema Pro", brightness = -0.04f, contrast = 1.28f, saturation = 1.06f, highlights = -0.10f, shadows = -0.14f, temperature = 0.08f, vignette = 0.34f, grain = 0.10f, sharpen = 0.18f), listOf(Color(0xFF2B2724), Color(0xFFD58B72))),
        BuiltInFilter("punjabi_cinema", "Punjabi Cinema", "Cinematic", false, ColorGradeState("Punjabi Cinema", brightness = 0.03f, contrast = 1.24f, saturation = 1.22f, highlights = 0.10f, shadows = -0.10f, temperature = 0.24f, redGain = 1.08f, vibrance = 0.22f, vignette = 0.28f, grain = 0.08f), listOf(Color(0xFF6B3F26), Color(0xFFDDB692))),
        BuiltInFilter("film_look", "Film Look", "Cinematic", false, ColorGradeState("Film Look", brightness = 0.02f, contrast = 1.14f, saturation = 0.92f, temperature = 0.14f, fade = 0.20f, grain = 0.24f, vignette = 0.26f), listOf(Color(0xFF4B4237), Color(0xFFD6CFC4))),
        BuiltInFilter("teal_orange", "Teal & Orange", "Cinematic", false, ColorGradeState("Teal & Orange", contrast = 1.28f, saturation = 1.16f, highlights = 0.12f, shadows = -0.12f, redGain = 1.14f, blueGain = 1.18f, temperature = 0.10f, vignette = 0.38f), listOf(Color(0xFF264653), Color(0xFFD58B72))),
        BuiltInFilter("warm_cinema", "Warm Cinema", "Cinematic", false, ColorGradeState("Warm Cinema", brightness = 0.05f, contrast = 1.18f, saturation = 1.12f, temperature = 0.32f, shadows = -0.06f, fade = 0.06f, vignette = 0.24f), listOf(Color(0xFF7F4F24), Color(0xFFD4A373))),
        BuiltInFilter("vintage_cinema", "Vintage Cinema", "Cinematic", true, ColorGradeState("Vintage Cinema", brightness = 0.04f, contrast = 0.98f, saturation = 0.80f, temperature = 0.24f, fade = 0.30f, grain = 0.32f, vignette = 0.35f), listOf(Color(0xFF6C584C), Color(0xFFDDE5B6))),
        BuiltInFilter("dramatic_movie", "Dramatic Movie", "Cinematic", true, ColorGradeState("Dramatic Movie", brightness = -0.08f, contrast = 1.44f, saturation = 0.94f, highlights = -0.12f, shadows = -0.26f, vignette = 0.52f, sharpen = 0.24f, grain = 0.12f), listOf(Color(0xFF1A1918), Color(0xFF8C6B4B))),
        BuiltInFilter("classic_film", "Classic Film", "Cinematic", false, ColorGradeState("Classic Film", brightness = -0.04f, contrast = 1.42f, saturation = 0f, grain = 0.30f, vignette = 0.48f, fade = 0.10f), listOf(Color(0xFF171717), Color(0xFFF2EEE7))),
        BuiltInFilter("golden_film", "Golden Film", "Cinematic", false, ColorGradeState("Golden Film", brightness = 0.06f, contrast = 1.16f, saturation = 1.18f, temperature = 0.38f, redGain = 1.10f, fade = 0.10f, grain = 0.18f, vignette = 0.22f), listOf(Color(0xFF9C6644), Color(0xFFE6CCB2))),
        BuiltInFilter("moody_cinema", "Moody Cinema", "Cinematic", true, ColorGradeState("Moody Cinema", brightness = -0.10f, contrast = 1.32f, saturation = 0.78f, temperature = -0.16f, shadows = -0.20f, fade = 0.12f, vignette = 0.46f), listOf(Color(0xFF222222), Color(0xFF6D6875))),

        // 2. Dark Aesthetic (7)
        BuiltInFilter("deep_black", "Deep Black", "Dark", false, ColorGradeState("Deep Black", brightness = -0.12f, contrast = 1.45f, saturation = 0.72f, shadows = -0.32f, gamma = 0.88f, vignette = 0.55f), listOf(Color(0xFF111111), Color(0xFF4A4641))),
        BuiltInFilter("dark_mood", "Dark Mood", "Dark", false, ColorGradeState("Dark Mood", brightness = -0.09f, contrast = 1.28f, saturation = 0.82f, temperature = -0.12f, tint = 0.10f, fade = 0.10f, vignette = 0.44f), listOf(Color(0xFF1F1D1B), Color(0xFF7D6B5D))),
        BuiltInFilter("midnight", "Midnight", "Dark", false, ColorGradeState("Midnight", brightness = -0.14f, contrast = 1.26f, saturation = 0.86f, temperature = -0.34f, blueGain = 1.18f, vignette = 0.50f), listOf(Color(0xFF141824), Color(0xFF415A77))),
        BuiltInFilter("shadow_pro", "Shadow Pro", "Dark", true, ColorGradeState("Shadow Pro", brightness = -0.06f, contrast = 1.36f, saturation = 0.90f, shadows = -0.28f, highlights = 0.08f, sharpen = 0.25f, vignette = 0.42f), listOf(Color(0xFF1D1B19), Color(0xFF9E9A93))),
        BuiltInFilter("dark_blue", "Dark Blue", "Dark", false, ColorGradeState("Dark Blue", brightness = -0.08f, contrast = 1.24f, saturation = 0.88f, temperature = -0.38f, redGain = 0.90f, blueGain = 1.22f, vignette = 0.40f), listOf(Color(0xFF1B263B), Color(0xFF778DA9))),
        BuiltInFilter("black_cinema", "Black Cinema", "Dark", false, ColorGradeState("Black Cinema", brightness = -0.08f, contrast = 1.52f, saturation = 0.0f, shadows = -0.20f, grain = 0.22f, vignette = 0.52f), listOf(Color(0xFF0E0E0E), Color(0xFFCCCCCC))),
        BuiltInFilter("moody_portrait", "Moody Portrait", "Dark", true, ColorGradeState("Moody Portrait", brightness = -0.05f, contrast = 1.22f, saturation = 0.90f, temperature = 0.10f, tint = 0.08f, fade = 0.14f, vignette = 0.40f, sharpen = 0.16f), listOf(Color(0xFF2F2622), Color(0xFFC99B87))),

        // 3. Aesthetic (7)
        BuiltInFilter("soft_glow", "Soft Glow", "Aesthetic", false, ColorGradeState("Soft Glow", brightness = 0.08f, contrast = 0.96f, saturation = 1.06f, highlights = 0.14f, fade = 0.14f, vibrance = 0.12f, blurRadius = 1.0f), listOf(Color(0xFFD6C7B2), Color(0xFFF2EEE7))),
        BuiltInFilter("dreamy", "Dreamy", "Aesthetic", false, ColorGradeState("Dreamy", brightness = 0.09f, contrast = 0.92f, saturation = 1.08f, temperature = 0.16f, tint = 0.12f, fade = 0.22f, vignette = 0.15f), listOf(Color(0xFFCDB4DB), Color(0xFFFDE2E4))),
        BuiltInFilter("pastel", "Pastel", "Aesthetic", false, ColorGradeState("Pastel", brightness = 0.10f, contrast = 0.88f, saturation = 0.90f, highlights = 0.12f, shadows = 0.18f, fade = 0.20f, vibrance = 0.16f), listOf(Color(0xFFE5D2B5), Color(0xFFF2E9E4))),
        BuiltInFilter("vintage_aesthetic", "Vintage Aesthetic", "Aesthetic", false, ColorGradeState("Vintage Aesthetic", brightness = 0.04f, contrast = 0.96f, saturation = 0.84f, temperature = 0.24f, fade = 0.28f, grain = 0.26f), listOf(Color(0xFF8C6B4B), Color(0xFFD6CFC4))),
        BuiltInFilter("warm_memories", "Warm Memories", "Aesthetic", false, ColorGradeState("Warm Memories", brightness = 0.06f, contrast = 1.04f, saturation = 1.02f, temperature = 0.30f, fade = 0.18f, grain = 0.16f, vignette = 0.20f), listOf(Color(0xFFB08968), Color(0xFFEDE0D4))),
        BuiltInFilter("soft_portrait", "Soft Portrait", "Aesthetic", false, ColorGradeState("Soft Portrait", brightness = 0.07f, contrast = 1.04f, saturation = 0.98f, temperature = 0.12f, shadows = 0.12f, fade = 0.10f, sharpen = 0.10f), listOf(Color(0xFF9C7A6B), Color(0xFFF2DDD2))),
        BuiltInFilter("romantic_tone", "Romantic Tone", "Aesthetic", true, ColorGradeState("Romantic Tone", brightness = 0.05f, contrast = 1.06f, saturation = 1.08f, temperature = 0.18f, tint = 0.20f, redGain = 1.08f, fade = 0.14f, vignette = 0.22f), listOf(Color(0xFFA26769), Color(0xFFEAD7C3))),

        // 4. HDR / HD (7)
        BuiltInFilter("hdr_natural", "HDR Natural", "HDR", false, ColorGradeState("HDR Natural", brightness = 0.02f, contrast = 1.18f, saturation = 1.14f, highlights = -0.14f, shadows = 0.20f, sharpen = 0.32f, vibrance = 0.20f), listOf(Color(0xFF3A3632), Color(0xFFF2EEE7))),
        BuiltInFilter("hdr_detail", "HDR Detail", "HDR", false, ColorGradeState("HDR Detail", brightness = 0.0f, contrast = 1.32f, saturation = 1.18f, highlights = -0.18f, shadows = 0.24f, sharpen = 0.55f, vibrance = 0.26f), listOf(Color(0xFF282624), Color(0xFFE2DFDA))),
        BuiltInFilter("ultra_clarity", "Ultra Clarity", "HDR", true, ColorGradeState("Ultra Clarity", contrast = 1.26f, saturation = 1.10f, sharpen = 0.65f, gamma = 1.06f, vibrance = 0.18f), listOf(Color(0xFF333333), Color(0xFFFFFFFF))),
        BuiltInFilter("sharp_pro", "Sharp Pro", "HDR", false, ColorGradeState("Sharp Pro", brightness = 0.04f, contrast = 1.20f, saturation = 1.06f, sharpen = 0.72f, highlights = 0.06f), listOf(Color(0xFF3F3D39), Color(0xFFDDD8D0))),
        BuiltInFilter("dynamic_range", "Dynamic Range", "HDR", false, ColorGradeState("Dynamic Range", contrast = 1.14f, saturation = 1.12f, highlights = -0.24f, shadows = 0.28f, vibrance = 0.24f, sharpen = 0.28f), listOf(Color(0xFF433F3A), Color(0xFFD5CBBF))),
        BuiltInFilter("rich_contrast", "Rich Contrast", "HDR", false, ColorGradeState("Rich Contrast", brightness = -0.02f, contrast = 1.40f, saturation = 1.18f, shadows = -0.10f, sharpen = 0.36f, vignette = 0.20f), listOf(Color(0xFF201E1D), Color(0xFFD58B72))),
        BuiltInFilter("natural_detail", "Natural Detail", "HDR", false, ColorGradeState("Natural Detail", brightness = 0.03f, contrast = 1.12f, saturation = 1.05f, sharpen = 0.38f, shadows = 0.12f), listOf(Color(0xFF4E4A45), Color(0xFFEFECE6))),

        // 5. Punjab / Pakistani Culture (8)
        BuiltInFilter("punjab_golden", "Punjab Golden Hour", "Punjab", false, ColorGradeState("Punjab Golden Hour", brightness = 0.06f, contrast = 1.16f, saturation = 1.28f, temperature = 0.40f, redGain = 1.10f, vibrance = 0.28f, highlights = 0.12f, vignette = 0.22f), listOf(Color(0xFFAA6C39), Color(0xFFF3C677))),
        BuiltInFilter("village_life", "Village Life", "Punjab", false, ColorGradeState("Village Life", brightness = 0.04f, contrast = 1.14f, saturation = 1.18f, temperature = 0.24f, greenGain = 1.08f, shadows = 0.12f, fade = 0.08f, grain = 0.10f), listOf(Color(0xFF6B705C), Color(0xFFDDB892))),
        BuiltInFilter("punjabi_cinematic", "Punjabi Cinematic", "Punjab", true, ColorGradeState("Punjabi Cinematic", brightness = 0.02f, contrast = 1.28f, saturation = 1.24f, temperature = 0.28f, redGain = 1.10f, shadows = -0.12f, sharpen = 0.22f, vignette = 0.30f), listOf(Color(0xFF5A3B34), Color(0xFFE6A972))),
        BuiltInFilter("desi_warmth", "Desi Warmth", "Punjab", false, ColorGradeState("Desi Warmth", brightness = 0.05f, contrast = 1.12f, saturation = 1.22f, temperature = 0.36f, redGain = 1.08f, greenGain = 1.02f, fade = 0.06f), listOf(Color(0xFF9C523B), Color(0xFFEDC9A3))),
        BuiltInFilter("traditional_colors", "Traditional Colors", "Punjab", false, ColorGradeState("Traditional Colors", brightness = 0.03f, contrast = 1.22f, saturation = 1.38f, vibrance = 0.34f, temperature = 0.16f, sharpen = 0.20f), listOf(Color(0xFF9B2226), Color(0xFFEE9B00))),
        BuiltInFilter("wedding_cinematic", "Wedding Cinematic", "Punjab", true, ColorGradeState("Wedding Cinematic", brightness = 0.05f, contrast = 1.18f, saturation = 1.20f, temperature = 0.30f, tint = 0.08f, redGain = 1.10f, highlights = 0.08f, vignette = 0.24f, fade = 0.06f), listOf(Color(0xFF7F1D1D), Color(0xFFD4B483))),
        BuiltInFilter("rural_sunset", "Rural Sunset", "Punjab", false, ColorGradeState("Rural Sunset", brightness = 0.04f, contrast = 1.20f, saturation = 1.26f, temperature = 0.44f, tint = 0.14f, shadows = -0.08f, vignette = 0.28f), listOf(Color(0xFF8C4327), Color(0xFFF4A261))),
        BuiltInFilter("punjabi_green_fields", "Punjabi Green Fields", "Punjab", false, ColorGradeState("Punjabi Green Fields", brightness = 0.04f, contrast = 1.16f, saturation = 1.24f, greenGain = 1.18f, temperature = 0.12f, vibrance = 0.28f, sharpen = 0.22f), listOf(Color(0xFF386641), Color(0xFFA7C957))),

        // 6. Nature / Greenery (8)
        BuiltInFilter("green_nature", "Green Nature", "Nature", false, ColorGradeState("Green Nature", brightness = 0.03f, contrast = 1.14f, saturation = 1.22f, greenGain = 1.16f, vibrance = 0.24f, sharpen = 0.20f), listOf(Color(0xFF2D6A4F), Color(0xFF95D5B2))),
        BuiltInFilter("forest_pro", "Forest Pro", "Nature", false, ColorGradeState("Forest Pro", brightness = -0.03f, contrast = 1.26f, saturation = 1.14f, greenGain = 1.20f, blueGain = 0.96f, shadows = -0.14f, vignette = 0.30f), listOf(Color(0xFF1B4332), Color(0xFF52B788))),
        BuiltInFilter("fresh_green", "Fresh Green", "Nature", false, ColorGradeState("Fresh Green", brightness = 0.06f, contrast = 1.12f, saturation = 1.26f, greenGain = 1.20f, vibrance = 0.30f, highlights = 0.08f), listOf(Color(0xFF40916C), Color(0xFFB7E4C7))),
        BuiltInFilter("natural_grass", "Natural Grass", "Nature", false, ColorGradeState("Natural Grass", brightness = 0.04f, contrast = 1.10f, saturation = 1.18f, greenGain = 1.14f, temperature = 0.10f), listOf(Color(0xFF4F772D), Color(0xFF90A955))),
        BuiltInFilter("deep_forest", "Deep Forest", "Nature", true, ColorGradeState("Deep Forest", brightness = -0.08f, contrast = 1.32f, saturation = 1.04f, greenGain = 1.18f, temperature = -0.10f, shadows = -0.22f, vignette = 0.42f), listOf(Color(0xFF14281D), Color(0xFF3A5A40))),
        BuiltInFilter("green_cinematic", "Green Cinematic", "Nature", false, ColorGradeState("Green Cinematic", brightness = -0.02f, contrast = 1.24f, saturation = 1.10f, greenGain = 1.16f, fade = 0.10f, grain = 0.10f, vignette = 0.28f), listOf(Color(0xFF344E41), Color(0xFFA3B18A))),
        BuiltInFilter("natural_landscape", "Natural Landscape", "Nature", false, ColorGradeState("Natural Landscape", brightness = 0.02f, contrast = 1.18f, saturation = 1.16f, greenGain = 1.10f, blueGain = 1.06f, sharpen = 0.30f, highlights = -0.10f), listOf(Color(0xFF3A5A40), Color(0xFF669BBC))),
        BuiltInFilter("botanical_beauty", "Botanical Beauty", "Nature", false, ColorGradeState("Botanical Beauty", brightness = 0.04f, contrast = 1.14f, saturation = 1.20f, greenGain = 1.18f, vibrance = 0.28f, fade = 0.08f), listOf(Color(0xFF3E6B5C), Color(0xFFCAD2C5))),

        // 7. Sky / Landscape (7)
        BuiltInFilter("blue_sky", "Blue Sky", "Sky", false, ColorGradeState("Blue Sky", brightness = 0.04f, contrast = 1.18f, saturation = 1.22f, blueGain = 1.22f, temperature = -0.18f, vibrance = 0.26f), listOf(Color(0xFF1D4E89), Color(0xFF7DCFB6))),
        BuiltInFilter("sunset_glow", "Sunset Glow", "Sky", false, ColorGradeState("Sunset Glow", brightness = 0.05f, contrast = 1.20f, saturation = 1.28f, temperature = 0.42f, tint = 0.16f, redGain = 1.14f, vignette = 0.22f), listOf(Color(0xFFD65A31), Color(0xFFF6BD60))),
        BuiltInFilter("golden_hour", "Golden Hour", "Sky", false, ColorGradeState("Golden Hour", brightness = 0.08f, contrast = 1.14f, saturation = 1.24f, highlights = 0.16f, temperature = 0.38f, fade = 0.06f, vignette = 0.18f), listOf(Color(0xFFBA7A54), Color(0xFFDDB692))),
        BuiltInFilter("cloud_detail", "Cloud Detail", "Sky", false, ColorGradeState("Cloud Detail", brightness = 0.0f, contrast = 1.28f, saturation = 1.10f, highlights = -0.26f, shadows = 0.18f, blueGain = 1.10f, sharpen = 0.40f), listOf(Color(0xFF457B9D), Color(0xFFE0E1DD))),
        BuiltInFilter("sunrise", "Sunrise", "Sky", false, ColorGradeState("Sunrise", brightness = 0.08f, contrast = 1.10f, saturation = 1.22f, temperature = 0.34f, tint = 0.14f, vibrance = 0.24f, fade = 0.08f), listOf(Color(0xFFE07A5F), Color(0xFFF4F1DE))),
        BuiltInFilter("sunset_cinema", "Sunset Cinema", "Sky", true, ColorGradeState("Sunset Cinema", brightness = 0.02f, contrast = 1.28f, saturation = 1.22f, temperature = 0.40f, tint = 0.18f, shadows = -0.14f, vignette = 0.36f, grain = 0.08f), listOf(Color(0xFF6D2E46), Color(0xFFE29578))),
        BuiltInFilter("landscape_hdr", "Landscape HDR", "Sky", true, ColorGradeState("Landscape HDR", brightness = 0.02f, contrast = 1.24f, saturation = 1.20f, highlights = -0.22f, shadows = 0.24f, blueGain = 1.08f, greenGain = 1.08f, sharpen = 0.42f, vibrance = 0.26f), listOf(Color(0xFF2B4C65), Color(0xFF8AB17D)))
    )

    val templates: List<CreativeTemplate> = listOf(
        CreativeTemplate("tmpl_pakistani_tiktok", "Pakistani Slow-Mo Reel", "TikTok", AspectRatioOption.PORTRAIT_9_16, "0:15", false, filters.first { it.id == "punjabi_cinema" }, "پاکستانی سنیما", Color(0xFFD58B72)),
        CreativeTemplate("tmpl_punjabi_culture", "Punjabi Heritage Edit", "Punjabi", AspectRatioOption.PORTRAIT_9_16, "0:18", false, filters.first { it.id == "punjab_golden" }, "میرا پنجاب", Color(0xFFDDB692)),
        CreativeTemplate("tmpl_village_life", "Rural Village Morning", "Village", AspectRatioOption.LANDSCAPE_16_9, "0:25", false, filters.first { it.id == "village_life" }, "گاؤں کی صبح", Color(0xFFA7C957)),
        CreativeTemplate("tmpl_green_fields", "Green Fields Aerial", "Nature", AspectRatioOption.LANDSCAPE_16_9, "0:20", false, filters.first { it.id == "punjabi_green_fields" }, "GREEN PUNJAB", Color(0xFF52B788)),
        CreativeTemplate("tmpl_urdu_poetry", "Urdu Cinema Title", "Poetry", AspectRatioOption.PORTRAIT_9_16, "0:12", false, filters.first { it.id == "classic_film" }, "خاموشی کی آواز", Color(0xFFA9A39A)),
        CreativeTemplate("tmpl_dark_aesthetic", "Dark Mood Edit", "Dark", AspectRatioOption.PORTRAIT_9_16, "0:15", false, filters.first { it.id == "dark_mood" }, "SILENT NIGHTS", Color(0xFF7D6B5D)),
        CreativeTemplate("tmpl_punjabi_mv", "Punjabi Music Video", "Music Video", AspectRatioOption.LANDSCAPE_16_9, "0:30", true, filters.first { it.id == "teal_orange" }, "BEAT DROP 2026", Color(0xFFD58B72)),
        CreativeTemplate("tmpl_wedding", "Royal Wedding Cinema", "Wedding", AspectRatioOption.PORTRAIT_9_16, "0:22", true, filters.first { it.id == "wedding_cinematic" }, "شادی مبارک", Color(0xFFD4B483)),
        CreativeTemplate("tmpl_sunset_sky", "Sunset Sky Story", "Sky", AspectRatioOption.PORTRAIT_9_16, "0:14", false, filters.first { it.id == "sunset_cinema" }, "GOLDEN HORIZON", Color(0xFFE29578)),
        CreativeTemplate("tmpl_nostalgic", "Emotional Memories", "Nostalgic", AspectRatioOption.SOCIAL_4_5, "0:16", false, filters.first { it.id == "warm_memories" }, "یادوں کی کتاب", Color(0xFFB08968)),
        CreativeTemplate("tmpl_portrait", "Soft Editorial Portrait", "Portrait", AspectRatioOption.SOCIAL_4_5, "0:12", false, filters.first { it.id == "soft_portrait" }, "SOFT LIGHT", Color(0xFFC99B87)),
        CreativeTemplate("tmpl_arabic_promo", "Arabic Luxury Promo", "Typography", AspectRatioOption.SOCIAL_4_5, "0:18", true, filters.first { it.id == "moody_cinema" }, "إبداع بلا حدود", Color(0xFFD58B72))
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
