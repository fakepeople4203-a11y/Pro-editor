package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.example.engine.FontFileValidator
import java.io.File
import java.util.UUID

private const val LIBRARY_TAG = "StudioLibraryStore"
private const val LIBRARY_FILE_NAME = "studio_library_v1.json"

enum class ImportCategory(val label: String) {
    VIDEO("Videos"),
    PHOTO("Photos"),
    AUDIO("Audio"),
    FONT("Fonts"),
    STICKER("Stickers"),
    XML("XML Projects")
}

data class ImportedFontRecord(
    val id: String = "font_${UUID.randomUUID()}",
    val displayName: String,
    val filePath: String,
    val extension: String,
    val category: String = "Custom",
    val sizeBytes: Long = 0L,
    val importedAtMs: Long = System.currentTimeMillis(),
    val fontFamily: String = "",
    val supportsArabicUrdu: Boolean = false,
    val isFavorite: Boolean = false
) {
    fun isFileAvailable(): Boolean {
        val f = File(filePath)
        return f.exists() && f.length() > 0L
    }

    fun loadTypeface(): Typeface? {
        if (!isFileAvailable()) return null
        return runCatching { Typeface.createFromFile(File(filePath)) }.getOrNull()
    }
}

data class ImportedAssetRecord(
    val id: String = "imp_${UUID.randomUUID()}",
    val category: ImportCategory,
    val displayName: String,
    val uriString: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val importedAtMs: Long = System.currentTimeMillis()
) {
    val uri: Uri get() = Uri.parse(uriString)
}

data class ExportHistoryRecord(
    val id: String = "exp_${UUID.randomUUID()}",
    val fileName: String,
    val filePath: String,
    val mediaType: String, // VIDEO | PHOTO
    val mimeType: String,
    val resolutionLabel: String,
    val fps: Int = 0,
    val codec: String = "",
    val sizeBytes: Long = 0L,
    val exportedAtMs: Long = System.currentTimeMillis()
)

data class UserTemplateRecord(
    val id: String = "utpl_${UUID.randomUUID()}",
    val title: String,
    val category: String,
    val aspectRatio: String,
    val sourceProjectId: String = "",
    val durationMs: Long = 0L,
    val summary: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Atomic JSON store for Pro Editor's persistent user libraries:
 * - My Fonts (real TTF/OTF files copied safely into app storage)
 * - Import Center (videos, photos, audio, stickers, XML projects with duplicate detection)
 * - Export History (real completed MP4/JPG/PNG exports)
 * - My Templates (user-created reusable templates)
 */
class StudioLibraryStore(private val storageDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val file = File(storageDir, LIBRARY_FILE_NAME)
    private val mutex = Mutex()

    private val _fonts = MutableStateFlow<List<ImportedFontRecord>>(emptyList())
    val fonts: StateFlow<List<ImportedFontRecord>> = _fonts.asStateFlow()

    private val _favoriteFontIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteFontIds: StateFlow<Set<String>> = _favoriteFontIds.asStateFlow()

    private val _imports = MutableStateFlow<List<ImportedAssetRecord>>(emptyList())
    val imports: StateFlow<List<ImportedAssetRecord>> = _imports.asStateFlow()

    private val _exportHistory = MutableStateFlow<List<ExportHistoryRecord>>(emptyList())
    val exportHistory: StateFlow<List<ExportHistoryRecord>> = _exportHistory.asStateFlow()

    private val _userTemplates = MutableStateFlow<List<UserTemplateRecord>>(emptyList())
    val userTemplates: StateFlow<List<UserTemplateRecord>> = _userTemplates.asStateFlow()

    init {
        loadFromDisk()
    }

    suspend fun importFontFromUri(
        context: Context,
        uri: Uri,
        category: String = "Custom"
    ): Result<ImportedFontRecord> = withContext(Dispatchers.IO) {
        val meta = queryUriMeta(context, uri)
        val rawName = meta.first.ifBlank { "CustomFont_${System.currentTimeMillis()}.ttf" }
        val ext = rawName.substringAfterLast('.', "").lowercase()
        val allowed = setOf("ttf", "otf", "ttc")
        if (ext.isNotBlank() && ext !in allowed) {
            return@withContext Result.failure(
                IllegalArgumentException("Unsupported font format (.$ext). Please select a .ttf or .otf file.")
            )
        }
        val safeExt = if (ext in allowed) ext else "ttf"
        val cleanDisplay = rawName.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Imported Font" }

        val fontsDir = File(storageDir, "custom_fonts").apply { mkdirs() }
        val outFile = File(fontsDir, "font_${System.currentTimeMillis()}_${cleanDisplay.replace(Regex("[^a-zA-Z0-9]+"), "_").take(24)}.$safeExt")
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open selected font file. Check permissions and try again."))
            stream.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                outFile.delete()
                return@withContext Result.failure(IllegalStateException("Selected font file was empty."))
            }
            // Real binary sfnt validation + metadata/script inspection
            val inspection = FontFileValidator.inspectFontFile(outFile)
            if (!inspection.isValid) {
                outFile.delete()
                return@withContext Result.failure(
                    IllegalArgumentException(inspection.errorMessage ?: "Invalid font file.")
                )
            }
            val resolvedFamily = inspection.familyName ?: cleanDisplay
            val resolvedCategory = when {
                category != "Custom" && category.isNotBlank() -> category.trim()
                inspection.supportsArabicUrdu -> "Urdu/Arabic"
                else -> "Custom"
            }
            val record = ImportedFontRecord(
                displayName = resolvedFamily,
                filePath = outFile.absolutePath,
                extension = inspection.formatLabel.ifBlank { safeExt.uppercase() },
                category = resolvedCategory,
                sizeBytes = outFile.length(),
                fontFamily = resolvedFamily,
                supportsArabicUrdu = inspection.supportsArabicUrdu,
                isFavorite = false
            )
            mutex.withLock {
                val duplicate = _fonts.value.any {
                    it.displayName.equals(record.displayName, ignoreCase = true) && it.sizeBytes == record.sizeBytes
                }
                if (duplicate) {
                    outFile.delete()
                    return@withContext Result.failure(IllegalArgumentException("Font \"$resolvedFamily\" is already in My Fonts."))
                }
                _fonts.value = listOf(record) + _fonts.value
                persistToDisk()
            }
            // Mirror into recent imports
            recordImportAsset(
                ImportedAssetRecord(
                    category = ImportCategory.FONT,
                    displayName = "$resolvedFamily.$safeExt",
                    uriString = Uri.fromFile(outFile).toString(),
                    mimeType = "font/$safeExt",
                    sizeBytes = record.sizeBytes
                )
            )
            Result.success(record)
        } catch (e: Exception) {
            outFile.delete()
            Result.failure(IllegalStateException("Failed to import font: ${e.localizedMessage ?: "Invalid file"}", e))
        }
    }

    suspend fun toggleFavoriteFont(fontId: String): Boolean = mutex.withLock {
        val current = _favoriteFontIds.value
        val nowFavorite = fontId !in current
        _favoriteFontIds.value = if (nowFavorite) current + fontId else current - fontId
        _fonts.value = _fonts.value.map {
            if (it.id == fontId) it.copy(isFavorite = nowFavorite) else it
        }
        withContext(Dispatchers.IO) { persistToDisk() }
        nowFavorite
    }

    suspend fun deleteFont(fontId: String): Boolean = mutex.withLock {
        val target = _fonts.value.firstOrNull { it.id == fontId } ?: return@withLock false
        withContext(Dispatchers.IO) {
            runCatching { File(target.filePath).delete() }
        }
        _fonts.value = _fonts.value.filterNot { it.id == fontId }
        _favoriteFontIds.value = _favoriteFontIds.value - fontId
        withContext(Dispatchers.IO) { persistToDisk() }
        true
    }

    suspend fun renameFont(fontId: String, newDisplayName: String): Result<ImportedFontRecord> = mutex.withLock {
        val clean = newDisplayName.trim().take(48)
        if (clean.isBlank()) {
            return@withLock Result.failure(IllegalArgumentException("Font name cannot be empty."))
        }
        val current = _fonts.value.firstOrNull { it.id == fontId }
            ?: return@withLock Result.failure(IllegalArgumentException("Font not found."))
        val updated = current.copy(displayName = clean)
        _fonts.value = _fonts.value.map { if (it.id == fontId) updated else it }
        withContext(Dispatchers.IO) { persistToDisk() }
        Result.success(updated)
    }

    suspend fun registerPickedAsset(
        context: Context,
        uri: Uri,
        category: ImportCategory
    ): Result<ImportedAssetRecord> = withContext(Dispatchers.IO) {
        try {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val (rawName, size) = queryUriMeta(context, uri)
            val mime = context.contentResolver.getType(uri).orEmpty()
            val safeName = rawName.ifBlank { "${category.label}_${System.currentTimeMillis()}" }
            val record = ImportedAssetRecord(
                category = category,
                displayName = safeName,
                uriString = uri.toString(),
                mimeType = mime,
                sizeBytes = size
            )
            val saved = recordImportAsset(record)
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not import file: ${e.localizedMessage ?: "Permission denied"}", e))
        }
    }

    suspend fun recordImportAsset(record: ImportedAssetRecord): ImportedAssetRecord = mutex.withLock {
        val existing = _imports.value.firstOrNull {
            it.category == record.category && it.uriString == record.uriString
        }
        val next = if (existing != null) {
            listOf(existing.copy(importedAtMs = System.currentTimeMillis())) +
                _imports.value.filterNot { it.id == existing.id }
        } else {
            listOf(record) + _imports.value.take(199)
        }
        _imports.value = next
        withContext(Dispatchers.IO) { persistToDisk() }
        existing ?: record
    }

    suspend fun deleteImport(importId: String): Boolean = mutex.withLock {
        val next = _imports.value.filterNot { it.id == importId }
        val changed = next.size != _imports.value.size
        if (changed) {
            _imports.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        changed
    }

    suspend fun recordExport(record: ExportHistoryRecord) = mutex.withLock {
        _exportHistory.value = listOf(record) + _exportHistory.value.take(99)
        withContext(Dispatchers.IO) { persistToDisk() }
    }

    suspend fun deleteExportRecord(id: String): Boolean = mutex.withLock {
        val next = _exportHistory.value.filterNot { it.id == id }
        val changed = next.size != _exportHistory.value.size
        if (changed) {
            _exportHistory.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        changed
    }

    suspend fun saveUserTemplate(template: UserTemplateRecord): UserTemplateRecord = mutex.withLock {
        val next = listOf(template) + _userTemplates.value.filterNot { it.id == template.id }
        _userTemplates.value = next
        withContext(Dispatchers.IO) { persistToDisk() }
        template
    }

    suspend fun deleteUserTemplate(id: String): Boolean = mutex.withLock {
        val next = _userTemplates.value.filterNot { it.id == id }
        val changed = next.size != _userTemplates.value.size
        if (changed) {
            _userTemplates.value = next
            withContext(Dispatchers.IO) { persistToDisk() }
        }
        changed
    }

    private fun queryUriMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = ""
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }
        }
        if (name.isBlank()) {
            name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        }
        return name to size
    }

    private fun loadFromDisk() {
        try {
            if (!file.exists()) return
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return
            val root = JSONObject(raw)

            val favArr = root.optJSONArray("favoriteFontIds") ?: JSONArray()
            val favSet = buildSet {
                for (i in 0 until favArr.length()) {
                    val fid = favArr.optString(i)
                    if (fid.isNotBlank()) add(fid)
                }
            }
            val fontsArr = root.optJSONArray("fonts") ?: JSONArray()
            _fonts.value = buildList {
                for (i in 0 until fontsArr.length()) {
                    val o = fontsArr.optJSONObject(i) ?: continue
                    val path = o.optString("filePath")
                    if (path.isBlank()) continue
                    val id = o.optString("id", UUID.randomUUID().toString())
                    val isFav = o.optBoolean("isFavorite", false) || id in favSet
                    add(
                        ImportedFontRecord(
                            id = id,
                            displayName = o.optString("displayName", "Custom Font"),
                            filePath = path,
                            extension = o.optString("extension", "TTF"),
                            category = o.optString("category", "Custom"),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            importedAtMs = o.optLong("importedAtMs", System.currentTimeMillis()),
                            fontFamily = o.optString("fontFamily", o.optString("displayName", "")),
                            supportsArabicUrdu = o.optBoolean("supportsArabicUrdu", false),
                            isFavorite = isFav
                        )
                    )
                }
            }
            _favoriteFontIds.value = favSet + _fonts.value.filter { it.isFavorite }.map { it.id }

            val impArr = root.optJSONArray("imports") ?: JSONArray()
            _imports.value = buildList {
                for (i in 0 until impArr.length()) {
                    val o = impArr.optJSONObject(i) ?: continue
                    val cat = runCatching { ImportCategory.valueOf(o.optString("category")) }.getOrDefault(ImportCategory.VIDEO)
                    add(
                        ImportedAssetRecord(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            category = cat,
                            displayName = o.optString("displayName", "Imported Asset"),
                            uriString = o.optString("uriString"),
                            mimeType = o.optString("mimeType"),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            importedAtMs = o.optLong("importedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }

            val expArr = root.optJSONArray("exports") ?: JSONArray()
            _exportHistory.value = buildList {
                for (i in 0 until expArr.length()) {
                    val o = expArr.optJSONObject(i) ?: continue
                    add(
                        ExportHistoryRecord(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            fileName = o.optString("fileName", "export"),
                            filePath = o.optString("filePath"),
                            mediaType = o.optString("mediaType", "VIDEO"),
                            mimeType = o.optString("mimeType", "video/mp4"),
                            resolutionLabel = o.optString("resolutionLabel", "1080p"),
                            fps = o.optInt("fps", 0),
                            codec = o.optString("codec"),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            exportedAtMs = o.optLong("exportedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }

            val tplArr = root.optJSONArray("userTemplates") ?: JSONArray()
            _userTemplates.value = buildList {
                for (i in 0 until tplArr.length()) {
                    val o = tplArr.optJSONObject(i) ?: continue
                    add(
                        UserTemplateRecord(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", "My Template"),
                            category = o.optString("category", "Custom"),
                            aspectRatio = o.optString("aspectRatio", "9:16"),
                            sourceProjectId = o.optString("sourceProjectId"),
                            durationMs = o.optLong("durationMs", 0L),
                            summary = o.optString("summary"),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(LIBRARY_TAG, "Failed to read studio library: ${e.message}", e)
        }
    }

    private fun persistToDisk() {
        try {
            if (!storageDir.exists()) storageDir.mkdirs()
            val root = JSONObject().apply {
                put("version", 2)
                put("favoriteFontIds", JSONArray().apply {
                    _favoriteFontIds.value.forEach { put(it) }
                })
                put("fonts", JSONArray().apply {
                    _fonts.value.forEach { f ->
                        put(JSONObject().apply {
                            put("id", f.id)
                            put("displayName", f.displayName)
                            put("filePath", f.filePath)
                            put("extension", f.extension)
                            put("category", f.category)
                            put("sizeBytes", f.sizeBytes)
                            put("importedAtMs", f.importedAtMs)
                            put("fontFamily", f.fontFamily)
                            put("supportsArabicUrdu", f.supportsArabicUrdu)
                            put("isFavorite", f.isFavorite)
                        })
                    }
                })
                put("imports", JSONArray().apply {
                    _imports.value.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("category", r.category.name)
                            put("displayName", r.displayName)
                            put("uriString", r.uriString)
                            put("mimeType", r.mimeType)
                            put("sizeBytes", r.sizeBytes)
                            put("importedAtMs", r.importedAtMs)
                        })
                    }
                })
                put("exports", JSONArray().apply {
                    _exportHistory.value.forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("fileName", e.fileName)
                            put("filePath", e.filePath)
                            put("mediaType", e.mediaType)
                            put("mimeType", e.mimeType)
                            put("resolutionLabel", e.resolutionLabel)
                            put("fps", e.fps)
                            put("codec", e.codec)
                            put("sizeBytes", e.sizeBytes)
                            put("exportedAtMs", e.exportedAtMs)
                        })
                    }
                })
                put("userTemplates", JSONArray().apply {
                    _userTemplates.value.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("title", t.title)
                            put("category", t.category)
                            put("aspectRatio", t.aspectRatio)
                            put("sourceProjectId", t.sourceProjectId)
                            put("durationMs", t.durationMs)
                            put("summary", t.summary)
                            put("createdAtMs", t.createdAtMs)
                        })
                    }
                })
            }
            val tmp = File(storageDir, "$LIBRARY_FILE_NAME.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(LIBRARY_TAG, "Failed to save studio library: ${e.message}", e)
        }
    }
}
