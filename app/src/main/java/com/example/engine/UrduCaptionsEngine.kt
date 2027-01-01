package com.example.engine

import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import java.util.Locale
import java.util.UUID

data class CaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val englishText: String = "",
    val isRtl: Boolean = true
)

data class UrduCaptionPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val colorHex: Long,
    val gradientEndHex: Long? = null,
    val outlineEnabled: Boolean = true,
    val strokeColorHex: Long = 0xFF171717,
    val strokeWidthDp: Float = 2.4f,
    val shadowEnabled: Boolean = true,
    val shadowOpacity: Float = 0.85f,
    val shadowBlurRadius: Float = 12f,
    val glowEnabled: Boolean = false,
    val backgroundPill: Boolean = false,
    val backgroundColorHex: Long = 0xFF171717,
    val backgroundOpacity: Float = 0.82f,
    val cornerRadiusDp: Float = 12f,
    val fontSizeSp: Float = 28f,
    val inAnimation: TextInAnimation = TextInAnimation.FADE_IN,
    val outAnimation: TextOutAnimation = TextOutAnimation.FADE_OUT,
    val loopAnimation: TextLoopAnimation = TextLoopAnimation.NONE
)

object PremiumUrduCaptionPresets {
    /**
     * All 9 premium Urdu caption style collections.
     */
    val presets: List<UrduCaptionPreset> = listOf(
        UrduCaptionPreset(
            id = "urdu_premium",
            name = "Premium Urdu",
            subtitle = "Ivory + warm terracotta gradient",
            colorHex = 0xFFF2EEE7,
            gradientEndHex = 0xFFD58B72,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 2.6f,
            shadowEnabled = true,
            fontSizeSp = 30f,
            inAnimation = TextInAnimation.SLIDE_UP,
            outAnimation = TextOutAnimation.FADE_OUT
        ),
        UrduCaptionPreset(
            id = "urdu_classic_nastaliq",
            name = "Classic Nastaliq",
            subtitle = "Clean ivory editorial poetry",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowBlurRadius = 14f,
            fontSizeSp = 32f,
            inAnimation = TextInAnimation.FADE_IN,
            outAnimation = TextOutAnimation.FADE_OUT
        ),
        UrduCaptionPreset(
            id = "urdu_white_cinematic",
            name = "White Cinematic",
            subtitle = "Film subtitle box with soft shadow",
            colorHex = 0xFFFFFFFF,
            outlineEnabled = true,
            strokeColorHex = 0xFF101010,
            strokeWidthDp = 1.8f,
            backgroundPill = true,
            backgroundColorHex = 0xFF101010,
            backgroundOpacity = 0.62f,
            cornerRadiusDp = 6f,
            fontSizeSp = 24f,
            inAnimation = TextInAnimation.FADE_IN,
            outAnimation = TextOutAnimation.FADE_OUT
        ),
        UrduCaptionPreset(
            id = "urdu_golden",
            name = "Golden Urdu",
            subtitle = "Royal wedding gold gradient",
            colorHex = 0xFFF6D28B,
            gradientEndHex = 0xFFB88644,
            outlineEnabled = true,
            strokeColorHex = 0xFF1B140E,
            strokeWidthDp = 2.8f,
            shadowEnabled = true,
            glowEnabled = true,
            fontSizeSp = 31f,
            inAnimation = TextInAnimation.ZOOM_IN,
            outAnimation = TextOutAnimation.FADE_OUT
        ),
        UrduCaptionPreset(
            id = "urdu_neon",
            name = "Neon Urdu",
            subtitle = "Luminous terracotta-amber glow",
            colorHex = 0xFFFFD8C2,
            gradientEndHex = 0xFFD58B72,
            outlineEnabled = true,
            strokeColorHex = 0xFF3A1D12,
            strokeWidthDp = 2.2f,
            shadowEnabled = true,
            glowEnabled = true,
            shadowBlurRadius = 20f,
            fontSizeSp = 30f,
            inAnimation = TextInAnimation.POP,
            outAnimation = TextOutAnimation.SHRINK,
            loopAnimation = TextLoopAnimation.GLOW_PULSE
        ),
        UrduCaptionPreset(
            id = "urdu_dark_aesthetic",
            name = "Dark Aesthetic",
            subtitle = "Muted matte graphite card",
            colorHex = 0xFFE6E0D6,
            outlineEnabled = false,
            shadowEnabled = true,
            backgroundPill = true,
            backgroundColorHex = 0xFF1D1B1A,
            backgroundOpacity = 0.90f,
            cornerRadiusDp = 14f,
            fontSizeSp = 26f,
            inAnimation = TextInAnimation.FADE_IN,
            outAnimation = TextOutAnimation.FADE_OUT
        ),
        UrduCaptionPreset(
            id = "urdu_minimal_subtitle",
            name = "Minimal Subtitle",
            subtitle = "Clean thin lower-third text",
            colorHex = 0xFFF2EEE7,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowOpacity = 0.7f,
            shadowBlurRadius = 8f,
            fontSizeSp = 22f,
            inAnimation = TextInAnimation.FADE_IN,
            outAnimation = TextOutAnimation.NONE
        ),
        UrduCaptionPreset(
            id = "urdu_punjabi_cultural",
            name = "Punjabi Cultural",
            subtitle = "Warm sandstone & heritage badge",
            colorHex = 0xFF171717,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowOpacity = 0.3f,
            backgroundPill = true,
            backgroundColorHex = 0xFFDDB692,
            backgroundOpacity = 0.95f,
            cornerRadiusDp = 16f,
            fontSizeSp = 27f,
            inAnimation = TextInAnimation.SLIDE_UP,
            outAnimation = TextOutAnimation.SLIDE_DOWN
        ),
        UrduCaptionPreset(
            id = "urdu_emotional_poetry",
            name = "Emotional Poetry",
            subtitle = "Soft dreamy reveal for shayari",
            colorHex = 0xFFF5EFE6,
            gradientEndHex = 0xFFC9B6A7,
            outlineEnabled = false,
            shadowEnabled = true,
            shadowOpacity = 0.88f,
            shadowBlurRadius = 18f,
            fontSizeSp = 30f,
            inAnimation = TextInAnimation.BLUR_REVEAL,
            outAnimation = TextOutAnimation.FADE_OUT,
            loopAnimation = TextLoopAnimation.FLOAT
        )
    )
}

object UrduCaptionsEngine {

    /**
     * Checks whether text contains any Devanagari (Hindi) code points (U+0900..U+097F).
     * Used to enforce strict Urdu/Arabic Nastaliq output in Urdu caption mode.
     */
    fun containsDevanagari(text: String): Boolean {
        return text.any { it in '\u0900'..'\u097F' }
    }

    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun formatVttTimestamp(ms: Long): String {
        return formatSrtTimestamp(ms).replace(',', '.')
    }

    fun toSrt(segments: List<CaptionSegment>, useEnglish: Boolean = false): String {
        val sorted = segments.sortedBy { it.startMs }
        return buildString {
            sorted.forEachIndexed { idx, seg ->
                val line = if (useEnglish && seg.englishText.isNotBlank()) seg.englishText else seg.text
                append(idx + 1).append('\n')
                append(formatSrtTimestamp(seg.startMs))
                append(" --> ")
                append(formatSrtTimestamp(seg.endMs.coerceAtLeast(seg.startMs + 250L)))
                append('\n')
                append(line.trim()).append("\n\n")
            }
        }
    }

    fun toVtt(segments: List<CaptionSegment>, useEnglish: Boolean = false): String {
        val sorted = segments.sortedBy { it.startMs }
        return buildString {
            append("WEBVTT\n\n")
            sorted.forEachIndexed { idx, seg ->
                val line = if (useEnglish && seg.englishText.isNotBlank()) seg.englishText else seg.text
                append(idx + 1).append('\n')
                append(formatVttTimestamp(seg.startMs))
                append(" --> ")
                append(formatVttTimestamp(seg.endMs.coerceAtLeast(seg.startMs + 250L)))
                append('\n')
                append(line.trim()).append("\n\n")
            }
        }
    }

    fun toStudioLayers(
        segments: List<CaptionSegment>,
        preset: UrduCaptionPreset,
        customFontPath: String? = null,
        useEnglish: Boolean = false,
        baseZIndex: Int = 10
    ): List<StudioLayer> {
        return segments.sortedBy { it.startMs }.mapIndexed { idx, seg ->
            val content = if (useEnglish && seg.englishText.isNotBlank()) seg.englishText else seg.text
            val rtl = if (useEnglish && seg.englishText.isNotBlank()) false else (seg.isRtl || content.any { it in '\u0600'..'\u06FF' })
            val font = when {
                !customFontPath.isNullOrBlank() -> TextScriptFont.CUSTOM
                rtl -> TextScriptFont.URDU
                else -> TextScriptFont.CLEAN
            }
            StudioLayer(
                name = "Cap ${idx + 1}: ${content.take(14)}",
                type = LayerType.TEXT,
                zIndex = baseZIndex + idx,
                startMs = seg.startMs.coerceAtLeast(0L),
                endMs = seg.endMs.coerceAtLeast(seg.startMs + 350L),
                posX = 0.5f,
                posY = 0.80f,
                text = content,
                font = font,
                customFontPath = customFontPath,
                fontSizeSp = preset.fontSizeSp,
                colorHex = preset.colorHex,
                gradientEndHex = preset.gradientEndHex,
                outlineEnabled = preset.outlineEnabled,
                strokeColorHex = preset.strokeColorHex,
                strokeWidthDp = preset.strokeWidthDp,
                shadowEnabled = preset.shadowEnabled,
                shadowOpacity = preset.shadowOpacity,
                shadowBlurRadius = preset.shadowBlurRadius,
                glowEnabled = preset.glowEnabled,
                backgroundPill = preset.backgroundPill,
                backgroundColorHex = preset.backgroundColorHex,
                backgroundOpacity = preset.backgroundOpacity,
                cornerRadiusDp = preset.cornerRadiusDp,
                textAlign = StudioTextAlign.CENTER,
                textDirection = if (rtl) TextDirectionMode.RTL else TextDirectionMode.LTR,
                isRtl = rtl,
                animation = TextAnimationStyle.FADE,
                inAnimation = preset.inAnimation,
                outAnimation = preset.outAnimation,
                loopAnimation = preset.loopAnimation
            )
        }
    }
}
