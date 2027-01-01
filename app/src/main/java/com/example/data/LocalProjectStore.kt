package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.ColorPreset
import com.example.model.CustomCanvasSize
import com.example.model.EditorProject
import com.example.model.ExportSettings
import com.example.model.KeyframePoint
import com.example.model.MaskShape
import com.example.model.StudioLayer
import com.example.model.TextAnimationStyle
import com.example.model.TextOverlayLayer
import com.example.model.TextScriptFont
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

private const val LOCAL_STORE_TAG = "LocalProjectStore"
private const val PROJECTS_FILE_NAME = "local_projects_v1.json"
private const val PRESETS_FILE_NAME = "local_presets_v1.json"
private const val RECOVERY_FILE_NAME = "recovery_snapshot_v1.json"

data class LocalProjectRecord(
    val id: String = "local_${UUID.randomUUID()}",
    val title: String = "Untitled Edit",
    val projectType: String = "VIDEO",
    val aspectRatio: String = AspectRatioOption.PORTRAIT_9_16.label,
    val durationMs: Long = 0L,
    val clipCount: Long = 0L,
    val mediaUri: String = "",
    val accentHex: String = "#A78BFA",
    val adjustmentsSummary: String = "Default Grade",
    val watermarkEnabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val migratedToUid: String? = null,
    val cloudProjectId: String? = null,
    // Full local editing payload so reopening restores the real project
    val clips: List<VideoClipItem> = emptyList(),
    val grade: ColorGradeState = ColorGradeState(),
    val textLayers: List<TextOverlayLayer> = emptyList(),
    val audioTracks: List<AudioTrackLayer> = emptyList(),
    val keyframes: List<KeyframePoint> = emptyList(),
    val photoUri: String = "",
    val photoRotation: Int = 0,
    val photoFlipH: Boolean = false,
    val pipOverlayUri: String = "",
    val selectedSticker: String? = null,
    val removeVideoAudio: Boolean = false,
    val exportSettings: ExportSettings = ExportSettings(),
    val layers: List<StudioLayer> = emptyList(),
    val tracksMeta: TracksMeta = TracksMeta(),
    val customCanvas: CustomCanvasSize = CustomCanvasSize()
) {
    fun toEditorProject(): EditorProject = EditorProject(
        id = id,
        userId = migratedToUid ?: "guest",
        title = title,
        projectType = projectType,
        aspectRatio = aspectRatio,
        durationMs = durationMs,
        clipCount = clipCount,
        mediaUri = mediaUri,
        accentHex = accentHex,
        adjustmentsSummary = adjustmentsSummary,
        watermarkEnabled = watermarkEnabled,
        createdAt = Timestamp(Date(createdAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )
}

data class MigrationSummary(
    val attempted: Int,
    val migrated: Int,
    val skippedDuplicates: Int,
    val failed: Int
)

class LocalProjectStore(private val storageDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val projectsFile = File(storageDir, PROJECTS_FILE_NAME)
    private val presetsFile = File(storageDir, PRESETS_FILE_NAME)
    private val recoveryFile = File(storageDir, RECOVERY_FILE_NAME)
    private val mutex = Mutex()

    private val _projects = MutableStateFlow(readProjectsFromDisk())
    val projects: Flow<List<LocalProjectRecord>> = _projects.asStateFlow()

    private val _presets = MutableStateFlow(readPresetsFromDisk())
    val presets: Flow<List<ColorPreset>> = _presets.asStateFlow()

    fun currentProjects(): List<LocalProjectRecord> = _projects.value

    fun getById(id: String): LocalProjectRecord? = _projects.value.firstOrNull { it.id == id }

    suspend fun saveOrUpdate(record: LocalProjectRecord): LocalProjectRecord = mutex.withLock {
        val now = System.currentTimeMillis()
        val safeTitle = record.title.trim().ifBlank { "Untitled Edit" }.take(100)
        val existing = _projects.value.firstOrNull { it.id == record.id }
        val updated = record.copy(
            title = safeTitle,
            createdAtMs = existing?.createdAtMs ?: record.createdAtMs,
            updatedAtMs = now,
            migratedToUid = if (existing?.migratedToUid != null) null else record.migratedToUid,
            cloudProjectId = existing?.cloudProjectId ?: record.cloudProjectId
        )
        val next = (_projects.value.filterNot { it.id == updated.id } + updated)
            .sortedByDescending { it.updatedAtMs }
        withContext(Dispatchers.IO) { writeProjectsToDisk(next) }
        _projects.value = next
        updated
    }

    suspend fun rename(id: String, newTitle: String): Result<LocalProjectRecord> = mutex.withLock {
        val trimmed = newTitle.trim().take(100)
        if (trimmed.isBlank()) return@withLock Result.failure(IllegalArgumentException("Project title cannot be blank."))
        val existing = _projects.value.firstOrNull { it.id == id }
            ?: return@withLock Result.failure(NoSuchElementException("Project not found."))
        val updated = existing.copy(title = trimmed, updatedAtMs = System.currentTimeMillis())
        val next = _projects.value.map { if (it.id == id) updated else it }
            .sortedByDescending { it.updatedAtMs }
        withContext(Dispatchers.IO) { writeProjectsToDisk(next) }
        _projects.value = next
        Result.success(updated)
    }

    suspend fun duplicate(id: String): Result<LocalProjectRecord> = mutex.withLock {
        val existing = _projects.value.firstOrNull { it.id == id }
            ?: return@withLock Result.failure(NoSuchElementException("Project not found."))
        val now = System.currentTimeMillis()
        val copyTitle = "${existing.title.take(90)} (Copy)"
        val copy = existing.copy(
            id = "local_${UUID.randomUUID()}",
            title = copyTitle,
            createdAtMs = now,
            updatedAtMs = now,
            migratedToUid = null,
            cloudProjectId = null
        )
        val next = (listOf(copy) + _projects.value).sortedByDescending { it.updatedAtMs }
        withContext(Dispatchers.IO) { writeProjectsToDisk(next) }
        _projects.value = next
        Result.success(copy)
    }

    suspend fun delete(id: String): Result<Unit> = mutex.withLock {
        val existing = _projects.value.firstOrNull { it.id == id }
            ?: return@withLock Result.failure(NoSuchElementException("Project not found."))
        val next = _projects.value.filterNot { it.id == existing.id }
        withContext(Dispatchers.IO) { writeProjectsToDisk(next) }
        _projects.value = next
        Result.success(Unit)
    }

    fun getPendingMigrationProjects(uid: String): List<LocalProjectRecord> {
        return _projects.value.filter { it.migratedToUid != uid }
    }

    suspend fun markMigrated(localId: String, uid: String, cloudProjectId: String) = mutex.withLock {
        val next = _projects.value.map { proj ->
            if (proj.id == localId) {
                proj.copy(migratedToUid = uid, cloudProjectId = cloudProjectId)
            } else {
                proj
            }
        }
        withContext(Dispatchers.IO) { writeProjectsToDisk(next) }
        _projects.value = next
    }

    suspend fun saveCustomPreset(name: String, grade: ColorGradeState): ColorPreset = mutex.withLock {
        val safeName = name.trim().ifBlank { "Custom LUT" }.take(60)
        val preset = ColorPreset(
            id = "local_preset_${UUID.randomUUID()}",
            userId = "guest",
            name = safeName,
            brightness = grade.brightness.toDouble(),
            contrast = grade.contrast.toDouble(),
            saturation = grade.saturation.toDouble(),
            exposure = grade.exposure.toDouble(),
            temperature = grade.temperature.toDouble(),
            tint = grade.tint.toDouble(),
            vignette = grade.vignette.toDouble(),
            sharpen = grade.sharpen.toDouble(),
            fade = grade.fade.toDouble(),
            grain = grade.grain.toDouble(),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val next = listOf(preset) + _presets.value
        withContext(Dispatchers.IO) { writePresetsToDisk(next) }
        _presets.value = next
        preset
    }

    suspend fun saveRecoverySnapshot(record: LocalProjectRecord) = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                if (!storageDir.exists()) storageDir.mkdirs()
                atomicWrite(recoveryFile, encodeProject(record).toString())
            }
        }
    }

    suspend fun loadRecoverySnapshot(): LocalProjectRecord? = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                if (!recoveryFile.exists()) return@withContext null
                val raw = recoveryFile.readText(Charsets.UTF_8)
                if (raw.isBlank()) return@withContext null
                decodeProject(JSONObject(raw))
            }.getOrNull()
        }
    }

    suspend fun clearRecoverySnapshot() = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching { if (recoveryFile.exists()) recoveryFile.delete() }
        }
    }

    private fun readProjectsFromDisk(): List<LocalProjectRecord> {
        return try {
            if (!projectsFile.exists()) return emptyList()
            val raw = projectsFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    runCatching { decodeProject(obj) }
                        .onSuccess { add(it) }
                        .onFailure { Log.w(LOCAL_STORE_TAG, "Skipping corrupt local project entry: ${it.message}") }
                }
            }.sortedByDescending { it.updatedAtMs }
        } catch (e: Exception) {
            Log.e(LOCAL_STORE_TAG, "Failed to load local projects: ${e.message}", e)
            emptyList()
        }
    }

    private fun writeProjectsToDisk(list: List<LocalProjectRecord>) {
        if (!storageDir.exists()) storageDir.mkdirs()
        val arr = JSONArray()
        list.forEach { arr.put(encodeProject(it)) }
        atomicWrite(projectsFile, arr.toString())
    }

    private fun readPresetsFromDisk(): List<ColorPreset> {
        return try {
            if (!presetsFile.exists()) return emptyList()
            val raw = presetsFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ColorPreset(
                            id = o.optString("id"),
                            userId = o.optString("userId", "guest"),
                            name = o.optString("name", "Custom LUT"),
                            brightness = o.optDouble("brightness", 0.0),
                            contrast = o.optDouble("contrast", 1.0),
                            saturation = o.optDouble("saturation", 1.0),
                            exposure = o.optDouble("exposure", 0.0),
                            temperature = o.optDouble("temperature", 0.0),
                            tint = o.optDouble("tint", 0.0),
                            vignette = o.optDouble("vignette", 0.0),
                            sharpen = o.optDouble("sharpen", 0.0),
                            fade = o.optDouble("fade", 0.0),
                            grain = o.optDouble("grain", 0.0)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(LOCAL_STORE_TAG, "Failed to load local presets: ${e.message}", e)
            emptyList()
        }
    }

    private fun writePresetsToDisk(list: List<ColorPreset>) {
        if (!storageDir.exists()) storageDir.mkdirs()
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("userId", p.userId)
                    put("name", p.name)
                    put("brightness", p.brightness)
                    put("contrast", p.contrast)
                    put("saturation", p.saturation)
                    put("exposure", p.exposure)
                    put("temperature", p.temperature)
                    put("tint", p.tint)
                    put("vignette", p.vignette)
                    put("sharpen", p.sharpen)
                    put("fade", p.fade)
                    put("grain", p.grain)
                }
            )
        }
        atomicWrite(presetsFile, arr.toString())
    }

    internal fun atomicWrite(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    internal fun encodeProject(p: LocalProjectRecord): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("title", p.title)
        put("projectType", p.projectType)
        put("aspectRatio", p.aspectRatio)
        put("durationMs", p.durationMs)
        put("clipCount", p.clipCount)
        put("mediaUri", p.mediaUri)
        put("accentHex", p.accentHex)
        put("adjustmentsSummary", p.adjustmentsSummary)
        put("watermarkEnabled", p.watermarkEnabled)
        put("createdAtMs", p.createdAtMs)
        put("updatedAtMs", p.updatedAtMs)
        if (p.migratedToUid != null) put("migratedToUid", p.migratedToUid)
        if (p.cloudProjectId != null) put("cloudProjectId", p.cloudProjectId)
        put("photoUri", p.photoUri)
        put("photoRotation", p.photoRotation)
        put("photoFlipH", p.photoFlipH)
        put("pipOverlayUri", p.pipOverlayUri)
        if (p.selectedSticker != null) put("selectedSticker", p.selectedSticker)
        put("removeVideoAudio", p.removeVideoAudio)

        put(
            "grade",
            JSONObject().apply {
                put("presetName", p.grade.presetName)
                put("brightness", p.grade.brightness.toDouble())
                put("contrast", p.grade.contrast.toDouble())
                put("saturation", p.grade.saturation.toDouble())
                put("exposure", p.grade.exposure.toDouble())
                put("highlights", p.grade.highlights.toDouble())
                put("shadows", p.grade.shadows.toDouble())
                put("temperature", p.grade.temperature.toDouble())
                put("tint", p.grade.tint.toDouble())
                put("redGain", p.grade.redGain.toDouble())
                put("greenGain", p.grade.greenGain.toDouble())
                put("blueGain", p.grade.blueGain.toDouble())
                put("vignette", p.grade.vignette.toDouble())
                put("sharpen", p.grade.sharpen.toDouble())
                put("fade", p.grade.fade.toDouble())
                put("grain", p.grade.grain.toDouble())
                put("blurRadius", p.grade.blurRadius.toDouble())
                put("vibrance", p.grade.vibrance.toDouble())
                put("gamma", p.grade.gamma.toDouble())
            }
        )

        put(
            "exportSettings",
            JSONObject().apply {
                put("resolutionHeight", p.exportSettings.resolutionHeight)
                put("fps", p.exportSettings.fps)
                put("qualityPercent", p.exportSettings.qualityPercent)
                put("format", p.exportSettings.format)
                put("includeCreatorWatermark", p.exportSettings.includeCreatorWatermark)
                put("videoCodec", p.exportSettings.videoCodec)
                put("videoBitrateMbps", p.exportSettings.videoBitrateMbps)
                put("audioBitrateKbps", p.exportSettings.audioBitrateKbps)
            }
        )

        put(
            "clips",
            JSONArray().apply {
                p.clips.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("uri", c.uri.toString())
                            put("label", c.label)
                            put("originalDurationMs", c.originalDurationMs)
                            put("trimStartMs", c.trimStartMs)
                            put("trimEndMs", c.trimEndMs)
                            put("startOffsetMs", c.startOffsetMs)
                            put("trackIndex", c.trackIndex)
                            put("speed", c.speed.toDouble())
                            put("rotationDegrees", c.rotationDegrees)
                            put("cropScale", c.cropScale.toDouble())
                            put("posX", c.posX.toDouble())
                            put("posY", c.posY.toDouble())
                            put("opacity", c.opacity.toDouble())
                            put("anchorX", c.anchorX.toDouble())
                            put("anchorY", c.anchorY.toDouble())
                            put("flipHorizontal", c.flipHorizontal)
                            put("flipVertical", c.flipVertical)
                            put("zIndex", c.zIndex)
                            put("volume", c.volume.toDouble())
                            put("muted", c.muted)
                            put("locked", c.locked)
                            put("reversed", c.reversed)
                            if (c.freezeFrameMs != null) put("freezeFrameMs", c.freezeFrameMs)
                            put("transition", c.transition.name)
                            put("transitionDurationMs", c.transitionDurationMs)
                            put("maskShape", c.maskShape.name)
                            put("chromaKeyEnabled", c.chromaKeyEnabled)
                            put("chromaKeyColorHex", c.chromaKeyColorHex)
                            put("chromaKeySimilarity", c.chromaKeySimilarity.toDouble())
                            put("chromaKeySmoothness", c.chromaKeySmoothness.toDouble())
                            if (c.reversedUri != null) put("reversedUri", c.reversedUri.toString())
                            put("stabilizationNote", c.stabilizationNote)
                            put("masks", LocalLayerJsonCodec.encodeMasks(c.masks))
                            put("speedRamp", LocalLayerJsonCodec.encodeSpeedRamp(c.speedRamp))
                            put("effects", LocalLayerJsonCodec.encodeEffects(c.effects))
                            LocalLayerJsonCodec.encodeMotionTrack(c.motionTrack)?.let { put("motionTrack", it) }
                        }
                    )
                }
            }
        )

        put(
            "textLayers",
            JSONArray().apply {
                p.textLayers.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("text", t.text)
                            put("font", t.font.name)
                            put("colorHex", t.colorHex)
                            if (t.gradientEndHex != null) put("gradientEndHex", t.gradientEndHex)
                            put("outlineEnabled", t.outlineEnabled)
                            put("shadowEnabled", t.shadowEnabled)
                            put("backgroundPill", t.backgroundPill)
                            put("fontSizeSp", t.fontSizeSp.toDouble())
                            put("offsetXFraction", t.offsetXFraction.toDouble())
                            put("offsetYFraction", t.offsetYFraction.toDouble())
                            put("animation", t.animation.name)
                            put("startMs", t.startMs)
                            put("endMs", t.endMs)
                            put("isRtl", t.isRtl)
                        }
                    )
                }
            }
        )

        put(
            "audioTracks",
            JSONArray().apply {
                p.audioTracks.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("id", a.id)
                            put("title", a.title)
                            put("uri", a.uri?.toString().orEmpty())
                            put("durationMs", a.durationMs)
                            put("trimStartMs", a.trimStartMs)
                            put("trimEndMs", a.trimEndMs)
                            put("startOffsetMs", a.startOffsetMs)
                            put("speed", a.speed.toDouble())
                            put("volume", a.volume.toDouble())
                            put("muted", a.muted)
                            put("locked", a.locked)
                            put("trackIndex", a.trackIndex)
                            put("fadeInMs", a.fadeInMs)
                            put("fadeOutMs", a.fadeOutMs)
                            put("isVoiceOver", a.isVoiceOver)
                            put("waveform", JSONArray().apply { a.waveform.forEach { put(it.toDouble()) } })
                        }
                    )
                }
            }
        )

        put(
            "keyframes",
            JSONArray().apply {
                p.keyframes.forEach { k ->
                    put(
                        JSONObject().apply {
                            put("id", k.id)
                            put("timeMs", k.timeMs)
                            put("scale", k.scale.toDouble())
                            put("opacity", k.opacity.toDouble())
                            put("translateX", k.translateX.toDouble())
                            put("translateY", k.translateY.toDouble())
                        }
                    )
                }
            }
        )

        put("layers", LocalLayerJsonCodec.encodeLayers(p.layers))
        put("tracksMeta", LocalLayerJsonCodec.encodeTracksMeta(p.tracksMeta))
        put("customCanvas", LocalLayerJsonCodec.encodeCustomCanvas(p.customCanvas))
    }

    internal fun decodeProject(o: JSONObject): LocalProjectRecord {
        val g = o.optJSONObject("grade")
        val grade = if (g != null) {
            ColorGradeState(
                presetName = g.optString("presetName", "Natural"),
                brightness = g.optDouble("brightness", 0.0).toFloat(),
                contrast = g.optDouble("contrast", 1.0).toFloat(),
                saturation = g.optDouble("saturation", 1.0).toFloat(),
                exposure = g.optDouble("exposure", 0.0).toFloat(),
                highlights = g.optDouble("highlights", 0.0).toFloat(),
                shadows = g.optDouble("shadows", 0.0).toFloat(),
                temperature = g.optDouble("temperature", 0.0).toFloat(),
                tint = g.optDouble("tint", 0.0).toFloat(),
                redGain = g.optDouble("redGain", 1.0).toFloat(),
                greenGain = g.optDouble("greenGain", 1.0).toFloat(),
                blueGain = g.optDouble("blueGain", 1.0).toFloat(),
                vignette = g.optDouble("vignette", 0.0).toFloat(),
                sharpen = g.optDouble("sharpen", 0.0).toFloat(),
                fade = g.optDouble("fade", 0.0).toFloat(),
                grain = g.optDouble("grain", 0.0).toFloat(),
                blurRadius = g.optDouble("blurRadius", 0.0).toFloat(),
                vibrance = g.optDouble("vibrance", 0.0).toFloat().coerceIn(-1f, 1f),
                gamma = g.optDouble("gamma", 1.0).toFloat().coerceIn(0.4f, 2.2f)
            )
        } else ColorGradeState()

        val e = o.optJSONObject("exportSettings")
        val exportSettings = if (e != null) {
            ExportSettings(
                resolutionHeight = e.optInt("resolutionHeight", 1080),
                fps = e.optInt("fps", 30),
                qualityPercent = e.optInt("qualityPercent", 85),
                format = e.optString("format", "MP4"),
                includeCreatorWatermark = e.optBoolean("includeCreatorWatermark", true),
                videoCodec = e.optString("videoCodec", "H264").let { if (it == "H265") "H265" else "H264" },
                videoBitrateMbps = e.optInt("videoBitrateMbps", 8).coerceIn(2, 30),
                audioBitrateKbps = e.optInt("audioBitrateKbps", 128).coerceIn(64, 256)
            )
        } else ExportSettings()

        val clipsArr = o.optJSONArray("clips") ?: JSONArray()
        val clips = buildList {
            for (i in 0 until clipsArr.length()) {
                val c = clipsArr.optJSONObject(i) ?: continue
                val uriStr = c.optString("uri")
                if (uriStr.isBlank()) continue
                add(
                    VideoClipItem(
                        id = c.optString("id", UUID.randomUUID().toString()),
                        uri = Uri.parse(uriStr),
                        label = c.optString("label", "Clip ${i + 1}"),
                        originalDurationMs = c.optLong("originalDurationMs", 10_000L),
                        trimStartMs = c.optLong("trimStartMs", 0L),
                        trimEndMs = c.optLong("trimEndMs", 10_000L),
                        startOffsetMs = c.optLong("startOffsetMs", 0L),
                        trackIndex = c.optInt("trackIndex", 0),
                        speed = c.optDouble("speed", 1.0).toFloat(),
                        rotationDegrees = c.optInt("rotationDegrees", 0),
                        cropScale = c.optDouble("cropScale", 1.0).toFloat(),
                        posX = c.optDouble("posX", 0.5).toFloat().coerceIn(-0.5f, 1.5f),
                        posY = c.optDouble("posY", 0.5).toFloat().coerceIn(-0.5f, 1.5f),
                        opacity = c.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                        anchorX = c.optDouble("anchorX", 0.5).toFloat().coerceIn(0f, 1f),
                        anchorY = c.optDouble("anchorY", 0.5).toFloat().coerceIn(0f, 1f),
                        flipHorizontal = c.optBoolean("flipHorizontal", false),
                        flipVertical = c.optBoolean("flipVertical", false),
                        zIndex = c.optInt("zIndex", 0),
                        volume = c.optDouble("volume", 1.0).toFloat(),
                        muted = c.optBoolean("muted", false),
                        locked = c.optBoolean("locked", false),
                        reversed = c.optBoolean("reversed", false),
                        freezeFrameMs = if (c.has("freezeFrameMs")) c.optLong("freezeFrameMs") else null,
                        transition = runCatching { TransitionStyle.valueOf(c.optString("transition")) }
                            .getOrDefault(TransitionStyle.NONE),
                        transitionDurationMs = c.optLong("transitionDurationMs", 450L).coerceIn(150L, 2000L),
                        maskShape = runCatching { MaskShape.valueOf(c.optString("maskShape")) }
                            .getOrDefault(MaskShape.NONE),
                        chromaKeyEnabled = c.optBoolean("chromaKeyEnabled", false),
                        chromaKeyColorHex = c.optLong("chromaKeyColorHex", 0xFF00D146),
                        chromaKeySimilarity = c.optDouble("chromaKeySimilarity", 0.28).toFloat(),
                        chromaKeySmoothness = c.optDouble("chromaKeySmoothness", 0.12).toFloat(),
                        reversedUri = c.optString("reversedUri").takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                        stabilizationNote = c.optBoolean("stabilizationNote", false),
                        masks = LocalLayerJsonCodec.decodeMasks(c.optJSONArray("masks")),
                        speedRamp = LocalLayerJsonCodec.decodeSpeedRamp(c.optJSONArray("speedRamp")),
                        effects = LocalLayerJsonCodec.decodeEffects(c.optJSONArray("effects")),
                        motionTrack = LocalLayerJsonCodec.decodeMotionTrack(c.optJSONObject("motionTrack"))
                    )
                )
            }
        }

        val textArr = o.optJSONArray("textLayers") ?: JSONArray()
        val textLayers = buildList {
            for (i in 0 until textArr.length()) {
                val t = textArr.optJSONObject(i) ?: continue
                add(
                    TextOverlayLayer(
                        id = t.optString("id", UUID.randomUUID().toString()),
                        text = t.optString("text", "PRO EDITOR"),
                        font = runCatching { TextScriptFont.valueOf(t.optString("font")) }
                            .getOrDefault(TextScriptFont.DISPLAY),
                        colorHex = t.optLong("colorHex", 0xFFFFFFFF),
                        gradientEndHex = if (t.has("gradientEndHex")) t.optLong("gradientEndHex") else null,
                        outlineEnabled = t.optBoolean("outlineEnabled", true),
                        shadowEnabled = t.optBoolean("shadowEnabled", true),
                        backgroundPill = t.optBoolean("backgroundPill", false),
                        fontSizeSp = t.optDouble("fontSizeSp", 26.0).toFloat(),
                        offsetXFraction = t.optDouble("offsetXFraction", 0.5).toFloat(),
                        offsetYFraction = t.optDouble("offsetYFraction", 0.8).toFloat(),
                        animation = runCatching { TextAnimationStyle.valueOf(t.optString("animation")) }
                            .getOrDefault(TextAnimationStyle.FADE),
                        startMs = t.optLong("startMs", 0L),
                        endMs = t.optLong("endMs", 10_000L),
                        isRtl = t.optBoolean("isRtl", false)
                    )
                )
            }
        }

        val audioArr = o.optJSONArray("audioTracks") ?: JSONArray()
        val audioTracks = buildList {
            for (i in 0 until audioArr.length()) {
                val a = audioArr.optJSONObject(i) ?: continue
                val uriStr = a.optString("uri")
                val waveArr = a.optJSONArray("waveform")
                val wave = if (waveArr != null && waveArr.length() > 0) {
                    List(waveArr.length()) { idx -> waveArr.optDouble(idx, 0.4).toFloat() }
                } else {
                    List(28) { idx -> (0.2f + 0.7f * kotlin.math.abs(kotlin.math.sin(idx * 0.75f))).coerceIn(0.15f, 0.95f) }
                }
                add(
                    AudioTrackLayer(
                        id = a.optString("id", UUID.randomUUID().toString()),
                        title = a.optString("title", "Audio Track"),
                        uri = uriStr.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                        durationMs = a.optLong("durationMs", 8_000L),
                        trimStartMs = a.optLong("trimStartMs", 0L),
                        trimEndMs = a.optLong("trimEndMs", 8_000L),
                        startOffsetMs = a.optLong("startOffsetMs", 0L),
                        speed = a.optDouble("speed", 1.0).toFloat(),
                        volume = a.optDouble("volume", 0.9).toFloat(),
                        muted = a.optBoolean("muted", false),
                        locked = a.optBoolean("locked", false),
                        trackIndex = a.optInt("trackIndex", 0),
                        fadeInMs = a.optLong("fadeInMs", 500L),
                        fadeOutMs = a.optLong("fadeOutMs", 500L),
                        isVoiceOver = a.optBoolean("isVoiceOver", false),
                        waveform = wave
                    )
                )
            }
        }

        val keyArr = o.optJSONArray("keyframes") ?: JSONArray()
        val keyframes = buildList {
            for (i in 0 until keyArr.length()) {
                val k = keyArr.optJSONObject(i) ?: continue
                add(
                    KeyframePoint(
                        id = k.optString("id", UUID.randomUUID().toString()),
                        timeMs = k.optLong("timeMs", 0L),
                        scale = k.optDouble("scale", 1.0).toFloat(),
                        opacity = k.optDouble("opacity", 1.0).toFloat(),
                        translateX = k.optDouble("translateX", 0.0).toFloat(),
                        translateY = k.optDouble("translateY", 0.0).toFloat()
                    )
                )
            }
        }

        return LocalProjectRecord(
            id = o.optString("id", "local_${UUID.randomUUID()}"),
            title = o.optString("title", "Untitled Edit"),
            projectType = o.optString("projectType", "VIDEO"),
            aspectRatio = o.optString("aspectRatio", AspectRatioOption.PORTRAIT_9_16.label),
            durationMs = o.optLong("durationMs", 0L),
            clipCount = o.optLong("clipCount", clips.size.toLong()),
            mediaUri = o.optString("mediaUri", ""),
            accentHex = o.optString("accentHex", "#A78BFA"),
            adjustmentsSummary = o.optString("adjustmentsSummary", "Default Grade"),
            watermarkEnabled = o.optBoolean("watermarkEnabled", true),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
            migratedToUid = o.optString("migratedToUid").takeIf { it.isNotBlank() },
            cloudProjectId = o.optString("cloudProjectId").takeIf { it.isNotBlank() },
            clips = clips,
            grade = grade,
            textLayers = textLayers,
            audioTracks = audioTracks,
            keyframes = keyframes,
            photoUri = o.optString("photoUri", ""),
            photoRotation = o.optInt("photoRotation", 0),
            photoFlipH = o.optBoolean("photoFlipH", false),
            pipOverlayUri = o.optString("pipOverlayUri", ""),
            selectedSticker = o.optString("selectedSticker").takeIf { it.isNotBlank() },
            removeVideoAudio = o.optBoolean("removeVideoAudio", false),
            exportSettings = exportSettings,
            layers = LocalLayerJsonCodec.decodeLayers(o.optJSONArray("layers")),
            tracksMeta = LocalLayerJsonCodec.decodeTracksMeta(o.optJSONObject("tracksMeta")),
            customCanvas = LocalLayerJsonCodec.decodeCustomCanvas(o.optJSONObject("customCanvas"))
        )
    }
}

suspend fun migrateLocalProjectsToCloud(
    uid: String,
    store: LocalProjectStore,
    existingCloudProjects: List<EditorProject>,
    saveCloudProject: suspend (LocalProjectRecord) -> Result<String>
): MigrationSummary {
    val pending = store.getPendingMigrationProjects(uid)
    if (pending.isEmpty()) {
        return MigrationSummary(attempted = 0, migrated = 0, skippedDuplicates = 0, failed = 0)
    }

    val existingKeys = existingCloudProjects.map {
        "${it.title.trim().lowercase()}|${it.projectType}"
    }.toMutableSet()

    var migrated = 0
    var skipped = 0
    var failed = 0

    for (local in pending) {
        val key = "${local.title.trim().lowercase()}|${local.projectType}"
        if (key in existingKeys) {
            // Do NOT overwrite an existing cloud project with the same title & type.
            skipped++
            continue
        }
        val result = saveCloudProject(local)
        result.onSuccess { cloudId ->
            store.markMigrated(local.id, uid, cloudId)
            existingKeys.add(key)
            migrated++
        }.onFailure { err ->
            Log.w(LOCAL_STORE_TAG, "Migration deferred for local project ${local.id}: ${err.message}")
            failed++
        }
    }

    return MigrationSummary(
        attempted = pending.size,
        migrated = migrated,
        skippedDuplicates = skipped,
        failed = failed
    )
}
