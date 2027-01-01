package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Independent version snapshot attached to a parent project ID.
 * Preserves original media URIs while isolating clips, layers, color grades,
 * audio tracks, canvas settings, and export preferences per version.
 */
data class ProjectVersionRecord(
    val id: String = "ver_${UUID.randomUUID()}",
    val parentProjectId: String,
    val versionNumber: Int,
    val name: String,
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val snapshot: LocalProjectRecord
) {
    val clipCount: Int get() = snapshot.clips.size
    val layerCount: Int get() = snapshot.layers.size
    val audioCount: Int get() = snapshot.audioTracks.size
    val durationMs: Long get() = snapshot.durationMs
    val gradePreset: String get() = snapshot.grade.presetName
}

data class VersionSwitchResult(
    val targetVersion: ProjectVersionRecord,
    val autoBackupVersion: ProjectVersionRecord?
)

/**
 * JSON-backed store for One Project, Multi-Version Studio.
 * Stores version stacks cleanly under `project_versions/<sanitizedProjectId>_versions_v1.json`
 * reusing [LocalProjectStore.encodeProject], [LocalProjectStore.decodeProject],
 * and [LocalProjectStore.atomicWrite].
 */
class ProjectVersionStore(
    private val context: Context,
    private val localProjectStore: LocalProjectStore = LocalProjectStore(context),
    private val storageDir: File = File(context.filesDir, "project_versions")
) {
    private fun versionsFileFor(parentProjectId: String): File {
        if (!storageDir.exists()) storageDir.mkdirs()
        val safeId = parentProjectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        return File(storageDir, "${safeId}_versions_v1.json")
    }

    private fun readList(parentProjectId: String): MutableList<ProjectVersionRecord> {
        val file = versionsFileFor(parentProjectId)
        if (!file.exists()) return mutableListOf()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8).trim()
            if (raw.isEmpty()) return mutableListOf()
            val arr = JSONArray(raw)
            val result = mutableListOf<ProjectVersionRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                runCatching { decodeVersion(obj) }.getOrNull()?.let { result.add(it) }
            }
            result
        }.getOrElse { mutableListOf() }
    }

    private fun writeList(parentProjectId: String, versions: List<ProjectVersionRecord>) {
        val arr = JSONArray()
        versions.forEach { v -> arr.put(encodeVersion(v)) }
        localProjectStore.atomicWrite(versionsFileFor(parentProjectId), arr.toString())
    }

    @Synchronized
    fun listVersions(parentProjectId: String): List<ProjectVersionRecord> {
        if (parentProjectId.isBlank()) return emptyList()
        return readList(parentProjectId).sortedByDescending { it.versionNumber }
    }

    @Synchronized
    fun createVersion(
        parentProjectId: String,
        name: String,
        notes: String = "",
        snapshot: LocalProjectRecord
    ): ProjectVersionRecord {
        val current = readList(parentProjectId)
        val nextNumber = (current.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        // Keep parent project id intact inside the snapshot so switching back updates the right project.
        val isolatedSnapshot = snapshot.copy(
            id = parentProjectId,
            updatedAtMs = now
        )
        val record = ProjectVersionRecord(
            parentProjectId = parentProjectId,
            versionNumber = nextNumber,
            name = name.trim().ifBlank { "Version $nextNumber" },
            notes = notes.trim(),
            createdAtMs = now,
            updatedAtMs = now,
            snapshot = isolatedSnapshot
        )
        current.add(record)
        writeList(parentProjectId, current)
        return record
    }

    @Synchronized
    fun duplicateVersion(
        parentProjectId: String,
        sourceVersionId: String,
        customName: String? = null
    ): ProjectVersionRecord? {
        val current = readList(parentProjectId)
        val source = current.firstOrNull { it.id == sourceVersionId } ?: return null
        val nextNumber = (current.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        val copyRecord = source.copy(
            id = "ver_${UUID.randomUUID()}",
            versionNumber = nextNumber,
            name = customName?.trim()?.takeIf { it.isNotEmpty() } ?: "${source.name} Copy",
            createdAtMs = now,
            updatedAtMs = now,
            snapshot = source.snapshot.copy(id = parentProjectId, updatedAtMs = now)
        )
        current.add(copyRecord)
        writeList(parentProjectId, current)
        return copyRecord
    }

    @Synchronized
    fun renameVersion(
        parentProjectId: String,
        versionId: String,
        newName: String,
        newNotes: String? = null
    ): ProjectVersionRecord? {
        val trimmedName = newName.trim()
        if (trimmedName.isEmpty()) return null
        val current = readList(parentProjectId)
        val idx = current.indexOfFirst { it.id == versionId }
        if (idx < 0) return null
        val updated = current[idx].copy(
            name = trimmedName,
            notes = newNotes?.trim() ?: current[idx].notes,
            updatedAtMs = System.currentTimeMillis()
        )
        current[idx] = updated
        writeList(parentProjectId, current)
        return updated
    }

    @Synchronized
    fun deleteVersion(parentProjectId: String, versionId: String): Boolean {
        val current = readList(parentProjectId)
        val removed = current.removeAll { it.id == versionId }
        if (removed) writeList(parentProjectId, current)
        return removed
    }

    /**
     * Safely prepares to switch to [targetVersionId].
     * When [backupActiveSnapshot] is true and [activeSnapshot] is provided, saves an automatic
     * recovery snapshot of the current active workspace before returning the target version.
     */
    @Synchronized
    fun switchToVersion(
        parentProjectId: String,
        targetVersionId: String,
        activeSnapshot: LocalProjectRecord?,
        backupActiveSnapshot: Boolean = true
    ): VersionSwitchResult? {
        val current = readList(parentProjectId)
        val target = current.firstOrNull { it.id == targetVersionId } ?: return null
        val backup = if (backupActiveSnapshot && activeSnapshot != null) {
            val nextNumber = (current.maxOfOrNull { it.versionNumber } ?: 0) + 1
            val now = System.currentTimeMillis()
            val autoBackup = ProjectVersionRecord(
                parentProjectId = parentProjectId,
                versionNumber = nextNumber,
                name = "Auto-Backup before ${target.name}".take(48),
                notes = "Created automatically when switching versions.",
                createdAtMs = now,
                updatedAtMs = now,
                snapshot = activeSnapshot.copy(id = parentProjectId, updatedAtMs = now)
            )
            current.add(autoBackup)
            writeList(parentProjectId, current)
            autoBackup
        } else {
            null
        }
        return VersionSwitchResult(targetVersion = target, autoBackupVersion = backup)
    }

    @Synchronized
    fun allVersionCounts(): Map<String, Int> {
        if (!storageDir.exists()) return emptyMap()
        val files = storageDir.listFiles { f -> f.isFile && f.name.endsWith("_versions_v1.json") } ?: return emptyMap()
        val counts = mutableMapOf<String, Int>()
        files.forEach { file ->
            runCatching {
                val arr = JSONArray(file.readText(Charsets.UTF_8))
                if (arr.length() > 0) {
                    val parentId = arr.optJSONObject(0)?.optString("parentProjectId").orEmpty()
                    if (parentId.isNotBlank()) counts[parentId] = arr.length()
                }
            }
        }
        return counts
    }

    private fun encodeVersion(v: ProjectVersionRecord): JSONObject = JSONObject().apply {
        put("id", v.id)
        put("parentProjectId", v.parentProjectId)
        put("versionNumber", v.versionNumber)
        put("name", v.name)
        put("notes", v.notes)
        put("createdAtMs", v.createdAtMs)
        put("updatedAtMs", v.updatedAtMs)
        put("snapshot", localProjectStore.encodeProject(v.snapshot))
    }

    private fun decodeVersion(o: JSONObject): ProjectVersionRecord {
        val snapObj = o.getJSONObject("snapshot")
        val parentId = o.optString("parentProjectId", snapObj.optString("id", ""))
        require(parentId.isNotBlank()) { "Missing parentProjectId in version record" }
        return ProjectVersionRecord(
            id = o.optString("id", "ver_${UUID.randomUUID()}"),
            parentProjectId = parentId,
            versionNumber = o.optInt("versionNumber", 1),
            name = o.optString("name", "Version 1"),
            notes = o.optString("notes", ""),
            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
            snapshot = localProjectStore.decodeProject(snapObj)
        )
    }
}
