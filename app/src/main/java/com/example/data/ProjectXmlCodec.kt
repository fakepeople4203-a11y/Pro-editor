package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.BlendModeType
import com.example.model.ColorGradeState
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
import com.example.model.ExportSettings
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.MaskItem
import com.example.model.MaskKeyframe
import com.example.model.MaskShape
import com.example.model.MaskType
import com.example.model.MotionTrackData
import com.example.model.MotionTrackPoint
import com.example.model.ShapeKind
import com.example.model.SpeedRampPoint
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import java.io.File
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.io.StringWriter
import java.util.UUID

/**
 * Validated Pro Editor Project XML serializer and pull-parser (Schema v1).
 *
 * Security & robustness:
 * - Disables DTD processing and external entity resolution to prevent XXE attacks.
 * - Rejects malformed XML, unsupported schema versions, and missing root elements with clear errors.
 * - Validates and clamps numeric parameters (scale, opacity, Bezier handles, trim bounds, speed).
 *
 * Note: This is Pro Editor's own open XML project format for backup/transfer/inspection.
 * It is NOT a Premiere Pro / Final Cut binary project importer.
 */
object ProjectXmlCodec {

    const val SCHEMA_VERSION = 1
    private const val ROOT_TAG = "proEditorProject"

    fun exportToXml(record: LocalProjectRecord): String {
        val writer = StringWriter()
        val xs = Xml.newSerializer()
        xs.setOutput(writer)
        xs.startDocument("UTF-8", true)
        xs.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true)

        xs.startTag(null, ROOT_TAG)
        xs.attribute(null, "schemaVersion", SCHEMA_VERSION.toString())
        xs.attribute(null, "id", record.id)
        xs.attribute(null, "title", record.title)
        xs.attribute(null, "projectType", record.projectType)
        xs.attribute(null, "aspectRatio", record.aspectRatio)
        xs.attribute(null, "removeVideoAudio", record.removeVideoAudio.toString())
        xs.attribute(null, "watermarkEnabled", record.watermarkEnabled.toString())

        // Canvas
        xs.startTag(null, "canvas")
        xs.attribute(null, "width", record.customCanvas.width.toString())
        xs.attribute(null, "height", record.customCanvas.height.toString())
        xs.attribute(null, "enabled", record.customCanvas.enabled.toString())
        xs.endTag(null, "canvas")

        // Export Settings
        xs.startTag(null, "export")
        xs.attribute(null, "resolutionHeight", record.exportSettings.resolutionHeight.toString())
        xs.attribute(null, "fps", record.exportSettings.fps.toString())
        xs.attribute(null, "qualityPercent", record.exportSettings.qualityPercent.toString())
        xs.attribute(null, "format", record.exportSettings.format)
        xs.attribute(null, "includeWatermark", record.exportSettings.includeCreatorWatermark.toString())
        xs.attribute(null, "videoCodec", record.exportSettings.videoCodec)
        xs.attribute(null, "videoBitrateMbps", record.exportSettings.videoBitrateMbps.toString())
        xs.attribute(null, "audioBitrateKbps", record.exportSettings.audioBitrateKbps.toString())
        xs.endTag(null, "export")

        // Track metadata
        xs.startTag(null, "tracksMeta")
        xs.attribute(null, "videoVisible", record.tracksMeta.videoVisible.toString())
        xs.attribute(null, "videoLocked", record.tracksMeta.videoLocked.toString())
        xs.attribute(null, "overlayVisible", record.tracksMeta.overlayVisible.toString())
        xs.attribute(null, "overlayLocked", record.tracksMeta.overlayLocked.toString())
        xs.attribute(null, "audioVisible", record.tracksMeta.audioVisible.toString())
        xs.attribute(null, "audioLocked", record.tracksMeta.audioLocked.toString())
        xs.endTag(null, "tracksMeta")

        // Color grade
        val g = record.grade
        xs.startTag(null, "grade")
        xs.attribute(null, "presetName", g.presetName)
        xs.attribute(null, "brightness", g.brightness.toString())
        xs.attribute(null, "contrast", g.contrast.toString())
        xs.attribute(null, "saturation", g.saturation.toString())
        xs.attribute(null, "exposure", g.exposure.toString())
        xs.attribute(null, "highlights", g.highlights.toString())
        xs.attribute(null, "shadows", g.shadows.toString())
        xs.attribute(null, "temperature", g.temperature.toString())
        xs.attribute(null, "tint", g.tint.toString())
        xs.attribute(null, "redGain", g.redGain.toString())
        xs.attribute(null, "greenGain", g.greenGain.toString())
        xs.attribute(null, "blueGain", g.blueGain.toString())
        xs.attribute(null, "vignette", g.vignette.toString())
        xs.attribute(null, "sharpen", g.sharpen.toString())
        xs.attribute(null, "fade", g.fade.toString())
        xs.attribute(null, "grain", g.grain.toString())
        xs.attribute(null, "blurRadius", g.blurRadius.toString())
        xs.attribute(null, "vibrance", g.vibrance.toString())
        xs.attribute(null, "gamma", g.gamma.toString())
        xs.endTag(null, "grade")

        // Video clips
        xs.startTag(null, "clips")
        record.clips.forEach { c ->
            xs.startTag(null, "clip")
            xs.attribute(null, "id", c.id)
            xs.attribute(null, "uri", c.uri.toString())
            xs.attribute(null, "label", c.label)
            xs.attribute(null, "originalDurationMs", c.originalDurationMs.toString())
            xs.attribute(null, "trimStartMs", c.trimStartMs.toString())
            xs.attribute(null, "trimEndMs", c.trimEndMs.toString())
            xs.attribute(null, "startOffsetMs", c.startOffsetMs.toString())
            xs.attribute(null, "trackIndex", c.trackIndex.toString())
            xs.attribute(null, "speed", c.speed.toString())
            xs.attribute(null, "rotationDegrees", c.rotationDegrees.toString())
            xs.attribute(null, "cropScale", c.cropScale.toString())
            xs.attribute(null, "posX", c.posX.toString())
            xs.attribute(null, "posY", c.posY.toString())
            xs.attribute(null, "opacity", c.opacity.toString())
            xs.attribute(null, "anchorX", c.anchorX.toString())
            xs.attribute(null, "anchorY", c.anchorY.toString())
            xs.attribute(null, "flipHorizontal", c.flipHorizontal.toString())
            xs.attribute(null, "flipVertical", c.flipVertical.toString())
            xs.attribute(null, "zIndex", c.zIndex.toString())
            xs.attribute(null, "volume", c.volume.toString())
            xs.attribute(null, "muted", c.muted.toString())
            xs.attribute(null, "locked", c.locked.toString())
            xs.attribute(null, "reversed", c.reversed.toString())
            c.reversedUri?.let { xs.attribute(null, "reversedUri", it.toString()) }
            c.freezeFrameMs?.let { xs.attribute(null, "freezeFrameMs", it.toString()) }
            xs.attribute(null, "transition", c.transition.name)
            xs.attribute(null, "transitionDurationMs", c.transitionDurationMs.toString())
            xs.attribute(null, "maskShape", c.maskShape.name)
            xs.attribute(null, "chromaKeyEnabled", c.chromaKeyEnabled.toString())
            xs.attribute(null, "chromaKeyColorHex", c.chromaKeyColorHex.toString())
            xs.attribute(null, "chromaKeySimilarity", c.chromaKeySimilarity.toString())
            xs.attribute(null, "chromaKeySmoothness", c.chromaKeySmoothness.toString())

            if (c.masks.isNotEmpty()) {
                xs.startTag(null, "masks")
                c.masks.forEach { writeMaskXml(xs, it) }
                xs.endTag(null, "masks")
            }
            if (c.speedRamp.isNotEmpty()) {
                xs.startTag(null, "speedRamp")
                c.speedRamp.forEach { pt ->
                    xs.startTag(null, "rampPt")
                    xs.attribute(null, "progress", pt.progress.toString())
                    xs.attribute(null, "speed", pt.speed.toString())
                    xs.endTag(null, "rampPt")
                }
                xs.endTag(null, "speedRamp")
            }
            if (c.effects.isNotEmpty()) {
                xs.startTag(null, "effects")
                c.effects.forEach { fx ->
                    xs.startTag(null, "effect")
                    xs.attribute(null, "id", fx.id)
                    xs.attribute(null, "type", fx.type.name)
                    xs.attribute(null, "intensity", fx.intensity.toString())
                    xs.attribute(null, "enabled", fx.enabled.toString())
                    xs.attribute(null, "order", fx.order.toString())
                    xs.attribute(null, "paramHex", fx.paramHex.toString())
                    xs.endTag(null, "effect")
                }
                xs.endTag(null, "effects")
            }
            c.motionTrack?.let { mt ->
                xs.startTag(null, "motionTrack")
                xs.attribute(null, "id", mt.id)
                xs.attribute(null, "sourceClipId", mt.sourceClipId)
                xs.attribute(null, "targetX", mt.targetX.toString())
                xs.attribute(null, "targetY", mt.targetY.toString())
                xs.attribute(null, "patchRadiusPx", mt.patchRadiusPx.toString())
                mt.points.forEach { tp ->
                    xs.startTag(null, "trackPt")
                    xs.attribute(null, "timeMs", tp.timeMs.toString())
                    xs.attribute(null, "x", tp.x.toString())
                    xs.attribute(null, "y", tp.y.toString())
                    xs.attribute(null, "confidence", tp.confidence.toString())
                    xs.attribute(null, "isLost", tp.isLost.toString())
                    xs.endTag(null, "trackPt")
                }
                xs.endTag(null, "motionTrack")
            }
            xs.endTag(null, "clip")
        }
        xs.endTag(null, "clips")

        // Studio layers + keyframes
        xs.startTag(null, "layers")
        record.layers.forEach { l ->
            xs.startTag(null, "layer")
            xs.attribute(null, "id", l.id)
            xs.attribute(null, "name", l.name)
            xs.attribute(null, "type", l.type.name)
            xs.attribute(null, "zIndex", l.zIndex.toString())
            l.groupId?.let { xs.attribute(null, "groupId", it) }
            xs.attribute(null, "visible", l.visible.toString())
            xs.attribute(null, "locked", l.locked.toString())
            xs.attribute(null, "startMs", l.startMs.toString())
            xs.attribute(null, "endMs", l.endMs.toString())
            xs.attribute(null, "posX", l.posX.toString())
            xs.attribute(null, "posY", l.posY.toString())
            xs.attribute(null, "scale", l.scale.toString())
            xs.attribute(null, "rotationDegrees", l.rotationDegrees.toString())
            xs.attribute(null, "opacity", l.opacity.toString())
            xs.attribute(null, "anchorX", l.anchorX.toString())
            xs.attribute(null, "anchorY", l.anchorY.toString())
            xs.attribute(null, "flipHorizontal", l.flipHorizontal.toString())
            xs.attribute(null, "flipVertical", l.flipVertical.toString())
            xs.attribute(null, "blendMode", l.blendMode.name)
            xs.attribute(null, "maskShape", l.maskShape.name)
            l.imageUri?.let { xs.attribute(null, "imageUri", it.toString()) }
            xs.attribute(null, "stickerText", l.stickerText)
            xs.attribute(null, "shapeKind", l.shapeKind.name)
            xs.attribute(null, "widthFraction", l.widthFraction.toString())
            xs.attribute(null, "heightFraction", l.heightFraction.toString())
            xs.attribute(null, "colorHex", l.colorHex.toString())
            l.gradientEndHex?.let { xs.attribute(null, "gradientEndHex", it.toString()) }
            xs.attribute(null, "strokeColorHex", l.strokeColorHex.toString())
            xs.attribute(null, "strokeWidthDp", l.strokeWidthDp.toString())
            xs.attribute(null, "cornerRadiusDp", l.cornerRadiusDp.toString())
            xs.attribute(null, "shadowEnabled", l.shadowEnabled.toString())
            xs.attribute(null, "shadowOpacity", l.shadowOpacity.toString())
            xs.attribute(null, "shadowBlurRadius", l.shadowBlurRadius.toString())
            xs.attribute(null, "shadowOffsetY", l.shadowOffsetY.toString())
            xs.attribute(null, "glowEnabled", l.glowEnabled.toString())
            xs.attribute(null, "text", l.text)
            xs.attribute(null, "font", l.font.name)
            l.customFontPath?.let { xs.attribute(null, "customFontPath", it) }
            xs.attribute(null, "fontSizeSp", l.fontSizeSp.toString())
            xs.attribute(null, "fontWeightBold", l.fontWeightBold.toString())
            xs.attribute(null, "letterSpacingEm", l.letterSpacingEm.toString())
            xs.attribute(null, "lineHeightMultiplier", l.lineHeightMultiplier.toString())
            xs.attribute(null, "textAlign", l.textAlign.name)
            xs.attribute(null, "textDirection", l.textDirection.name)
            xs.attribute(null, "outlineEnabled", l.outlineEnabled.toString())
            xs.attribute(null, "backgroundPill", l.backgroundPill.toString())
            xs.attribute(null, "backgroundColorHex", l.backgroundColorHex.toString())
            xs.attribute(null, "backgroundOpacity", l.backgroundOpacity.toString())
            xs.attribute(null, "animation", l.animation.name)
            xs.attribute(null, "inAnimation", l.inAnimation.name)
            xs.attribute(null, "inDurationMs", l.inDurationMs.toString())
            xs.attribute(null, "outAnimation", l.outAnimation.name)
            xs.attribute(null, "outDurationMs", l.outDurationMs.toString())
            xs.attribute(null, "loopAnimation", l.loopAnimation.name)
            xs.attribute(null, "loopSpeed", l.loopSpeed.toString())
            xs.attribute(null, "animationDelayMs", l.animationDelayMs.toString())
            xs.attribute(null, "isRtl", l.isRtl.toString())

            l.keyframes.forEach { kf ->
                xs.startTag(null, "keyframe")
                xs.attribute(null, "id", kf.id)
                xs.attribute(null, "timeMs", kf.timeMs.toString())
                xs.attribute(null, "posX", kf.posX.toString())
                xs.attribute(null, "posY", kf.posY.toString())
                xs.attribute(null, "scale", kf.scale.toString())
                xs.attribute(null, "rotationDegrees", kf.rotationDegrees.toString())
                xs.attribute(null, "opacity", kf.opacity.toString())
                xs.attribute(null, "easing", kf.easing.name)
                xs.attribute(null, "bezierX1", kf.bezierX1.toString())
                xs.attribute(null, "bezierY1", kf.bezierY1.toString())
                xs.attribute(null, "bezierX2", kf.bezierX2.toString())
                xs.attribute(null, "bezierY2", kf.bezierY2.toString())
                xs.endTag(null, "keyframe")
            }
            if (l.masks.isNotEmpty()) {
                xs.startTag(null, "masks")
                l.masks.forEach { writeMaskXml(xs, it) }
                xs.endTag(null, "masks")
            }
            xs.endTag(null, "layer")
        }
        xs.endTag(null, "layers")

        // Audio tracks
        xs.startTag(null, "audioTracks")
        record.audioTracks.forEach { a ->
            xs.startTag(null, "audio")
            xs.attribute(null, "id", a.id)
            xs.attribute(null, "title", a.title)
            a.uri?.let { xs.attribute(null, "uri", it.toString()) }
            xs.attribute(null, "durationMs", a.durationMs.toString())
            xs.attribute(null, "trimStartMs", a.trimStartMs.toString())
            xs.attribute(null, "trimEndMs", a.trimEndMs.toString())
            xs.attribute(null, "startOffsetMs", a.startOffsetMs.toString())
            xs.attribute(null, "speed", a.speed.toString())
            xs.attribute(null, "volume", a.volume.toString())
            xs.attribute(null, "muted", a.muted.toString())
            xs.attribute(null, "locked", a.locked.toString())
            xs.attribute(null, "trackIndex", a.trackIndex.toString())
            xs.attribute(null, "fadeInMs", a.fadeInMs.toString())
            xs.attribute(null, "fadeOutMs", a.fadeOutMs.toString())
            xs.attribute(null, "isVoiceOver", a.isVoiceOver.toString())
            xs.endTag(null, "audio")
        }
        xs.endTag(null, "audioTracks")

        xs.endTag(null, ROOT_TAG)
        xs.endDocument()
        return writer.toString()
    }

    /**
     * Unified XML analyzer and importer. Supports:
     * 1. Pro Editor native `<proEditorProject>` XML (Schema v1)
     * 2. Compatible Alight Motion `<scene>` XML (reconstructs separate layers + compatibility report)
     * Preserves the verbatim original XML inside [XmlImportBundle.originalXml].
     */
    fun analyzeAndImportXml(xmlText: String): Result<XmlImportBundle> {
        if (xmlText.isBlank()) {
            return Result.failure(IllegalArgumentException("XML file is empty."))
        }
        if (xmlText.contains("<!DOCTYPE", ignoreCase = true) || xmlText.contains("<!ENTITY", ignoreCase = true)) {
            return Result.failure(SecurityException("XML DTD/entity declarations are rejected for security."))
        }
        if (AlightMotionXmlParser.isAlightMotionXml(xmlText)) {
            return AlightMotionXmlParser.parse(xmlText)
        }
        val native = importFromXml(xmlText).getOrElse { return Result.failure(it) }
        val report = XmlCompatibilityReport(
            sourceFormat = "Pro Editor Native XML",
            sourceVersion = "v$SCHEMA_VERSION",
            sceneSummary = "${native.customCanvas.width}×${native.customCanvas.height} • ${native.exportSettings.fps} FPS • ${native.aspectRatio}",
            isNativeFormat = true,
            importedLayerNames = buildList {
                native.clips.forEach { add("Video: ${it.label}") }
                native.layers.forEach { add("${it.type.label}: ${it.name}") }
                native.audioTracks.forEach { add("Audio: ${it.title}") }
            },
            importedVideoCount = native.clips.size,
            importedAudioCount = native.audioTracks.size,
            importedTextCount = native.layers.count { it.type == LayerType.TEXT },
            importedImageCount = native.layers.count { it.type == LayerType.IMAGE || it.type == LayerType.VIDEO_PIP },
            importedShapeCount = native.layers.count { it.type == LayerType.SHAPE || it.type == LayerType.STICKER },
            importedKeyframeCount = native.layers.sumOf { it.keyframes.size },
            importedProperties = listOf("Full Timeline", "Transforms & Keyframes", "Color Grade", "Text Styles & Animations", "Masks & Audio Sync")
        )
        return Result.success(XmlImportBundle(project = native, report = report, originalXml = xmlText))
    }

    fun importFromXml(xmlText: String): Result<LocalProjectRecord> {
        if (xmlText.isBlank()) {
            return Result.failure(IllegalArgumentException("XML file is empty."))
        }
        if (xmlText.contains("<!DOCTYPE", ignoreCase = true) || xmlText.contains("<!ENTITY", ignoreCase = true)) {
            return Result.failure(SecurityException("XML DTD/entity declarations are rejected for security."))
        }
        val detectedExternalFormat = detectUnsupportedExternalXmlFormat(xmlText)
        if (detectedExternalFormat != null) {
            return Result.failure(
                IllegalArgumentException(
                    "Detected $detectedExternalFormat XML. Pro Editor currently imports <proEditorProject> XML (schema v$SCHEMA_VERSION) and compatible Alight Motion <scene> XMLs via XML Import."
                )
            )
        }

        return try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlText))

            var sawRoot = false
            var projectId = "local_${UUID.randomUUID()}"
            var title = "Imported Project"
            var projectType = "VIDEO"
            var aspectRatio = AspectRatioOption.PORTRAIT_9_16.label
            var removeVideoAudio = false
            var watermarkEnabled = true
            var canvas = CustomCanvasSize()
            var exportSettings = ExportSettings()
            var tracksMeta = TracksMeta()
            var grade = ColorGradeState()
            val clips = mutableListOf<VideoClipItem>()
            val layers = mutableListOf<StudioLayer>()
            val audioTracks = mutableListOf<AudioTrackLayer>()

            var pendingClip: VideoClipItem? = null
            var pendingClipMasks = mutableListOf<MaskItem>()
            var pendingSpeedRamp = mutableListOf<SpeedRampPoint>()
            var pendingEffects = mutableListOf<VideoEffectItem>()
            var pendingMotionTrack: MotionTrackData? = null
            var pendingTrackPoints = mutableListOf<MotionTrackPoint>()

            var pendingLayer: StudioLayer? = null
            var pendingKeyframes = mutableListOf<LayerKeyframe>()
            var pendingLayerMasks = mutableListOf<MaskItem>()

            var pendingMask: MaskItem? = null
            var pendingMaskKeyframes = mutableListOf<MaskKeyframe>()
            var insideClip = false
            var insideLayer = false

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            ROOT_TAG -> {
                                sawRoot = true
                                val ver = parser.intAttr("schemaVersion", SCHEMA_VERSION)
                                if (ver !in 1..SCHEMA_VERSION) {
                                    return Result.failure(
                                        IllegalArgumentException("Unsupported Pro Editor XML schema version: $ver")
                                    )
                                }
                                projectId = parser.strAttr("id").ifBlank { projectId }.take(80)
                                title = parser.strAttr("title").ifBlank { "Imported Project" }.take(100)
                                projectType = if (parser.strAttr("projectType") == "PHOTO") "PHOTO" else "VIDEO"
                                val ar = parser.strAttr("aspectRatio")
                                aspectRatio = if (AspectRatioOption.entries.any { it.label == ar }) ar else AspectRatioOption.PORTRAIT_9_16.label
                                removeVideoAudio = parser.boolAttr("removeVideoAudio", false)
                                watermarkEnabled = parser.boolAttr("watermarkEnabled", true)
                            }
                            "canvas" -> {
                                canvas = CustomCanvasSize(
                                    width = parser.intAttr("width", 1080).coerceIn(240, 3840),
                                    height = parser.intAttr("height", 1920).coerceIn(240, 3840),
                                    enabled = parser.boolAttr("enabled", false)
                                )
                            }
                            "export" -> {
                                exportSettings = ExportSettings(
                                    resolutionHeight = parser.intAttr("resolutionHeight", 1080).coerceIn(720, 2160),
                                    fps = parser.intAttr("fps", 30).coerceIn(24, 60),
                                    qualityPercent = parser.intAttr("qualityPercent", 85).coerceIn(50, 100),
                                    format = parser.strAttr("format").ifBlank { "MP4" },
                                    includeCreatorWatermark = parser.boolAttr("includeWatermark", watermarkEnabled),
                                    videoCodec = parser.strAttr("videoCodec").let { if (it == "H265") "H265" else "H264" },
                                    videoBitrateMbps = parser.intAttr("videoBitrateMbps", 8).coerceIn(2, 30),
                                    audioBitrateKbps = parser.intAttr("audioBitrateKbps", 128).coerceIn(64, 256)
                                )
                            }
                            "tracksMeta" -> {
                                tracksMeta = TracksMeta(
                                    videoVisible = parser.boolAttr("videoVisible", true),
                                    videoLocked = parser.boolAttr("videoLocked", false),
                                    overlayVisible = parser.boolAttr("overlayVisible", true),
                                    overlayLocked = parser.boolAttr("overlayLocked", false),
                                    audioVisible = parser.boolAttr("audioVisible", true),
                                    audioLocked = parser.boolAttr("audioLocked", false)
                                )
                            }
                            "grade" -> {
                                grade = ColorGradeState(
                                    presetName = parser.strAttr("presetName").ifBlank { "Natural" }.take(48),
                                    brightness = parser.floatAttr("brightness", 0f).coerceIn(-1f, 1f),
                                    contrast = parser.floatAttr("contrast", 1f).coerceIn(0.2f, 2.2f),
                                    saturation = parser.floatAttr("saturation", 1f).coerceIn(0f, 2f),
                                    exposure = parser.floatAttr("exposure", 0f).coerceIn(-1f, 1f),
                                    highlights = parser.floatAttr("highlights", 0f).coerceIn(-1f, 1f),
                                    shadows = parser.floatAttr("shadows", 0f).coerceIn(-1f, 1f),
                                    temperature = parser.floatAttr("temperature", 0f).coerceIn(-1f, 1f),
                                    tint = parser.floatAttr("tint", 0f).coerceIn(-1f, 1f),
                                    redGain = parser.floatAttr("redGain", 1f).coerceIn(0.4f, 1.8f),
                                    greenGain = parser.floatAttr("greenGain", 1f).coerceIn(0.4f, 1.8f),
                                    blueGain = parser.floatAttr("blueGain", 1f).coerceIn(0.4f, 1.8f),
                                    vignette = parser.floatAttr("vignette", 0f).coerceIn(0f, 1f),
                                    sharpen = parser.floatAttr("sharpen", 0f).coerceIn(0f, 1f),
                                    fade = parser.floatAttr("fade", 0f).coerceIn(0f, 1f),
                                    grain = parser.floatAttr("grain", 0f).coerceIn(0f, 1f),
                                    blurRadius = parser.floatAttr("blurRadius", 0f).coerceIn(0f, 25f),
                                    vibrance = parser.floatAttr("vibrance", 0f).coerceIn(-1f, 1f),
                                    gamma = parser.floatAttr("gamma", 1f).coerceIn(0.4f, 2.2f)
                                )
                            }
                            "clip" -> {
                                val uriStr = parser.strAttr("uri")
                                if (uriStr.isNotBlank()) {
                                    insideClip = true
                                    pendingClipMasks = mutableListOf()
                                    pendingSpeedRamp = mutableListOf()
                                    pendingEffects = mutableListOf()
                                    pendingMotionTrack = null
                                    pendingTrackPoints = mutableListOf()
                                    val orig = parser.longAttr("originalDurationMs", 10_000L).coerceAtLeast(300L)
                                    val ts = parser.longAttr("trimStartMs", 0L).coerceIn(0L, orig - 300L)
                                    val te = parser.longAttr("trimEndMs", orig).coerceIn(ts + 300L, orig)
                                    pendingClip = VideoClipItem(
                                        id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                        uri = Uri.parse(uriStr),
                                        label = parser.strAttr("label").ifBlank { "Clip ${clips.size + 1}" }.take(60),
                                        originalDurationMs = orig,
                                        trimStartMs = ts,
                                        trimEndMs = te,
                                        startOffsetMs = parser.longAttr("startOffsetMs", 0L).coerceAtLeast(0L),
                                        trackIndex = parser.intAttr("trackIndex", 0).coerceAtLeast(0),
                                        speed = parser.floatAttr("speed", 1f).coerceIn(0.25f, 4f),
                                        rotationDegrees = parser.intAttr("rotationDegrees", 0) % 360,
                                        cropScale = parser.floatAttr("cropScale", 1f).coerceIn(0.25f, 3f),
                                        posX = parser.floatAttr("posX", 0.5f).coerceIn(-0.5f, 1.5f),
                                        posY = parser.floatAttr("posY", 0.5f).coerceIn(-0.5f, 1.5f),
                                        opacity = parser.floatAttr("opacity", 1f).coerceIn(0f, 1f),
                                        anchorX = parser.floatAttr("anchorX", 0.5f).coerceIn(0f, 1f),
                                        anchorY = parser.floatAttr("anchorY", 0.5f).coerceIn(0f, 1f),
                                        flipHorizontal = parser.boolAttr("flipHorizontal", false),
                                        flipVertical = parser.boolAttr("flipVertical", false),
                                        zIndex = parser.intAttr("zIndex", 0),
                                        volume = parser.floatAttr("volume", 1f).coerceIn(0f, 1f),
                                        muted = parser.boolAttr("muted", false),
                                        locked = parser.boolAttr("locked", false),
                                        reversed = parser.boolAttr("reversed", false),
                                        reversedUri = parser.strAttr("reversedUri").takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                                        freezeFrameMs = parser.optLongAttr("freezeFrameMs"),
                                        transition = enumOrDefault(parser.strAttr("transition"), TransitionStyle.NONE),
                                        transitionDurationMs = parser.longAttr("transitionDurationMs", 450L).coerceIn(150L, 2000L),
                                        maskShape = enumOrDefault(parser.strAttr("maskShape"), MaskShape.NONE),
                                        chromaKeyEnabled = parser.boolAttr("chromaKeyEnabled", false),
                                        chromaKeyColorHex = parser.longAttr("chromaKeyColorHex", 0xFF00D146),
                                        chromaKeySimilarity = parser.floatAttr("chromaKeySimilarity", 0.28f).coerceIn(0.01f, 0.85f),
                                        chromaKeySmoothness = parser.floatAttr("chromaKeySmoothness", 0.12f).coerceIn(0.01f, 0.45f)
                                    )
                                }
                            }
                            "mask" -> {
                                pendingMaskKeyframes = mutableListOf()
                                val rawPts = parser.strAttr("points")
                                val pts = if (rawPts.isNotBlank()) {
                                    rawPts.split(";").mapNotNull { pair ->
                                        val parts = pair.split(",")
                                        if (parts.size == 2) {
                                            val px = parts[0].toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
                                            val py = parts[1].toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
                                            if (px != null && py != null) px to py else null
                                        } else null
                                    }
                                } else emptyList()
                                pendingMask = MaskItem(
                                    id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                    type = enumOrDefault(parser.strAttr("type"), MaskType.RECTANGLE),
                                    centerX = parser.floatAttr("centerX", 0.5f).coerceIn(0f, 1f),
                                    centerY = parser.floatAttr("centerY", 0.5f).coerceIn(0f, 1f),
                                    width = parser.floatAttr("width", 0.55f).coerceIn(0.05f, 1.5f),
                                    height = parser.floatAttr("height", 0.45f).coerceIn(0.05f, 1.5f),
                                    feather = parser.floatAttr("feather", 0.08f).coerceIn(0f, 0.5f),
                                    opacity = parser.floatAttr("opacity", 1f).coerceIn(0f, 1f),
                                    inverted = parser.boolAttr("inverted", false),
                                    points = pts
                                )
                            }
                            "maskKf" -> {
                                pendingMaskKeyframes.add(
                                    MaskKeyframe(
                                        id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                        timeMs = parser.longAttr("timeMs", 0L).coerceAtLeast(0L),
                                        centerX = parser.floatAttr("centerX", 0.5f).coerceIn(0f, 1f),
                                        centerY = parser.floatAttr("centerY", 0.5f).coerceIn(0f, 1f),
                                        width = parser.floatAttr("width", 0.5f).coerceIn(0.05f, 1.5f),
                                        height = parser.floatAttr("height", 0.45f).coerceIn(0.05f, 1.5f),
                                        opacity = parser.floatAttr("opacity", 1f).coerceIn(0f, 1f)
                                    )
                                )
                            }
                            "rampPt" -> {
                                pendingSpeedRamp.add(
                                    SpeedRampPoint(
                                        progress = parser.floatAttr("progress", 0f).coerceIn(0f, 1f),
                                        speed = parser.floatAttr("speed", 1f).coerceIn(0.25f, 4f)
                                    )
                                )
                            }
                            "effect" -> {
                                val fxType = runCatching { VideoEffectType.valueOf(parser.strAttr("type")) }.getOrNull()
                                if (fxType != null) {
                                    pendingEffects.add(
                                        VideoEffectItem(
                                            id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                            type = fxType,
                                            intensity = parser.floatAttr("intensity", 0.5f).coerceIn(0f, 1f),
                                            enabled = parser.boolAttr("enabled", true),
                                            order = parser.intAttr("order", pendingEffects.size),
                                            paramHex = parser.longAttr("paramHex", 0xFFD58B72)
                                        )
                                    )
                                }
                            }
                            "motionTrack" -> {
                                val srcId = parser.strAttr("sourceClipId")
                                if (srcId.isNotBlank()) {
                                    pendingTrackPoints = mutableListOf()
                                    pendingMotionTrack = MotionTrackData(
                                        id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                        sourceClipId = srcId,
                                        targetX = parser.floatAttr("targetX", 0.5f).coerceIn(0f, 1f),
                                        targetY = parser.floatAttr("targetY", 0.5f).coerceIn(0f, 1f),
                                        patchRadiusPx = parser.intAttr("patchRadiusPx", 10).coerceIn(4, 24)
                                    )
                                }
                            }
                            "trackPt" -> {
                                pendingTrackPoints.add(
                                    MotionTrackPoint(
                                        timeMs = parser.longAttr("timeMs", 0L).coerceAtLeast(0L),
                                        x = parser.floatAttr("x", 0.5f).coerceIn(0f, 1f),
                                        y = parser.floatAttr("y", 0.5f).coerceIn(0f, 1f),
                                        confidence = parser.floatAttr("confidence", 0f).coerceIn(0f, 1f),
                                        isLost = parser.boolAttr("isLost", false)
                                    )
                                )
                            }
                            "layer" -> {
                                insideLayer = true
                                pendingKeyframes = mutableListOf()
                                pendingLayerMasks = mutableListOf()
                                val sMs = parser.longAttr("startMs", 0L).coerceAtLeast(0L)
                                val eMs = parser.longAttr("endMs", sMs + 6_000L).coerceAtLeast(sMs + 250L)
                                pendingLayer = StudioLayer(
                                    id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                    name = parser.strAttr("name").ifBlank { "Layer ${layers.size + 1}" }.take(60),
                                    type = enumOrDefault(parser.strAttr("type"), LayerType.TEXT),
                                    zIndex = parser.intAttr("zIndex", layers.size),
                                    groupId = parser.strAttr("groupId").takeIf { it.isNotBlank() },
                                    visible = parser.boolAttr("visible", true),
                                    locked = parser.boolAttr("locked", false),
                                    startMs = sMs,
                                    endMs = eMs,
                                    posX = parser.floatAttr("posX", 0.5f).coerceIn(-0.5f, 1.5f),
                                    posY = parser.floatAttr("posY", 0.5f).coerceIn(-0.5f, 1.5f),
                                    scale = parser.floatAttr("scale", 1f).coerceIn(0.1f, 6f),
                                    rotationDegrees = parser.floatAttr("rotationDegrees", 0f) % 360f,
                                    opacity = parser.floatAttr("opacity", 1f).coerceIn(0f, 1f),
                                    anchorX = parser.floatAttr("anchorX", 0.5f).coerceIn(0f, 1f),
                                    anchorY = parser.floatAttr("anchorY", 0.5f).coerceIn(0f, 1f),
                                    flipHorizontal = parser.boolAttr("flipHorizontal", false),
                                    flipVertical = parser.boolAttr("flipVertical", false),
                                    blendMode = enumOrDefault(parser.strAttr("blendMode"), BlendModeType.NORMAL),
                                    maskShape = enumOrDefault(parser.strAttr("maskShape"), MaskShape.NONE),
                                    imageUri = parser.strAttr("imageUri").takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                                    stickerText = parser.strAttr("stickerText"),
                                    shapeKind = enumOrDefault(parser.strAttr("shapeKind"), ShapeKind.ROUNDED_RECT),
                                    widthFraction = parser.floatAttr("widthFraction", 0.36f).coerceIn(0.05f, 1.5f),
                                    heightFraction = parser.floatAttr("heightFraction", 0.2f).coerceIn(0.02f, 1.5f),
                                    colorHex = parser.longAttr("colorHex", 0xFFFFFFFF),
                                    gradientEndHex = parser.optLongAttr("gradientEndHex"),
                                    strokeColorHex = parser.longAttr("strokeColorHex", 0xFF07080D),
                                    strokeWidthDp = parser.floatAttr("strokeWidthDp", 0f).coerceIn(0f, 20f),
                                    cornerRadiusDp = parser.floatAttr("cornerRadiusDp", 14f).coerceIn(0f, 80f),
                                    shadowEnabled = parser.boolAttr("shadowEnabled", true),
                                    shadowOpacity = parser.floatAttr("shadowOpacity", 0.76f).coerceIn(0f, 1f),
                                    shadowBlurRadius = parser.floatAttr("shadowBlurRadius", 12f).coerceIn(0f, 40f),
                                    shadowOffsetY = parser.floatAttr("shadowOffsetY", 5f).coerceIn(-24f, 24f),
                                    glowEnabled = parser.boolAttr("glowEnabled", false),
                                    text = parser.strAttr("text"),
                                    font = enumOrDefault(parser.strAttr("font"), TextScriptFont.DISPLAY),
                                    customFontPath = parser.strAttr("customFontPath").takeIf { it.isNotBlank() },
                                    fontSizeSp = parser.floatAttr("fontSizeSp", 26f).coerceIn(8f, 96f),
                                    fontWeightBold = parser.boolAttr("fontWeightBold", true),
                                    letterSpacingEm = parser.floatAttr("letterSpacingEm", 0f).coerceIn(-0.1f, 0.8f),
                                    lineHeightMultiplier = parser.floatAttr("lineHeightMultiplier", 1.2f).coerceIn(0.8f, 2.5f),
                                    textAlign = enumOrDefault(parser.strAttr("textAlign"), StudioTextAlign.CENTER),
                                    textDirection = enumOrDefault(parser.strAttr("textDirection"), TextDirectionMode.AUTO),
                                    outlineEnabled = parser.boolAttr("outlineEnabled", true),
                                    backgroundPill = parser.boolAttr("backgroundPill", false),
                                    backgroundColorHex = parser.longAttr("backgroundColorHex", 0xFF171717),
                                    backgroundOpacity = parser.floatAttr("backgroundOpacity", 0.76f).coerceIn(0f, 1f),
                                    animation = enumOrDefault(parser.strAttr("animation"), TextAnimationStyle.FADE),
                                    inAnimation = enumOrDefault(parser.strAttr("inAnimation"), TextInAnimation.NONE),
                                    inDurationMs = parser.longAttr("inDurationMs", 500L).coerceIn(100L, 4000L),
                                    outAnimation = enumOrDefault(parser.strAttr("outAnimation"), TextOutAnimation.NONE),
                                    outDurationMs = parser.longAttr("outDurationMs", 500L).coerceIn(100L, 4000L),
                                    loopAnimation = enumOrDefault(parser.strAttr("loopAnimation"), TextLoopAnimation.NONE),
                                    loopSpeed = parser.floatAttr("loopSpeed", 1f).coerceIn(0.25f, 3f),
                                    animationDelayMs = parser.longAttr("animationDelayMs", 0L).coerceIn(0L, 5000L),
                                    isRtl = parser.boolAttr("isRtl", false)
                                )
                            }
                            "keyframe" -> {
                                pendingKeyframes.add(
                                    LayerKeyframe(
                                        id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                        timeMs = parser.longAttr("timeMs", 0L).coerceAtLeast(0L),
                                        posX = parser.floatAttr("posX", 0.5f).coerceIn(-0.5f, 1.5f),
                                        posY = parser.floatAttr("posY", 0.5f).coerceIn(-0.5f, 1.5f),
                                        scale = parser.floatAttr("scale", 1f).coerceIn(0.1f, 6f),
                                        rotationDegrees = parser.floatAttr("rotationDegrees", 0f) % 360f,
                                        opacity = parser.floatAttr("opacity", 1f).coerceIn(0f, 1f),
                                        easing = enumOrDefault(parser.strAttr("easing"), EasingType.EASE_IN_OUT),
                                        bezierX1 = parser.floatAttr("bezierX1", 0.42f).coerceIn(0f, 1f),
                                        bezierY1 = parser.floatAttr("bezierY1", 0f).coerceIn(-0.4f, 1.4f),
                                        bezierX2 = parser.floatAttr("bezierX2", 0.58f).coerceIn(0f, 1f),
                                        bezierY2 = parser.floatAttr("bezierY2", 1f).coerceIn(-0.4f, 1.4f)
                                    )
                                )
                            }
                            "audio" -> {
                                val dur = parser.longAttr("durationMs", 8_000L).coerceAtLeast(250L)
                                val ts = parser.longAttr("trimStartMs", 0L).coerceIn(0L, dur - 250L)
                                val te = parser.longAttr("trimEndMs", dur).coerceIn(ts + 250L, dur)
                                audioTracks.add(
                                    AudioTrackLayer(
                                        id = parser.strAttr("id").ifBlank { UUID.randomUUID().toString() },
                                        title = parser.strAttr("title").ifBlank { "Audio Track" }.take(60),
                                        uri = parser.strAttr("uri").takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                                        durationMs = dur,
                                        trimStartMs = ts,
                                        trimEndMs = te,
                                        startOffsetMs = parser.longAttr("startOffsetMs", 0L).coerceAtLeast(0L),
                                        speed = parser.floatAttr("speed", 1f).coerceIn(0.5f, 2f),
                                        volume = parser.floatAttr("volume", 0.9f).coerceIn(0f, 1f),
                                        muted = parser.boolAttr("muted", false),
                                        locked = parser.boolAttr("locked", false),
                                        trackIndex = parser.intAttr("trackIndex", 0).coerceAtLeast(0),
                                        fadeInMs = parser.longAttr("fadeInMs", 500L).coerceAtLeast(0L),
                                        fadeOutMs = parser.longAttr("fadeOutMs", 500L).coerceAtLeast(0L),
                                        isVoiceOver = parser.boolAttr("isVoiceOver", false)
                                    )
                                )
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "mask" -> {
                                pendingMask?.let { m ->
                                    val finalized = m.copy(keyframes = pendingMaskKeyframes.sortedBy { it.timeMs })
                                    if (insideLayer) pendingLayerMasks.add(finalized)
                                    else if (insideClip) pendingClipMasks.add(finalized)
                                }
                                pendingMask = null
                                pendingMaskKeyframes = mutableListOf()
                            }
                            "motionTrack" -> {
                                pendingMotionTrack = pendingMotionTrack?.copy(points = pendingTrackPoints.sortedBy { it.timeMs })
                                pendingTrackPoints = mutableListOf()
                            }
                            "clip" -> {
                                pendingClip?.let { c ->
                                    clips.add(
                                        c.copy(
                                            masks = pendingClipMasks.toList(),
                                            speedRamp = pendingSpeedRamp.sortedBy { it.progress },
                                            effects = pendingEffects.sortedBy { it.order },
                                            motionTrack = pendingMotionTrack
                                        )
                                    )
                                }
                                pendingClip = null
                                pendingClipMasks = mutableListOf()
                                pendingSpeedRamp = mutableListOf()
                                pendingEffects = mutableListOf()
                                pendingMotionTrack = null
                                pendingTrackPoints = mutableListOf()
                                insideClip = false
                            }
                            "layer" -> {
                                pendingLayer?.let { l ->
                                    layers.add(
                                        l.copy(
                                            keyframes = pendingKeyframes.sortedBy { it.timeMs },
                                            masks = pendingLayerMasks.toList()
                                        )
                                    )
                                }
                                pendingLayer = null
                                pendingKeyframes = mutableListOf()
                                pendingLayerMasks = mutableListOf()
                                insideLayer = false
                            }
                        }
                    }
                }
                event = parser.next()
            }

            if (!sawRoot) {
                return Result.failure(IllegalArgumentException("Invalid XML: missing <$ROOT_TAG> root element."))
            }

            val totalDur = maxOf(
                clips.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L,
                layers.maxOfOrNull { it.endMs } ?: 0L,
                audioTracks.maxOfOrNull { it.startOffsetMs + it.trimmedDurationMs } ?: 0L
            )
            Result.success(
                LocalProjectRecord(
                    id = projectId,
                    title = title,
                    projectType = projectType,
                    aspectRatio = aspectRatio,
                    durationMs = totalDur,
                    clipCount = clips.size.toLong(),
                    mediaUri = clips.firstOrNull()?.uri?.toString().orEmpty(),
                    adjustmentsSummary = grade.summary(),
                    watermarkEnabled = watermarkEnabled,
                    clips = clips,
                    grade = grade,
                    layers = layers,
                    audioTracks = audioTracks,
                    tracksMeta = tracksMeta,
                    customCanvas = canvas,
                    removeVideoAudio = removeVideoAudio,
                    exportSettings = exportSettings
                )
            )
        } catch (e: XmlPullParserException) {
            Result.failure(IllegalArgumentException("Malformed XML project file: ${e.message}", e))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Unable to import XML: ${e.localizedMessage ?: e.javaClass.simpleName}", e))
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T {
        if (raw.isBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    private fun XmlPullParser.strAttr(name: String): String = getAttributeValue(null, name).orEmpty()

    private fun XmlPullParser.intAttr(name: String, fallback: Int): Int =
        getAttributeValue(null, name)?.toIntOrNull() ?: fallback

    private fun XmlPullParser.longAttr(name: String, fallback: Long): Long =
        getAttributeValue(null, name)?.toLongOrNull() ?: fallback

    private fun XmlPullParser.optLongAttr(name: String): Long? =
        getAttributeValue(null, name)?.toLongOrNull()

    private fun XmlPullParser.floatAttr(name: String, fallback: Float): Float =
        getAttributeValue(null, name)?.toFloatOrNull()?.takeIf { it.isFinite() } ?: fallback

    private fun XmlPullParser.boolAttr(name: String, fallback: Boolean): Boolean =
        when (getAttributeValue(null, name)?.lowercase()) {
            "true" -> true
            "false" -> false
            else -> fallback
        }

    private fun writeMaskXml(xs: org.xmlpull.v1.XmlSerializer, m: MaskItem) {
        xs.startTag(null, "mask")
        xs.attribute(null, "id", m.id)
        xs.attribute(null, "type", m.type.name)
        xs.attribute(null, "centerX", m.centerX.toString())
        xs.attribute(null, "centerY", m.centerY.toString())
        xs.attribute(null, "width", m.width.toString())
        xs.attribute(null, "height", m.height.toString())
        xs.attribute(null, "feather", m.feather.toString())
        xs.attribute(null, "opacity", m.opacity.toString())
        xs.attribute(null, "inverted", m.inverted.toString())
        if (m.points.isNotEmpty()) {
            val encodedPts = m.points.joinToString(";") { (px, py) -> "$px,$py" }
            xs.attribute(null, "points", encodedPts)
        }
        m.keyframes.forEach { k ->
            xs.startTag(null, "maskKf")
            xs.attribute(null, "id", k.id)
            xs.attribute(null, "timeMs", k.timeMs.toString())
            xs.attribute(null, "centerX", k.centerX.toString())
            xs.attribute(null, "centerY", k.centerY.toString())
            xs.attribute(null, "width", k.width.toString())
            xs.attribute(null, "height", k.height.toString())
            xs.attribute(null, "opacity", k.opacity.toString())
            xs.endTag(null, "maskKf")
        }
        xs.endTag(null, "mask")
    }

    /**
     * Detects common third-party XML formats so we can return an honest, helpful error
     * instead of a generic "missing root element" message.
     */
    fun detectUnsupportedExternalXmlFormat(xmlText: String): String? {
        val sample = xmlText.take(2048)
        return when {
            sample.contains("<scene", ignoreCase = true) && sample.contains("amver", ignoreCase = true) -> "Alight Motion"
            sample.contains("<xmeml", ignoreCase = true) -> "Premiere Pro / Final Cut 7 (xmeml)"
            sample.contains("<fcpxml", ignoreCase = true) -> "Final Cut Pro (fcpxml)"
            sample.contains("<mlt", ignoreCase = true) -> "MLT / Shotcut"
            else -> null
        }
    }

    enum class MissingMediaKind(val label: String) {
        VIDEO_CLIP("Video Clip"),
        AUDIO_TRACK("Audio Track"),
        LAYER_IMAGE("Image / PiP"),
        CUSTOM_FONT("Custom Font")
    }

    data class MissingMediaItem(
        val kind: MissingMediaKind,
        val targetId: String,
        val label: String,
        val originalRef: String
    )

    /**
     * Properly validates accessibility of video clips, audio tracks, image/PiP layers,
     * and custom font files referenced inside an imported XML project.
     */
    fun inspectMissingMedia(record: LocalProjectRecord, context: Context): List<MissingMediaItem> {
        val missing = mutableListOf<MissingMediaItem>()
        record.clips.forEach { clip ->
            if (!isUriReadable(context, clip.uri)) {
                missing.add(MissingMediaItem(MissingMediaKind.VIDEO_CLIP, clip.id, clip.label, clip.uri.toString()))
            }
        }
        record.audioTracks.forEach { audio ->
            val uri = audio.uri ?: return@forEach
            if (!isUriReadable(context, uri)) {
                missing.add(MissingMediaItem(MissingMediaKind.AUDIO_TRACK, audio.id, audio.title, uri.toString()))
            }
        }
        record.layers.forEach { layer ->
            val imgUri = layer.imageUri
            if (imgUri != null && (layer.type == LayerType.IMAGE || layer.type == LayerType.VIDEO_PIP)) {
                if (!isUriReadable(context, imgUri)) {
                    missing.add(MissingMediaItem(MissingMediaKind.LAYER_IMAGE, layer.id, layer.name, imgUri.toString()))
                }
            }
            val fontPath = layer.customFontPath
            if (!fontPath.isNullOrBlank()) {
                val f = File(fontPath)
                if (!f.exists() || f.length() == 0L) {
                    missing.add(MissingMediaItem(MissingMediaKind.CUSTOM_FONT, layer.id, "${layer.name} Font", fontPath))
                }
            }
        }
        return missing
    }

    fun isUriReadable(context: Context, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "file") {
            val p = uri.path ?: return false
            val f = File(p)
            return f.exists() && f.length() > 0L
        }
        return runCatching {
            val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
            if (afd != null) {
                afd.close()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
