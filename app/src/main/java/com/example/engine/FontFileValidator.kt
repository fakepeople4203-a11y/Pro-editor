package com.example.engine

import com.example.model.TextDirectionMode
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Result of inspecting a real TrueType/OpenType (.ttf / .otf / .ttc) font binary.
 */
data class FontInspectionResult(
    val isValid: Boolean,
    val formatLabel: String = "",
    val familyName: String? = null,
    val subfamilyName: String? = null,
    val supportsLatin: Boolean = false,
    val supportsArabicUrdu: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Pure-Kotlin binary sfnt validator & Unicode BiDi helper.
 * Works identically on Android devices and JVM Robolectric unit tests (no native dependencies).
 */
object FontFileValidator {

    private const val MAGIC_TRUETYPE = 0x00010000
    private const val MAGIC_OTTO = 0x4F54544F      // "OTTO" (CFF OpenType)
    private const val MAGIC_TRUE = 0x74727565      // "true" (Apple TrueType)
    private const val MAGIC_TTCF = 0x74746366      // "ttcf" (TrueType Collection)
    private const val MAX_REASONABLE_FONT_BYTES = 40L * 1024L * 1024L // 40 MB safety cap

    fun inspectFontFile(file: File): FontInspectionResult {
        if (!file.exists()) {
            return FontInspectionResult(false, errorMessage = "Font file not found on disk.")
        }
        val length = file.length()
        if (length < 16L) {
            return FontInspectionResult(false, errorMessage = "File is too small to be a valid TTF/OTF font.")
        }
        if (length > MAX_REASONABLE_FONT_BYTES) {
            return FontInspectionResult(false, errorMessage = "Font file exceeds the 40 MB safety limit.")
        }
        return try {
            val bytes = file.readBytes()
            inspectFontBytes(bytes)
        } catch (e: Exception) {
            FontInspectionResult(false, errorMessage = "Could not read font file: ${e.localizedMessage ?: "I/O error"}")
        }
    }

    fun inspectFontBytes(bytes: ByteArray): FontInspectionResult {
        if (bytes.size < 16) {
            return FontInspectionResult(false, errorMessage = "File is too small to be a valid TTF/OTF font.")
        }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val sfntVersion = buf.getInt(0)
        val formatLabel = when (sfntVersion) {
            MAGIC_TRUETYPE, MAGIC_TRUE -> "TTF"
            MAGIC_OTTO -> "OTF"
            MAGIC_TTCF -> "TTC"
            else -> return FontInspectionResult(
                false,
                errorMessage = "Invalid font header. Please select a genuine .ttf, .otf, or .ttc font file."
            )
        }

        val sfntOffset = if (sfntVersion == MAGIC_TTCF) {
            if (bytes.size < 24) {
                return FontInspectionResult(false, errorMessage = "Corrupt TrueType Collection header.")
            }
            val numFonts = buf.getInt(8)
            if (numFonts <= 0 || numFonts > 256) {
                return FontInspectionResult(false, errorMessage = "Invalid font count in TTC file.")
            }
            buf.getInt(12).also {
                if (it < 0 || it + 12 > bytes.size) {
                    return FontInspectionResult(false, errorMessage = "Corrupt TTC table offset.")
                }
            }
        } else {
            0
        }

        val numTables = buf.getShort(sfntOffset + 4).toInt() and 0xFFFF
        if (numTables == 0 || numTables > 128) {
            return FontInspectionResult(false, errorMessage = "Invalid font table count ($numTables).")
        }
        val tableDirEnd = sfntOffset + 12 + numTables * 16
        if (tableDirEnd > bytes.size) {
            return FontInspectionResult(false, errorMessage = "Truncated font table directory.")
        }

        var nameOffset = -1
        var nameLength = 0
        var cmapOffset = -1
        var cmapLength = 0
        val foundTags = mutableSetOf<String>()

        for (i in 0 until numTables) {
            val recPos = sfntOffset + 12 + i * 16
            val tag = String(bytes, recPos, 4, StandardCharsets.US_ASCII)
            val offset = buf.getInt(recPos + 8)
            val len = buf.getInt(recPos + 12)
            if (offset < 0 || len < 0 || offset.toLong() + len.toLong() > bytes.size.toLong()) {
                return FontInspectionResult(false, errorMessage = "Corrupt '$tag' table bounds in font file.")
            }
            foundTags.add(tag)
            when (tag) {
                "name" -> { nameOffset = offset; nameLength = len }
                "cmap" -> { cmapOffset = offset; cmapLength = len }
            }
        }

        if ("head" !in foundTags || "cmap" !in foundTags) {
            return FontInspectionResult(false, errorMessage = "Font is missing required sfnt tables (head/cmap).")
        }

        val (family, subfamily) = if (nameOffset >= 0 && nameLength >= 6) {
            parseNameTable(buf, bytes, nameOffset, nameLength)
        } else {
            null to null
        }

        val (hasLatin, hasArabic) = if (cmapOffset >= 0 && cmapLength >= 4) {
            inspectCmapCoverage(buf, cmapOffset, cmapLength)
        } else {
            false to false
        }

        return FontInspectionResult(
            isValid = true,
            formatLabel = formatLabel,
            familyName = family?.trim()?.takeIf { it.isNotBlank() },
            subfamilyName = subfamily?.trim()?.takeIf { it.isNotBlank() },
            supportsLatin = hasLatin,
            supportsArabicUrdu = hasArabic
        )
    }

    private fun parseNameTable(
        buf: ByteBuffer,
        bytes: ByteArray,
        offset: Int,
        length: Int
    ): Pair<String?, String?> {
        if (offset + 6 > bytes.size) return null to null
        val count = buf.getShort(offset + 2).toInt() and 0xFFFF
        val stringOffset = offset + (buf.getShort(offset + 4).toInt() and 0xFFFF)
        var family: String? = null
        var subfamily: String? = null
        var bestFamilyScore = -1
        var bestSubScore = -1

        val end = minOf(offset + length, bytes.size)
        for (i in 0 until count) {
            val rec = offset + 6 + i * 12
            if (rec + 12 > end) break
            val platformId = buf.getShort(rec).toInt() and 0xFFFF
            val encodingId = buf.getShort(rec + 2).toInt() and 0xFFFF
            val langId = buf.getShort(rec + 4).toInt() and 0xFFFF
            val nameId = buf.getShort(rec + 6).toInt() and 0xFFFF
            val strLen = buf.getShort(rec + 8).toInt() and 0xFFFF
            val strPos = stringOffset + (buf.getShort(rec + 10).toInt() and 0xFFFF)
            if (strLen <= 0 || strPos < offset || strPos + strLen > bytes.size) continue
            if (nameId != 1 && nameId != 2 && nameId != 16) continue

            val score = when {
                platformId == 3 && encodingId == 1 && langId == 0x0409 -> 10
                platformId == 3 && encodingId == 1 -> 8
                platformId == 0 -> 7
                platformId == 1 && encodingId == 0 -> 5
                else -> 1
            } + if (nameId == 16) 2 else 0

            val decoded = runCatching {
                when (platformId) {
                    3, 0 -> String(bytes, strPos, strLen, Charsets.UTF_16BE)
                    1 -> String(bytes, strPos, strLen, Charsets.ISO_8859_1)
                    else -> null
                }
            }.getOrNull()?.replace("\u0000", "")?.trim()?.takeIf { it.isNotBlank() } ?: continue

            if (nameId == 1 || nameId == 16) {
                if (score > bestFamilyScore) {
                    bestFamilyScore = score
                    family = decoded
                }
            } else if (nameId == 2 && score > bestSubScore) {
                bestSubScore = score
                subfamily = decoded
            }
        }
        return family to subfamily
    }

    private fun inspectCmapCoverage(buf: ByteBuffer, offset: Int, length: Int): Pair<Boolean, Boolean> {
        val end = minOf(offset + length, buf.capacity())
        if (offset + 4 > end) return false to false
        val numTables = buf.getShort(offset + 2).toInt() and 0xFFFF
        var hasLatin = false
        var hasArabic = false
        val probeLatin = intArrayOf(0x0041, 0x0061) // 'A', 'a'
        val probeArabicUrdu = intArrayOf(0x0627, 0x0645, 0x06CC, 0x06D2) // ا م ی ے

        for (i in 0 until numTables) {
            val rec = offset + 4 + i * 8
            if (rec + 8 > end) break
            val subOffset = offset + buf.getInt(rec + 4)
            if (subOffset < offset || subOffset + 4 > end) continue
            val format = buf.getShort(subOffset).toInt() and 0xFFFF
            if (format == 4 && subOffset + 14 <= end) {
                val segCount = (buf.getShort(subOffset + 6).toInt() and 0xFFFF) / 2
                val endCodesPos = subOffset + 14
                val startCodesPos = endCodesPos + segCount * 2 + 2
                if (startCodesPos + segCount * 2 <= end) {
                    for (s in 0 until segCount) {
                        val ec = buf.getShort(endCodesPos + s * 2).toInt() and 0xFFFF
                        val sc = buf.getShort(startCodesPos + s * 2).toInt() and 0xFFFF
                        if (ec == 0xFFFF && sc == 0xFFFF) break
                        if (!hasLatin && probeLatin.any { it in sc..ec }) hasLatin = true
                        if (!hasArabic && probeArabicUrdu.any { it in sc..ec }) hasArabic = true
                        if (hasLatin && hasArabic) return true to true
                    }
                }
            } else if (format == 12 && subOffset + 16 <= end) {
                val numGroups = buf.getInt(subOffset + 12)
                var gPos = subOffset + 16
                val limit = minOf(numGroups, 10_000)
                for (g in 0 until limit) {
                    if (gPos + 12 > end) break
                    val sc = buf.getInt(gPos)
                    val ec = buf.getInt(gPos + 4)
                    if (!hasLatin && probeLatin.any { it in sc..ec }) hasLatin = true
                    if (!hasArabic && probeArabicUrdu.any { it in sc..ec }) hasArabic = true
                    if (hasLatin && hasArabic) return true to true
                    gPos += 12
                }
            }
        }
        return hasLatin to hasArabic
    }

    /** Returns true if text contains any Arabic, Persian, or Urdu Unicode characters. */
    fun containsArabicOrUrdu(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code in 0x0600..0x06FF ||
                code in 0x0750..0x077F ||
                code in 0x08A0..0x08FF ||
                code in 0xFB50..0xFDFF ||
                code in 0xFE70..0xFEFF
            ) {
                return true
            }
        }
        return false
    }

    /** Resolves effective RTL direction honoring explicit mode or automatic script detection. */
    fun resolveIsRtl(text: String, mode: TextDirectionMode, legacyIsRtl: Boolean = false): Boolean {
        return when (mode) {
            TextDirectionMode.RTL -> true
            TextDirectionMode.LTR -> false
            TextDirectionMode.AUTO -> containsArabicOrUrdu(text) || legacyIsRtl
        }
    }

    /**
     * Joining scripts (Arabic/Urdu/Persian) MUST have 0 letter spacing; positive tracking breaks
     * glyph connections and Nastaliq ligatures on Android HarfBuzz/Skia.
     */
    fun safeLetterSpacing(text: String, requestedEm: Float, isRtl: Boolean): Float {
        return if (isRtl || containsArabicOrUrdu(text)) 0f else requestedEm.coerceIn(-0.08f, 0.6f)
    }

    /** Reads only the first 4 bytes safely to check magic number quickly. */
    fun hasValidMagicBytes(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val magic = raf.readInt()
                magic == MAGIC_TRUETYPE || magic == MAGIC_OTTO || magic == MAGIC_TRUE || magic == MAGIC_TTCF
            }
        }.getOrDefault(false)
    }
}
