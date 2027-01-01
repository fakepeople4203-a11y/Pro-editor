package com.example.data

import android.net.Uri
import com.example.engine.FontFileValidator
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.BlendModeType
import com.example.model.ColorGradeState
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
import com.example.model.ExportSettings
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextDirectionMode
import com.example.model.TextScriptFont
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.UUID
import kotlin.math.abs

/**
 * Detailed compatibility report produced before & after importing an XML project.
 */
data class XmlCompatibilityReport(
    val sourceFormat: String,
    val sourceVersion: String = "",
    val sceneSummary: String = "",
    val isNativeFormat: Boolean = false,
    val importedLayerNames: List<String> = emptyList(),
    val importedVideoCount: Int = 0,
    val importedAudioCount: Int = 0,
    val importedTextCount: Int = 0,
    val importedImageCount: Int = 0,
    val importedShapeCount: Int = 0,
    val importedKeyframeCount: Int = 0,
    val importedProperties: List<String> = emptyList(),
    val unsupportedEffects: List<String> = emptyList(),
    val unsupportedElements: List<String> = emptyList(),
    val manualAdjustmentNotes: List<String> = emptyList()
)

/**
 * Full result of analyzing and reconstructing an XML project, preserving the original raw XML verbatim.
 */
data class XmlImportBundle(
    val project: LocalProjectRecord,
    val report: XmlCompatibilityReport,
    val originalXml: String
)

/**
 * Dedicated XXE-safe compatibility parser for accessible Alight Motion (<scene>) XML structures.
 *
 * Reconstructs supported video, image, text, audio, shape, and overlay layers with transforms,
 * normalized positions, scale, rotation, opacity, start/end timings, keyframes, cubic-bezier easing,
 * layer ordering, visibility, blend modes, and supported color/blur/glow/sharpen/vignette effects.
 *
 * Honest scope: undocumented proprietary shaders, 3D cameras, expressions, or encrypted media refs
 * are reported in [XmlCompatibilityReport] instead of being silently dropped.
 */
object AlightMotionXmlParser {

    private data class MediaAssetRef(
        val id: String,
        val uri: String,
        val type: String, // image, video, audio
        val filename: String,
        val width: Int,
        val height: Int,
        val durationMs: Long
    )

    private data class RawKeyframe(
        val timeRatio: Float, // 0..1 inside element duration OR absolute ms if > 1.5
        val valueStr: String,
        val easingStr: String
    )

    private data class RawLayerBuilder(
        val id: String,
        val tagName: String,
        var label: String = "",
        var startMs: Long = 0L,
        var endMs: Long = 5_000L,
        var hidden: Boolean = false,
        var blending: String = "normal",
        var srcRef: String = "",
        var mediaFillUri: String = "",
        var shapeType: String = "",
        var textContent: String = "",
        var textSizeSp: Float = 28f,
        var textAlign: String = "center",
        var fontName: String = "",
        var fillColorHex: Long = 0xFFF2EEE7,
        var strokeColorHex: Long = 0xFF171717,
        var strokeWidth: Float = 0f,
        var widthPx: Float = 0f,
        var heightPx: Float = 0f,
        var posX: Float = Float.NaN,
        var posY: Float = Float.NaN,
        var scaleX: Float = 1f,
        var scaleY: Float = 1f,
        var rotationDeg: Float = 0f,
        var opacity: Float = 1f,
        var speed: Float = 1f,
        var volume: Float = 1f,
        val locationKfs: MutableList<RawKeyframe> = mutableListOf(),
        val scaleKfs: MutableList<RawKeyframe> = mutableListOf(),
        val rotationKfs: MutableList<RawKeyframe> = mutableListOf(),
        val opacityKfs: MutableList<RawKeyframe> = mutableListOf(),
        val effectIds: MutableList<String> = mutableListOf(),
        val effectParams: MutableMap<String, MutableMap<String, Float>> = mutableMapOf()
    )

    fun isAlightMotionXml(xmlText: String): Boolean {
        val sample = xmlText.take(2048)
        return sample.contains("<scene", ignoreCase = true) &&
            (sample.contains("amver", ignoreCase = true) ||
                sample.contains("alightmotion", ignoreCase = true) ||
                sample.contains("exportAdjust", ignoreCase = true) ||
                sample.contains("totalTime", ignoreCase = true))
    }

    fun parse(xmlText: String): Result<XmlImportBundle> {
        if (xmlText.isBlank()) {
            return Result.failure(IllegalArgumentException("XML file is empty."))
        }
        if (xmlText.contains("<!DOCTYPE", ignoreCase = true) || xmlText.contains("<!ENTITY", ignoreCase = true)) {
            return Result.failure(SecurityException("XML DTD/entity declarations are rejected for security."))
        }

        return try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlText))

            var sawScene = false
            var title = "Alight Motion Import"
            var amver = ""
            var sceneW = 1080
            var sceneH = 1920
            var sceneFps = 30
            var totalTimeMs = 10_000L

            val mediaManifest = mutableMapOf<String, MediaAssetRef>()
            val rawLayers = mutableListOf<RawLayerBuilder>()
            val unsupportedElements = mutableSetOf<String>()

            var currentLayer: RawLayerBuilder? = null
            var layerDepth = 0
            var currentTransformProp: String? = null
            var currentEffectId: String? = null
            var insideContent = false
            var insideFont = false

            var event = parser.eventType
            var depth = 0
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        depth++
                        val tag = parser.name.orEmpty().lowercase()
                        when (tag) {
                            "scene" -> {
                                sawScene = true
                                title = parser.attr("title").ifBlank { "Alight Motion Import" }.take(90)
                                amver = parser.attr("amver").ifBlank { parser.attr("ver") }
                                sceneW = parser.intAttr("width", 1080).coerceIn(240, 3840)
                                sceneH = parser.intAttr("height", 1920).coerceIn(240, 3840)
                                sceneFps = parser.intAttr("fps", 30).coerceIn(24, 60)
                                totalTimeMs = parser.longAttr("totalTime", 10_000L).coerceAtLeast(1_000L)
                            }
                            "media" -> {
                                val mUri = parser.attr("uri").ifBlank { parser.attr("src") }
                                val mId = parser.attr("id").ifBlank { mUri }
                                val rawType = parser.attr("type").lowercase()
                                val mFile = parser.attr("filename").ifBlank {
                                    mUri.substringAfterLast('/').substringAfterLast(':').ifBlank { "media_${mediaManifest.size + 1}" }
                                }
                                val inferredType = when {
                                    rawType.contains("video") || mFile.endsWith(".mp4", true) || mFile.endsWith(".mov", true) || mFile.endsWith(".mkv", true) -> "video"
                                    rawType.contains("audio") || mFile.endsWith(".mp3", true) || mFile.endsWith(".wav", true) || mFile.endsWith(".m4a", true) -> "audio"
                                    else -> "image"
                                }
                                val ref = MediaAssetRef(
                                    id = mId,
                                    uri = mUri.ifBlank { mFile },
                                    type = inferredType,
                                    filename = mFile,
                                    width = parser.intAttr("width", sceneW),
                                    height = parser.intAttr("height", sceneH),
                                    durationMs = parser.longAttr("duration", 0L)
                                )
                                if (mUri.isNotBlank()) mediaManifest[mUri] = ref
                                if (mId.isNotBlank()) mediaManifest[mId] = ref
                            }
                            "shape", "text", "audio", "image", "video", "nullobj", "embedscene" -> {
                                if (currentLayer == null) {
                                    layerDepth = depth
                                    val lb = RawLayerBuilder(
                                        id = parser.attr("id").ifBlank { "am_${UUID.randomUUID().toString().take(8)}" },
                                        tagName = tag,
                                        label = parser.attr("label").ifBlank { parser.attr("name") },
                                        startMs = parser.longAttr("startTime", 0L).coerceAtLeast(0L),
                                        endMs = parser.longAttr("endTime", totalTimeMs).coerceAtLeast(300L),
                                        hidden = parser.attr("hidden").equals("true", true) ||
                                            parser.attr("visible").equals("false", true),
                                        blending = parser.attr("blending").ifBlank { "normal" }.lowercase(),
                                        srcRef = parser.attr("src").ifBlank { parser.attr("uri") },
                                        shapeType = parser.attr("s").ifBlank { parser.attr("shape") }.lowercase(),
                                        speed = parser.floatAttr("speed", 1f).coerceIn(0.25f, 4f),
                                        volume = parser.floatAttr("volume", 1f).coerceIn(0f, 2f)
                                    )
                                    if (tag == "embedscene") {
                                        unsupportedElements.add("Nested embedScene (${lb.label.ifBlank { lb.id }})")
                                    }
                                    if (tag == "nullobj") {
                                        unsupportedElements.add("Null parent rig (${lb.label.ifBlank { lb.id }})")
                                    }
                                    currentLayer = lb
                                }
                            }
                            "location", "scale", "rotation", "opacity" -> {
                                if (currentLayer != null) {
                                    currentTransformProp = tag
                                    val v = parser.attr("value")
                                    if (v.isNotBlank()) {
                                        applyStaticTransform(currentLayer, tag, v)
                                    }
                                }
                            }
                            "kf" -> {
                                val layer = currentLayer
                                val prop = currentTransformProp
                                if (layer != null && prop != null) {
                                    val t = parser.floatAttr("t", 0f)
                                    val v = parser.attr("v")
                                    val e = parser.attr("e")
                                    val kf = RawKeyframe(t, v, e)
                                    when (prop) {
                                        "location" -> layer.locationKfs.add(kf)
                                        "scale" -> layer.scaleKfs.add(kf)
                                        "rotation" -> layer.rotationKfs.add(kf)
                                        "opacity" -> layer.opacityKfs.add(kf)
                                    }
                                }
                            }
                            "fillimage" -> {
                                currentLayer?.let { l ->
                                    val uri = parser.attr("value").ifBlank { parser.attr("src") }
                                    if (uri.isNotBlank()) l.mediaFillUri = uri
                                }
                            }
                            "fillcolor" -> {
                                currentLayer?.let { l ->
                                    parseColorHex(parser.attr("value"))?.let { l.fillColorHex = it }
                                }
                            }
                            "stroke" -> {
                                currentLayer?.let { l ->
                                    val colorStr = parser.attr("color").ifBlank { parser.attr("value") }
                                    parseColorHex(colorStr)?.let { l.strokeColorHex = it }
                                    val w = parser.floatAttr("size", parser.floatAttr("width", 0f))
                                    if (w > 0f) l.strokeWidth = w.coerceIn(0f, 16f)
                                }
                            }
                            "size" -> {
                                currentLayer?.let { l ->
                                    if (l.tagName == "text") {
                                        val s = parser.floatAttr("value", 28f)
                                        if (s > 0f) l.textSizeSp = (s * 0.85f).coerceIn(12f, 96f)
                                    } else {
                                        val v = parser.attr("value")
                                        val parts = v.split(",").mapNotNull { it.trim().toFloatOrNull() }
                                        if (parts.size >= 2) {
                                            l.widthPx = parts[0]
                                            l.heightPx = parts[1]
                                        }
                                    }
                                }
                            }
                            "property" -> {
                                val layer = currentLayer
                                val name = parser.attr("name").lowercase()
                                val value = parser.attr("value")
                                if (layer != null && currentEffectId != null) {
                                    val numVal = value.toFloatOrNull()
                                    if (numVal != null) {
                                        layer.effectParams.getOrPut(currentEffectId!!) { mutableMapOf() }[name] = numVal
                                    }
                                } else if (layer != null && name == "size") {
                                    val parts = value.split(",").mapNotNull { it.trim().toFloatOrNull() }
                                    if (parts.size >= 2) {
                                        layer.widthPx = parts[0]
                                        layer.heightPx = parts[1]
                                    } else if (parts.size == 1 && layer.tagName == "text") {
                                        layer.textSizeSp = parts[0].coerceIn(12f, 96f)
                                    }
                                } else if (layer != null && name == "align") {
                                    layer.textAlign = value.lowercase()
                                }
                            }
                            "content" -> if (currentLayer?.tagName == "text") insideContent = true
                            "font" -> {
                                if (currentLayer?.tagName == "text") {
                                    insideFont = true
                                    val nameAttr = parser.attr("name")
                                    if (nameAttr.isNotBlank()) currentLayer.fontName = nameAttr
                                }
                            }
                            "effect" -> {
                                val layer = currentLayer
                                val effId = parser.attr("id").ifBlank { parser.attr("name") }
                                if (layer != null && effId.isNotBlank()) {
                                    layer.effectIds.add(effId)
                                    currentEffectId = effId
                                }
                            }
                            "camera" -> unsupportedElements.add("3D Camera layer (not supported in 2D compositor)")
                            "expression" -> unsupportedElements.add("Script expression (manual keyframe adjustment needed)")
                        }
                    }

                    XmlPullParser.TEXT -> {
                        val txt = parser.text.orEmpty()
                        if (txt.isNotBlank()) {
                            if (insideContent && currentLayer != null) {
                                currentLayer.textContent += txt
                            } else if (insideFont && currentLayer != null && currentLayer.fontName.isBlank()) {
                                currentLayer.fontName = txt.trim()
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.orEmpty().lowercase()
                        when (tag) {
                            "location", "scale", "rotation", "opacity" -> currentTransformProp = null
                            "content" -> insideContent = false
                            "font" -> insideFont = false
                            "effect" -> currentEffectId = null
                        }
                        if (currentLayer != null && depth == layerDepth &&
                            tag in setOf("shape", "text", "audio", "image", "video", "nullobj", "embedscene")
                        ) {
                            rawLayers.add(currentLayer)
                            currentLayer = null
                            layerDepth = 0
                        }
                        depth--
                    }
                }
                event = parser.next()
            }

            if (!sawScene) {
                return Result.failure(IllegalArgumentException("Missing <scene> root tag for Alight Motion XML."))
            }

            val videoClips = mutableListOf<VideoClipItem>()
            val studioLayers = mutableListOf<StudioLayer>()
            val audioTracks = mutableListOf<AudioTrackLayer>()
            val unsupportedEffects = linkedSetOf<String>()
            val importedLayerNames = mutableListOf<String>()
            val propertiesFound = linkedSetOf<String>()
            val manualNotes = mutableListOf<String>()

            var globalGrade = ColorGradeState(presetName = "Alight Motion Import")
            var appliedGradeFromEffects = false
            var totalKeyframes = 0

            rawLayers.forEachIndexed { idx, raw ->
                val safeEnd = maxOf(raw.endMs, raw.startMs + 300L)
                val durMs = (safeEnd - raw.startMs).coerceAtLeast(300L)
                val effectiveSrc = raw.mediaFillUri.ifBlank { raw.srcRef }
                val mediaRef = mediaManifest[effectiveSrc] ?: mediaManifest[effectiveSrc.substringAfterLast('/')]

                val normX = if (!raw.posX.isNaN()) (raw.posX / sceneW.toFloat()).coerceIn(-0.5f, 1.5f) else 0.5f
                val normY = if (!raw.posY.isNaN()) (raw.posY / sceneH.toFloat()).coerceIn(-0.5f, 1.5f) else 0.5f
                val avgScale = ((abs(raw.scaleX) + abs(raw.scaleY)) * 0.5f).coerceIn(0.1f, 5f)
                val blend = mapBlending(raw.blending)
                if (blend != BlendModeType.NORMAL) propertiesFound.add("Blend Modes")

                val builtEffects = mutableListOf<VideoEffectItem>()
                raw.effectIds.forEachIndexed { eIdx, effId ->
                    val lower = effId.lowercase()
                    val params = raw.effectParams[effId].orEmpty()
                    val mapped = mapEffect(lower, params, eIdx)
                    if (mapped != null) {
                        builtEffects.add(mapped)
                        propertiesFound.add("Effects (${mapped.type.label})")
                        if (!appliedGradeFromEffects) {
                            when (mapped.type) {
                                VideoEffectType.VIGNETTE -> globalGrade = globalGrade.copy(vignette = maxOf(globalGrade.vignette, mapped.intensity * 0.65f))
                                VideoEffectType.SHARPEN -> globalGrade = globalGrade.copy(sharpen = maxOf(globalGrade.sharpen, mapped.intensity * 0.65f))
                                VideoEffectType.VIBRANCE -> globalGrade = globalGrade.copy(vibrance = (globalGrade.vibrance + mapped.intensity * 0.45f).coerceIn(-1f, 1f))
                                VideoEffectType.GAMMA -> globalGrade = globalGrade.copy(gamma = (1f + mapped.intensity * 0.25f).coerceIn(0.4f, 2.2f))
                                else -> Unit
                            }
                        }
                    } else if (lower.contains("exposure") || lower.contains("bright")) {
                        val v = params["exposure"] ?: params["brightness"] ?: 0.1f
                        globalGrade = globalGrade.copy(exposure = v.coerceIn(-0.8f, 0.8f))
                        appliedGradeFromEffects = true
                        propertiesFound.add("Exposure / Brightness")
                    } else if (lower.contains("sat") || lower.contains("hsl")) {
                        val v = params["saturation"] ?: 0.15f
                        globalGrade = globalGrade.copy(saturation = (1f + v).coerceIn(0f, 2f))
                        appliedGradeFromEffects = true
                        propertiesFound.add("Saturation")
                    } else if (lower.contains("contrast")) {
                        val v = params["contrast"] ?: 0.15f
                        globalGrade = globalGrade.copy(contrast = (1f + v).coerceIn(0.4f, 2f))
                        appliedGradeFromEffects = true
                        propertiesFound.add("Contrast")
                    } else if (lower.contains("temp") || lower.contains("warm")) {
                        val v = params["temperature"] ?: params["temp"] ?: 0.2f
                        globalGrade = globalGrade.copy(temperature = v.coerceIn(-1f, 1f))
                        appliedGradeFromEffects = true
                        propertiesFound.add("Temperature")
                    } else {
                        unsupportedEffects.add(effId.substringAfterLast('.').take(48))
                    }
                }

                // Reconstruct keyframes onto normalized timeline timestamps
                val kfs = buildLayerKeyframes(raw, sceneW.toFloat(), sceneH.toFloat(), normX, normY, avgScale, raw.rotationDeg, raw.opacity)
                totalKeyframes += kfs.size
                if (kfs.isNotEmpty()) propertiesFound.add("Keyframes & Curves")
                propertiesFound.add("Transforms & Timing")

                val displayLabel = raw.label.ifBlank {
                    mediaRef?.filename?.substringBeforeLast('.')?.take(28)
                        ?: raw.textContent.trim().take(24)
                        ?: "${raw.tagName.replaceFirstChar { it.uppercase() }} ${idx + 1}"
                }.ifBlank { "Layer ${idx + 1}" }

                when {
                    raw.tagName == "audio" || mediaRef?.type == "audio" -> {
                        val uri = safeUri(effectiveSrc, mediaRef?.uri)
                        audioTracks.add(
                            AudioTrackLayer(
                                id = raw.id,
                                title = displayLabel,
                                uri = uri,
                                durationMs = durMs,
                                trimStartMs = 0L,
                                trimEndMs = durMs,
                                startOffsetMs = raw.startMs,
                                speed = raw.speed,
                                volume = raw.volume.coerceIn(0f, 1f),
                                muted = raw.hidden,
                                trackIndex = audioTracks.size.coerceAtMost(2)
                            )
                        )
                        importedLayerNames.add("Audio: $displayLabel")
                    }

                    raw.tagName == "video" || mediaRef?.type == "video" -> {
                        val uri = safeUri(effectiveSrc, mediaRef?.uri) ?: Uri.parse("file:///missing_media/$displayLabel.mp4")
                        videoClips.add(
                            VideoClipItem(
                                id = raw.id,
                                uri = uri,
                                label = displayLabel,
                                originalDurationMs = durMs,
                                trimStartMs = 0L,
                                trimEndMs = durMs,
                                startOffsetMs = raw.startMs,
                                trackIndex = if (videoClips.isEmpty()) 0 else 1,
                                speed = raw.speed,
                                rotationDegrees = raw.rotationDeg.toInt(),
                                cropScale = avgScale.coerceIn(0.25f, 3f),
                                posX = normX,
                                posY = normY,
                                opacity = raw.opacity.coerceIn(0f, 1f),
                                zIndex = idx,
                                muted = raw.hidden,
                                volume = raw.volume.coerceIn(0f, 1f),
                                effects = builtEffects
                            )
                        )
                        importedLayerNames.add("Video: $displayLabel")
                    }

                    raw.tagName == "text" -> {
                        val cleanText = raw.textContent.trim().ifBlank { displayLabel }
                        val isRtl = FontFileValidator.containsArabicOrUrdu(cleanText)
                        val font = when {
                            raw.fontName.contains("urdu", true) || raw.fontName.contains("nastaliq", true) || isRtl -> TextScriptFont.URDU
                            raw.fontName.contains("arab", true) || raw.fontName.contains("cairo", true) -> TextScriptFont.ARABIC
                            raw.fontName.contains("mono", true) -> TextScriptFont.MONO
                            raw.fontName.contains("sans", true) -> TextScriptFont.CLEAN
                            else -> TextScriptFont.DISPLAY
                        }
                        if (raw.fontName.isNotBlank()) {
                            manualNotes.add("Text layer \"$displayLabel\" referenced font \"${raw.fontName}\" — verify or import its TTF/OTF in My Fonts.")
                        }
                        studioLayers.add(
                            StudioLayer(
                                id = raw.id,
                                name = displayLabel,
                                type = LayerType.TEXT,
                                zIndex = idx,
                                visible = !raw.hidden,
                                startMs = raw.startMs,
                                endMs = safeEnd,
                                posX = normX,
                                posY = normY,
                                scale = avgScale,
                                rotationDegrees = raw.rotationDeg,
                                opacity = raw.opacity.coerceIn(0f, 1f),
                                blendMode = blend,
                                colorHex = raw.fillColorHex,
                                strokeColorHex = raw.strokeColorHex,
                                strokeWidthDp = raw.strokeWidth,
                                outlineEnabled = raw.strokeWidth > 0.2f,
                                text = cleanText,
                                font = font,
                                fontSizeSp = raw.textSizeSp,
                                textAlign = mapAlign(raw.textAlign),
                                textDirection = if (isRtl) TextDirectionMode.RTL else TextDirectionMode.AUTO,
                                isRtl = isRtl,
                                keyframes = kfs
                            )
                        )
                        importedLayerNames.add("Text: $displayLabel")
                    }

                    raw.tagName == "image" || mediaRef?.type == "image" || raw.mediaFillUri.isNotBlank() -> {
                        val uri = safeUri(effectiveSrc, mediaRef?.uri)
                        studioLayers.add(
                            StudioLayer(
                                id = raw.id,
                                name = displayLabel,
                                type = LayerType.IMAGE,
                                zIndex = idx,
                                visible = !raw.hidden,
                                startMs = raw.startMs,
                                endMs = safeEnd,
                                posX = normX,
                                posY = normY,
                                scale = avgScale,
                                rotationDegrees = raw.rotationDeg,
                                opacity = raw.opacity.coerceIn(0f, 1f),
                                blendMode = blend,
                                imageUri = uri,
                                widthFraction = if (raw.widthPx > 0f) (raw.widthPx / sceneW).coerceIn(0.1f, 1.5f) else 0.5f,
                                heightFraction = if (raw.heightPx > 0f) (raw.heightPx / sceneH).coerceIn(0.1f, 1.5f) else 0.35f,
                                keyframes = kfs
                            )
                        )
                        importedLayerNames.add("Image: $displayLabel")
                    }

                    raw.tagName == "shape" -> {
                        studioLayers.add(
                            StudioLayer(
                                id = raw.id,
                                name = displayLabel,
                                type = LayerType.SHAPE,
                                zIndex = idx,
                                visible = !raw.hidden,
                                startMs = raw.startMs,
                                endMs = safeEnd,
                                posX = normX,
                                posY = normY,
                                scale = avgScale,
                                rotationDegrees = raw.rotationDeg,
                                opacity = raw.opacity.coerceIn(0f, 1f),
                                blendMode = blend,
                                shapeKind = mapShapeKind(raw.shapeType),
                                colorHex = raw.fillColorHex,
                                strokeColorHex = raw.strokeColorHex,
                                strokeWidthDp = raw.strokeWidth,
                                widthFraction = if (raw.widthPx > 0f) (raw.widthPx / sceneW).coerceIn(0.08f, 1.5f) else 0.36f,
                                heightFraction = if (raw.heightPx > 0f) (raw.heightPx / sceneH).coerceIn(0.08f, 1.5f) else 0.2f,
                                keyframes = kfs
                            )
                        )
                        importedLayerNames.add("Shape: $displayLabel")
                    }

                    else -> {
                        // Preserve null/embed placeholder as a hidden editable guide marker
                        studioLayers.add(
                            StudioLayer(
                                id = raw.id,
                                name = "[${raw.tagName}] $displayLabel",
                                type = LayerType.SHAPE,
                                zIndex = idx,
                                visible = false,
                                startMs = raw.startMs,
                                endMs = safeEnd,
                                posX = normX,
                                posY = normY,
                                scale = avgScale,
                                rotationDegrees = raw.rotationDeg,
                                opacity = 0.25f,
                                keyframes = kfs
                            )
                        )
                        importedLayerNames.add("Placeholder: $displayLabel")
                    }
                }
            }

            if (rawLayers.isEmpty()) {
                manualNotes.add("No timeline layers were found inside this <scene>. The file may reference an external encrypted bundle.")
            }
            if (unsupportedEffects.isNotEmpty()) {
                manualNotes.add("Unsupported Alight Motion effects (${unsupportedEffects.size}) were logged below so you can replace them with Pro Editor GPU Effects.")
            }
            if (videoClips.isNotEmpty() || audioTracks.isNotEmpty() || studioLayers.any { it.type == LayerType.IMAGE }) {
                manualNotes.add("Alight Motion XMLs reference original device URIs (amproj:// / content://). Use Relink below for any missing clips, images, or audio.")
            }

            val ratioOption = guessAspectRatio(sceneW, sceneH)
            val record = LocalProjectRecord(
                id = "am_${UUID.randomUUID().toString().take(8)}",
                title = title,
                projectType = "VIDEO",
                aspectRatio = ratioOption.label,
                durationMs = maxOf(totalTimeMs, videoClips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L, studioLayers.maxOfOrNull { it.endMs } ?: 0L),
                clipCount = videoClips.size.toLong(),
                mediaUri = videoClips.firstOrNull()?.uri?.toString().orEmpty(),
                clips = videoClips,
                layers = studioLayers,
                audioTracks = audioTracks,
                grade = globalGrade,
                customCanvas = CustomCanvasSize(width = sceneW, height = sceneH, enabled = true),
                exportSettings = ExportSettings(
                    resolutionHeight = sceneH.coerceIn(720, 2160),
                    fps = sceneFps
                )
            )

            val report = XmlCompatibilityReport(
                sourceFormat = "Alight Motion XML",
                sourceVersion = amver,
                sceneSummary = "${sceneW}×${sceneH} • ${sceneFps} FPS • ${String.format("%.1f", totalTimeMs / 1000.0)}s",
                isNativeFormat = false,
                importedLayerNames = importedLayerNames,
                importedVideoCount = videoClips.size,
                importedAudioCount = audioTracks.size,
                importedTextCount = studioLayers.count { it.type == LayerType.TEXT },
                importedImageCount = studioLayers.count { it.type == LayerType.IMAGE },
                importedShapeCount = studioLayers.count { it.type == LayerType.SHAPE },
                importedKeyframeCount = totalKeyframes,
                importedProperties = propertiesFound.toList(),
                unsupportedEffects = unsupportedEffects.toList(),
                unsupportedElements = unsupportedElements.toList(),
                manualAdjustmentNotes = manualNotes
            )

            Result.success(XmlImportBundle(project = record, report = report, originalXml = xmlText))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Failed to parse Alight Motion XML: ${e.localizedMessage ?: "Malformed syntax"}", e))
        }
    }

    private fun applyStaticTransform(layer: RawLayerBuilder, prop: String, rawValue: String) {
        val parts = rawValue.split(",").mapNotNull { it.trim().toFloatOrNull() }
        if (parts.isEmpty()) return
        when (prop) {
            "location" -> {
                if (parts.size >= 2) {
                    layer.posX = parts[0]
                    layer.posY = parts[1]
                }
            }
            "scale" -> {
                layer.scaleX = parts[0]
                layer.scaleY = if (parts.size >= 2) parts[1] else parts[0]
            }
            "rotation" -> layer.rotationDeg = parts[0]
            "opacity" -> layer.opacity = parts[0].coerceIn(0f, 1f)
        }
    }

    private fun buildLayerKeyframes(
        raw: RawLayerBuilder,
        sceneW: Float,
        sceneH: Float,
        baseX: Float,
        baseY: Float,
        baseScale: Float,
        baseRot: Float,
        baseOpacity: Float
    ): List<LayerKeyframe> {
        val dur = maxOf(raw.endMs - raw.startMs, 300L).toFloat()
        val timeBuckets = linkedMapOf<Long, LayerKeyframe>()

        fun resolveTimeMs(t: Float): Long {
            val offset = if (t in 0f..1.05f) (t.coerceIn(0f, 1f) * dur).toLong() else t.toLong()
            return (raw.startMs + offset).coerceIn(raw.startMs, maxOf(raw.endMs, raw.startMs + 300L))
        }

        fun parseEasing(e: String): Pair<EasingType, FloatArray> {
            if (e.contains("cubicBezier", true)) {
                val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(e).mapNotNull { it.value.toFloatOrNull() }.toList()
                if (nums.size >= 4) {
                    return EasingType.CUBIC_BEZIER to floatArrayOf(
                        nums[0].coerceIn(0f, 1f), nums[1].coerceIn(-1f, 2f),
                        nums[2].coerceIn(0f, 1f), nums[3].coerceIn(-1f, 2f)
                    )
                }
            }
            return EasingType.EASE_IN_OUT to floatArrayOf(0.42f, 0f, 0.58f, 1f)
        }

        fun bucket(timeMs: Long, easing: Pair<EasingType, FloatArray>): LayerKeyframe {
            return timeBuckets.getOrPut(timeMs) {
                LayerKeyframe(
                    timeMs = timeMs,
                    posX = baseX,
                    posY = baseY,
                    scale = baseScale,
                    rotationDegrees = baseRot,
                    opacity = baseOpacity,
                    easing = easing.first,
                    bezierX1 = easing.second[0],
                    bezierY1 = easing.second[1],
                    bezierX2 = easing.second[2],
                    bezierY2 = easing.second[3]
                )
            }
        }

        raw.locationKfs.forEach { kf ->
            val tMs = resolveTimeMs(kf.timeRatio)
            val nums = kf.valueStr.split(",").mapNotNull { it.trim().toFloatOrNull() }
            if (nums.size >= 2) {
                val cur = bucket(tMs, parseEasing(kf.easingStr))
                timeBuckets[tMs] = cur.copy(
                    posX = (nums[0] / sceneW).coerceIn(-0.5f, 1.5f),
                    posY = (nums[1] / sceneH).coerceIn(-0.5f, 1.5f)
                )
            }
        }
        raw.scaleKfs.forEach { kf ->
            val tMs = resolveTimeMs(kf.timeRatio)
            val nums = kf.valueStr.split(",").mapNotNull { it.trim().toFloatOrNull() }
            if (nums.isNotEmpty()) {
                val sc = if (nums.size >= 2) (abs(nums[0]) + abs(nums[1])) * 0.5f else abs(nums[0])
                val cur = bucket(tMs, parseEasing(kf.easingStr))
                timeBuckets[tMs] = cur.copy(scale = sc.coerceIn(0.1f, 5f))
            }
        }
        raw.rotationKfs.forEach { kf ->
            val tMs = resolveTimeMs(kf.timeRatio)
            kf.valueStr.trim().toFloatOrNull()?.let { deg ->
                val cur = bucket(tMs, parseEasing(kf.easingStr))
                timeBuckets[tMs] = cur.copy(rotationDegrees = deg)
            }
        }
        raw.opacityKfs.forEach { kf ->
            val tMs = resolveTimeMs(kf.timeRatio)
            kf.valueStr.trim().toFloatOrNull()?.let { op ->
                val cur = bucket(tMs, parseEasing(kf.easingStr))
                timeBuckets[tMs] = cur.copy(opacity = op.coerceIn(0f, 1f))
            }
        }
        return timeBuckets.values.sortedBy { it.timeMs }
    }

    private fun mapBlending(raw: String): BlendModeType = when {
        raw.contains("multiply") -> BlendModeType.MULTIPLY
        raw.contains("screen") -> BlendModeType.SCREEN
        raw.contains("overlay") -> BlendModeType.OVERLAY
        raw.contains("darken") -> BlendModeType.DARKEN
        raw.contains("lighten") || raw.contains("add") -> BlendModeType.LIGHTEN
        else -> BlendModeType.NORMAL
    }

    private fun mapAlign(raw: String): StudioTextAlign = when {
        raw.contains("left") || raw.contains("start") -> StudioTextAlign.START
        raw.contains("right") || raw.contains("end") -> StudioTextAlign.END
        else -> StudioTextAlign.CENTER
    }

    private fun mapShapeKind(raw: String): ShapeKind = when {
        raw.contains("circle") || raw.contains("ellipse") -> ShapeKind.CIRCLE
        raw.contains("star") -> ShapeKind.STAR
        raw.contains("arrow") -> ShapeKind.ARROW
        raw.contains("roundrect") || raw.contains("round") -> ShapeKind.ROUNDED_RECT
        else -> ShapeKind.ROUNDED_RECT
    }

    private fun mapEffect(idLower: String, params: Map<String, Float>, order: Int): VideoEffectItem? {
        return when {
            idLower.contains("gaussianblur") || idLower.contains("blur") -> VideoEffectItem(
                type = VideoEffectType.GAUSSIAN_BLUR,
                intensity = (params["strength"] ?: params["radius"] ?: 0.35f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("motionblur") -> VideoEffectItem(
                type = VideoEffectType.MOTION_BLUR,
                intensity = (params["tune"] ?: params["strength"] ?: 0.35f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("sharpen") -> VideoEffectItem(
                type = VideoEffectType.SHARPEN,
                intensity = (params["strength"] ?: params["amount"] ?: 0.4f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("vignette") -> VideoEffectItem(
                type = VideoEffectType.VIGNETTE,
                intensity = (params["strength"] ?: params["size"] ?: 0.45f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("glow") -> VideoEffectItem(
                type = VideoEffectType.GLOW,
                intensity = (params["radius"] ?: params["alpha"] ?: 0.4f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("vibrance") -> VideoEffectItem(
                type = VideoEffectType.VIBRANCE,
                intensity = (params["vibrance"] ?: params["strength"] ?: 0.35f).coerceIn(0.05f, 1f),
                order = order
            )
            idLower.contains("gamma") -> VideoEffectItem(
                type = VideoEffectType.GAMMA,
                intensity = (params["gamma"] ?: 0.35f).coerceIn(0.05f, 1f),
                order = order
            )
            else -> null
        }
    }

    private fun guessAspectRatio(w: Int, h: Int): AspectRatioOption {
        val ratio = w.toFloat() / h.coerceAtLeast(1).toFloat()
        return AspectRatioOption.entries.minByOrNull { abs(it.toFloatRatio() - ratio) }
            ?: AspectRatioOption.PORTRAIT_9_16
    }

    private fun parseColorHex(raw: String): Long? {
        val clean = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return when (clean.length) {
            6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
            8 -> clean.toLongOrNull(16)
            else -> null
        }
    }

    private fun safeUri(primary: String, fallback: String?): Uri? {
        val chosen = primary.ifBlank { fallback.orEmpty() }.trim()
        if (chosen.isBlank()) return null
        return runCatching {
            if (chosen.startsWith("content://") || chosen.startsWith("file://") || chosen.startsWith("amproj://")) {
                Uri.parse(chosen)
            } else {
                Uri.parse("file:///missing_media/${Uri.encode(chosen)}")
            }
        }.getOrNull()
    }

    private fun XmlPullParser.attr(name: String): String = getAttributeValue(null, name).orEmpty()
    private fun XmlPullParser.intAttr(name: String, fallback: Int): Int =
        getAttributeValue(null, name)?.toIntOrNull() ?: fallback
    private fun XmlPullParser.longAttr(name: String, fallback: Long): Long =
        getAttributeValue(null, name)?.toLongOrNull() ?: fallback
    private fun XmlPullParser.floatAttr(name: String, fallback: Float): Float =
        getAttributeValue(null, name)?.toFloatOrNull()?.takeIf { it.isFinite() } ?: fallback
}
