package com.example.engine

import android.content.Context
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TextScriptFont
import com.example.model.VideoClipItem
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class DoctorSeverity(val label: String, val priority: Int) {
    CRITICAL("Critical", 0),
    WARNING("Warning", 1),
    INFO("Information", 2),
    PASSED("Passed", 3)
}

enum class DoctorCategory(val label: String) {
    TEXT("Text & Safe Areas"),
    MEDIA("Media Files"),
    AUDIO("Audio Tracks"),
    TIMELINE("Timeline Sync"),
    EXPORT("Export Settings"),
    FONTS("Fonts & Assets"),
    COMPATIBILITY("Compatibility")
}

enum class DoctorFixType {
    NONE,
    REPOSITION_SAFE_AREA,
    FIX_TEXT_OVERFLOW,
    FIX_TEXT_CONTRAST,
    FIX_MISSING_FONT,
    FIX_INVERTED_LAYER_TIME,
    TRIM_LAYER_TO_VIDEO,
    FIX_NEGATIVE_CLIP_OFFSET,
    CLOSE_VIDEO_GAP,
    FIX_NEGATIVE_AUDIO_OFFSET,
    TRIM_AUDIO_TO_VIDEO,
    FIX_EXPORT_CODEC,
    FIX_EXPORT_BITRATE,
    FIX_EXPORT_FPS,
    FIX_INVALID_TRANSFORM
}

data class DoctorIssue(
    val id: String = UUID.randomUUID().toString(),
    val category: DoctorCategory,
    val severity: DoctorSeverity,
    val title: String,
    val description: String,
    val timelinePositionMs: Long? = null,
    val affectedId: String? = null,
    val recommendation: String,
    val canAutoFix: Boolean = false,
    val fixType: DoctorFixType = DoctorFixType.NONE,
    val fixLabel: String = "Fix Automatically",
    val manualGuidance: String = "",
    val resolved: Boolean = false
)

data class DoctorScanConfig(
    val enabledCategories: Set<DoctorCategory> = DoctorCategory.entries.toSet(),
    val sampleBlackFrames: Boolean = true,
    val allowAutoFix: Boolean = true
)

data class DoctorQualityReport(
    val id: String = UUID.randomUUID().toString(),
    val projectTitle: String,
    val scannedAtMs: Long = System.currentTimeMillis(),
    val issues: List<DoctorIssue>,
    val totalChecks: Int,
    val passedCount: Int,
    val warningCount: Int,
    val criticalCount: Int,
    val infoCount: Int,
    val resolvedCount: Int,
    val scanDurationMs: Long = 0L,
    val checksPerformed: List<String> = emptyList()
) {
    val remainingCount: Int
        get() = issues.count { it.severity != DoctorSeverity.PASSED && !it.resolved }

    val healthScore: Int
        get() {
            if (totalChecks <= 0) return 100
            val activeCritical = issues.count { it.severity == DoctorSeverity.CRITICAL && !it.resolved }
            val activeWarning = issues.count { it.severity == DoctorSeverity.WARNING && !it.resolved }
            val activeInfo = issues.count { it.severity == DoctorSeverity.INFO && !it.resolved }
            val penalty = activeCritical * 22 + activeWarning * 9 + activeInfo * 2
            return (100 - penalty).coerceIn(0, 100)
        }
}

data class DoctorFixResult(
    val clips: List<VideoClipItem>,
    val layers: List<StudioLayer>,
    val audioTracks: List<AudioTrackLayer>,
    val exportSettings: ExportSettings,
    val summary: String,
    val applied: Boolean
)

/**
 * Genuine on-device project diagnostic & safe auto-fix engine.
 * Reports ONLY checks that were actually executed against real project state,
 * URIs, font files, timeline intervals, contrast ratios, and export parameters.
 */
object AiEditDoctorEngine {

    private val SUPPORTED_VIDEO_EXT = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v")
    private val SUPPORTED_AUDIO_EXT = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus")
    private val SUPPORTED_IMAGE_EXT = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")

    fun inspectProject(
        context: Context?,
        projectTitle: String,
        projectType: String,
        clips: List<VideoClipItem>,
        layers: List<StudioLayer>,
        audioTracks: List<AudioTrackLayer>,
        grade: ColorGradeState,
        exportSettings: ExportSettings,
        config: DoctorScanConfig = DoctorScanConfig(),
        hevcSupportedOverride: Boolean? = null
    ): DoctorQualityReport {
        val startNs = System.nanoTime()
        val issues = mutableListOf<DoctorIssue>()
        val checksPerformed = mutableListOf<String>()
        var totalChecks = 0

        val isCategoryEnabled: (DoctorCategory) -> Boolean = { it in config.enabledCategories }
        val videoDurationMs = clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
        val hevcSupported = hevcSupportedOverride ?: ExportCodecSupport.isHevcEncodingSupported()

        // ------------------------------------------------------------------
        // 1. MEDIA FILES + FORMATS + BLACK FRAMES
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.MEDIA)) {
            checksPerformed.add("Missing media files")
            checksPerformed.add("Unsupported media formats")
            totalChecks += 2

            if (clips.isEmpty() && projectType.equals("VIDEO", ignoreCase = true)) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.MEDIA,
                        severity = DoctorSeverity.CRITICAL,
                        title = "No video clips in timeline",
                        description = "This video project currently has 0 clips on the video track. Exporting MP4 requires at least one clip or image.",
                        recommendation = "Import a video or photo from your device before exporting.",
                        canAutoFix = false,
                        manualGuidance = "Open the Video Editor and tap the '+' button on the timeline or use Import Hub."
                    )
                )
            } else {
                var missingMediaFound = false
                var unsupportedFound = false
                clips.forEach { clip ->
                    val accessible = isUriAccessible(context, clip.effectiveUri)
                    if (!accessible) {
                        missingMediaFound = true
                        issues.add(
                            DoctorIssue(
                                category = DoctorCategory.MEDIA,
                                severity = DoctorSeverity.CRITICAL,
                                title = "Missing media: ${clip.label}",
                                description = "The source file for \"${clip.label}\" could not be opened (${clip.effectiveUri.scheme ?: "unknown"} URI).",
                                timelinePositionMs = clip.startOffsetMs,
                                affectedId = clip.id,
                                recommendation = "Relink or re-import the missing clip from device storage.",
                                canAutoFix = false,
                                manualGuidance = "Select \"${clip.label}\" in the timeline, delete the broken reference, and re-import via Import Hub."
                            )
                        )
                    } else {
                        val ext = extractExtension(context, clip.effectiveUri, clip.label)
                        if (ext != null && ext !in SUPPORTED_VIDEO_EXT && ext !in SUPPORTED_IMAGE_EXT) {
                            unsupportedFound = true
                            issues.add(
                                DoctorIssue(
                                    category = DoctorCategory.MEDIA,
                                    severity = DoctorSeverity.WARNING,
                                    title = "Unusual media format (.$ext)",
                                    description = "Clip \"${clip.label}\" uses .$ext which may decode inconsistently on some Android devices.",
                                    timelinePositionMs = clip.startOffsetMs,
                                    affectedId = clip.id,
                                    recommendation = "Convert to H.264 MP4 or PNG/JPG for most reliable playback and export.",
                                    canAutoFix = false,
                                    manualGuidance = "Re-encode or replace \"${clip.label}\" with an MP4/MOV clip."
                                )
                            )
                        }
                    }
                }
                if (!missingMediaFound && clips.isNotEmpty()) {
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.MEDIA,
                            severity = DoctorSeverity.PASSED,
                            title = "All video clips accessible",
                            description = "Verified ${clips.size} timeline clip${if (clips.size == 1) "" else "s"} are readable.",
                            recommendation = "No action required."
                        )
                    )
                }
                if (!unsupportedFound && clips.isNotEmpty()) {
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.MEDIA,
                            severity = DoctorSeverity.PASSED,
                            title = "Supported media containers",
                            description = "All checked clip extensions/MIME types match supported Android formats.",
                            recommendation = "No action required."
                        )
                    )
                }
            }

            // Optional real black-frame sampling using MediaMetadataRetriever when file:// is readable
            if (config.sampleBlackFrames && context != null && clips.isNotEmpty()) {
                checksPerformed.add("Black frame inspection")
                totalChecks += 1
                var detectedBlack = false
                for (clip in clips.take(4)) {
                    val sampleLuma = probeClipStartLuminance(context, clip)
                    if (sampleLuma != null && sampleLuma < 8.0) {
                        detectedBlack = true
                        issues.add(
                            DoctorIssue(
                                category = DoctorCategory.MEDIA,
                                severity = DoctorSeverity.WARNING,
                                title = "Very dark/black frame detected",
                                description = "The start frame of \"${clip.label}\" measured near-black luminance (${sampleLuma.toInt()}/255).",
                                timelinePositionMs = clip.startOffsetMs,
                                affectedId = clip.id,
                                recommendation = "Trim leading black leader frames or raise brightness/exposure slightly.",
                                canAutoFix = false,
                                manualGuidance = "Scrub to ${clip.startOffsetMs}ms and trim the opening dark frame in the timeline."
                            )
                        )
                    }
                }
                if (!detectedBlack) {
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.MEDIA,
                            severity = DoctorSeverity.INFO,
                            title = "Black frame check complete",
                            description = "No near-black leading frames detected among inspectable local clips.",
                            recommendation = "If you notice dark cuts during preview, trim the clip edges manually."
                        )
                    )
                }
            }
        }

        // ------------------------------------------------------------------
        // 2. TEXT OVERFLOW, SAFE AREAS, CONTRAST
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.TEXT)) {
            checksPerformed.add("Text overflow and clipping")
            checksPerformed.add("Text positioning and safe areas")
            checksPerformed.add("Text/background contrast")
            totalChecks += 3

            val textLayers = layers.filter { it.type == LayerType.TEXT && it.visible }
            var overflowCount = 0
            var safeAreaCount = 0
            var contrastCount = 0

            textLayers.forEach { layer ->
                val content = layer.text.trim()
                if (content.isEmpty()) return@forEach

                // 2a. Overflow / clipping estimate based on line lengths, font size, and scale
                val lines = content.split("\n")
                val maxLineChars = lines.maxOfOrNull { it.length } ?: 0
                val approxWidthFraction = (maxLineChars * layer.fontSizeSp * 0.0046f) * layer.scale.coerceAtLeast(0.2f)
                val approxHeightFraction = (lines.size * layer.fontSizeSp * layer.lineHeightMultiplier * 0.0038f) * layer.scale.coerceAtLeast(0.2f)
                val leftEdge = layer.posX - approxWidthFraction * 0.5f
                val rightEdge = layer.posX + approxWidthFraction * 0.5f

                if (approxWidthFraction > 0.94f || leftEdge < -0.02f || rightEdge > 1.02f || approxHeightFraction > 0.85f) {
                    overflowCount++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TEXT,
                            severity = DoctorSeverity.WARNING,
                            title = "Text overflow risk: \"${content.take(22)}\"",
                            description = "Estimated text width is ${(approxWidthFraction * 100).toInt()}% of canvas width at ${layer.fontSizeSp.toInt()}sp × ${"%.1f".format(layer.scale)}x scale, which may clip edges.",
                            timelinePositionMs = layer.startMs,
                            affectedId = layer.id,
                            recommendation = "Reduce font size or scale, or wrap long captions across two lines.",
                            canAutoFix = true,
                            fixType = DoctorFixType.FIX_TEXT_OVERFLOW,
                            fixLabel = "Auto-Fit Text"
                        )
                    )
                }

                // 2b. Safe area check (title-safe margin 0.08..0.92)
                if (layer.posX < 0.08f || layer.posX > 0.92f || layer.posY < 0.08f || layer.posY > 0.92f) {
                    safeAreaCount++
                    val offCanvas = layer.posX < 0f || layer.posX > 1f || layer.posY < 0f || layer.posY > 1f
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TEXT,
                            severity = if (offCanvas) DoctorSeverity.CRITICAL else DoctorSeverity.WARNING,
                            title = if (offCanvas) "Text outside canvas: \"${content.take(20)}\"" else "Text outside safe area: \"${content.take(20)}\"",
                            description = "Anchor position (${(layer.posX * 100).toInt()}%, ${(layer.posY * 100).toInt()}%) sits outside the recommended 8%–92% safe title zone.",
                            timelinePositionMs = layer.startMs,
                            affectedId = layer.id,
                            recommendation = "Move text inside the safe title area so platform UI buttons don't cover it.",
                            canAutoFix = true,
                            fixType = DoctorFixType.REPOSITION_SAFE_AREA,
                            fixLabel = "Move to Safe Area"
                        )
                    )
                }

                // 2c. Text / background contrast ratio (WCAG 2.1 formula)
                val bgHex = if (layer.backgroundPill) layer.backgroundColorHex else estimateBackdropColorHex(grade)
                val ratio = computeContrastRatio(layer.colorHex, bgHex)
                val hasStrongStrokeOrShadow = layer.outlineEnabled || (layer.shadowEnabled && layer.shadowOpacity >= 0.5f)
                if ((layer.backgroundPill && ratio < 3.0) || (!layer.backgroundPill && ratio < 2.5 && !hasStrongStrokeOrShadow)) {
                    contrastCount++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TEXT,
                            severity = DoctorSeverity.WARNING,
                            title = "Low text contrast: \"${content.take(20)}\"",
                            description = "Contrast ratio is ${"%.1f".format(ratio)}:1 (recommended ≥ 3.0:1 for bold video captions).",
                            timelinePositionMs = layer.startMs,
                            affectedId = layer.id,
                            recommendation = "Enable a dark translucent caption pill or add a crisp text outline.",
                            canAutoFix = true,
                            fixType = DoctorFixType.FIX_TEXT_CONTRAST,
                            fixLabel = "Boost Contrast"
                        )
                    )
                }
            }

            if (textLayers.isNotEmpty() && overflowCount == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TEXT,
                        severity = DoctorSeverity.PASSED,
                        title = "No text overflow detected",
                        description = "All ${textLayers.size} visible text layer${if (textLayers.size == 1) "" else "s"} fit inside horizontal bounds.",
                        recommendation = "No action required."
                    )
                )
            }
            if (textLayers.isNotEmpty() && safeAreaCount == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TEXT,
                        severity = DoctorSeverity.PASSED,
                        title = "Safe title margins respected",
                        description = "All visible text anchors lie within the 8%–92% safe zone.",
                        recommendation = "No action required."
                    )
                )
            }
            if (textLayers.isNotEmpty() && contrastCount == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TEXT,
                        severity = DoctorSeverity.PASSED,
                        title = "Readable text contrast",
                        description = "All visible captions pass contrast or carry an outline/shadow boost.",
                        recommendation = "No action required."
                    )
                )
            }
            if (textLayers.isEmpty()) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TEXT,
                        severity = DoctorSeverity.INFO,
                        title = "No active text layers",
                        description = "Skipped typography overflow & contrast checks because there are no visible text layers.",
                        recommendation = "Add captions in Text Studio or Emotion Sync if desired."
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // 3. AUDIO FILES & DURATION MISMATCH
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.AUDIO)) {
            checksPerformed.add("Missing audio files")
            checksPerformed.add("Audio/video duration mismatch")
            totalChecks += 2

            var missingAudio = 0
            audioTracks.forEach { track ->
                val uri = track.uri
                if (uri != null && !isUriAccessible(context, uri)) {
                    missingAudio++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.AUDIO,
                            severity = DoctorSeverity.CRITICAL,
                            title = "Missing audio: ${track.title}",
                            description = "Audio track \"${track.title}\" could not be read from storage.",
                            timelinePositionMs = track.startOffsetMs,
                            affectedId = track.id,
                            recommendation = "Relink or remove the unavailable audio track.",
                            canAutoFix = false,
                            manualGuidance = "Select \"${track.title}\" in the Audio track and re-import the sound file."
                        )
                    )
                } else if (uri != null) {
                    val ext = extractExtension(context, uri, track.title)
                    if (ext != null && ext !in SUPPORTED_AUDIO_EXT && ext !in SUPPORTED_VIDEO_EXT) {
                        issues.add(
                            DoctorIssue(
                                category = DoctorCategory.AUDIO,
                                severity = DoctorSeverity.WARNING,
                                title = "Unusual audio format (.$ext)",
                                description = "Track \"${track.title}\" uses .$ext which may fail in MediaCodec export.",
                                timelinePositionMs = track.startOffsetMs,
                                affectedId = track.id,
                                recommendation = "Use MP3, M4A, AAC, or WAV audio files.",
                                canAutoFix = false,
                                manualGuidance = "Convert \"${track.title}\" to M4A or MP3 before exporting."
                            )
                        )
                    }
                }
            }

            if (audioTracks.isNotEmpty() && missingAudio == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.AUDIO,
                        severity = DoctorSeverity.PASSED,
                        title = "Audio references valid",
                        description = "Checked ${audioTracks.size} audio track${if (audioTracks.size == 1) "" else "s"} successfully.",
                        recommendation = "No action required."
                    )
                )
            }

            if (videoDurationMs > 0L && audioTracks.isNotEmpty()) {
                val maxAudioEnd = audioTracks.maxOf { it.startOffsetMs + it.trimmedDurationMs }
                val diffMs = maxAudioEnd - videoDurationMs
                if (diffMs > 1_500L) {
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.AUDIO,
                            severity = DoctorSeverity.WARNING,
                            title = "Audio extends past video (+${"%.1f".format(diffMs / 1000f)}s)",
                            description = "Audio track ends at ${maxAudioEnd}ms while video ends at ${videoDurationMs}ms, leaving silent black tail on export.",
                            timelinePositionMs = videoDurationMs,
                            affectedId = audioTracks.maxByOrNull { it.startOffsetMs + it.trimmedDurationMs }?.id,
                            recommendation = "Trim the trailing audio to match the video end with a fade-out.",
                            canAutoFix = true,
                            fixType = DoctorFixType.TRIM_AUDIO_TO_VIDEO,
                            fixLabel = "Trim Audio to Video"
                        )
                    )
                } else {
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.AUDIO,
                            severity = DoctorSeverity.PASSED,
                            title = "Audio/video length aligned",
                            description = "Audio ends within tolerance of the video timeline.",
                            recommendation = "No action required."
                        )
                    )
                }
            }
        }

        // ------------------------------------------------------------------
        // 4. TIMELINE SYNCHRONIZATION & EMPTY GAPS
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.TIMELINE)) {
            checksPerformed.add("Timeline synchronization issues")
            totalChecks += 1

            var syncIssueCount = 0
            // Negative offsets on clips
            clips.filter { it.startOffsetMs < 0L }.forEach { clip ->
                syncIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TIMELINE,
                        severity = DoctorSeverity.CRITICAL,
                        title = "Negative clip start: ${clip.label}",
                        description = "Clip starts at ${clip.startOffsetMs}ms before timeline 0:00.",
                        timelinePositionMs = 0L,
                        affectedId = clip.id,
                        recommendation = "Clamp start offset to 0ms.",
                        canAutoFix = true,
                        fixType = DoctorFixType.FIX_NEGATIVE_CLIP_OFFSET,
                        fixLabel = "Snap to 0:00"
                    )
                )
            }

            // Negative audio offsets
            audioTracks.filter { it.startOffsetMs < 0L }.forEach { track ->
                syncIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TIMELINE,
                        severity = DoctorSeverity.WARNING,
                        title = "Negative audio offset: ${track.title}",
                        description = "Audio track starts at ${track.startOffsetMs}ms before timeline 0:00.",
                        timelinePositionMs = 0L,
                        affectedId = track.id,
                        recommendation = "Clamp audio start offset to 0ms.",
                        canAutoFix = true,
                        fixType = DoctorFixType.FIX_NEGATIVE_AUDIO_OFFSET,
                        fixLabel = "Snap to 0:00"
                    )
                )
            }

            // Empty gaps on V1 primary video track
            val v1Sorted = clips.filter { it.trackIndex == 0 }.sortedBy { it.startOffsetMs }
            if (v1Sorted.isNotEmpty() && v1Sorted.first().startOffsetMs >= 300L) {
                syncIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TIMELINE,
                        severity = DoctorSeverity.WARNING,
                        title = "Empty opening gap (${v1Sorted.first().startOffsetMs}ms)",
                        description = "Primary video track has a blank section from 0ms to ${v1Sorted.first().startOffsetMs}ms.",
                        timelinePositionMs = 0L,
                        affectedId = v1Sorted.first().id,
                        recommendation = "Ripple-close V1 gaps so playback starts immediately.",
                        canAutoFix = true,
                        fixType = DoctorFixType.CLOSE_VIDEO_GAP,
                        fixLabel = "Close Gaps"
                    )
                )
            }
            for (i in 0 until v1Sorted.size - 1) {
                val curEnd = v1Sorted[i].startOffsetMs + v1Sorted[i].trimmedDurationMs
                val nextStart = v1Sorted[i + 1].startOffsetMs
                if (nextStart - curEnd >= 300L) {
                    syncIssueCount++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TIMELINE,
                            severity = DoctorSeverity.WARNING,
                            title = "Black gap between clips (${nextStart - curEnd}ms)",
                            description = "Empty gap detected on V1 between \"${v1Sorted[i].label}\" and \"${v1Sorted[i + 1].label}\".",
                            timelinePositionMs = curEnd,
                            affectedId = v1Sorted[i + 1].id,
                            recommendation = "Close the gap between sequential V1 clips.",
                            canAutoFix = true,
                            fixType = DoctorFixType.CLOSE_VIDEO_GAP,
                            fixLabel = "Close Gaps"
                        )
                    )
                }
            }

            // Inverted or overhanging layers
            layers.forEach { layer ->
                if (layer.endMs <= layer.startMs) {
                    syncIssueCount++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TIMELINE,
                            severity = DoctorSeverity.CRITICAL,
                            title = "Invalid layer timing: ${layer.name}",
                            description = "Layer ends (${layer.endMs}ms) at or before its start (${layer.startMs}ms).",
                            timelinePositionMs = layer.startMs,
                            affectedId = layer.id,
                            recommendation = "Extend layer duration to a valid positive span.",
                            canAutoFix = true,
                            fixType = DoctorFixType.FIX_INVERTED_LAYER_TIME,
                            fixLabel = "Repair Timing"
                        )
                    )
                } else if (videoDurationMs > 0L && layer.endMs > videoDurationMs + 500L) {
                    syncIssueCount++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.TIMELINE,
                            severity = DoctorSeverity.WARNING,
                            title = "Layer extends past video: ${layer.name}",
                            description = "\"${layer.name}\" stays visible until ${layer.endMs}ms after video ends (${videoDurationMs}ms).",
                            timelinePositionMs = videoDurationMs,
                            affectedId = layer.id,
                            recommendation = "Trim the overlay layer to match the end of the video.",
                            canAutoFix = true,
                            fixType = DoctorFixType.TRIM_LAYER_TO_VIDEO,
                            fixLabel = "Trim to Video"
                        )
                    )
                }
            }

            if (syncIssueCount == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.TIMELINE,
                        severity = DoctorSeverity.PASSED,
                        title = "Timeline synchronized",
                        description = "No gaps, negative offsets, or inverted layer ranges were found.",
                        recommendation = "No action required."
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // 5. EXPORT RESOLUTION, FPS, CODEC & BITRATE
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.EXPORT)) {
            checksPerformed.add("Export resolution and frame-rate configuration")
            totalChecks += 1

            var exportIssueCount = 0
            if (exportSettings.videoCodec == "H265" && !hevcSupported) {
                exportIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.EXPORT,
                        severity = DoctorSeverity.CRITICAL,
                        title = "H.265 codec unsupported on device",
                        description = "This device does not advertise a hardware HEVC encoder, so export may fail.",
                        recommendation = "Switch video codec to widely compatible H.264.",
                        canAutoFix = true,
                        fixType = DoctorFixType.FIX_EXPORT_CODEC,
                        fixLabel = "Switch to H.264"
                    )
                )
            }
            if (exportSettings.fps !in listOf(24, 25, 30, 50, 60)) {
                exportIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.EXPORT,
                        severity = DoctorSeverity.WARNING,
                        title = "Non-standard frame rate (${exportSettings.fps} fps)",
                        description = "Social platforms play best with 24, 30, or 60 fps.",
                        recommendation = "Set frame rate to 30 fps for reliable playback.",
                        canAutoFix = true,
                        fixType = DoctorFixType.FIX_EXPORT_FPS,
                        fixLabel = "Set 30 FPS"
                    )
                )
            }
            val minRecommendedMbps = when (exportSettings.resolutionHeight) {
                2160 -> 18
                1080 -> 8
                else -> 4
            }
            if (exportSettings.videoBitrateMbps < minRecommendedMbps) {
                exportIssueCount++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.EXPORT,
                        severity = DoctorSeverity.WARNING,
                        title = "Low bitrate (${exportSettings.videoBitrateMbps} Mbps) for ${exportSettings.resolutionHeight}p",
                        description = "A bitrate below $minRecommendedMbps Mbps can cause banding or compression blocks.",
                        recommendation = "Increase bitrate to at least $minRecommendedMbps Mbps.",
                        canAutoFix = true,
                        fixType = DoctorFixType.FIX_EXPORT_BITRATE,
                        fixLabel = "Optimize Bitrate"
                    )
                )
            }
            if (exportSettings.resolutionHeight >= 2160 && exportSettings.fps >= 60) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.EXPORT,
                        severity = DoctorSeverity.INFO,
                        title = "Heavy 4K 60fps export selected",
                        description = "4K 60fps uses more RAM and takes longer to encode on mid-range phones.",
                        recommendation = "Ensure sufficient free storage before starting export."
                    )
                )
            }
            if (exportIssueCount == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.EXPORT,
                        severity = DoctorSeverity.PASSED,
                        title = "Export configuration valid",
                        description = "${exportSettings.resolutionHeight}p • ${exportSettings.fps}fps • ${exportSettings.videoCodec} • ${exportSettings.videoBitrateMbps} Mbps.",
                        recommendation = "Ready to export."
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // 6. MISSING FONTS & UNAVAILABLE OVERLAY ASSETS
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.FONTS)) {
            checksPerformed.add("Missing fonts and unavailable assets")
            totalChecks += 1

            var assetIssues = 0
            layers.forEach { layer ->
                val fontPath = layer.customFontPath
                if (!fontPath.isNullOrBlank()) {
                    val f = File(fontPath)
                    if (!f.exists() || f.length() <= 0L) {
                        assetIssues++
                        issues.add(
                            DoctorIssue(
                                category = DoctorCategory.FONTS,
                                severity = DoctorSeverity.WARNING,
                                title = "Missing custom font on \"${layer.name}\"",
                                description = "Font file \"${f.name}\" is missing or unreadable on disk.",
                                timelinePositionMs = layer.startMs,
                                affectedId = layer.id,
                                recommendation = "Revert this layer cleanly to a built-in studio font (RTL preserved).",
                                canAutoFix = true,
                                fixType = DoctorFixType.FIX_MISSING_FONT,
                                fixLabel = "Use Built-in Font"
                            )
                        )
                    }
                }
                val imgUri = layer.imageUri
                if (imgUri != null && layer.type in listOf(LayerType.IMAGE, LayerType.STICKER, LayerType.VIDEO_PIP)) {
                    if (!isUriAccessible(context, imgUri)) {
                        assetIssues++
                        issues.add(
                            DoctorIssue(
                                category = DoctorCategory.FONTS,
                                severity = DoctorSeverity.CRITICAL,
                                title = "Unavailable overlay asset: ${layer.name}",
                                description = "The image/sticker/PiP file for \"${layer.name}\" could not be opened.",
                                timelinePositionMs = layer.startMs,
                                affectedId = layer.id,
                                recommendation = "Re-import or remove the broken overlay layer.",
                                canAutoFix = false,
                                manualGuidance = "Open Layers panel and replace or delete \"${layer.name}\"."
                            )
                        )
                    }
                }
            }
            if (assetIssues == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.FONTS,
                        severity = DoctorSeverity.PASSED,
                        title = "All fonts & assets available",
                        description = "Every custom font path and overlay asset URI passed verification.",
                        recommendation = "No action required."
                    )
                )
            }
        }

        // ------------------------------------------------------------------
        // 7. PROJECT COMPATIBILITY & RENDERING SAFETY
        // ------------------------------------------------------------------
        if (isCategoryEnabled(DoctorCategory.COMPATIBILITY)) {
            checksPerformed.add("Project compatibility and rendering problems")
            totalChecks += 1

            var compatIssues = 0
            val duplicateLayerIds = layers.groupBy { it.id }.filter { it.value.size > 1 }.keys
            if (duplicateLayerIds.isNotEmpty()) {
                compatIssues++
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.COMPATIBILITY,
                        severity = DoctorSeverity.WARNING,
                        title = "Duplicate layer IDs detected (${duplicateLayerIds.size})",
                        description = "Duplicate identifiers can cause unexpected selection or keyframe conflicts.",
                        recommendation = "Duplicate or re-save the layer to refresh unique IDs.",
                        canAutoFix = false,
                        manualGuidance = "Save project and reopen it to trigger safe ID regeneration."
                    )
                )
            }

            layers.forEach { layer ->
                val badScale = layer.scale.isNaN() || layer.scale <= 0.05f || layer.scale > 6f
                val badOpacity = layer.opacity.isNaN() || layer.opacity < 0f || layer.opacity > 1f
                if (badScale || badOpacity) {
                    compatIssues++
                    issues.add(
                        DoctorIssue(
                            category = DoctorCategory.COMPATIBILITY,
                            severity = DoctorSeverity.WARNING,
                            title = "Extreme transform value on \"${layer.name}\"",
                            description = "Scale (${"%.2f".format(layer.scale)}x) or opacity (${"%.2f".format(layer.opacity)}) is outside safe rendering bounds.",
                            timelinePositionMs = layer.startMs,
                            affectedId = layer.id,
                            recommendation = "Clamp transform values into safe rendering limits.",
                            canAutoFix = true,
                            fixType = DoctorFixType.FIX_INVALID_TRANSFORM,
                            fixLabel = "Normalize Transform"
                        )
                    )
                }
            }

            if (compatIssues == 0) {
                issues.add(
                    DoctorIssue(
                        category = DoctorCategory.COMPATIBILITY,
                        severity = DoctorSeverity.PASSED,
                        title = "Rendering compatibility healthy",
                        description = "All layer IDs, scales, opacities, and transforms are safe for export.",
                        recommendation = "No action required."
                    )
                )
            }
        }

        val sortedIssues = issues.sortedWith(compareBy({ it.severity.priority }, { it.timelinePositionMs ?: Long.MAX_VALUE }))
        val durationMs = max(1L, (System.nanoTime() - startNs) / 1_000_000L)

        return DoctorQualityReport(
            projectTitle = projectTitle,
            issues = sortedIssues,
            totalChecks = totalChecks,
            passedCount = sortedIssues.count { it.severity == DoctorSeverity.PASSED },
            warningCount = sortedIssues.count { it.severity == DoctorSeverity.WARNING },
            criticalCount = sortedIssues.count { it.severity == DoctorSeverity.CRITICAL },
            infoCount = sortedIssues.count { it.severity == DoctorSeverity.INFO },
            resolvedCount = 0,
            scanDurationMs = durationMs,
            checksPerformed = checksPerformed
        )
    }

    /**
     * Executes a single safe, non-destructive automatic fix.
     * Caller MUST push an undo snapshot before applying the returned state.
     */
    fun applySafeFix(
        issue: DoctorIssue,
        clips: List<VideoClipItem>,
        layers: List<StudioLayer>,
        audioTracks: List<AudioTrackLayer>,
        exportSettings: ExportSettings
    ): DoctorFixResult {
        val videoDurationMs = clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
        return when (issue.fixType) {
            DoctorFixType.REPOSITION_SAFE_AREA -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        l.copy(
                            posX = l.posX.coerceIn(0.14f, 0.86f),
                            posY = l.posY.coerceIn(0.12f, 0.86f)
                        )
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Moved text into safe title margins.", true)
            }

            DoctorFixType.FIX_TEXT_OVERFLOW -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        val lines = l.text.trim().split("\n")
                        val maxChars = (lines.maxOfOrNull { it.length } ?: 1).coerceAtLeast(1)
                        val estWidth = maxChars * l.fontSizeSp * 0.0046f * l.scale.coerceAtLeast(0.2f)
                        val factor = if (estWidth > 0.84f) (0.84f / estWidth).coerceIn(0.4f, 0.95f) else 0.85f
                        l.copy(
                            scale = (l.scale * factor).coerceIn(0.35f, 3f),
                            posX = l.posX.coerceIn(0.22f, 0.78f)
                        )
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Scaled text safely inside canvas width.", true)
            }

            DoctorFixType.FIX_TEXT_CONTRAST -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        val isLightBg = relativeLuminance(l.backgroundColorHex) > 0.55
                        l.copy(
                            backgroundPill = true,
                            backgroundColorHex = if (isLightBg) 0xFF101426 else l.backgroundColorHex,
                            backgroundOpacity = max(0.84f, l.backgroundOpacity),
                            colorHex = 0xFFF5F3FF,
                            outlineEnabled = true,
                            strokeColorHex = 0xFF101426,
                            strokeWidthDp = max(1.8f, l.strokeWidthDp)
                        )
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Added high-contrast caption pill and outline.", true)
            }

            DoctorFixType.FIX_MISSING_FONT -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        val fallback = if (l.resolvedIsRtl()) TextScriptFont.URDU else TextScriptFont.DISPLAY
                        l.copy(customFontPath = null, font = fallback)
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Restored built-in fallback font safely.", true)
            }

            DoctorFixType.FIX_INVERTED_LAYER_TIME -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        val safeStart = l.startMs.coerceAtLeast(0L)
                        val targetEnd = if (videoDurationMs > safeStart + 500L) min(safeStart + 3_000L, videoDurationMs) else safeStart + 3_000L
                        l.copy(startMs = safeStart, endMs = targetEnd)
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Repaired layer start/end timing span.", true)
            }

            DoctorFixType.TRIM_LAYER_TO_VIDEO -> {
                if (videoDurationMs <= 0L) return DoctorFixResult(clips, layers, audioTracks, exportSettings, "No video duration available.", false)
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        val newEnd = videoDurationMs
                        val newStart = l.startMs.coerceAtMost((newEnd - 300L).coerceAtLeast(0L))
                        l.copy(startMs = newStart, endMs = max(newStart + 300L, newEnd))
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Trimmed layer cleanly to video end.", true)
            }

            DoctorFixType.FIX_NEGATIVE_CLIP_OFFSET -> {
                val updated = clips.map { c ->
                    if (c.id == issue.affectedId) c.copy(startOffsetMs = 0L) else c
                }
                DoctorFixResult(updated, layers, audioTracks, exportSettings, "Snapped clip offset to 0:00.", true)
            }

            DoctorFixType.CLOSE_VIDEO_GAP -> {
                var cursor = 0L
                val v1 = clips.filter { it.trackIndex == 0 }.sortedBy { it.startOffsetMs }.map { c ->
                    val moved = c.copy(startOffsetMs = cursor)
                    cursor += c.trimmedDurationMs
                    moved
                }
                val others = clips.filter { it.trackIndex != 0 }
                DoctorFixResult(v1 + others, layers, audioTracks, exportSettings, "Closed empty gaps on primary video track.", true)
            }

            DoctorFixType.FIX_NEGATIVE_AUDIO_OFFSET -> {
                val updated = audioTracks.map { a ->
                    if (a.id == issue.affectedId) a.copy(startOffsetMs = 0L) else a
                }
                DoctorFixResult(clips, layers, updated, exportSettings, "Snapped audio track start to 0:00.", true)
            }

            DoctorFixType.TRIM_AUDIO_TO_VIDEO -> {
                if (videoDurationMs <= 0L) return DoctorFixResult(clips, layers, audioTracks, exportSettings, "No video duration available.", false)
                val updated = audioTracks.map { a ->
                    if (a.id == issue.affectedId && a.startOffsetMs + a.trimmedDurationMs > videoDurationMs) {
                        val allowedMs = ((videoDurationMs - a.startOffsetMs).coerceAtLeast(300L) * a.speed.coerceIn(0.5f, 2f)).toLong()
                        val newTrimEnd = (a.trimStartMs + allowedMs).coerceAtMost(a.durationMs.coerceAtLeast(a.trimStartMs + 300L))
                        a.copy(trimEndMs = newTrimEnd, fadeOutMs = max(a.fadeOutMs, 400L))
                    } else a
                }
                DoctorFixResult(clips, layers, updated, exportSettings, "Trimmed trailing audio to match video end with fade-out.", true)
            }

            DoctorFixType.FIX_EXPORT_CODEC -> {
                DoctorFixResult(clips, layers, audioTracks, exportSettings.copy(videoCodec = "H264"), "Switched export codec to H.264.", true)
            }

            DoctorFixType.FIX_EXPORT_FPS -> {
                DoctorFixResult(clips, layers, audioTracks, exportSettings.copy(fps = 30), "Set export frame rate to 30 fps.", true)
            }

            DoctorFixType.FIX_EXPORT_BITRATE -> {
                val target = when (exportSettings.resolutionHeight) {
                    2160 -> 20
                    1080 -> 12
                    else -> 6
                }
                DoctorFixResult(clips, layers, audioTracks, exportSettings.copy(videoBitrateMbps = target), "Optimized video bitrate to $target Mbps.", true)
            }

            DoctorFixType.FIX_INVALID_TRANSFORM -> {
                val updated = layers.map { l ->
                    if (l.id == issue.affectedId) {
                        l.copy(
                            scale = if (l.scale.isNaN()) 1f else l.scale.coerceIn(0.25f, 4f),
                            opacity = if (l.opacity.isNaN()) 1f else l.opacity.coerceIn(0f, 1f)
                        )
                    } else l
                }
                DoctorFixResult(clips, updated, audioTracks, exportSettings, "Clamped layer transform into safe rendering range.", true)
            }

            DoctorFixType.NONE -> DoctorFixResult(clips, layers, audioTracks, exportSettings, "No automatic fix available.", false)
        }
    }

    fun computeContrastRatio(fgHex: Long, bgHex: Long): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    fun relativeLuminance(colorHex: Long): Double {
        val c = colorHex.toInt()
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = channel((c shr 16) and 0xFF)
        val g = channel((c shr 8) and 0xFF)
        val b = channel(c and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun estimateBackdropColorHex(grade: ColorGradeState): Long {
        val baseLuma = (0.30f + grade.brightness * 0.45f + grade.exposure * 0.25f).coerceIn(0.05f, 0.92f)
        val ch = (baseLuma * 255f).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (ch.toLong() shl 16) or (ch.toLong() shl 8) or ch.toLong()
    }

    fun isUriAccessible(context: Context?, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "file" || scheme.isEmpty()) {
            val path = uri.path ?: return false
            val f = File(path)
            return f.exists() && f.length() > 0L
        }
        if (context == null) return false
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: Exception) {
            try {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun extractExtension(context: Context?, uri: Uri, labelFallback: String): String? {
        val mime = if (context != null && uri.scheme == "content") {
            try { context.contentResolver.getType(uri) } catch (_: Exception) { null }
        } else null
        if (!mime.isNullOrBlank()) {
            val sub = mime.substringAfter('/').substringBefore(';').lowercase()
            when (sub) {
                "quicktime" -> return "mov"
                "mpeg" -> return "mp3"
                "mp4" -> return "mp4"
                "x-wav", "wave" -> return "wav"
                "x-matroska" -> return "mkv"
                "jpeg" -> return "jpg"
                "png" -> return "png"
                "webp" -> return "webp"
                "aac" -> return "aac"
                "ogg" -> return "ogg"
                "flac" -> return "flac"
            }
        }
        val raw = (uri.lastPathSegment ?: labelFallback).substringBefore('?').substringAfterLast('.', "")
        return raw.lowercase().takeIf { it.isNotBlank() && it.length <= 5 && it.all(Char::isLetterOrDigit) }
    }

    private fun probeClipStartLuminance(context: Context, clip: VideoClipItem): Double? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = clip.effectiveUri
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val bmp = retriever.getFrameAtTime(clip.trimStartMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            var sum = 0.0
            var count = 0
            val stepX = max(1, bmp.width / 16)
            val stepY = max(1, bmp.height / 16)
            var y = 0
            while (y < bmp.height) {
                var x = 0
                while (x < bmp.width) {
                    val p = bmp.getPixel(x, y)
                    sum += 0.2126 * Color.red(p) + 0.7152 * Color.green(p) + 0.0722 * Color.blue(p)
                    count++
                    x += stepX
                }
                y += stepY
            }
            bmp.recycle()
            if (count == 0) null else sum / count
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }
}
