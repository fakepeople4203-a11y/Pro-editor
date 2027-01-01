package com.example.data

import android.content.Context
import java.io.File
import kotlin.math.roundToInt

/**
 * Real disk usage helper for Settings -> Project Storage readout and cache clearing.
 */
object StorageUtils {
    private val CACHE_SUBDIRS = listOf("exports", "reversed", "motion_cache", "temp_audio")

    fun computeExportCacheBytes(context: Context): Long {
        var total = 0L
        CACHE_SUBDIRS.forEach { name ->
            total += dirSizeBytes(File(context.cacheDir, name))
        }
        return total
    }

    fun computeLocalProjectsFileBytes(context: Context): Long {
        val candidates = listOf(
            File(context.filesDir, "local_projects_v1.json"),
            File(context.filesDir, "local_presets_v1.json"),
            File(context.filesDir, "recovery_snapshot_v1.json"),
            File(context.filesDir, "pro_editor_presets_v2.json"),
            File(context.filesDir, "studio_library_v1.json")
        )
        return candidates.sumOf { if (it.exists() && it.isFile) it.length() else 0L }
    }

    /** Clears temporary export/reverse cache files only; never touches saved user projects or presets. */
    fun clearExportCache(context: Context): Long {
        var freed = 0L
        CACHE_SUBDIRS.forEach { name ->
            val dir = File(context.cacheDir, name)
            if (dir.exists()) {
                freed += deleteDirContents(dir)
            }
        }
        return freed
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "${(safe / 1024.0).roundToInt()} KB"
            safe < 1024L * 1024L * 1024L -> "${"%.1f".format(safe / (1024.0 * 1024.0))} MB"
            else -> "${"%.2f".format(safe / (1024.0 * 1024.0 * 1024.0))} GB"
        }
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSizeBytes(it) } ?: 0L
    }

    private fun deleteDirContents(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += if (child.isDirectory) {
                val inner = deleteDirContents(child)
                child.delete()
                inner
            } else {
                val len = child.length()
                if (child.delete()) len else 0L
            }
        }
        return freed
    }
}
