package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.ColorGradeState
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

private const val PRESET_STORE_TAG = "StudioPresetStore"
private const val PRESETS_V2_FILE = "pro_editor_presets_v2.json"

data class CustomColorGradePreset(
    val id: String = "cgrade_${UUID.randomUUID()}",
    val name: String,
    val grade: ColorGradeState,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CustomEffectPreset(
    val id: String = "cfx_${UUID.randomUUID()}",
    val name: String,
    val effects: List<VideoEffectItem>,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CustomTransformPreset(
    val id: String = "ctrf_${UUID.randomUUID()}",
    val name: String,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Atomic JSON store for reusable user-created Color Grading, Multi-Effect Stack,
 * and Transform presets. Supports save, rename/update, and delete across app sessions.
 */
class StudioPresetStore(private val storageDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val file = File(storageDir, PRESETS_V2_FILE)
    private val mutex = Mutex()

    private val _colorPresets = MutableStateFlow<List<CustomColorGradePreset>>(emptyList())
    val colorPresets: StateFlow<List<CustomColorGradePreset>> = _colorPresets.asStateFlow()

    private val _effectPresets = MutableStateFlow<List<CustomEffectPreset>>(emptyList())
    val effectPresets: StateFlow<List<CustomEffectPreset>> = _effectPresets.asStateFlow()

    private val _transformPresets = MutableStateFlow<List<CustomTransformPreset>>(emptyList())
    val transformPresets: StateFlow<List<CustomTransformPreset>> = _transformPresets.asStateFlow()

    init {
        loadFromDisk()
    }

    suspend fun saveColorPreset(name: String, grade: ColorGradeState): CustomColorGradePreset = mutex.withLock {
        val safeName = name.trim().ifBlank { "Color Preset" }.take(60)
        val item = CustomColorGradePreset(name = safeName, grade = grade.copy(presetName = safeName))
        val next = listOf(item) + _colorPresets.value
        _colorPresets.value = next
        withContext(Dispatchers.IO) { persistToDisk() }
        item
    }

    suspend fun updateColorPreset(id: String, newName: String, newGrade: ColorGradeState? = null): Boolean = mutex.withLock {
        val safeName = newName.trim().take(60)
        if (safeName.isBlank()) return@withLock false
        var found = false
        val next = _colorPresets.value.map { p ->
            if (p.id == id) {
                found = true
                p.copy(
                    name = safeName,
                    grade = (newGrade ?: p.grade).copy(presetName = safeName),
                    updatedAtMs = System.currentTimeMillis()
                )
            } else p
        }
        if (found) {
            _colorPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        found
    }

    suspend fun deleteColorPreset(id: String): Boolean = mutex.withLock {
        val next = _colorPresets.value.filterNot { it.id == id }
        val removed = next.size != _colorPresets.value.size
        if (removed) {
            _colorPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        removed
    }

    suspend fun saveEffectPreset(name: String, effects: List<VideoEffectItem>): CustomEffectPreset = mutex.withLock {
        val safeName = name.trim().ifBlank { "FX Stack" }.take(60)
        val item = CustomEffectPreset(
            name = safeName,
            effects = effects.sortedBy { it.order }.mapIndexed { idx, fx -> fx.copy(order = idx) }
        )
        val next = listOf(item) + _effectPresets.value
        _effectPresets.value = next
        withContext(Dispatchers.IO) { persistToDisk() }
        item
    }

    suspend fun renameEffectPreset(id: String, newName: String): Boolean = mutex.withLock {
        val safeName = newName.trim().take(60)
        if (safeName.isBlank()) return@withLock false
        var found = false
        val next = _effectPresets.value.map { p ->
            if (p.id == id) {
                found = true
                p.copy(name = safeName, updatedAtMs = System.currentTimeMillis())
            } else p
        }
        if (found) {
            _effectPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        found
    }

    suspend fun deleteEffectPreset(id: String): Boolean = mutex.withLock {
        val next = _effectPresets.value.filterNot { it.id == id }
        val removed = next.size != _effectPresets.value.size
        if (removed) {
            _effectPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        removed
    }

    suspend fun saveTransformPreset(preset: CustomTransformPreset): CustomTransformPreset = mutex.withLock {
        val safeName = preset.name.trim().ifBlank { "Transform" }.take(60)
        val item = preset.copy(name = safeName, updatedAtMs = System.currentTimeMillis())
        val next = listOf(item) + _transformPresets.value.filterNot { it.id == item.id }
        _transformPresets.value = next
        withContext(Dispatchers.IO) { persistToDisk() }
        item
    }

    suspend fun renameTransformPreset(id: String, newName: String): Boolean = mutex.withLock {
        val safeName = newName.trim().take(60)
        if (safeName.isBlank()) return@withLock false
        var found = false
        val next = _transformPresets.value.map { p ->
            if (p.id == id) {
                found = true
                p.copy(name = safeName, updatedAtMs = System.currentTimeMillis())
            } else p
        }
        if (found) {
            _transformPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        found
    }

    suspend fun deleteTransformPreset(id: String): Boolean = mutex.withLock {
        val next = _transformPresets.value.filterNot { it.id == id }
        val removed = next.size != _transformPresets.value.size
        if (removed) {
            _transformPresets.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        removed
    }

    private fun loadFromDisk() {
        try {
            if (!file.exists()) return
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return
            val root = JSONObject(raw)

            val colorArr = root.optJSONArray("colorPresets") ?: JSONArray()
            _colorPresets.value = buildList {
                for (i in 0 until colorArr.length()) {
                    val o = colorArr.optJSONObject(i) ?: continue
                    val g = o.optJSONObject("grade") ?: continue
                    add(
                        CustomColorGradePreset(
                            id = o.optString("id", "cgrade_${UUID.randomUUID()}"),
                            name = o.optString("name", "Color Preset"),
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                            grade = decodeGrade(g)
                        )
                    )
                }
            }

            val fxArr = root.optJSONArray("effectPresets") ?: JSONArray()
            _effectPresets.value = buildList {
                for (i in 0 until fxArr.length()) {
                    val o = fxArr.optJSONObject(i) ?: continue
                    val itemsArr = o.optJSONArray("effects") ?: JSONArray()
                    val effects = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val e = itemsArr.optJSONObject(j) ?: continue
                            val type = runCatching { VideoEffectType.valueOf(e.optString("type")) }.getOrNull() ?: continue
                            add(
                                VideoEffectItem(
                                    id = e.optString("id", UUID.randomUUID().toString()),
                                    type = type,
                                    intensity = e.optDouble("intensity", 0.5).toFloat().coerceIn(0f, 1f),
                                    enabled = e.optBoolean("enabled", true),
                                    order = e.optInt("order", j),
                                    paramHex = e.optLong("paramHex", 0xFF8B6BFF)
                                )
                            )
                        }
                    }
                    add(
                        CustomEffectPreset(
                            id = o.optString("id", "cfx_${UUID.randomUUID()}"),
                            name = o.optString("name", "FX Stack"),
                            effects = effects,
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }

            val trArr = root.optJSONArray("transformPresets") ?: JSONArray()
            _transformPresets.value = buildList {
                for (i in 0 until trArr.length()) {
                    val o = trArr.optJSONObject(i) ?: continue
                    add(
                        CustomTransformPreset(
                            id = o.optString("id", "ctrf_${UUID.randomUUID()}"),
                            name = o.optString("name", "Transform"),
                            posX = o.optDouble("posX", 0.5).toFloat(),
                            posY = o.optDouble("posY", 0.5).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat(),
                            rotationDegrees = o.optDouble("rotationDegrees", 0.0).toFloat(),
                            opacity = o.optDouble("opacity", 1.0).toFloat(),
                            anchorX = o.optDouble("anchorX", 0.5).toFloat(),
                            anchorY = o.optDouble("anchorY", 0.5).toFloat(),
                            flipHorizontal = o.optBoolean("flipHorizontal", false),
                            flipVertical = o.optBoolean("flipVertical", false),
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(PRESET_STORE_TAG, "Failed to read presets v2: ${e.message}", e)
        }
    }

    private fun persistToDisk() {
        try {
            if (!storageDir.exists()) storageDir.mkdirs()
            val root = JSONObject().apply {
                put("version", 2)
                put("colorPresets", JSONArray().apply {
                    _colorPresets.value.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("updatedAtMs", p.updatedAtMs)
                            put("grade", encodeGrade(p.grade))
                        })
                    }
                })
                put("effectPresets", JSONArray().apply {
                    _effectPresets.value.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("updatedAtMs", p.updatedAtMs)
                            put("effects", JSONArray().apply {
                                p.effects.forEach { fx ->
                                    put(JSONObject().apply {
                                        put("id", fx.id)
                                        put("type", fx.type.name)
                                        put("intensity", fx.intensity.toDouble())
                                        put("enabled", fx.enabled)
                                        put("order", fx.order)
                                        put("paramHex", fx.paramHex)
                                    })
                                }
                            })
                        })
                    }
                })
                put("transformPresets", JSONArray().apply {
                    _transformPresets.value.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("posX", p.posX.toDouble())
                            put("posY", p.posY.toDouble())
                            put("scale", p.scale.toDouble())
                            put("rotationDegrees", p.rotationDegrees.toDouble())
                            put("opacity", p.opacity.toDouble())
                            put("anchorX", p.anchorX.toDouble())
                            put("anchorY", p.anchorY.toDouble())
                            put("flipHorizontal", p.flipHorizontal)
                            put("flipVertical", p.flipVertical)
                            put("updatedAtMs", p.updatedAtMs)
                        })
                    }
                })
            }
            val tmp = File(storageDir, "$PRESETS_V2_FILE.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(PRESET_STORE_TAG, "Failed to write presets v2: ${e.message}", e)
        }
    }

    private fun encodeGrade(g: ColorGradeState): JSONObject = JSONObject().apply {
        put("presetName", g.presetName)
        put("brightness", g.brightness.toDouble())
        put("contrast", g.contrast.toDouble())
        put("saturation", g.saturation.toDouble())
        put("exposure", g.exposure.toDouble())
        put("highlights", g.highlights.toDouble())
        put("shadows", g.shadows.toDouble())
        put("temperature", g.temperature.toDouble())
        put("tint", g.tint.toDouble())
        put("redGain", g.redGain.toDouble())
        put("greenGain", g.greenGain.toDouble())
        put("blueGain", g.blueGain.toDouble())
        put("vignette", g.vignette.toDouble())
        put("sharpen", g.sharpen.toDouble())
        put("fade", g.fade.toDouble())
        put("grain", g.grain.toDouble())
        put("blurRadius", g.blurRadius.toDouble())
        put("vibrance", g.vibrance.toDouble())
        put("gamma", g.gamma.toDouble())
    }

    private fun decodeGrade(o: JSONObject): ColorGradeState = ColorGradeState(
        presetName = o.optString("presetName", "Custom"),
        brightness = o.optDouble("brightness", 0.0).toFloat(),
        contrast = o.optDouble("contrast", 1.0).toFloat(),
        saturation = o.optDouble("saturation", 1.0).toFloat(),
        exposure = o.optDouble("exposure", 0.0).toFloat(),
        highlights = o.optDouble("highlights", 0.0).toFloat(),
        shadows = o.optDouble("shadows", 0.0).toFloat(),
        temperature = o.optDouble("temperature", 0.0).toFloat(),
        tint = o.optDouble("tint", 0.0).toFloat(),
        redGain = o.optDouble("redGain", 1.0).toFloat(),
        greenGain = o.optDouble("greenGain", 1.0).toFloat(),
        blueGain = o.optDouble("blueGain", 1.0).toFloat(),
        vignette = o.optDouble("vignette", 0.0).toFloat(),
        sharpen = o.optDouble("sharpen", 0.0).toFloat(),
        fade = o.optDouble("fade", 0.0).toFloat(),
        grain = o.optDouble("grain", 0.0).toFloat(),
        blurRadius = o.optDouble("blurRadius", 0.0).toFloat(),
        vibrance = o.optDouble("vibrance", 0.0).toFloat(),
        gamma = o.optDouble("gamma", 1.0).toFloat()
    )
}
