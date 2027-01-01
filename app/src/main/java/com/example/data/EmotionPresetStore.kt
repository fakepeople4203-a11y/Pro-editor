package com.example.data

import android.content.Context
import com.example.engine.EmotionCategory
import com.example.model.TextInAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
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

data class EmotionSyncPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val emotion: EmotionCategory,
    val font: TextScriptFont = emotion.suggestedFont,
    val colorHex: Long = 0xFFF5F3FF,
    val inAnimation: TextInAnimation = emotion.recommendedInAnim,
    val outAnimation: TextOutAnimation = emotion.recommendedOutAnim,
    val pauseBetweenLinesMs: Long = emotion.pauseBetweenLinesMs,
    val animationIntensity: Float = 1f,
    val applyGrade: Boolean = true,
    val isBuiltIn: Boolean = false
)

/**
 * Persistent local JSON library for editable Emotion Sync presets.
 */
class EmotionPresetStore(private val storageDir: File) {

    constructor(context: Context) : this(File(context.filesDir, "signature_features").apply { mkdirs() })

    private val file = File(storageDir, "emotion_presets_v1.json")
    private val mutex = Mutex()

    private val _presets = MutableStateFlow<List<EmotionSyncPreset>>(emptyList())
    val presets: StateFlow<List<EmotionSyncPreset>> = _presets.asStateFlow()

    init {
        storageDir.mkdirs()
        _presets.value = loadSync()
    }

    suspend fun savePreset(preset: EmotionSyncPreset): EmotionSyncPreset = mutex.withLock {
        val clean = preset.copy(isBuiltIn = false)
        val cur = _presets.value
        val updated = if (cur.any { it.id == clean.id }) {
            cur.map { if (it.id == clean.id) clean else it }
        } else {
            listOf(clean) + cur
        }
        _presets.value = updated
        persist(updated)
        clean
    }

    suspend fun deletePreset(id: String): Boolean = mutex.withLock {
        val before = _presets.value
        val after = before.filterNot { it.id == id }
        if (after.size == before.size) return false
        _presets.value = after
        persist(after)
        true
    }

    private fun builtInPresets(): List<EmotionSyncPreset> = EmotionCategory.entries.map { cat ->
        EmotionSyncPreset(
            id = "preset_emo_${cat.id.lowercase()}",
            name = "${cat.label} Sync",
            emotion = cat,
            isBuiltIn = true
        )
    }

    private suspend fun persist(list: List<EmotionSyncPreset>) {
        withContext(Dispatchers.IO) {
            val arr = JSONArray()
            list.forEach { p ->
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("emotion", p.emotion.id)
                        put("font", p.font.name)
                        put("colorHex", p.colorHex)
                        put("inAnim", p.inAnimation.name)
                        put("outAnim", p.outAnimation.name)
                        put("pauseMs", p.pauseBetweenLinesMs)
                        put("intensity", p.animationIntensity.toDouble())
                        put("applyGrade", p.applyGrade)
                        put("isBuiltIn", p.isBuiltIn)
                    }
                )
            }
            file.parentFile?.mkdirs()
            file.writeText(arr.toString())
        }
    }

    private fun loadSync(): List<EmotionSyncPreset> {
        if (!file.exists()) return builtInPresets()
        return try {
            val arr = JSONArray(file.readText())
            val loaded = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val emo = EmotionCategory.fromId(o.optString("emotion"))
                    add(
                        EmotionSyncPreset(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", "${emo.label} Preset"),
                            emotion = emo,
                            font = TextScriptFont.entries.firstOrNull { it.name == o.optString("font") } ?: emo.suggestedFont,
                            colorHex = o.optLong("colorHex", 0xFFF5F3FF),
                            inAnimation = TextInAnimation.entries.firstOrNull { it.name == o.optString("inAnim") } ?: emo.recommendedInAnim,
                            outAnimation = TextOutAnimation.entries.firstOrNull { it.name == o.optString("outAnim") } ?: emo.recommendedOutAnim,
                            pauseBetweenLinesMs = o.optLong("pauseMs", emo.pauseBetweenLinesMs),
                            animationIntensity = o.optDouble("intensity", 1.0).toFloat(),
                            applyGrade = o.optBoolean("applyGrade", true),
                            isBuiltIn = o.optBoolean("isBuiltIn", false)
                        )
                    )
                }
            }
            if (loaded.isEmpty()) builtInPresets() else loaded
        } catch (_: Exception) {
            builtInPresets()
        }
    }
}
