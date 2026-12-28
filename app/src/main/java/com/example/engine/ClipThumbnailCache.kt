package com.example.engine

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thread-safe, memory-bounded video thumbnail strip cache for the multi-track timeline.
 * Tuned for Android 15 devices with 4GB RAM:
 * - Each frame thumbnail is capped to 96×54px (~20 KB in RGB_565).
 * - At most [MAX_THUMBS_PER_CLIP] frames per clip and [MAX_CACHED_CLIPS] clips (~1 MB peak).
 * - Never eagerly recycles evicted bitmaps while Compose may still be drawing them, eliminating
 *   `Canvas: trying to use a recycled bitmap` crashes during fast scroll/trim gestures.
 * - Responds to system memory pressure via [trimMemory].
 */
object ClipThumbnailCache {

    private const val THUMB_W = 96
    private const val THUMB_H = 54
    private const val MAX_THUMBS_PER_CLIP = 5
    private const val MAX_CACHED_CLIPS = 10

    private val lock = Any()
    private val cache = LruCache<String, List<Bitmap>>(MAX_CACHED_CLIPS)

    private fun keyFor(uri: Uri, trimStartMs: Long, trimEndMs: Long, count: Int): String {
        // Bucket trim boundaries to 250ms to avoid thrashing decoders during continuous edge drags
        val sBucket = (trimStartMs / 250L) * 250L
        val eBucket = (trimEndMs / 250L) * 250L
        return "$uri|$sBucket|$eBucket|$count"
    }

    fun getCached(uri: Uri, trimStartMs: Long, trimEndMs: Long, count: Int = 4): List<Bitmap>? = synchronized(lock) {
        val exact = cache.get(keyFor(uri, trimStartMs, trimEndMs, count.coerceIn(1, MAX_THUMBS_PER_CLIP)))
        if (exact != null && exact.all { !it.isRecycled }) return@synchronized exact
        // Fallback: return any valid cached strip for this URI while fresh frames decode
        val prefix = "$uri|"
        cache.snapshot().entries.firstOrNull { (k, v) ->
            k.startsWith(prefix) && v.isNotEmpty() && v.all { !it.isRecycled }
        }?.value
    }

    suspend fun loadStrip(
        context: Context,
        uri: Uri,
        trimStartMs: Long,
        trimEndMs: Long,
        count: Int = 4
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val targetCount = count.coerceIn(1, MAX_THUMBS_PER_CLIP)
        val cacheKey = keyFor(uri, trimStartMs, trimEndMs, targetCount)
        synchronized(lock) {
            cache.get(cacheKey)?.takeIf { it.all { b -> !b.isRecycled } }?.let { return@withContext it }
        }

        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(appContext, uri)
            val safeStart = trimStartMs.coerceAtLeast(0L)
            val span = (trimEndMs - safeStart).coerceAtLeast(300L)
            for (i in 0 until targetCount) {
                val frac = if (targetCount == 1) 0f else i.toFloat() / (targetCount - 1).toFloat()
                val timeUs = (safeStart + (span * frac).toLong()) * 1000L
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_W, THUMB_H)
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { full ->
                        val scaled = Bitmap.createScaledBitmap(full, THUMB_W, THUMB_H, false)
                        if (scaled !== full) full.recycle()
                        scaled
                    }
                }
                if (raw != null) {
                    frames.add(raw)
                }
            }
            if (frames.isNotEmpty()) {
                synchronized(lock) { cache.put(cacheKey, frames) }
            }
        } catch (_: Exception) {
            // Only uncached local frames that were never exposed to UI can be recycled immediately
            frames.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            frames.clear()
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    fun trimMemory(level: Int) = synchronized(lock) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> cache.trimToSize(MAX_CACHED_CLIPS / 2)
        }
    }

    fun size(): Int = synchronized(lock) { cache.size() }

    fun clear() = synchronized(lock) {
        cache.evictAll()
    }
}
