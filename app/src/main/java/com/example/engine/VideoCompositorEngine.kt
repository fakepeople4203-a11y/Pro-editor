package com.example.engine

import androidx.annotation.OptIn
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.StaticOverlaySettings
import com.example.model.AudioTrackLayer
import com.example.model.StudioLayer
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem

/**
 * Represents one chronological clip entry inside a single Media3 `EditedMediaItemSequence`,
 * paired with the exact silent/transparent lead-in gap duration (in ms) before it begins.
 */
data class ClipTrackSegment(
    val gapMs: Long,
    val clip: VideoClipItem
) {
    val startMs: Long get() = clip.startOffsetMs.coerceAtLeast(0L)
    val endMs: Long get() = startMs + clip.trimmedDurationMs.coerceAtLeast(300L)
}

/**
 * Complete dual-track scheduling plan optimized for 4GB RAM Android hardware
 * (maximum 2 simultaneous H.264 video decoders: V1 base + V2 overlay).
 */
data class CompositorPlan(
    val v1Segments: List<ClipTrackSegment>,
    val v2Segments: List<ClipTrackSegment>,
    val totalDurationMs: Long,
    val hasSimultaneousOverlap: Boolean,
    val v1SequenceIndex: Int,
    val v2SequenceIndex: Int,
    val clampedIntraTrackOverlaps: Int = 0
) {
    val isDualTrack: Boolean get() = v1SequenceIndex >= 0 && v2SequenceIndex >= 0
    val videoSequenceCount: Int
        get() = (if (v1SequenceIndex >= 0) 1 else 0) + (if (v2SequenceIndex >= 0) 1 else 0)

    fun segmentsForInputId(inputId: Int): List<ClipTrackSegment> = when (inputId) {
        v1SequenceIndex -> v1Segments
        v2SequenceIndex -> v2Segments
        else -> emptyList()
    }
}

/**
 * Real timeline transition window used by the composition-level [OverlayEffect].
 */
data class TransitionWindow(
    val startMs: Long,
    val durationMs: Long,
    val transition: TransitionStyle,
    val trackIndex: Int,
    val transitionDurationMs: Long = 450L
)

/**
 * Genuine multi-track video compositor planner & Media3 [VideoCompositorSettings] factory.
 *
 * Maps normalized top-left Compose/Canvas coordinates (`0..1`) to Media3 OpenGL NDC anchors (`-1..1`,
 * Y-flipped), handles V1-only, V2-only, overlapping V1+V2, gaps, independent scale/rotation/opacity,
 * and caps simultaneous video sequences to 2 for 4GB RAM decoder stability.
 */
object VideoCompositorEngine {

    const val MAX_SIMULTANEOUS_VIDEO_DECODERS = 2

    /**
     * Converts normalized Canvas/Compose coordinates (`posX`: 0 left -> 1 right, `posY`: 0 top -> 1 bottom)
     * into Media3 OpenGL NDC anchor coordinates (`x`: -1 left -> +1 right, `y`: -1 bottom -> +1 top).
     */
    fun normalizedToMedia3Anchor(posX: Float, posY: Float): Pair<Float, Float> {
        val anchorX = (posX * 2f - 1f).coerceIn(-2f, 2f)
        val anchorY = (1f - posY * 2f).coerceIn(-2f, 2f)
        return anchorX to anchorY
    }

    /**
     * Builds a deterministic chronological schedule for a single track.
     */
    fun buildTrackSchedule(clips: List<VideoClipItem>): List<ClipTrackSegment> {
        val sorted = clips.sortedWith(
            compareBy<VideoClipItem> { it.startOffsetMs.coerceAtLeast(0L) }
                .thenBy { it.zIndex }
                .thenBy { it.id }
        )
        var cursorMs = 0L
        return sorted.map { clip ->
            val start = clip.startOffsetMs.coerceAtLeast(0L)
            val gapMs = (start - cursorMs).coerceAtLeast(0L)
            val dur = clip.trimmedDurationMs.coerceAtLeast(300L)
            cursorMs = maxOf(cursorMs, start + dur)
            ClipTrackSegment(gapMs = gapMs, clip = clip)
        }
    }

    /**
     * Builds the full V1 (base) + V2 (overlay) compositing plan.
     * - V1 (`trackIndex == 0`) plays on the base video sequence.
     * - V2 (`trackIndex >= 1`) plays simultaneously above V1.
     * - Intra-track overlaps on V1 can spill safely into V2 when V2 is free at that moment.
     * - Never emits more than 2 simultaneous video sequences (4GB RAM hardware decoder limit).
     */
    fun buildCompositorPlan(
        clips: List<VideoClipItem>,
        layers: List<StudioLayer> = emptyList(),
        audioTracks: List<AudioTrackLayer> = emptyList()
    ): CompositorPlan {
        if (clips.isEmpty()) {
            val layerEnd = layers.maxOfOrNull { it.endMs } ?: 0L
            val audioEnd = audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            return CompositorPlan(
                v1Segments = emptyList(),
                v2Segments = emptyList(),
                totalDurationMs = maxOf(layerEnd, audioEnd),
                hasSimultaneousOverlap = false,
                v1SequenceIndex = -1,
                v2SequenceIndex = -1
            )
        }

        val orderedV1Candidates = clips.filter { it.trackIndex == 0 }
            .sortedWith(compareBy<VideoClipItem> { it.startOffsetMs.coerceAtLeast(0L) }.thenBy { it.zIndex }.thenBy { it.id })
        val orderedV2Candidates = clips.filter { it.trackIndex >= 1 }
            .sortedWith(compareBy<VideoClipItem> { it.startOffsetMs.coerceAtLeast(0L) }.thenBy { it.zIndex }.thenBy { it.id })

        val v1Placed = mutableListOf<VideoClipItem>()
        val v2Placed = mutableListOf<VideoClipItem>()
        var clampedOverlaps = 0

        // Place explicit V2 clips first so explicit overlay tracks always retain priority on V2
        var v2CursorMs = 0L
        orderedV2Candidates.forEach { clip ->
            val start = clip.startOffsetMs.coerceAtLeast(0L)
            if (start < v2CursorMs) clampedOverlaps++
            v2Placed.add(clip)
            v2CursorMs = maxOf(v2CursorMs, start + clip.trimmedDurationMs.coerceAtLeast(300L))
        }

        // Place V1 clips; if two V1 clips overlap in time and V2 has no clip during that span, spill to V2
        var v1CursorMs = 0L
        orderedV1Candidates.forEach { clip ->
            val start = clip.startOffsetMs.coerceAtLeast(0L)
            val end = start + clip.trimmedDurationMs.coerceAtLeast(300L)
            if (start < v1CursorMs) {
                val v2Free = v2Placed.none { other ->
                    val oStart = other.startOffsetMs.coerceAtLeast(0L)
                    val oEnd = oStart + other.trimmedDurationMs.coerceAtLeast(300L)
                    start < oEnd && end > oStart
                }
                if (v2Free) {
                    v2Placed.add(clip)
                } else {
                    clampedOverlaps++
                    v1Placed.add(clip)
                    v1CursorMs = maxOf(v1CursorMs, end)
                }
            } else {
                v1Placed.add(clip)
                v1CursorMs = maxOf(v1CursorMs, end)
            }
        }

        val v1Schedule = buildTrackSchedule(v1Placed)
        val v2Schedule = buildTrackSchedule(v2Placed)

        val v1Idx = if (v1Schedule.isNotEmpty()) 0 else -1
        val v2Idx = when {
            v2Schedule.isEmpty() -> -1
            v1Schedule.isNotEmpty() -> 1
            else -> 0
        }

        val hasOverlap = v1Schedule.any { s1 ->
            v2Schedule.any { s2 -> s1.startMs < s2.endMs && s1.endMs > s2.startMs }
        }

        val clipsEnd = (v1Schedule + v2Schedule).maxOfOrNull { it.endMs } ?: 0L
        val layersEnd = layers.maxOfOrNull { it.endMs } ?: 0L
        val audioEnd = audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L

        return CompositorPlan(
            v1Segments = v1Schedule,
            v2Segments = v2Schedule,
            totalDurationMs = maxOf(clipsEnd, layersEnd, audioEnd),
            hasSimultaneousOverlap = hasOverlap,
            v1SequenceIndex = v1Idx,
            v2SequenceIndex = v2Idx,
            clampedIntraTrackOverlaps = clampedOverlaps
        )
    }

    /**
     * Returns the clip occupying [timeMs] on a given track schedule, or null during a gap.
     */
    fun findActiveClipAt(segments: List<ClipTrackSegment>, timeMs: Long): VideoClipItem? {
        if (timeMs < 0L) return null
        return segments.firstOrNull { timeMs >= it.startMs && timeMs < it.endMs }?.clip
    }

    /**
     * Evaluates the Media3 [StaticOverlaySettings] for a given [clip].
     */
    @OptIn(UnstableApi::class)
    fun buildOverlaySettingsForClip(clip: VideoClipItem): StaticOverlaySettings {
        val (anchorX, anchorY) = normalizedToMedia3Anchor(clip.posX, clip.posY)
        val (ovAnchorX, ovAnchorY) = normalizedToMedia3Anchor(clip.anchorX.coerceIn(0f, 1f), clip.anchorY.coerceIn(0f, 1f))
        val baseScale = clip.cropScale.coerceIn(0.25f, 3f)
        val scaleX = if (clip.flipHorizontal) -baseScale else baseScale
        val scaleY = if (clip.flipVertical) -baseScale else baseScale
        val alpha = clip.opacity.coerceIn(0f, 1f)
        // Canvas rotates clockwise (+deg), OpenGL/Media3 rotates counter-clockwise (+deg)
        val media3Rotation = (-clip.rotationDegrees).toFloat()
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(anchorX, anchorY)
            .setOverlayFrameAnchor(ovAnchorX, ovAnchorY)
            .setScale(scaleX, scaleY)
            .setRotationDegrees(media3Rotation)
            .setAlphaScale(alpha)
            .build()
    }

    /**
     * Builds the Media3 [VideoCompositorSettings] that composites V1 (sequence 0) and V2
     * (sequence 1, or 0 for V2-only) at fixed even output dimensions with frame-accurate
     * position, scale, rotation, opacity, and transparent gaps.
     */
    @OptIn(UnstableApi::class)
    fun createVideoCompositorSettings(
        plan: CompositorPlan,
        targetWidth: Int,
        targetHeight: Int
    ): VideoCompositorSettings {
        val transparentGap = StaticOverlaySettings.Builder()
            .setAlphaScale(0f)
            .build()

        return object : VideoCompositorSettings {
            override fun getOutputSize(inputSizes: List<Size>): Size {
                return Size(targetWidth, targetHeight)
            }

            override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
                val timeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                val segments = plan.segmentsForInputId(inputId)
                val activeClip = findActiveClipAt(segments, timeMs) ?: return transparentGap
                return buildOverlaySettingsForClip(activeClip)
            }
        }
    }

    /**
     * Collects transition windows across V1 and V2, prioritizing V2 transitions during overlaps
     * so composition-level transitions sync cleanly with the playhead.
     */
    fun collectTransitionWindows(plan: CompositorPlan): List<TransitionWindow> {
        val v2Windows = plan.v2Segments
            .filter { it.clip.transition != TransitionStyle.NONE }
            .map {
                TransitionWindow(
                    startMs = it.startMs,
                    durationMs = it.clip.trimmedDurationMs.coerceAtLeast(300L),
                    transition = it.clip.transition,
                    trackIndex = 1,
                    transitionDurationMs = it.clip.transitionDurationMs.coerceIn(150L, 2000L)
                )
            }
        val v1Windows = plan.v1Segments
            .filter { it.clip.transition != TransitionStyle.NONE }
            .map {
                TransitionWindow(
                    startMs = it.startMs,
                    durationMs = it.clip.trimmedDurationMs.coerceAtLeast(300L),
                    transition = it.clip.transition,
                    trackIndex = 0,
                    transitionDurationMs = it.clip.transitionDurationMs.coerceIn(150L, 2000L)
                )
            }
        return v2Windows + v1Windows
    }
}
