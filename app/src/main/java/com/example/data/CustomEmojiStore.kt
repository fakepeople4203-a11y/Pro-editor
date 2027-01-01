package com.example.data

import android.content.Context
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
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream

private const val EMOJI_TAG = "CustomEmojiStore"
private const val EMOJI_STORE_FILE = "custom_emoji_library_v1.json"
private const val MAX_SINGLE_ASSET_BYTES = 10L * 1024L * 1024L
private const val MAX_RECENT_ITEMS = 32
private const val MAX_ZIP_ENTRIES = 120

enum class EmojiAssetFormat(val label: String, val extension: String) {
    UNICODE("Unicode", ""),
    PNG("PNG", "png"),
    WEBP("WebP", "webp"),
    GIF("GIF", "gif"),
    LOTTIE("Lottie", "json");

    companion object {
        fun fromExtension(ext: String): EmojiAssetFormat? = when (ext.lowercase().trimStart('.')) {
            "png" -> PNG
            "webp" -> WEBP
            "gif" -> GIF
            "json", "lottie" -> LOTTIE
            else -> null
        }

        fun fromName(name: String?): EmojiAssetFormat =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: UNICODE
    }
}

data class CustomEmojiAsset(
    val id: String = "ce_${UUID.randomUUID().toString().take(8)}",
    val packId: String,
    val name: String,
    val shortcode: String,
    val category: String = "General",
    val unicodeGlyph: String = "",
    val filePath: String = "",
    val format: EmojiAssetFormat = EmojiAssetFormat.UNICODE,
    val isAnimated: Boolean = false,
    val tags: List<String> = emptyList(),
    val lottieFrameRate: Float = 0f,
    val lottieDurationMs: Long = 0L
) {
    fun inlineToken(): String = if (format == EmojiAssetFormat.UNICODE && unicodeGlyph.isNotBlank()) {
        unicodeGlyph
    } else {
        "[ce:$id]"
    }

    fun isLocalFileAvailable(): Boolean =
        filePath.isNotBlank() && File(filePath).let { it.exists() && it.length() > 0L }
}

data class CustomEmojiPack(
    val id: String = "pack_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val author: String = "Pro Editor Studio",
    val description: String = "",
    val category: String = "General",
    val isBuiltIn: Boolean = false,
    val version: String = "1.0",
    val createdAtMs: Long = System.currentTimeMillis(),
    val emojis: List<CustomEmojiAsset> = emptyList()
)

data class LottieInspection(
    val isValid: Boolean,
    val frameRate: Float = 0f,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val layerCount: Int = 0,
    val error: String? = null
)

/**
 * Independent, Telegram-inspired Custom Emoji Library & Pack Importer for Pro Editor.
 * Supports:
 *  - Original built-in Unicode starter packs
 *  - Local PNG, WebP, GIF, and Lottie JSON imports via zero-permission document pickers
 *  - Safe ZIP pack imports with Zip-Slip protection & optional pack.json manifest metadata
 *  - Pack CRUD (create, edit metadata, add/delete asset, delete pack)
 *  - Persistent Favorites, Recently Used, Categories & Search
 */
class CustomEmojiStore(private val storageDir: File) {
    constructor(context: Context) : this(context.applicationContext.filesDir)

    private val libraryFile = File(storageDir, EMOJI_STORE_FILE)
    private val mutex = Mutex()

    private val _packs = MutableStateFlow<List<CustomEmojiPack>>(emptyList())
    val packs: StateFlow<List<CustomEmojiPack>> = _packs.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    private val _recentIds = MutableStateFlow<List<String>>(emptyList())
    val recentIds: StateFlow<List<String>> = _recentIds.asStateFlow()

    init {
        activeInstance = this
        loadFromDisk()
        if (_packs.value.none { it.isBuiltIn }) {
            _packs.value = buildBuiltInStarterPacks() + _packs.value
        }
    }

    fun allEmojis(): List<CustomEmojiAsset> = _packs.value.flatMap { it.emojis }

    fun findEmojiById(id: String): CustomEmojiAsset? =
        _packs.value.asSequence().flatMap { it.emojis.asSequence() }.firstOrNull { it.id == id }

    fun favoriteEmojis(): List<CustomEmojiAsset> {
        val favs = _favoriteIds.value
        return allEmojis().filter { it.id in favs }
    }

    fun recentEmojis(): List<CustomEmojiAsset> {
        val byId = allEmojis().associateBy { it.id }
        return _recentIds.value.mapNotNull { byId[it] }
    }

    fun categories(): List<String> = buildList {
        add("All")
        _packs.value.flatMap { it.emojis }.map { it.category }.filter { it.isNotBlank() }.distinct().sorted().forEach { add(it) }
    }

    fun searchEmojis(
        query: String,
        category: String = "All",
        packId: String? = null,
        animatedOnly: Boolean = false
    ): List<CustomEmojiAsset> {
        val q = query.trim().lowercase()
        val source = if (packId != null) {
            _packs.value.firstOrNull { it.id == packId }?.emojis.orEmpty()
        } else {
            allEmojis()
        }
        return source.filter { e ->
            val catOk = category == "All" || e.category.equals(category, ignoreCase = true)
            val animOk = !animatedOnly || e.isAnimated
            val qOk = q.isBlank() ||
                e.name.lowercase().contains(q) ||
                e.shortcode.lowercase().contains(q) ||
                e.category.lowercase().contains(q) ||
                e.tags.any { it.lowercase().contains(q) }
            catOk && animOk && qOk
        }
    }

    suspend fun toggleFavorite(emojiId: String): Boolean = mutex.withLock {
        val cur = _favoriteIds.value
        val nowFav = emojiId !in cur
        _favoriteIds.value = if (nowFav) cur + emojiId else cur - emojiId
        withContext(Dispatchers.IO) { persistToDisk() }
        nowFav
    }

    suspend fun recordRecentlyUsed(emojiId: String) = mutex.withLock {
        val isKnown = findEmojiById(emojiId) != null ||
            (emojiId.startsWith("ios:") && IosStyleEmojiCatalog.byId(emojiId.removePrefix("ios:")) != null) ||
            IosStyleEmojiCatalog.byId(emojiId) != null
        if (!isKnown) return@withLock
        _recentIds.value = (listOf(emojiId) + _recentIds.value.filterNot { it == emojiId }).take(MAX_RECENT_ITEMS)
        withContext(Dispatchers.IO) { persistToDisk() }
    }

    suspend fun createPack(
        name: String,
        author: String = "Local Creator",
        description: String = "",
        category: String = "Custom"
    ): Result<CustomEmojiPack> = mutex.withLock {
        val cleanName = name.trim().take(48)
        if (cleanName.isBlank()) {
            return@withLock Result.failure(IllegalArgumentException("Pack name cannot be empty."))
        }
        val pack = CustomEmojiPack(
            name = cleanName,
            author = author.trim().ifBlank { "Local Creator" }.take(40),
            description = description.trim().take(160),
            category = category.trim().ifBlank { "Custom" }.take(28),
            isBuiltIn = false
        )
        _packs.value = listOf(pack) + _packs.value
        withContext(Dispatchers.IO) { persistToDisk() }
        Result.success(pack)
    }

    suspend fun updatePackMetadata(
        packId: String,
        name: String,
        author: String,
        description: String,
        category: String
    ): Result<CustomEmojiPack> = mutex.withLock {
        val cleanName = name.trim().take(48)
        if (cleanName.isBlank()) {
            return@withLock Result.failure(IllegalArgumentException("Pack name cannot be empty."))
        }
        val target = _packs.value.firstOrNull { it.id == packId }
            ?: return@withLock Result.failure(IllegalArgumentException("Pack not found."))
        if (target.isBuiltIn) {
            return@withLock Result.failure(IllegalArgumentException("Built-in starter packs cannot be edited."))
        }
        val updated = target.copy(
            name = cleanName,
            author = author.trim().ifBlank { target.author }.take(40),
            description = description.trim().take(160),
            category = category.trim().ifBlank { target.category }.take(28)
        )
        _packs.value = _packs.value.map { if (it.id == packId) updated else it }
        withContext(Dispatchers.IO) { persistToDisk() }
        Result.success(updated)
    }

    suspend fun deletePack(packId: String): Result<Unit> = mutex.withLock {
        val target = _packs.value.firstOrNull { it.id == packId }
            ?: return@withLock Result.failure(IllegalArgumentException("Pack not found."))
        if (target.isBuiltIn) {
            return@withLock Result.failure(IllegalArgumentException("Built-in starter packs cannot be deleted."))
        }
        val removedIds = target.emojis.map { it.id }.toSet()
        withContext(Dispatchers.IO) {
            target.emojis.forEach { e ->
                if (e.filePath.isNotBlank()) runCatching { File(e.filePath).delete() }
            }
            val packDir = File(storageDir, "custom_emojis/$packId")
            runCatching { packDir.deleteRecursively() }
        }
        _packs.value = _packs.value.filterNot { it.id == packId }
        _favoriteIds.value = _favoriteIds.value - removedIds
        _recentIds.value = _recentIds.value.filterNot { it in removedIds }
        withContext(Dispatchers.IO) { persistToDisk() }
        Result.success(Unit)
    }

    suspend fun deleteEmoji(packId: String, emojiId: String): Boolean = mutex.withLock {
        val pack = _packs.value.firstOrNull { it.id == packId } ?: return@withLock false
        if (pack.isBuiltIn) return@withLock false
        val target = pack.emojis.firstOrNull { it.id == emojiId } ?: return@withLock false
        withContext(Dispatchers.IO) {
            if (target.filePath.isNotBlank()) runCatching { File(target.filePath).delete() }
        }
        val updatedPack = pack.copy(emojis = pack.emojis.filterNot { it.id == emojiId })
        _packs.value = _packs.value.map { if (it.id == packId) updatedPack else it }
        _favoriteIds.value = _favoriteIds.value - emojiId
        _recentIds.value = _recentIds.value.filterNot { it == emojiId }
        withContext(Dispatchers.IO) { persistToDisk() }
        true
    }

    suspend fun importEmojiAssetFromUri(
        context: Context,
        uri: Uri,
        packId: String,
        displayName: String = "",
        category: String = "Custom",
        tags: List<String> = emptyList()
    ): Result<CustomEmojiAsset> = withContext(Dispatchers.IO) {
        val (rawName, rawSize) = queryUriMeta(context, uri)
        if (rawSize > MAX_SINGLE_ASSET_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Emoji asset exceeds 10 MB limit."))
        }
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = rawName.substringAfterLast('.', "").lowercase().ifBlank {
            when {
                mime.contains("gif") -> "gif"
                mime.contains("webp") -> "webp"
                mime.contains("json") -> "json"
                mime.contains("png") -> "png"
                else -> ""
            }
        }
        val format = EmojiAssetFormat.fromExtension(ext)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Unsupported format. Import PNG, WebP, GIF, or Lottie JSON files.")
            )

        val targetPackId = if (_packs.value.any { it.id == packId && !it.isBuiltIn }) {
            packId
        } else {
            // Auto-create a user pack if none was selected or target was built-in
            createPack("My Imported Emojis", "Local Creator", "Custom imported emoji assets", category)
                .getOrElse { return@withContext Result.failure(it) }.id
        }

        val packDir = File(storageDir, "custom_emojis/$targetPackId").apply { mkdirs() }
        val emojiId = "ce_${UUID.randomUUID().toString().take(8)}"
        val outFile = File(packDir, "${emojiId}.${format.extension}")

        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size.toLong() > MAX_SINGLE_ASSET_BYTES) {
                    throw IllegalArgumentException("Emoji asset exceeds 10 MB limit.")
                }
                raw
            } ?: return@withContext Result.failure(IllegalStateException("Could not read selected file."))

            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is empty."))
            }

            var isAnimated = false
            var lottieFps = 0f
            var lottieDur = 0L
            if (format == EmojiAssetFormat.LOTTIE) {
                val info = inspectLottieJson(bytes.toString(Charsets.UTF_8))
                if (!info.isValid) {
                    return@withContext Result.failure(
                        IllegalArgumentException(info.error ?: "Invalid Lottie JSON file.")
                    )
                }
                isAnimated = true
                lottieFps = info.frameRate
                lottieDur = info.durationMs
            } else if (format == EmojiAssetFormat.GIF) {
                isAnimated = detectAnimatedGif(bytes)
            } else if (format == EmojiAssetFormat.WEBP) {
                isAnimated = detectAnimatedWebP(bytes)
            }

            FileOutputStream(outFile).use { it.write(bytes) }

            val cleanName = displayName.trim().ifBlank {
                rawName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
            }.ifBlank { "Custom Emoji" }.take(32)
            val shortcode = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { emojiId }
            val asset = CustomEmojiAsset(
                id = emojiId,
                packId = targetPackId,
                name = cleanName,
                shortcode = shortcode,
                category = category.trim().ifBlank { "Custom" },
                filePath = outFile.absolutePath,
                format = format,
                isAnimated = isAnimated,
                tags = (tags + listOf(cleanName.lowercase(), format.label.lowercase())).distinct(),
                lottieFrameRate = lottieFps,
                lottieDurationMs = lottieDur
            )

            mutex.withLock {
                _packs.value = _packs.value.map { pack ->
                    if (pack.id == targetPackId) pack.copy(emojis = pack.emojis + asset) else pack
                }
                persistToDisk()
            }
            Result.success(asset)
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            Result.failure(IllegalStateException("Emoji import failed: ${e.localizedMessage ?: "Unknown error"}", e))
        }
    }

    /**
     * Safely imports a custom emoji pack from a local .zip archive.
     * Supports optional `pack.json` manifest metadata (`name`, `author`, `description`, `category`).
     * Defends against Zip-Slip directory traversal and oversized archives.
     */
    suspend fun importEmojiPackZip(
        context: Context,
        uri: Uri,
        overrideName: String = "",
        overrideAuthor: String = ""
    ): Result<CustomEmojiPack> = withContext(Dispatchers.IO) {
        val packId = "pack_${UUID.randomUUID().toString().take(8)}"
        val packDir = File(storageDir, "custom_emojis/$packId").apply { mkdirs() }
        val canonicalPackDir = packDir.canonicalFile

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Could not open ZIP pack."))

            var manifestName = ""
            var manifestAuthor = ""
            var manifestDesc = ""
            var manifestCat = "Custom"
            val importedAssets = mutableListOf<CustomEmojiAsset>()
            var entryCount = 0

            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && entryCount < MAX_ZIP_ENTRIES) {
                    entryCount++
                    if (!entry.isDirectory) {
                        val rawEntryName = entry.name.substringAfterLast('/')
                        if (rawEntryName.isNotBlank() && !rawEntryName.startsWith("._")) {
                            val bytes = readEntryBounded(zis, MAX_SINGLE_ASSET_BYTES)
                            if (bytes.isNotEmpty()) {
                                if (rawEntryName.equals("pack.json", ignoreCase = true)) {
                                    runCatching {
                                        val m = JSONObject(bytes.toString(Charsets.UTF_8))
                                        manifestName = m.optString("name", manifestName)
                                        manifestAuthor = m.optString("author", manifestAuthor)
                                        manifestDesc = m.optString("description", manifestDesc)
                                        manifestCat = m.optString("category", manifestCat)
                                    }
                                } else {
                                    val ext = rawEntryName.substringAfterLast('.', "").lowercase()
                                    val format = EmojiAssetFormat.fromExtension(ext)
                                    if (format != null) {
                                        val emojiId = "ce_${UUID.randomUUID().toString().take(8)}"
                                        val destFile = File(canonicalPackDir, "${emojiId}.${format.extension}")
                                        // Zip-Slip check
                                        if (destFile.canonicalPath.startsWith(canonicalPackDir.path + File.separator)) {
                                            var isAnim = false
                                            var lFps = 0f
                                            var lDur = 0L
                                            var valid = true
                                            if (format == EmojiAssetFormat.LOTTIE) {
                                                val info = inspectLottieJson(bytes.toString(Charsets.UTF_8))
                                                valid = info.isValid
                                                isAnim = true
                                                lFps = info.frameRate
                                                lDur = info.durationMs
                                            } else if (format == EmojiAssetFormat.GIF) {
                                                isAnim = detectAnimatedGif(bytes)
                                            } else if (format == EmojiAssetFormat.WEBP) {
                                                isAnim = detectAnimatedWebP(bytes)
                                            }
                                            if (valid) {
                                                FileOutputStream(destFile).use { it.write(bytes) }
                                                val label = rawEntryName.substringBeforeLast('.')
                                                    .replace('_', ' ').replace('-', ' ').trim()
                                                    .ifBlank { "Emoji ${importedAssets.size + 1}" }.take(32)
                                                importedAssets.add(
                                                    CustomEmojiAsset(
                                                        id = emojiId,
                                                        packId = packId,
                                                        name = label,
                                                        shortcode = label.lowercase().replace(Regex("[^a-z0-9]+"), "_"),
                                                        category = manifestCat.ifBlank { "Custom" },
                                                        filePath = destFile.absolutePath,
                                                        format = format,
                                                        isAnimated = isAnim,
                                                        tags = listOf(label.lowercase(), format.label.lowercase()),
                                                        lottieFrameRate = lFps,
                                                        lottieDurationMs = lDur
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (importedAssets.isEmpty()) {
                runCatching { packDir.deleteRecursively() }
                return@withContext Result.failure(
                    IllegalArgumentException("No supported emoji files (PNG, WebP, GIF, or valid Lottie JSON) found in ZIP pack.")
                )
            }

            val finalName = overrideName.trim().ifBlank { manifestName }.ifBlank {
                queryUriMeta(context, uri).first.substringBeforeLast('.').replace('_', ' ').trim()
            }.ifBlank { "Imported Emoji Pack" }.take(48)

            val pack = CustomEmojiPack(
                id = packId,
                name = finalName,
                author = overrideAuthor.trim().ifBlank { manifestAuthor }.ifBlank { "Local Pack" }.take(40),
                description = manifestDesc.ifBlank { "Imported ${importedAssets.size} custom emoji asset(s)" },
                category = manifestCat.ifBlank { "Custom" },
                isBuiltIn = false,
                emojis = importedAssets.map { it.copy(category = manifestCat.ifBlank { "Custom" }) }
            )
            mutex.withLock {
                _packs.value = listOf(pack) + _packs.value
                persistToDisk()
            }
            Result.success(pack)
        } catch (e: Exception) {
            runCatching { packDir.deleteRecursively() }
            Result.failure(IllegalStateException("ZIP pack import failed: ${e.localizedMessage ?: "Invalid archive"}", e))
        }
    }

    private fun readEntryBounded(zis: ZipInputStream, maxBytes: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return ByteArray(0)
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun queryUriMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = ""
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni).orEmpty()
                    if (si >= 0) size = c.getLong(si).coerceAtLeast(0L)
                }
            }
        }
        if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        return name to size
    }

    private fun loadFromDisk() {
        try {
            if (!libraryFile.exists()) return
            val raw = libraryFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return
            val root = JSONObject(raw)

            val favArr = root.optJSONArray("favoriteIds") ?: JSONArray()
            _favoriteIds.value = buildSet {
                for (i in 0 until favArr.length()) {
                    favArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }

            val recArr = root.optJSONArray("recentIds") ?: JSONArray()
            _recentIds.value = buildList {
                for (i in 0 until recArr.length()) {
                    recArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }

            val userPacksArr = root.optJSONArray("userPacks") ?: JSONArray()
            val userPacks = buildList {
                for (i in 0 until userPacksArr.length()) {
                    val po = userPacksArr.optJSONObject(i) ?: continue
                    val pId = po.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val eArr = po.optJSONArray("emojis") ?: JSONArray()
                    val emojis = buildList {
                        for (j in 0 until eArr.length()) {
                            val eo = eArr.optJSONObject(j) ?: continue
                            val tagArr = eo.optJSONArray("tags") ?: JSONArray()
                            val tags = buildList {
                                for (k in 0 until tagArr.length()) tagArr.optString(k).takeIf { it.isNotBlank() }?.let { add(it) }
                            }
                            add(
                                CustomEmojiAsset(
                                    id = eo.optString("id", "ce_${UUID.randomUUID().toString().take(8)}"),
                                    packId = pId,
                                    name = eo.optString("name", "Emoji"),
                                    shortcode = eo.optString("shortcode", "emoji"),
                                    category = eo.optString("category", "Custom"),
                                    unicodeGlyph = eo.optString("unicodeGlyph", ""),
                                    filePath = eo.optString("filePath", ""),
                                    format = EmojiAssetFormat.fromName(eo.optString("format")),
                                    isAnimated = eo.optBoolean("isAnimated", false),
                                    tags = tags,
                                    lottieFrameRate = eo.optDouble("lottieFrameRate", 0.0).toFloat(),
                                    lottieDurationMs = eo.optLong("lottieDurationMs", 0L)
                                )
                            )
                        }
                    }
                    add(
                        CustomEmojiPack(
                            id = pId,
                            name = po.optString("name", "Imported Pack"),
                            author = po.optString("author", "Local Creator"),
                            description = po.optString("description", ""),
                            category = po.optString("category", "Custom"),
                            isBuiltIn = false,
                            version = po.optString("version", "1.0"),
                            createdAtMs = po.optLong("createdAtMs", System.currentTimeMillis()),
                            emojis = emojis
                        )
                    )
                }
            }
            _packs.value = buildBuiltInStarterPacks() + userPacks
        } catch (e: Exception) {
            Log.e(EMOJI_TAG, "Failed to load custom emoji library: ${e.message}", e)
            _packs.value = buildBuiltInStarterPacks()
        }
    }

    private fun persistToDisk() {
        try {
            if (!storageDir.exists()) storageDir.mkdirs()
            val root = JSONObject().apply {
                put("version", 1)
                put("favoriteIds", JSONArray().apply { _favoriteIds.value.forEach { put(it) } })
                put("recentIds", JSONArray().apply { _recentIds.value.forEach { put(it) } })
                put("userPacks", JSONArray().apply {
                    _packs.value.filterNot { it.isBuiltIn }.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("author", p.author)
                            put("description", p.description)
                            put("category", p.category)
                            put("version", p.version)
                            put("createdAtMs", p.createdAtMs)
                            put("emojis", JSONArray().apply {
                                p.emojis.forEach { e ->
                                    put(JSONObject().apply {
                                        put("id", e.id)
                                        put("name", e.name)
                                        put("shortcode", e.shortcode)
                                        put("category", e.category)
                                        put("unicodeGlyph", e.unicodeGlyph)
                                        put("filePath", e.filePath)
                                        put("format", e.format.name)
                                        put("isAnimated", e.isAnimated)
                                        put("tags", JSONArray().apply { e.tags.forEach { put(it) } })
                                        put("lottieFrameRate", e.lottieFrameRate.toDouble())
                                        put("lottieDurationMs", e.lottieDurationMs)
                                    })
                                }
                            })
                        })
                    }
                })
            }
            val tmp = File(storageDir, "$EMOJI_STORE_FILE.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(libraryFile)) {
                libraryFile.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(EMOJI_TAG, "Failed to persist custom emoji library: ${e.message}", e)
        }
    }

    companion object {
        @Volatile
        private var activeInstance: CustomEmojiStore? = null

        fun getActiveOrNull(): CustomEmojiStore? = activeInstance

        fun inspectLottieJson(rawJson: String): LottieInspection {
            return try {
                val obj = JSONObject(rawJson)
                val layers = obj.optJSONArray("layers")
                val fr = obj.optDouble("fr", 0.0).toFloat()
                val ip = obj.optDouble("ip", 0.0)
                val op = obj.optDouble("op", 0.0)
                val w = obj.optInt("w", 0)
                val h = obj.optInt("h", 0)
                if (layers == null || fr <= 0f || op <= ip) {
                    LottieInspection(
                        isValid = false,
                        error = "JSON is missing required Lottie fields (layers, fr, ip, op)."
                    )
                } else {
                    val durMs = (((op - ip) / fr) * 1000.0).toLong().coerceAtLeast(100L)
                    LottieInspection(
                        isValid = true,
                        frameRate = fr,
                        durationMs = durMs,
                        width = w,
                        height = h,
                        layerCount = layers.length()
                    )
                }
            } catch (e: Exception) {
                LottieInspection(isValid = false, error = "Invalid JSON: ${e.localizedMessage ?: "parse error"}")
            }
        }

        fun detectAnimatedGif(bytes: ByteArray): Boolean {
            if (bytes.size < 14) return false
            val header = String(bytes, 0, 6, Charsets.US_ASCII)
            if (header != "GIF87a" && header != "GIF89a") return false
            // Count image descriptor markers (0x2C) conservatively
            var descriptors = 0
            for (i in 13 until bytes.size - 1) {
                if (bytes[i] == 0x2C.toByte()) {
                    descriptors++
                    if (descriptors >= 2) return true
                }
            }
            return false
        }

        fun detectAnimatedWebP(bytes: ByteArray): Boolean {
            if (bytes.size < 32) return false
            val text = String(bytes, 0, minOf(bytes.size, 64), Charsets.US_ASCII)
            return text.contains("WEBP") && text.contains("ANIM")
        }

        fun buildBuiltInStarterPacks(): List<CustomEmojiPack> = listOf(
            CustomEmojiPack(
                id = "starter_reactions",
                name = "Studio Reactions",
                author = "Pro Editor Originals",
                description = "High-impact creator expressions ready for captions and overlays.",
                category = "Reactions",
                isBuiltIn = true,
                emojis = listOf(
                    unicodeEmoji("starter_reactions", "fire", "Fire", "Reactions", "🔥", listOf("hot", "lit", "trending")),
                    unicodeEmoji("starter_reactions", "sparkles", "Sparkles", "Reactions", "✨", listOf("glow", "magic", "shine")),
                    unicodeEmoji("starter_reactions", "crown", "Crown", "Reactions", "👑", listOf("king", "pro", "royal")),
                    unicodeEmoji("starter_reactions", "diamond", "Diamond", "Reactions", "💎", listOf("luxury", "gem", "vip")),
                    unicodeEmoji("starter_reactions", "clap", "Applaud", "Reactions", "👏", listOf("bravo", "hype")),
                    unicodeEmoji("starter_reactions", "rocket", "Launch", "Reactions", "🚀", listOf("boost", "viral")),
                    unicodeEmoji("starter_reactions", "heart_purple", "Violet Heart", "Reactions", "💜", listOf("love", "violet")),
                    unicodeEmoji("starter_reactions", "star", "Star", "Reactions", "⭐", listOf("best", "favorite")),
                    unicodeEmoji("starter_reactions", "bolt", "Energy", "Reactions", "⚡", listOf("fast", "flash")),
                    unicodeEmoji("starter_reactions", "hundred", "Perfect", "Reactions", "💯", listOf("100", "win")),
                    unicodeEmoji("starter_reactions", "trophy", "Winner", "Reactions", "🏆", listOf("award", "gold")),
                    unicodeEmoji("starter_reactions", "boom", "Impact", "Reactions", "💥", listOf("drop", "beat"))
                )
            ),
            CustomEmojiPack(
                id = "starter_cinema",
                name = "Cinema & Edit",
                author = "Pro Editor Originals",
                description = "Essential filmmaking, audio, and creator workflow badges.",
                category = "Cinema",
                isBuiltIn = true,
                emojis = listOf(
                    unicodeEmoji("starter_cinema", "clapper", "Clapper", "Cinema", "🎬", listOf("movie", "cut", "scene")),
                    unicodeEmoji("starter_cinema", "camera", "Camera", "Cinema", "🎥", listOf("shoot", "film")),
                    unicodeEmoji("starter_cinema", "reel", "Film Reel", "Cinema", "🎞️", listOf("vintage", "cinema")),
                    unicodeEmoji("starter_cinema", "mic", "Studio Mic", "Cinema", "🎙️", listOf("voice", "podcast")),
                    unicodeEmoji("starter_cinema", "headphones", "Audio", "Cinema", "🎧", listOf("music", "mix")),
                    unicodeEmoji("starter_cinema", "music", "Music", "Cinema", "🎵", listOf("beat", "song")),
                    unicodeEmoji("starter_cinema", "palette", "Color Grade", "Cinema", "🎨", listOf("lut", "filter")),
                    unicodeEmoji("starter_cinema", "wand", "Effects", "Cinema", "🪄", listOf("ai", "fx")),
                    unicodeEmoji("starter_cinema", "bulb", "Idea", "Cinema", "💡", listOf("tip", "creative")),
                    unicodeEmoji("starter_cinema", "globe", "Global", "Cinema", "🌍", listOf("world", "travel")),
                    unicodeEmoji("starter_cinema", "check", "Verified", "Cinema", "✅", listOf("done", "ok")),
                    unicodeEmoji("starter_cinema", "bell", "Alert", "Cinema", "🔔", listOf("subscribe", "notify"))
                )
            ),
            CustomEmojiPack(
                id = "starter_moods",
                name = "Moods & Faces",
                author = "Pro Editor Originals",
                description = "Expressive faces for vlogs, reels, and storytelling captions.",
                category = "Faces",
                isBuiltIn = true,
                emojis = listOf(
                    unicodeEmoji("starter_moods", "cool", "Cool", "Faces", "😎", listOf("swag", "chill")),
                    unicodeEmoji("starter_moods", "heart_eyes", "Adore", "Faces", "😍", listOf("wow", "love")),
                    unicodeEmoji("starter_moods", "mind_blown", "Mind Blown", "Faces", "🤯", listOf("shock", "insane")),
                    unicodeEmoji("starter_moods", "party", "Celebrate", "Faces", "🥳", listOf("birthday", "yay")),
                    unicodeEmoji("starter_moods", "laugh", "Laugh", "Faces", "😂", listOf("funny", "lol")),
                    unicodeEmoji("starter_moods", "wink", "Wink", "Faces", "😉", listOf("playful")),
                    unicodeEmoji("starter_moods", "star_struck", "Star Struck", "Faces", "🤩", listOf("amazing")),
                    unicodeEmoji("starter_moods", "thumbs_up", "Approve", "Faces", "👍", listOf("good", "like")),
                    unicodeEmoji("starter_moods", "salute", "Respect", "Faces", "🫡", listOf("boss", "yes")),
                    unicodeEmoji("starter_moods", "muscle", "Strong", "Faces", "💪", listOf("gym", "power")),
                    unicodeEmoji("starter_moods", "peace", "Peace", "Faces", "✌️", listOf("vibe")),
                    unicodeEmoji("starter_moods", "pray", "Thanks", "Faces", "🙏", listOf("dua", "please"))
                )
            ),
            CustomEmojiPack(
                id = "starter_urdu_arabic",
                name = "Urdu & Arabic Vibes",
                author = "Pro Editor Originals",
                description = "Curated symbols for poetry, wedding films, and Eid edits.",
                category = "Poetry",
                isBuiltIn = true,
                emojis = listOf(
                    unicodeEmoji("starter_urdu_arabic", "crescent", "Crescent", "Poetry", "🌙", listOf("eid", "moon", "night")),
                    unicodeEmoji("starter_urdu_arabic", "star_crescent", "Royal Crescent", "Poetry", "☪️", listOf("eid", "islamic")),
                    unicodeEmoji("starter_urdu_arabic", "rose", "Rose", "Poetry", "🌹", listOf("poetry", "love", "shairi")),
                    unicodeEmoji("starter_urdu_arabic", "tulip", "Tulip", "Poetry", "🌷", listOf("wedding", "soft")),
                    unicodeEmoji("starter_urdu_arabic", "tea", "Chai", "Poetry", "☕", listOf("chai", "mood", "urdu")),
                    unicodeEmoji("starter_urdu_arabic", "nib", "Calligraphy", "Poetry", "✒️", listOf("ink", "poetry", "write")),
                    unicodeEmoji("starter_urdu_arabic", "candle", "Warm Light", "Poetry", "🕯️", listOf("aesthetic", "mehfil")),
                    unicodeEmoji("starter_urdu_arabic", "ribbon", "Celebration", "Poetry", "🎀", listOf("wedding", "gift")),
                    unicodeEmoji("starter_urdu_arabic", "dove", "Peace Dove", "Poetry", "🕊️", listOf("salam", "calm")),
                    unicodeEmoji("starter_urdu_arabic", "glow_star", "Glowing Star", "Poetry", "🌟", listOf("shimmer")),
                    unicodeEmoji("starter_urdu_arabic", "ring", "Wedding Ring", "Poetry", "💍", listOf("nikah", "shadi")),
                    unicodeEmoji("starter_urdu_arabic", "petal", "Blossom", "Poetry", "🌸", listOf("spring", "floral"))
                )
            )
        )

        private fun unicodeEmoji(
            packId: String,
            short: String,
            name: String,
            category: String,
            glyph: String,
            tags: List<String>
        ) = CustomEmojiAsset(
            id = "${packId}_$short",
            packId = packId,
            name = name,
            shortcode = short,
            category = category,
            unicodeGlyph = glyph,
            format = EmojiAssetFormat.UNICODE,
            isAnimated = false,
            tags = tags
        )
    }
}
