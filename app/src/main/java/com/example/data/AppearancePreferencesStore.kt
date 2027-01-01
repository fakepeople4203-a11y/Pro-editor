package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.BuiltInWallpaperCatalog
import com.example.ui.theme.IconAccentStyle
import com.example.ui.theme.StudioThemeCatalog
import com.example.ui.theme.WallpaperSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

private val Context.appearanceDataStore by preferencesDataStore(name = "pro_editor_appearance_prefs")

/**
 * Persistent DataStore + file storage for Theme Studio, Custom Wallpaper System,
 * and Advanced Appearance Controls. Survives full application restarts.
 */
class AppearancePreferencesStore(private val context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val themeId = stringPreferencesKey("theme_id")
        val hasCustomPrimary = booleanPreferencesKey("has_custom_primary")
        val customPrimaryHex = longPreferencesKey("custom_primary_hex")
        val hasCustomSecondary = booleanPreferencesKey("has_custom_secondary")
        val customSecondaryHex = longPreferencesKey("custom_secondary_hex")
        val cardTransparency = floatPreferencesKey("card_transparency")
        val bgGradientEnabled = booleanPreferencesKey("bg_gradient_enabled")
        val cardCornerRadiusDp = floatPreferencesKey("card_corner_radius_dp")
        val interfaceBrightness = floatPreferencesKey("interface_brightness")
        val iconAccentStyle = stringPreferencesKey("icon_accent_style")
        val wallpaperSource = stringPreferencesKey("wallpaper_source")
        val builtinWallpaperId = stringPreferencesKey("builtin_wallpaper_id")
        val customWallpaperPath = stringPreferencesKey("custom_wallpaper_path")
        val wallpaperOpacity = floatPreferencesKey("wallpaper_opacity")
        val wallpaperBlurDp = floatPreferencesKey("wallpaper_blur_dp")
        val wallpaperBrightness = floatPreferencesKey("wallpaper_brightness")
        val wallpaperDarkOverlay = floatPreferencesKey("wallpaper_dark_overlay")
    }

    val appearanceFlow: Flow<AppearancePreferences> = appContext.appearanceDataStore.data.map { p ->
        val customPath = p[Keys.customWallpaperPath].orEmpty()
        val storedSource = p[Keys.wallpaperSource] ?: WallpaperSource.BUILTIN.id
        // If custom file was deleted externally, fall back cleanly to built-in default
        val resolvedSource = if (storedSource == WallpaperSource.CUSTOM_FILE.id &&
            (customPath.isBlank() || !File(customPath).exists())
        ) {
            WallpaperSource.BUILTIN.id
        } else {
            storedSource
        }

        AppearancePreferences(
            themeId = p[Keys.themeId] ?: StudioThemeCatalog.DEFAULT_THEME_ID,
            customPrimaryHex = if (p[Keys.hasCustomPrimary] == true) p[Keys.customPrimaryHex] else null,
            customSecondaryHex = if (p[Keys.hasCustomSecondary] == true) p[Keys.customSecondaryHex] else null,
            cardTransparency = (p[Keys.cardTransparency] ?: 0.86f).coerceIn(0.35f, 1.0f),
            backgroundGradientEnabled = p[Keys.bgGradientEnabled] ?: true,
            cardCornerRadiusDp = (p[Keys.cardCornerRadiusDp] ?: 18f).coerceIn(8f, 28f),
            interfaceBrightness = (p[Keys.interfaceBrightness] ?: 1.0f).coerceIn(0.78f, 1.18f),
            iconAccentStyle = IconAccentStyle.fromId(p[Keys.iconAccentStyle]).id,
            wallpaperSource = resolvedSource,
            builtinWallpaperId = p[Keys.builtinWallpaperId] ?: BuiltInWallpaperCatalog.DEFAULT_WALLPAPER_ID,
            customWallpaperPath = customPath,
            wallpaperOpacity = (p[Keys.wallpaperOpacity] ?: 0.58f).coerceIn(0f, 1f),
            wallpaperBlurDp = (p[Keys.wallpaperBlurDp] ?: 0f).coerceIn(0f, 28f),
            wallpaperBrightness = (p[Keys.wallpaperBrightness] ?: 0.88f).coerceIn(0.35f, 1.35f),
            wallpaperDarkOverlay = (p[Keys.wallpaperDarkOverlay] ?: 0.48f).coerceIn(0f, 0.85f)
        )
    }

    suspend fun saveAppearance(prefs: AppearancePreferences) {
        appContext.appearanceDataStore.edit { e ->
            e[Keys.themeId] = prefs.themeId
            if (prefs.customPrimaryHex != null) {
                e[Keys.hasCustomPrimary] = true
                e[Keys.customPrimaryHex] = prefs.customPrimaryHex
            } else {
                e[Keys.hasCustomPrimary] = false
                e.remove(Keys.customPrimaryHex)
            }
            if (prefs.customSecondaryHex != null) {
                e[Keys.hasCustomSecondary] = true
                e[Keys.customSecondaryHex] = prefs.customSecondaryHex
            } else {
                e[Keys.hasCustomSecondary] = false
                e.remove(Keys.customSecondaryHex)
            }
            e[Keys.cardTransparency] = prefs.cardTransparency.coerceIn(0.35f, 1.0f)
            e[Keys.bgGradientEnabled] = prefs.backgroundGradientEnabled
            e[Keys.cardCornerRadiusDp] = prefs.cardCornerRadiusDp.coerceIn(8f, 28f)
            e[Keys.interfaceBrightness] = prefs.interfaceBrightness.coerceIn(0.78f, 1.18f)
            e[Keys.iconAccentStyle] = IconAccentStyle.fromId(prefs.iconAccentStyle).id
            e[Keys.wallpaperSource] = WallpaperSource.fromId(prefs.wallpaperSource).id
            e[Keys.builtinWallpaperId] = prefs.builtinWallpaperId
            e[Keys.customWallpaperPath] = prefs.customWallpaperPath
            e[Keys.wallpaperOpacity] = prefs.wallpaperOpacity.coerceIn(0f, 1f)
            e[Keys.wallpaperBlurDp] = prefs.wallpaperBlurDp.coerceIn(0f, 28f)
            e[Keys.wallpaperBrightness] = prefs.wallpaperBrightness.coerceIn(0.35f, 1.35f)
            e[Keys.wallpaperDarkOverlay] = prefs.wallpaperDarkOverlay.coerceIn(0f, 0.85f)
        }
    }

    suspend fun applyTheme(themeId: String, syncDefaultWallpaper: Boolean = true) {
        val spec = StudioThemeCatalog.byId(themeId)
        appContext.appearanceDataStore.edit { e ->
            e[Keys.themeId] = spec.id
            // Clear custom accent overrides when switching to a complete preset theme
            e[Keys.hasCustomPrimary] = false
            e.remove(Keys.customPrimaryHex)
            e[Keys.hasCustomSecondary] = false
            e.remove(Keys.customSecondaryHex)
            if (syncDefaultWallpaper && (e[Keys.wallpaperSource] != WallpaperSource.CUSTOM_FILE.id)) {
                e[Keys.wallpaperSource] = WallpaperSource.BUILTIN.id
                e[Keys.builtinWallpaperId] = spec.defaultWallpaperId
            }
        }
    }

    suspend fun applyBuiltInWallpaper(wallpaperId: String) {
        val spec = BuiltInWallpaperCatalog.byId(wallpaperId)
        appContext.appearanceDataStore.edit { e ->
            e[Keys.wallpaperSource] = WallpaperSource.BUILTIN.id
            e[Keys.builtinWallpaperId] = spec.id
        }
    }

    suspend fun updateWallpaperAdjustments(
        opacity: Float? = null,
        blurDp: Float? = null,
        brightness: Float? = null,
        darkOverlay: Float? = null
    ) {
        appContext.appearanceDataStore.edit { e ->
            if (opacity != null) e[Keys.wallpaperOpacity] = opacity.coerceIn(0f, 1f)
            if (blurDp != null) e[Keys.wallpaperBlurDp] = blurDp.coerceIn(0f, 28f)
            if (brightness != null) e[Keys.wallpaperBrightness] = brightness.coerceIn(0.35f, 1.35f)
            if (darkOverlay != null) e[Keys.wallpaperDarkOverlay] = darkOverlay.coerceIn(0f, 0.85f)
        }
    }

    /**
     * Copies a high-res portrait or landscape wallpaper image from gallery/file picker into app storage.
     * Downsamples safely up to 1920px max dimension so 4GB RAM devices never OOM.
     */
    suspend fun importWallpaperFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open selected image."))

            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is not a valid image."))
            }

            val maxDim = 1920
            var sampleSize = 1
            while ((max(srcW, srcH) / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Failed to decode selected image."))

            val finalBitmap = if (max(decoded.width, decoded.height) > maxDim) {
                val ratio = maxDim.toFloat() / max(decoded.width, decoded.height).toFloat()
                val nw = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val nh = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val dir = File(appContext.filesDir, "wallpapers").apply { mkdirs() }
            // Delete previous custom wallpaper file to keep storage clean
            dir.listFiles()?.forEach { old ->
                if (old.name.startsWith("custom_wp_")) runCatching { old.delete() }
            }
            val outFile = File(dir, "custom_wp_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            finalBitmap.recycle()

            appContext.appearanceDataStore.edit { e ->
                e[Keys.wallpaperSource] = WallpaperSource.CUSTOM_FILE.id
                e[Keys.customWallpaperPath] = outFile.absolutePath
            }
            Result.success(outFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Wallpaper import failed: ${e.localizedMessage ?: "Unknown error"}", e))
        }
    }

    suspend fun removeCustomWallpaper() {
        withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "wallpapers")
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("custom_wp_")) runCatching { f.delete() }
            }
        }
        appContext.appearanceDataStore.edit { e ->
            e[Keys.customWallpaperPath] = ""
            if (e[Keys.wallpaperSource] == WallpaperSource.CUSTOM_FILE.id) {
                e[Keys.wallpaperSource] = WallpaperSource.NONE.id
            }
        }
    }

    suspend fun resetWallpaperToDefault() {
        withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "wallpapers")
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("custom_wp_")) runCatching { f.delete() }
            }
        }
        appContext.appearanceDataStore.edit { e ->
            val activeTheme = StudioThemeCatalog.byId(e[Keys.themeId])
            e[Keys.customWallpaperPath] = ""
            e[Keys.wallpaperSource] = WallpaperSource.BUILTIN.id
            e[Keys.builtinWallpaperId] = activeTheme.defaultWallpaperId
            e[Keys.wallpaperOpacity] = 0.58f
            e[Keys.wallpaperBlurDp] = 0f
            e[Keys.wallpaperBrightness] = 0.88f
            e[Keys.wallpaperDarkOverlay] = 0.48f
        }
    }

    suspend fun resetAllToDefaults() {
        withContext(Dispatchers.IO) {
            val dir = File(appContext.filesDir, "wallpapers")
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        saveAppearance(AppearancePreferences())
    }
}

/**
 * Pure Kotlin box-blur helper used as a compatibility fallback on Android API 24–30
 * where Compose Modifier.blur() (RenderEffect) is unavailable.
 */
object WallpaperBlurFallback {
    fun blurDownscaled(src: Bitmap, radiusDp: Float): Bitmap {
        val r = radiusDp.toInt().coerceIn(0, 28)
        if (r <= 0) return src
        val factor = (2 + r / 6).coerceIn(2, 6)
        val w = (src.width / factor).coerceAtLeast(16)
        val h = (src.height / factor).coerceAtLeast(16)
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val passes = min(3, max(1, r / 8))
        val pixels = IntArray(w * h)
        val out = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        val box = (r / factor).coerceIn(1, 4)

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var sr = 0; var sg = 0; var sb = 0; var c = 0
                    val x0 = max(0, x - box)
                    val x1 = min(w - 1, x + box)
                    for (xx in x0..x1) {
                        val p = pixels[row + xx]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        c++
                    }
                    out[row + x] = (0xFF shl 24) or ((sr / c) shl 16) or ((sg / c) shl 8) or (sb / c)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var sr = 0; var sg = 0; var sb = 0; var c = 0
                    val y0 = max(0, y - box)
                    val y1 = min(h - 1, y + box)
                    for (yy in y0..y1) {
                        val p = out[yy * w + x]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        c++
                    }
                    pixels[y * w + x] = (0xFF shl 24) or ((sr / c) shl 16) or ((sg / c) shl 8) or (sb / c)
                }
            }
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== src && small !== result) small.recycle()
        return result
    }
}
