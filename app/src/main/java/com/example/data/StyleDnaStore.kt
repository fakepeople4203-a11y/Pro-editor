package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class StyleDnaTypography(
    val font: TextScriptFont = TextScriptFont.DISPLAY,
    val customFontPath: String? = null,
    val fontSizeSp: Float = 28f,
    val fontWeightBold: Boolean = true,
    val letterSpacingEm: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.2f,
    val textAlign: StudioTextAlign = StudioTextAlign.CENTER,
    val textDirection: TextDirectionMode = TextDirectionMode.AUTO,
    val textColorHex: Long = 0xFFF5F3FF,
    val gradientEndHex: Long? = null,
    val outlineEnabled: Boolean = false,
    val strokeColorHex: Long = 0xFF101426,
    val strokeWidthDp: Float = 2f,
    val shadowEnabled: Boolean = true,
    val backgroundPill: Boolean = false,
    val backgroundColorHex: Long = 0xFF101426,
    val backgroundOpacity: Float = 0.80f,
    val posX: Float = 0.5f,
    val posY: Float = 0.74f,
    val emojiStyle: String = "ANDROID"
)

data class StyleDnaAnimations(
    val legacyAnimation: TextAnimationStyle = TextAnimationStyle.FADE,
    val inAnimation: TextInAnimation = TextInAnimation.FADE_IN,
    val inDurationMs: Long = 500L,
    val outAnimation: TextOutAnimation = TextOutAnimation.FADE_OUT,
    val outDurationMs: Long = 450L,
    val loopAnimation: TextLoopAnimation = TextLoopAnimation.NONE
)

data class StyleDnaEffectSpec(
    val type: VideoEffectType,
    val intensity: Float = 0.35f
)

data class StyleDnaAudioPrefs(
    val targetVolume: Float = 0.85f,
    val fadeInMs: Long = 450L,
    val fadeOutMs: Long = 600L
)

data class StyleDnaProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val sourceType: String = "MANUAL", // PROJECT, REFERENCE_VIDEO, MANUAL, BUILTIN
    val sourceLabel: String = "",
    val isBuiltIn: Boolean = false,
    val typography: StyleDnaTypography = StyleDnaTypography(),
    val animations: StyleDnaAnimations = StyleDnaAnimations(),
    val transition: TransitionStyle = TransitionStyle.CROSS_DISSOLVE,
    val transitionDurationMs: Long = 450L,
    val colorGrade: ColorGradeState = ColorGradeState(),
    val audio: StyleDnaAudioPrefs = StyleDnaAudioPrefs(),
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val effects: List<StyleDnaEffectSpec> = emptyList(),
    val previewSwatches: List<Long> = listOf(0xFF101426, 0xFF24233D, 0xFFA78BFA, 0xFF67DCEB)
)

data class StyleDnaAnalysisResult(
    val suggestedProfile: StyleDnaProfile,
    val extractedProperties: List<String>,
    val unavailableProperties: List<String>,
    val frameSampleCount: Int = 0,
    val measuredBrightness: Float = 0f,
    val measuredContrast: Float = 1f,
    val measuredSaturation: Float = 1f
)

data class StyleDnaApplicationOptions(
    val applyTypography: Boolean = true,
    val applyColorsAndGrade: Boolean = true,
    val applyAnimations: Boolean = true,
    val applyTransitions: Boolean = true,
    val applyEffects: Boolean = true,
    val applyAudio: Boolean = true,
    val applyLayout: Boolean = true
)

data class StyleDnaApplyResult(
    val clips: List<VideoClipItem>,
    val layers: List<StudioLayer>,
    val audioTracks: List<AudioTrackLayer>,
    val grade: ColorGradeState,
    val aspectRatio: AspectRatioOption,
    val warnings: List<String>,
    val appliedSummary: String
)

/**
 * Genuine Style DNA extractor & compatibility-safe applicator.
 * Never claims to recover hidden project metadata from flattened video files.
 */
object StyleDnaAnalyzer {

    fun extractFromProject(
        profileName: String,
        projectTitle: String,
        clips: List<VideoClipItem>,
        layers: List<StudioLayer>,
        audioTracks: List<AudioTrackLayer>,
        grade: ColorGradeState,
        aspectRatio: AspectRatioOption
    ): StyleDnaAnalysisResult {
        val extracted = mutableListOf<String>()
        val missing = mutableListOf<String>()

        val sampleText = layers.firstOrNull { it.type == LayerType.TEXT && it.visible }
            ?: layers.firstOrNull { it.type == LayerType.TEXT }
        val typography = if (sampleText != null) {
            extracted.add("Typography & font family (${sampleText.font.label})")
            extracted.add("Text colors & positioning")
            StyleDnaTypography(
                font = sampleText.font,
                customFontPath = sampleText.customFontPath?.takeIf { File(it).exists() },
                fontSizeSp = sampleText.fontSizeSp,
                fontWeightBold = sampleText.fontWeightBold,
                letterSpacingEm = sampleText.letterSpacingEm,
                lineHeightMultiplier = sampleText.lineHeightMultiplier,
                textAlign = sampleText.textAlign,
                textDirection = sampleText.textDirection,
                textColorHex = sampleText.colorHex,
                gradientEndHex = sampleText.gradientEndHex,
                outlineEnabled = sampleText.outlineEnabled,
                strokeColorHex = sampleText.strokeColorHex,
                strokeWidthDp = sampleText.strokeWidthDp,
                shadowEnabled = sampleText.shadowEnabled,
                backgroundPill = sampleText.backgroundPill,
                backgroundColorHex = sampleText.backgroundColorHex,
                backgroundOpacity = sampleText.backgroundOpacity,
                posX = sampleText.posX,
                posY = sampleText.posY,
                emojiStyle = sampleText.emojiStyle
            )
        } else {
            missing.add("Text styling (no text layers in project; using studio defaults)")
            StyleDnaTypography()
        }

        val animations = if (sampleText != null) {
            extracted.add("Text animations (${sampleText.inAnimation.label} / ${sampleText.outAnimation.label})")
            StyleDnaAnimations(
                legacyAnimation = sampleText.animation,
                inAnimation = sampleText.inAnimation,
                inDurationMs = sampleText.inDurationMs,
                outAnimation = sampleText.outAnimation,
                outDurationMs = sampleText.outDurationMs,
                loopAnimation = sampleText.loopAnimation
            )
        } else {
            StyleDnaAnimations()
        }

        val sampleClip = clips.firstOrNull { it.transition != TransitionStyle.NONE } ?: clips.firstOrNull()
        val transition = sampleClip?.transition ?: TransitionStyle.CROSS_DISSOLVE
        val transitionDur = sampleClip?.transitionDurationMs ?: 450L
        if (sampleClip != null) extracted.add("Transition preference (${transition.label})")
        else missing.add("Clip transitions (no clips present)")

        extracted.add("Color grading & brightness/contrast (${grade.presetName})")

        val sampleAudio = audioTracks.firstOrNull()
        val audioPrefs = if (sampleAudio != null) {
            extracted.add("Audio volume & fade timing")
            StyleDnaAudioPrefs(
                targetVolume = sampleAudio.volume.coerceIn(0.1f, 1f),
                fadeInMs = sampleAudio.fadeInMs,
                fadeOutMs = sampleAudio.fadeOutMs
            )
        } else {
            missing.add("Audio timing (no audio track present)")
            StyleDnaAudioPrefs()
        }

        val effects = clips.flatMap { it.effects }
            .filter { it.enabled }
            .distinctBy { it.type }
            .map { StyleDnaEffectSpec(it.type, it.intensity.coerceIn(0f, 1f)) }
        if (effects.isNotEmpty()) extracted.add("Visual effects stack (${effects.size} active)")
        else missing.add("Visual effects (none enabled in source project)")

        extracted.add("Aspect ratio & canvas layout (${aspectRatio.label})")

        val swatches = buildList {
            add(typography.backgroundColorHex)
            add(typography.textColorHex)
            typography.gradientEndHex?.let { add(it) }
            add(0xFFA78BFA)
            add(0xFF67DCEB)
        }.distinct().take(4)

        val profile = StyleDnaProfile(
            name = profileName.trim().ifBlank { "$projectTitle DNA" },
            description = "Extracted from project \"$projectTitle\"",
            sourceType = "PROJECT",
            sourceLabel = projectTitle,
            typography = typography,
            animations = animations,
            transition = transition,
            transitionDurationMs = transitionDur,
            colorGrade = grade,
            audio = audioPrefs,
            aspectRatio = aspectRatio,
            effects = effects,
            previewSwatches = swatches
        )
        return StyleDnaAnalysisResult(
            suggestedProfile = profile,
            extractedProperties = extracted,
            unavailableProperties = missing,
            frameSampleCount = 0,
            measuredBrightness = grade.brightness,
            measuredContrast = grade.contrast,
            measuredSaturation = grade.saturation
        )
    }

    /**
     * Analyzes a real flattened reference video using MediaMetadataRetriever.
     * Extracts ONLY detectable metadata & pixel statistics (aspect ratio, brightness,
     * contrast, saturation, warmth, dominant palette). Explicitly lists properties that
     * cannot be recovered from a flattened MP4/MOV.
     */
    fun analyzeReferenceVideo(
        context: Context,
        uri: Uri,
        label: String,
        profileName: String
    ): Result<StyleDnaAnalysisResult> = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

            val effW = if (rotation == 90 || rotation == 270) rawH else rawW
            val effH = if (rotation == 90 || rotation == 270) rawW else rawH
            val ratio = if (effW > 0 && effH > 0) detectClosestAspectRatio(effW.toFloat() / effH.toFloat())
            else AspectRatioOption.PORTRAIT_9_16

            // Sample up to 4 frames evenly across duration for honest color/contrast stats
            val sampleTimesMs = if (durationMs > 800L) {
                listOf(durationMs / 6, durationMs / 3, (durationMs * 2) / 3, (durationMs * 5) / 6)
            } else listOf(0L)

            var totalLuma = 0.0
            var totalLumaSq = 0.0
            var totalSat = 0.0
            var totalRed = 0.0
            var totalBlue = 0.0
            var pixelCount = 0
            var framesRead = 0
            val buckets = mutableMapOf<Int, Int>()

            for (tMs in sampleTimesMs) {
                val bmp = retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                framesRead++
                val stepX = max(1, bmp.width / 20)
                val stepY = max(1, bmp.height / 20)
                val hsv = FloatArray(3)
                var y = 0
                while (y < bmp.height) {
                    var x = 0
                    while (x < bmp.width) {
                        val p = bmp.getPixel(x, y)
                        val r = Color.red(p)
                        val g = Color.green(p)
                        val b = Color.blue(p)
                        val luma = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                        totalLuma += luma
                        totalLumaSq += luma * luma
                        totalRed += r / 255.0
                        totalBlue += b / 255.0
                        Color.RGBToHSV(r, g, b, hsv)
                        totalSat += hsv[1]
                        pixelCount++

                        val qR = (r / 48) * 48
                        val qG = (g / 48) * 48
                        val qB = (b / 48) * 48
                        val key = Color.rgb(qR.coerceIn(0, 255), qG.coerceIn(0, 255), qB.coerceIn(0, 255))
                        buckets[key] = (buckets[key] ?: 0) + 1
                        x += stepX
                    }
                    y += stepY
                }
                bmp.recycle()
            }

            if (pixelCount == 0 && rawW == 0) {
                throw IllegalStateException("Could not decode frames or dimensions from reference video.")
            }

            val avgLuma = if (pixelCount > 0) (totalLuma / pixelCount).toFloat() else 0.5f
            val variance = if (pixelCount > 0) max(0.0, (totalLumaSq / pixelCount) - (totalLuma / pixelCount).let { it * it }) else 0.04
            val stdDev = sqrt(variance).toFloat()
            val avgSat = if (pixelCount > 0) (totalSat / pixelCount).toFloat() else 0.4f
            val warmth = if (pixelCount > 0) ((totalRed - totalBlue) / pixelCount).toFloat() else 0f

            val derivedBrightness = ((avgLuma - 0.46f) * 0.45f).coerceIn(-0.28f, 0.28f)
            val derivedContrast = (0.90f + stdDev * 1.45f).coerceIn(0.80f, 1.48f)
            val derivedSaturation = (0.72f + avgSat * 0.85f).coerceIn(0.55f, 1.45f)
            val derivedTemp = (warmth * 0.9f).coerceIn(-0.35f, 0.35f)
            val derivedVignette = if (avgLuma < 0.42f) 0.28f else 0.10f

            val topColors = buckets.entries
                .sortedByDescending { it.value }
                .take(4)
                .map { (it.key.toLong() and 0xFFFFFFFFL) or 0xFF000000L }
                .ifEmpty { listOf(0xFF101426, 0xFF24233D, 0xFFA78BFA, 0xFF67DCEB) }

            val textColor = if (avgLuma > 0.62f) 0xFF101426 else 0xFFF5F3FF
            val pillBg = if (avgLuma > 0.62f) 0xFFF5F3FF else 0xFF101426

            val grade = ColorGradeState(
                presetName = "Ref: ${label.take(14)}",
                brightness = derivedBrightness,
                contrast = derivedContrast,
                saturation = derivedSaturation,
                temperature = derivedTemp,
                vignette = derivedVignette
            )

            val extracted = buildList {
                if (effW > 0 && effH > 0) add("Aspect ratio & layout (${effW}×${effH} → ${ratio.label})")
                if (framesRead > 0) {
                    add("Average luminance & brightness (${(avgLuma * 100).toInt()}%)")
                    add("Contrast spread (${"%.2f".format(derivedContrast)}x)")
                    add("Color saturation (${"%.2f".format(derivedSaturation)}x)")
                    add("Color temperature balance (${if (derivedTemp >= 0) "warm" else "cool"})")
                    add("Dominant color palette (${topColors.size} swatches)")
                }
            }
            val unavailable = listOf(
                "Original font files & exact typography (not embedded in flattened video)",
                "Hidden text animation curves & keyframes",
                "Original transition preset names & clip audio fade settings",
                "Individual effect stack parameters"
            )

            val profile = StyleDnaProfile(
                name = profileName.trim().ifBlank { "Ref: ${label.substringBeforeLast('.').take(20)}" },
                description = "Color, luminance & ratio extracted from $framesRead sampled frame${if (framesRead == 1) "" else "s"} of \"$label\"",
                sourceType = "REFERENCE_VIDEO",
                sourceLabel = label,
                typography = StyleDnaTypography(
                    textColorHex = textColor,
                    backgroundColorHex = pillBg,
                    backgroundPill = avgLuma in 0.35f..0.65f,
                    shadowEnabled = true
                ),
                colorGrade = grade,
                aspectRatio = ratio,
                previewSwatches = topColors
            )

            StyleDnaAnalysisResult(
                suggestedProfile = profile,
                extractedProperties = extracted,
                unavailableProperties = unavailable,
                frameSampleCount = framesRead,
                measuredBrightness = derivedBrightness,
                measuredContrast = derivedContrast,
                measuredSaturation = derivedSaturation
            )
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    fun detectClosestAspectRatio(wOverH: Float): AspectRatioOption {
        return AspectRatioOption.entries.minByOrNull { abs(it.toFloatRatio() - wOverH) }
            ?: AspectRatioOption.PORTRAIT_9_16
    }

    /**
     * Compatibility-safe selective application of a Style DNA profile onto an active project.
     * Preserves original media URIs, text strings, and clip durations!
     */
    fun applyStyle(
        profile: StyleDnaProfile,
        options: StyleDnaApplicationOptions,
        clips: List<VideoClipItem>,
        layers: List<StudioLayer>,
        audioTracks: List<AudioTrackLayer>,
        currentGrade: ColorGradeState,
        currentAspectRatio: AspectRatioOption
    ): StyleDnaApplyResult {
        val warnings = mutableListOf<String>()
        val appliedParts = mutableListOf<String>()

        // Check custom font availability gracefully
        val resolvedFontPath = if (options.applyTypography && !profile.typography.customFontPath.isNullOrBlank()) {
            val f = File(profile.typography.customFontPath)
            if (f.exists() && f.length() > 0L) profile.typography.customFontPath
            else {
                warnings.add("Custom font \"${f.name}\" is missing; fell back to ${profile.typography.font.label}.")
                null
            }
        } else null

        val updatedLayers = if (options.applyTypography || options.applyAnimations) {
            layers.map { l ->
                if (l.type != LayerType.TEXT) l else {
                    var next = l
                    if (options.applyTypography) {
                        next = next.copy(
                            font = if (resolvedFontPath != null) TextScriptFont.CUSTOM else if (l.resolvedIsRtl() && profile.typography.font !in listOf(TextScriptFont.URDU, TextScriptFont.ARABIC)) l.font else profile.typography.font,
                            customFontPath = resolvedFontPath,
                            fontSizeSp = profile.typography.fontSizeSp.coerceIn(12f, 96f),
                            fontWeightBold = profile.typography.fontWeightBold,
                            letterSpacingEm = profile.typography.letterSpacingEm,
                            lineHeightMultiplier = profile.typography.lineHeightMultiplier,
                            textAlign = profile.typography.textAlign,
                            colorHex = profile.typography.textColorHex,
                            gradientEndHex = profile.typography.gradientEndHex,
                            outlineEnabled = profile.typography.outlineEnabled,
                            strokeColorHex = profile.typography.strokeColorHex,
                            strokeWidthDp = profile.typography.strokeWidthDp,
                            shadowEnabled = profile.typography.shadowEnabled,
                            backgroundPill = profile.typography.backgroundPill,
                            backgroundColorHex = profile.typography.backgroundColorHex,
                            backgroundOpacity = profile.typography.backgroundOpacity,
                            posX = profile.typography.posX.coerceIn(0.08f, 0.92f),
                            posY = profile.typography.posY.coerceIn(0.08f, 0.92f),
                            emojiStyle = profile.typography.emojiStyle
                        )
                    }
                    if (options.applyAnimations) {
                        next = next.copy(
                            animation = profile.animations.legacyAnimation,
                            inAnimation = profile.animations.inAnimation,
                            inDurationMs = profile.animations.inDurationMs,
                            outAnimation = profile.animations.outAnimation,
                            outDurationMs = profile.animations.outDurationMs,
                            loopAnimation = profile.animations.loopAnimation
                        )
                    }
                    next
                }
            }
        } else layers

        if (options.applyTypography && layers.any { it.type == LayerType.TEXT }) appliedParts.add("Typography")
        if (options.applyAnimations && layers.any { it.type == LayerType.TEXT }) appliedParts.add("Animations")

        val updatedClips = clips.map { c ->
            var next = c
            if (options.applyTransitions) {
                next = next.copy(
                    transition = profile.transition,
                    transitionDurationMs = profile.transitionDurationMs.coerceIn(150L, 1800L)
                )
            }
            if (options.applyEffects) {
                val fxItems = profile.effects.mapIndexed { idx, spec ->
                    VideoEffectItem(type = spec.type, intensity = spec.intensity.coerceIn(0f, 1f), enabled = true, order = idx)
                }
                next = next.copy(effects = fxItems)
            }
            next
        }
        if (options.applyTransitions && clips.isNotEmpty()) appliedParts.add("Transitions")
        if (options.applyEffects && clips.isNotEmpty()) appliedParts.add("Effects")

        val updatedAudio = if (options.applyAudio) {
            audioTracks.map { a ->
                a.copy(
                    volume = profile.audio.targetVolume.coerceIn(0.1f, 1f),
                    fadeInMs = profile.audio.fadeInMs.coerceIn(0L, 3000L),
                    fadeOutMs = profile.audio.fadeOutMs.coerceIn(0L, 3000L)
                )
            }
        } else audioTracks
        if (options.applyAudio && audioTracks.isNotEmpty()) appliedParts.add("Audio")

        val newGrade = if (options.applyColorsAndGrade) {
            appliedParts.add("Color Grade")
            profile.colorGrade.copy(presetName = profile.name)
        } else currentGrade

        val newRatio = if (options.applyLayout) {
            appliedParts.add("Aspect Ratio")
            profile.aspectRatio
        } else currentAspectRatio

        val summary = if (appliedParts.isEmpty()) {
            "No compatible properties were applied (add text, clips, or audio first)."
        } else {
            "Applied ${appliedParts.joinToString(", ")} from \"${profile.name}\"."
        }

        return StyleDnaApplyResult(
            clips = updatedClips,
            layers = updatedLayers,
            audioTracks = updatedAudio,
            grade = newGrade,
            aspectRatio = newRatio,
            warnings = warnings,
            appliedSummary = summary
        )
    }
}

/**
 * Persistent local JSON library for Style DNA Profiles.
 */
class StyleDnaStore(private val storageDir: File) {

    constructor(context: Context) : this(File(context.filesDir, "signature_features").apply { mkdirs() })

    private val file = File(storageDir, "style_dna_library_v1.json")
    private val mutex = Mutex()

    private val _profiles = MutableStateFlow<List<StyleDnaProfile>>(emptyList())
    val profiles: StateFlow<List<StyleDnaProfile>> = _profiles.asStateFlow()

    init {
        storageDir.mkdirs()
        _profiles.value = loadSync()
    }

    suspend fun saveProfile(profile: StyleDnaProfile): StyleDnaProfile = mutex.withLock {
        val now = System.currentTimeMillis()
        val stamped = profile.copy(updatedAtMs = now, isBuiltIn = false)
        val cur = _profiles.value
        val updated = if (cur.any { it.id == stamped.id }) {
            cur.map { if (it.id == stamped.id) stamped else it }
        } else {
            listOf(stamped) + cur
        }
        _profiles.value = updated
        persist(updated)
        stamped
    }

    suspend fun duplicateProfile(id: String): StyleDnaProfile? = mutex.withLock {
        val src = _profiles.value.firstOrNull { it.id == id } ?: return null
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} Copy",
            isBuiltIn = false,
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        val updated = listOf(copy) + _profiles.value
        _profiles.value = updated
        persist(updated)
        copy
    }

    suspend fun deleteProfile(id: String): Boolean = mutex.withLock {
        val before = _profiles.value
        val after = before.filterNot { it.id == id }
        if (after.size == before.size) return false
        _profiles.value = after
        persist(after)
        true
    }

    fun getById(id: String?): StyleDnaProfile? =
        if (id.isNullOrBlank()) null else _profiles.value.firstOrNull { it.id == id }

    fun storageBytes(): Long = if (file.exists()) file.length() else 0L

    private fun builtInStarterProfiles(): List<StyleDnaProfile> = listOf(
        StyleDnaProfile(
            id = "dna_midnight_cinema",
            name = "Midnight Cinema",
            description = "Moody contrast, crisp ivory titles, smooth dissolve cuts.",
            sourceType = "BUILTIN",
            sourceLabel = "Pro Editor Preset",
            isBuiltIn = true,
            typography = StyleDnaTypography(
                font = TextScriptFont.DISPLAY,
                fontSizeSp = 28f,
                fontWeightBold = true,
                letterSpacingEm = 0.04f,
                textColorHex = 0xFFF5F3FF,
                gradientEndHex = 0xFF67DCEB,
                shadowEnabled = true,
                posY = 0.78f
            ),
            animations = StyleDnaAnimations(
                legacyAnimation = TextAnimationStyle.FADE,
                inAnimation = TextInAnimation.FADE_IN,
                inDurationMs = 600L,
                outAnimation = TextOutAnimation.FADE_OUT,
                outDurationMs = 500L
            ),
            transition = TransitionStyle.CROSS_DISSOLVE,
            transitionDurationMs = 550L,
            colorGrade = ColorGradeState("Midnight Cinema", brightness = -0.05f, contrast = 1.24f, saturation = 0.92f, temperature = -0.10f, vignette = 0.36f, sharpen = 0.16f),
            audio = StyleDnaAudioPrefs(0.85f, 500L, 700L),
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            effects = listOf(StyleDnaEffectSpec(VideoEffectType.VIGNETTE, 0.32f)),
            previewSwatches = listOf(0xFF101426, 0xFF24233D, 0xFFA78BFA, 0xFF67DCEB)
        ),
        StyleDnaProfile(
            id = "dna_urdu_poetry",
            name = "Urdu Poetry Classic",
            description = "Soft fade timing, RTL Nastaliq styling & warm nostalgic grade.",
            sourceType = "BUILTIN",
            sourceLabel = "Pro Editor Preset",
            isBuiltIn = true,
            typography = StyleDnaTypography(
                font = TextScriptFont.URDU,
                fontSizeSp = 30f,
                fontWeightBold = false,
                lineHeightMultiplier = 1.45f,
                textDirection = TextDirectionMode.RTL,
                textColorHex = 0xFFF5F3FF,
                gradientEndHex = 0xFFE7D4A5,
                outlineEnabled = true,
                strokeWidthDp = 2f,
                shadowEnabled = true,
                posY = 0.72f
            ),
            animations = StyleDnaAnimations(
                legacyAnimation = TextAnimationStyle.FADE,
                inAnimation = TextInAnimation.BLUR_REVEAL,
                inDurationMs = 800L,
                outAnimation = TextOutAnimation.FADE_OUT,
                outDurationMs = 700L,
                loopAnimation = TextLoopAnimation.FLOAT
            ),
            transition = TransitionStyle.FADE_BLACK,
            transitionDurationMs = 650L,
            colorGrade = ColorGradeState("Urdu Poetry Classic", brightness = -0.03f, contrast = 1.12f, saturation = 0.88f, temperature = 0.18f, fade = 0.18f, vignette = 0.32f),
            audio = StyleDnaAudioPrefs(0.78f, 800L, 1000L),
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            previewSwatches = listOf(0xFF1D1B2C, 0xFF534054, 0xFFE7D4A5, 0xFFF5F3FF)
        ),
        StyleDnaProfile(
            id = "dna_vibrant_reel",
            name = "Vibrant Storyteller",
            description = "Punchy captions, energetic zoom cuts & rich color lift.",
            sourceType = "BUILTIN",
            sourceLabel = "Pro Editor Preset",
            isBuiltIn = true,
            typography = StyleDnaTypography(
                font = TextScriptFont.CLEAN,
                fontSizeSp = 30f,
                fontWeightBold = true,
                textColorHex = 0xFFF5F3FF,
                backgroundPill = true,
                backgroundColorHex = 0xFF24233D,
                backgroundOpacity = 0.88f,
                posY = 0.70f,
                emojiStyle = "IOS_INSPIRED"
            ),
            animations = StyleDnaAnimations(
                legacyAnimation = TextAnimationStyle.ZOOM_POP,
                inAnimation = TextInAnimation.POP,
                inDurationMs = 350L,
                outAnimation = TextOutAnimation.SHRINK,
                outDurationMs = 300L
            ),
            transition = TransitionStyle.ZOOM_IN,
            transitionDurationMs = 320L,
            colorGrade = ColorGradeState("Vibrant Storyteller", brightness = 0.04f, contrast = 1.20f, saturation = 1.24f, vibrance = 0.25f, sharpen = 0.22f),
            audio = StyleDnaAudioPrefs(0.95f, 250L, 400L),
            aspectRatio = AspectRatioOption.PORTRAIT_9_16,
            effects = listOf(StyleDnaEffectSpec(VideoEffectType.SHARPEN, 0.24f), StyleDnaEffectSpec(VideoEffectType.VIBRANCE, 0.22f)),
            previewSwatches = listOf(0xFF24233D, 0xFFA78BFA, 0xFFE7D4A5, 0xFF67DCEB)
        )
    )

    private suspend fun persist(list: List<StyleDnaProfile>) {
        withContext(Dispatchers.IO) {
            val arr = JSONArray()
            list.forEach { arr.put(encodeProfile(it)) }
            file.parentFile?.mkdirs()
            file.writeText(arr.toString())
        }
    }

    private fun loadSync(): List<StyleDnaProfile> {
        if (!file.exists()) return builtInStarterProfiles()
        return try {
            val arr = JSONArray(file.readText())
            val loaded = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(decodeProfile(o))
                }
            }
            if (loaded.isEmpty()) builtInStarterProfiles() else loaded
        } catch (_: Exception) {
            builtInStarterProfiles()
        }
    }

    private fun encodeProfile(p: StyleDnaProfile): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("description", p.description)
        put("createdAtMs", p.createdAtMs)
        put("updatedAtMs", p.updatedAtMs)
        put("sourceType", p.sourceType)
        put("sourceLabel", p.sourceLabel)
        put("isBuiltIn", p.isBuiltIn)
        put("transition", p.transition.name)
        put("transitionDurationMs", p.transitionDurationMs)
        put("aspectRatio", p.aspectRatio.name)
        put("typography", JSONObject().apply {
            val t = p.typography
            put("font", t.font.name)
            put("customFontPath", t.customFontPath ?: JSONObject.NULL)
            put("fontSizeSp", t.fontSizeSp.toDouble())
            put("fontWeightBold", t.fontWeightBold)
            put("letterSpacingEm", t.letterSpacingEm.toDouble())
            put("lineHeightMultiplier", t.lineHeightMultiplier.toDouble())
            put("textAlign", t.textAlign.name)
            put("textDirection", t.textDirection.name)
            put("textColorHex", t.textColorHex)
            put("gradientEndHex", t.gradientEndHex ?: JSONObject.NULL)
            put("outlineEnabled", t.outlineEnabled)
            put("strokeColorHex", t.strokeColorHex)
            put("strokeWidthDp", t.strokeWidthDp.toDouble())
            put("shadowEnabled", t.shadowEnabled)
            put("backgroundPill", t.backgroundPill)
            put("backgroundColorHex", t.backgroundColorHex)
            put("backgroundOpacity", t.backgroundOpacity.toDouble())
            put("posX", t.posX.toDouble())
            put("posY", t.posY.toDouble())
            put("emojiStyle", t.emojiStyle)
        })
        put("animations", JSONObject().apply {
            val a = p.animations
            put("legacy", a.legacyAnimation.name)
            put("inAnim", a.inAnimation.name)
            put("inDur", a.inDurationMs)
            put("outAnim", a.outAnimation.name)
            put("outDur", a.outDurationMs)
            put("loopAnim", a.loopAnimation.name)
        })
        put("grade", JSONObject().apply {
            val g = p.colorGrade
            put("presetName", g.presetName)
            put("brightness", g.brightness.toDouble())
            put("contrast", g.contrast.toDouble())
            put("saturation", g.saturation.toDouble())
            put("exposure", g.exposure.toDouble())
            put("temperature", g.temperature.toDouble())
            put("vignette", g.vignette.toDouble())
            put("sharpen", g.sharpen.toDouble())
            put("fade", g.fade.toDouble())
            put("grain", g.grain.toDouble())
            put("vibrance", g.vibrance.toDouble())
        })
        put("audio", JSONObject().apply {
            put("vol", p.audio.targetVolume.toDouble())
            put("fadeIn", p.audio.fadeInMs)
            put("fadeOut", p.audio.fadeOutMs)
        })
        put("effects", JSONArray().apply {
            p.effects.forEach { fx ->
                put(JSONObject().apply {
                    put("type", fx.type.name)
                    put("intensity", fx.intensity.toDouble())
                })
            }
        })
        put("swatches", JSONArray().apply { p.previewSwatches.forEach { put(it) } })
    }

    private fun decodeProfile(o: JSONObject): StyleDnaProfile {
        val to = o.optJSONObject("typography")
        val typography = if (to != null) StyleDnaTypography(
            font = enumOr(to.optString("font"), TextScriptFont.DISPLAY),
            customFontPath = to.optString("customFontPath").takeIf { it.isNotBlank() && it != "null" },
            fontSizeSp = to.optDouble("fontSizeSp", 28.0).toFloat(),
            fontWeightBold = to.optBoolean("fontWeightBold", true),
            letterSpacingEm = to.optDouble("letterSpacingEm", 0.0).toFloat(),
            lineHeightMultiplier = to.optDouble("lineHeightMultiplier", 1.2).toFloat(),
            textAlign = enumOr(to.optString("textAlign"), StudioTextAlign.CENTER),
            textDirection = enumOr(to.optString("textDirection"), TextDirectionMode.AUTO),
            textColorHex = to.optLong("textColorHex", 0xFFF5F3FF),
            gradientEndHex = if (to.has("gradientEndHex") && !to.isNull("gradientEndHex")) to.optLong("gradientEndHex") else null,
            outlineEnabled = to.optBoolean("outlineEnabled", false),
            strokeColorHex = to.optLong("strokeColorHex", 0xFF101426),
            strokeWidthDp = to.optDouble("strokeWidthDp", 2.0).toFloat(),
            shadowEnabled = to.optBoolean("shadowEnabled", true),
            backgroundPill = to.optBoolean("backgroundPill", false),
            backgroundColorHex = to.optLong("backgroundColorHex", 0xFF101426),
            backgroundOpacity = to.optDouble("backgroundOpacity", 0.80).toFloat(),
            posX = to.optDouble("posX", 0.5).toFloat(),
            posY = to.optDouble("posY", 0.74).toFloat(),
            emojiStyle = to.optString("emojiStyle", "ANDROID")
        ) else StyleDnaTypography()

        val ao = o.optJSONObject("animations")
        val animations = if (ao != null) StyleDnaAnimations(
            legacyAnimation = enumOr(ao.optString("legacy"), TextAnimationStyle.FADE),
            inAnimation = enumOr(ao.optString("inAnim"), TextInAnimation.FADE_IN),
            inDurationMs = ao.optLong("inDur", 500L),
            outAnimation = enumOr(ao.optString("outAnim"), TextOutAnimation.FADE_OUT),
            outDurationMs = ao.optLong("outDur", 450L),
            loopAnimation = enumOr(ao.optString("loopAnim"), TextLoopAnimation.NONE)
        ) else StyleDnaAnimations()

        val go = o.optJSONObject("grade")
        val grade = if (go != null) ColorGradeState(
            presetName = go.optString("presetName", "Custom"),
            brightness = go.optDouble("brightness", 0.0).toFloat(),
            contrast = go.optDouble("contrast", 1.0).toFloat(),
            saturation = go.optDouble("saturation", 1.0).toFloat(),
            exposure = go.optDouble("exposure", 0.0).toFloat(),
            temperature = go.optDouble("temperature", 0.0).toFloat(),
            vignette = go.optDouble("vignette", 0.0).toFloat(),
            sharpen = go.optDouble("sharpen", 0.0).toFloat(),
            fade = go.optDouble("fade", 0.0).toFloat(),
            grain = go.optDouble("grain", 0.0).toFloat(),
            vibrance = go.optDouble("vibrance", 0.0).toFloat()
        ) else ColorGradeState()

        val auo = o.optJSONObject("audio")
        val audio = if (auo != null) StyleDnaAudioPrefs(
            targetVolume = auo.optDouble("vol", 0.85).toFloat(),
            fadeInMs = auo.optLong("fadeIn", 450L),
            fadeOutMs = auo.optLong("fadeOut", 600L)
        ) else StyleDnaAudioPrefs()

        val fxArr = o.optJSONArray("effects")
        val effects = buildList {
            if (fxArr != null) {
                for (i in 0 until fxArr.length()) {
                    val fo = fxArr.optJSONObject(i) ?: continue
                    val type = enumOr<VideoEffectType>(fo.optString("type"), VideoEffectType.VIGNETTE)
                    add(StyleDnaEffectSpec(type, fo.optDouble("intensity", 0.35).toFloat()))
                }
            }
        }

        val swArr = o.optJSONArray("swatches")
        val swatches = buildList {
            if (swArr != null) {
                for (i in 0 until swArr.length()) add(swArr.optLong(i))
            }
        }.ifEmpty { listOf(0xFF101426, 0xFF24233D, 0xFFA78BFA, 0xFF67DCEB) }

        return StyleDnaProfile(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name", "Style Profile"),
            description = o.optString("description", ""),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
            sourceType = o.optString("sourceType", "MANUAL"),
            sourceLabel = o.optString("sourceLabel", ""),
            isBuiltIn = o.optBoolean("isBuiltIn", false),
            typography = typography,
            animations = animations,
            transition = enumOr(o.optString("transition"), TransitionStyle.CROSS_DISSOLVE),
            transitionDurationMs = o.optLong("transitionDurationMs", 450L),
            colorGrade = grade,
            audio = audio,
            aspectRatio = enumOr(o.optString("aspectRatio"), AspectRatioOption.PORTRAIT_9_16),
            effects = effects,
            previewSwatches = swatches
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback
}
