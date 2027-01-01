package com.example.data

import android.net.Uri
import com.example.model.BlendModeType
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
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
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object LocalLayerJsonCodec {

    fun encodeLayers(layers: List<StudioLayer>): JSONArray = JSONArray().apply {
        layers.forEach { l ->
            put(
                JSONObject().apply {
                    put("id", l.id)
                    put("name", l.name)
                    put("type", l.type.name)
                    put("zIndex", l.zIndex)
                    if (l.groupId != null) put("groupId", l.groupId)
                    put("visible", l.visible)
                    put("locked", l.locked)
                    put("startMs", l.startMs)
                    put("endMs", l.endMs)
                    put("posX", l.posX.toDouble())
                    put("posY", l.posY.toDouble())
                    put("scale", l.scale.toDouble())
                    put("rotationDegrees", l.rotationDegrees.toDouble())
                    put("opacity", l.opacity.toDouble())
                    put("anchorX", l.anchorX.toDouble())
                    put("anchorY", l.anchorY.toDouble())
                    put("flipHorizontal", l.flipHorizontal)
                    put("flipVertical", l.flipVertical)
                    put("blendMode", l.blendMode.name)
                    put("maskShape", l.maskShape.name)
                    if (l.imageUri != null) put("imageUri", l.imageUri.toString())
                    put("stickerText", l.stickerText)
                    put("shapeKind", l.shapeKind.name)
                    put("widthFraction", l.widthFraction.toDouble())
                    put("heightFraction", l.heightFraction.toDouble())
                    put("colorHex", l.colorHex)
                    if (l.gradientEndHex != null) put("gradientEndHex", l.gradientEndHex)
                    put("strokeColorHex", l.strokeColorHex)
                    put("strokeWidthDp", l.strokeWidthDp.toDouble())
                    put("cornerRadiusDp", l.cornerRadiusDp.toDouble())
                    put("shadowEnabled", l.shadowEnabled)
                    put("shadowOpacity", l.shadowOpacity.toDouble())
                    put("shadowBlurRadius", l.shadowBlurRadius.toDouble())
                    put("shadowOffsetY", l.shadowOffsetY.toDouble())
                    put("glowEnabled", l.glowEnabled)
                    put("text", l.text)
                    put("font", l.font.name)
                    if (l.customFontPath != null) put("customFontPath", l.customFontPath)
                    put("fontSizeSp", l.fontSizeSp.toDouble())
                    put("fontWeightBold", l.fontWeightBold)
                    put("letterSpacingEm", l.letterSpacingEm.toDouble())
                    put("lineHeightMultiplier", l.lineHeightMultiplier.toDouble())
                    put("textAlign", l.textAlign.name)
                    put("textDirection", l.textDirection.name)
                    put("outlineEnabled", l.outlineEnabled)
                    put("backgroundPill", l.backgroundPill)
                    put("backgroundColorHex", l.backgroundColorHex)
                    put("backgroundOpacity", l.backgroundOpacity.toDouble())
                    put("animation", l.animation.name)
                    put("inAnimation", l.inAnimation.name)
                    put("inDurationMs", l.inDurationMs)
                    put("outAnimation", l.outAnimation.name)
                    put("outDurationMs", l.outDurationMs)
                    put("loopAnimation", l.loopAnimation.name)
                    put("loopSpeed", l.loopSpeed.toDouble())
                    put("animationDelayMs", l.animationDelayMs)
                    put("isRtl", l.isRtl)
                    put("emojiStyle", l.emojiStyle)
                    put(
                        "keyframes",
                        JSONArray().apply {
                            l.keyframes.forEach { k ->
                                put(
                                    JSONObject().apply {
                                        put("id", k.id)
                                        put("timeMs", k.timeMs)
                                        put("posX", k.posX.toDouble())
                                        put("posY", k.posY.toDouble())
                                        put("scale", k.scale.toDouble())
                                        put("rotationDegrees", k.rotationDegrees.toDouble())
                                        put("opacity", k.opacity.toDouble())
                                        put("easing", k.easing.name)
                                        put("bezierX1", k.bezierX1.toDouble())
                                        put("bezierY1", k.bezierY1.toDouble())
                                        put("bezierX2", k.bezierX2.toDouble())
                                        put("bezierY2", k.bezierY2.toDouble())
                                    }
                                )
                            }
                        }
                    )
                    put("masks", encodeMasks(l.masks))
                }
            )
        }
    }

    fun decodeLayers(arr: JSONArray?): List<StudioLayer> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kfArr = o.optJSONArray("keyframes") ?: JSONArray()
                val kfs = buildList {
                    for (j in 0 until kfArr.length()) {
                        val k = kfArr.optJSONObject(j) ?: continue
                        add(
                            LayerKeyframe(
                                id = k.optString("id", UUID.randomUUID().toString()),
                                timeMs = k.optLong("timeMs", 0L),
                                posX = k.optDouble("posX", 0.5).toFloat(),
                                posY = k.optDouble("posY", 0.5).toFloat(),
                                scale = k.optDouble("scale", 1.0).toFloat(),
                                rotationDegrees = k.optDouble("rotationDegrees", 0.0).toFloat(),
                                opacity = k.optDouble("opacity", 1.0).toFloat(),
                                easing = runCatching { EasingType.valueOf(k.optString("easing")) }
                                    .getOrDefault(EasingType.EASE_IN_OUT),
                                bezierX1 = k.optDouble("bezierX1", 0.42).toFloat(),
                                bezierY1 = k.optDouble("bezierY1", 0.0).toFloat(),
                                bezierX2 = k.optDouble("bezierX2", 0.58).toFloat(),
                                bezierY2 = k.optDouble("bezierY2", 1.0).toFloat()
                            )
                        )
                    }
                }
                add(
                    StudioLayer(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        name = o.optString("name", "Layer ${i + 1}"),
                        type = runCatching { LayerType.valueOf(o.optString("type")) }.getOrDefault(LayerType.TEXT),
                        zIndex = o.optInt("zIndex", i),
                        groupId = o.optString("groupId").takeIf { it.isNotBlank() },
                        visible = o.optBoolean("visible", true),
                        locked = o.optBoolean("locked", false),
                        startMs = o.optLong("startMs", 0L),
                        endMs = o.optLong("endMs", 10_000L),
                        posX = o.optDouble("posX", 0.5).toFloat(),
                        posY = o.optDouble("posY", 0.5).toFloat(),
                        scale = o.optDouble("scale", 1.0).toFloat(),
                        rotationDegrees = o.optDouble("rotationDegrees", 0.0).toFloat(),
                        opacity = o.optDouble("opacity", 1.0).toFloat(),
                        anchorX = o.optDouble("anchorX", 0.5).toFloat().coerceIn(0f, 1f),
                        anchorY = o.optDouble("anchorY", 0.5).toFloat().coerceIn(0f, 1f),
                        flipHorizontal = o.optBoolean("flipHorizontal", false),
                        flipVertical = o.optBoolean("flipVertical", false),
                        blendMode = runCatching { BlendModeType.valueOf(o.optString("blendMode")) }
                            .getOrDefault(BlendModeType.NORMAL),
                        maskShape = runCatching { MaskShape.valueOf(o.optString("maskShape")) }
                            .getOrDefault(MaskShape.NONE),
                        imageUri = o.optString("imageUri").takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                        stickerText = o.optString("stickerText", ""),
                        shapeKind = runCatching { ShapeKind.valueOf(o.optString("shapeKind")) }
                            .getOrDefault(ShapeKind.ROUNDED_RECT),
                        widthFraction = o.optDouble("widthFraction", 0.36).toFloat(),
                        heightFraction = o.optDouble("heightFraction", 0.2).toFloat(),
                        colorHex = o.optLong("colorHex", 0xFFFFFFFF),
                        gradientEndHex = if (o.has("gradientEndHex")) o.optLong("gradientEndHex") else null,
                        strokeColorHex = o.optLong("strokeColorHex", 0xFF07080D),
                        strokeWidthDp = o.optDouble("strokeWidthDp", 0.0).toFloat(),
                        cornerRadiusDp = o.optDouble("cornerRadiusDp", 14.0).toFloat(),
                        shadowEnabled = o.optBoolean("shadowEnabled", true),
                        shadowOpacity = o.optDouble("shadowOpacity", 0.76).toFloat().coerceIn(0f, 1f),
                        shadowBlurRadius = o.optDouble("shadowBlurRadius", 12.0).toFloat().coerceIn(0f, 40f),
                        shadowOffsetY = o.optDouble("shadowOffsetY", 5.0).toFloat().coerceIn(-24f, 24f),
                        glowEnabled = o.optBoolean("glowEnabled", false),
                        text = o.optString("text", ""),
                        font = runCatching { TextScriptFont.valueOf(o.optString("font")) }
                            .getOrDefault(TextScriptFont.DISPLAY),
                        customFontPath = o.optString("customFontPath").takeIf { it.isNotBlank() },
                        fontSizeSp = o.optDouble("fontSizeSp", 26.0).toFloat(),
                        fontWeightBold = o.optBoolean("fontWeightBold", true),
                        letterSpacingEm = o.optDouble("letterSpacingEm", 0.0).toFloat(),
                        lineHeightMultiplier = o.optDouble("lineHeightMultiplier", 1.2).toFloat(),
                        textAlign = runCatching { StudioTextAlign.valueOf(o.optString("textAlign")) }
                            .getOrDefault(StudioTextAlign.CENTER),
                        textDirection = runCatching { TextDirectionMode.valueOf(o.optString("textDirection")) }
                            .getOrDefault(TextDirectionMode.AUTO),
                        outlineEnabled = o.optBoolean("outlineEnabled", true),
                        backgroundPill = o.optBoolean("backgroundPill", false),
                        backgroundColorHex = o.optLong("backgroundColorHex", 0xFF171717),
                        backgroundOpacity = o.optDouble("backgroundOpacity", 0.76).toFloat().coerceIn(0f, 1f),
                        animation = runCatching { TextAnimationStyle.valueOf(o.optString("animation")) }
                            .getOrDefault(TextAnimationStyle.FADE),
                        inAnimation = runCatching { TextInAnimation.valueOf(o.optString("inAnimation")) }
                            .getOrDefault(TextInAnimation.NONE),
                        inDurationMs = o.optLong("inDurationMs", 500L).coerceIn(100L, 4000L),
                        outAnimation = runCatching { TextOutAnimation.valueOf(o.optString("outAnimation")) }
                            .getOrDefault(TextOutAnimation.NONE),
                        outDurationMs = o.optLong("outDurationMs", 500L).coerceIn(100L, 4000L),
                        loopAnimation = runCatching { TextLoopAnimation.valueOf(o.optString("loopAnimation")) }
                            .getOrDefault(TextLoopAnimation.NONE),
                        loopSpeed = o.optDouble("loopSpeed", 1.0).toFloat().coerceIn(0.25f, 3f),
                        animationDelayMs = o.optLong("animationDelayMs", 0L).coerceIn(0L, 5000L),
                        isRtl = o.optBoolean("isRtl", false),
                        emojiStyle = o.optString("emojiStyle", "ANDROID").let {
                            if (it.equals("IOS_INSPIRED", ignoreCase = true)) "IOS_INSPIRED" else "ANDROID"
                        },
                        keyframes = kfs,
                        masks = decodeMasks(o.optJSONArray("masks"))
                    )
                )
            }
        }
    }

    fun encodeTracksMeta(meta: TracksMeta): JSONObject = JSONObject().apply {
        put("videoLocked", meta.videoLocked)
        put("videoVisible", meta.videoVisible)
        put("overlayLocked", meta.overlayLocked)
        put("overlayVisible", meta.overlayVisible)
        put("audioLocked", meta.audioLocked)
        put("audioVisible", meta.audioVisible)
    }

    fun decodeTracksMeta(o: JSONObject?): TracksMeta = if (o == null) TracksMeta() else TracksMeta(
        videoLocked = o.optBoolean("videoLocked", false),
        videoVisible = o.optBoolean("videoVisible", true),
        overlayLocked = o.optBoolean("overlayLocked", false),
        overlayVisible = o.optBoolean("overlayVisible", true),
        audioLocked = o.optBoolean("audioLocked", false),
        audioVisible = o.optBoolean("audioVisible", true)
    )

    fun encodeCustomCanvas(size: CustomCanvasSize): JSONObject = JSONObject().apply {
        put("width", size.width)
        put("height", size.height)
        put("enabled", size.enabled)
    }

    fun decodeCustomCanvas(o: JSONObject?): CustomCanvasSize = if (o == null) CustomCanvasSize() else CustomCanvasSize(
        width = o.optInt("width", 1080),
        height = o.optInt("height", 1920),
        enabled = o.optBoolean("enabled", false)
    )

    fun encodeMasks(masks: List<MaskItem>): JSONArray = JSONArray().apply {
        masks.forEach { m ->
            put(
                JSONObject().apply {
                    put("id", m.id)
                    put("type", m.type.name)
                    put("centerX", m.centerX.toDouble())
                    put("centerY", m.centerY.toDouble())
                    put("width", m.width.toDouble())
                    put("height", m.height.toDouble())
                    put("feather", m.feather.toDouble())
                    put("opacity", m.opacity.toDouble())
                    put("inverted", m.inverted)
                    put(
                        "points",
                        JSONArray().apply {
                            m.points.forEach { (px, py) ->
                                put(JSONObject().apply {
                                    put("x", px.toDouble())
                                    put("y", py.toDouble())
                                })
                            }
                        }
                    )
                    put(
                        "keyframes",
                        JSONArray().apply {
                            m.keyframes.forEach { k ->
                                put(JSONObject().apply {
                                    put("id", k.id)
                                    put("timeMs", k.timeMs)
                                    put("centerX", k.centerX.toDouble())
                                    put("centerY", k.centerY.toDouble())
                                    put("width", k.width.toDouble())
                                    put("height", k.height.toDouble())
                                    put("opacity", k.opacity.toDouble())
                                })
                            }
                        }
                    )
                }
            )
        }
    }

    fun decodeMasks(arr: JSONArray?): List<MaskItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ptArr = o.optJSONArray("points")
                val points = if (ptArr != null) {
                    buildList {
                        for (j in 0 until ptArr.length()) {
                            val pt = ptArr.optJSONObject(j) ?: continue
                            add(pt.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f) to pt.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f))
                        }
                    }
                } else emptyList()
                val kfArr = o.optJSONArray("keyframes")
                val kfs = if (kfArr != null) {
                    buildList {
                        for (j in 0 until kfArr.length()) {
                            val k = kfArr.optJSONObject(j) ?: continue
                            add(
                                MaskKeyframe(
                                    id = k.optString("id", UUID.randomUUID().toString()),
                                    timeMs = k.optLong("timeMs", 0L).coerceAtLeast(0L),
                                    centerX = k.optDouble("centerX", 0.5).toFloat().coerceIn(0f, 1f),
                                    centerY = k.optDouble("centerY", 0.5).toFloat().coerceIn(0f, 1f),
                                    width = k.optDouble("width", 0.5).toFloat().coerceIn(0.05f, 1.5f),
                                    height = k.optDouble("height", 0.45).toFloat().coerceIn(0.05f, 1.5f),
                                    opacity = k.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                } else emptyList()
                add(
                    MaskItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        type = runCatching { MaskType.valueOf(o.optString("type")) }.getOrDefault(MaskType.RECTANGLE),
                        centerX = o.optDouble("centerX", 0.5).toFloat().coerceIn(0f, 1f),
                        centerY = o.optDouble("centerY", 0.5).toFloat().coerceIn(0f, 1f),
                        width = o.optDouble("width", 0.55).toFloat().coerceIn(0.05f, 1.5f),
                        height = o.optDouble("height", 0.45).toFloat().coerceIn(0.05f, 1.5f),
                        feather = o.optDouble("feather", 0.08).toFloat().coerceIn(0f, 0.5f),
                        opacity = o.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                        inverted = o.optBoolean("inverted", false),
                        points = points,
                        keyframes = kfs
                    )
                )
            }
        }
    }

    fun encodeSpeedRamp(points: List<SpeedRampPoint>): JSONArray = JSONArray().apply {
        points.forEach { pt ->
            put(JSONObject().apply {
                put("progress", pt.progress.toDouble())
                put("speed", pt.speed.toDouble())
            })
        }
    }

    fun decodeSpeedRamp(arr: JSONArray?): List<SpeedRampPoint> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    SpeedRampPoint(
                        progress = o.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                        speed = o.optDouble("speed", 1.0).toFloat().coerceIn(0.25f, 4f)
                    )
                )
            }
        }
    }

    fun encodeEffects(effects: List<VideoEffectItem>): JSONArray = JSONArray().apply {
        effects.forEach { fx ->
            put(JSONObject().apply {
                put("id", fx.id)
                put("type", fx.type.name)
                put("intensity", fx.intensity.toDouble())
                put("enabled", fx.enabled)
                put("order", fx.order)
                put("paramHex", fx.paramHex)
            })
        }
    }

    fun decodeEffects(arr: JSONArray?): List<VideoEffectItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val type = runCatching { VideoEffectType.valueOf(o.optString("type")) }.getOrNull() ?: continue
                add(
                    VideoEffectItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        type = type,
                        intensity = o.optDouble("intensity", 0.5).toFloat().coerceIn(0f, 1f),
                        enabled = o.optBoolean("enabled", true),
                        order = o.optInt("order", i),
                        paramHex = o.optLong("paramHex", 0xFFD58B72)
                    )
                )
            }
        }
    }

    fun encodeMotionTrack(track: MotionTrackData?): JSONObject? {
        if (track == null) return null
        return JSONObject().apply {
            put("id", track.id)
            put("sourceClipId", track.sourceClipId)
            put("targetX", track.targetX.toDouble())
            put("targetY", track.targetY.toDouble())
            put("patchRadiusPx", track.patchRadiusPx)
            put(
                "points",
                JSONArray().apply {
                    track.points.forEach { p ->
                        put(JSONObject().apply {
                            put("timeMs", p.timeMs)
                            put("x", p.x.toDouble())
                            put("y", p.y.toDouble())
                            put("confidence", p.confidence.toDouble())
                            put("isLost", p.isLost)
                        })
                    }
                }
            )
        }
    }

    fun decodeMotionTrack(o: JSONObject?): MotionTrackData? {
        if (o == null) return null
        val srcId = o.optString("sourceClipId")
        if (srcId.isBlank()) return null
        val ptArr = o.optJSONArray("points")
        val pts = if (ptArr != null) {
            buildList {
                for (i in 0 until ptArr.length()) {
                    val p = ptArr.optJSONObject(i) ?: continue
                    add(
                        MotionTrackPoint(
                            timeMs = p.optLong("timeMs", 0L).coerceAtLeast(0L),
                            x = p.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f),
                            y = p.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f),
                            confidence = p.optDouble("confidence", 0.0).toFloat().coerceIn(0f, 1f),
                            isLost = p.optBoolean("isLost", false)
                        )
                    )
                }
            }
        } else emptyList()
        return MotionTrackData(
            id = o.optString("id", UUID.randomUUID().toString()),
            sourceClipId = srcId,
            targetX = o.optDouble("targetX", 0.5).toFloat().coerceIn(0f, 1f),
            targetY = o.optDouble("targetY", 0.5).toFloat().coerceIn(0f, 1f),
            patchRadiusPx = o.optInt("patchRadiusPx", 10).coerceIn(4, 24),
            points = pts
        )
    }
}
