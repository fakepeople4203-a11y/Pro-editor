package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Metadata and serialized snapshot record for a Timeline Time Machine entry.
 * Pairs 1:1 with [com.example.viewmodel.EditorSnapshot] entries in EditorViewModel's
 * existing undo stack so there is never a conflicting second history engine.
 */
data class HistoryEntry(
    val id: String = "hist_${UUID.randomUUID()}",
    val projectId: String,
    val label: String,
    val category: String = "EDIT",
    val timestampMs: Long = System.currentTimeMillis(),
    val clipCount: Int = 0,
    val layerCount: Int = 0,
    val audioCount: Int = 0,
    val durationMs: Long = 0L,
    val aspectRatioLabel: String = "9:16",
    val gradePreset: String = "Natural",
    val snapshot: LocalProjectRecord? = null
) {
    fun summarySubtitle(): String {
        val sec = (durationMs / 1000L).coerceAtLeast(0L)
        return "${clipCount} clips • ${layerCount} layers • ${audioCount} audio • ${sec}s • $gradePreset"
    }
}

/**
 * Persistent JSON store for Timeline Time Machine checkpoints.
 * Reuses [LocalProjectStore.encodeProject], [LocalProjectStore.decodeProject],
 * and [LocalProjectStore.atomicWrite] with zero codec duplication.
 */
class TimelineTimeMachineStore(
    private val context: Context,
    private val localProjectStore: LocalProjectStore = LocalProjectStore(context),
    private val storageDir: File = File(context.filesDir, "signature_features")
) {
    private val historyFile: File
        get() {
            if (!storageDir.exists()) storageDir.mkdirs()
            return File(storageDir, "timeline_history_v1.json")
        }

    private fun safeLoadAll(): MutableList<HistoryEntry> {
        val file = historyFile
        if (!file.exists()) return mutableListOf()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8).trim()
            if (raw.isEmpty()) return mutableListOf()
            val arr = JSONArray(raw)
            val result = mutableListOf<HistoryEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                runCatching { decodeEntry(obj) }.getOrNull()?.let { result.add(it) }
            }
            result
        }.getOrElse {
            // Gracefully preserve workspace usability if history JSON is corrupted.
            mutableListOf()
        }
    }

    private fun saveAll(entries: List<HistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { entry ->
            runCatching { encodeEntry(entry) }.getOrNull()?.let { arr.put(it) }
        }
        localProjectStore.atomicWrite(historyFile, arr.toString())
    }

    @Synchronized
    fun listEntries(projectId: String): List<HistoryEntry> {
        if (projectId.isBlank()) return emptyList()
        return safeLoadAll()
            .filter { it.projectId == projectId }
            .sortedByDescending { it.timestampMs }
    }

    @Synchronized
    fun appendEntry(entry: HistoryEntry): List<HistoryEntry> {
        val all = safeLoadAll()
        all.removeAll { it.id == entry.id }
        all.add(entry)
        // Enforce cap of MAX_ENTRIES_PER_PROJECT newest snapshots per project.
        val grouped = all.groupBy { it.projectId }
        val trimmed = grouped.values.flatMap { group ->
            group.sortedByDescending { it.timestampMs }.take(MAX_ENTRIES_PER_PROJECT)
        }.sortedByDescending { it.timestampMs }
        saveAll(trimmed)
        return trimmed.filter { it.projectId == entry.projectId }
    }

    @Synchronized
    fun replaceProjectEntries(projectId: String, entries: List<HistoryEntry>) {
        val others = safeLoadAll().filterNot { it.projectId == projectId }
        val capped = entries.sortedByDescending { it.timestampMs }.take(MAX_ENTRIES_PER_PROJECT)
        saveAll(others + capped)
    }

    @Synchronized
    fun deleteEntry(projectId: String, entryId: String): List<HistoryEntry> {
        val all = safeLoadAll()
        all.removeAll { it.projectId == projectId && it.id == entryId }
        saveAll(all)
        return all.filter { it.projectId == projectId }.sortedByDescending { it.timestampMs }
    }

    @Synchronized
    fun clearProjectHistory(projectId: String) {
        val remaining = safeLoadAll().filterNot { it.projectId == projectId }
        saveAll(remaining)
    }

    @Synchronized
    fun allEntryCounts(): Map<String, Int> {
        return safeLoadAll().groupingBy { it.projectId }.eachCount()
    }

    private fun encodeEntry(entry: HistoryEntry): JSONObject = JSONObject().apply {
        put("id", entry.id)
        put("projectId", entry.projectId)
        put("label", entry.label)
        put("category", entry.category)
        put("timestampMs", entry.timestampMs)
        put("clipCount", entry.clipCount)
        put("layerCount", entry.layerCount)
        put("audioCount", entry.audioCount)
        put("durationMs", entry.durationMs)
        put("aspectRatioLabel", entry.aspectRatioLabel)
        put("gradePreset", entry.gradePreset)
        if (entry.snapshot != null) {
            put("snapshot", localProjectStore.encodeProject(entry.snapshot))
        }
    }

    private fun decodeEntry(o: JSONObject): HistoryEntry {
        val projectId = o.optString("projectId", "").trim()
        require(projectId.isNotEmpty()) { "Missing projectId in history entry" }
        val snapObj = o.optJSONObject("snapshot")
        val decodedSnapshot = snapObj?.let { runCatching { localProjectStore.decodeProject(it) }.getOrNull() }
        return HistoryEntry(
            id = o.optString("id", "hist_${UUID.randomUUID()}"),
            projectId = projectId,
            label = o.optString("label", "Edit Checkpoint"),
            category = o.optString("category", "EDIT"),
            timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
            clipCount = o.optInt("clipCount", decodedSnapshot?.clips?.size ?: 0),
            layerCount = o.optInt("layerCount", decodedSnapshot?.layers?.size ?: 0),
            audioCount = o.optInt("audioCount", decodedSnapshot?.audioTracks?.size ?: 0),
            durationMs = o.optLong("durationMs", decodedSnapshot?.durationMs ?: 0L),
            aspectRatioLabel = o.optString("aspectRatioLabel", decodedSnapshot?.aspectRatio ?: "9:16"),
            gradePreset = o.optString("gradePreset", decodedSnapshot?.grade?.presetName ?: "Natural"),
            snapshot = decodedSnapshot
        )
    }

    companion object {
        const val MAX_ENTRIES_PER_PROJECT = 30
    }
}
