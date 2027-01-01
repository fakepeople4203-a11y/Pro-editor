package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppearancePreferencesStore
import com.example.data.WallpaperBlurFallback
import com.example.ui.screens.ThemeAndWallpaperStudioSection
import com.example.ui.theme.AppearancePreferences
import com.example.ui.theme.BuiltInWallpaperCatalog
import com.example.ui.theme.IconAccentStyle
import com.example.ui.theme.ProEditorTheme
import com.example.ui.theme.StudioThemeCatalog
import com.example.ui.theme.WallpaperSource
import com.example.ui.theme.resolveStudioPalette
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppearanceAndWallpaperRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allEightThemesExistAndMidnightVioletMatchesRequestedPalette() {
        val themes = StudioThemeCatalog.themes
        assertEquals(8, themes.size)
        val expectedIds = setOf(
            "midnight_violet",
            "ocean_blue",
            "emerald_forest",
            "rose_gold",
            "cosmic_purple",
            "diamond_dark",
            "arctic_cyan",
            "minimal_premium"
        )
        assertEquals(expectedIds, themes.map { it.id }.toSet())
        assertEquals(8, themes.map { it.background }.toSet().size)

        val mv = StudioThemeCatalog.byId("midnight_violet")
        assertEquals(Color(0xFF0E0B1E), mv.background)
        assertEquals(Color(0xFF1D1838), mv.cardSurface)
        assertEquals(Color(0xFFA78BFA), mv.primaryAccent)
        assertEquals(Color(0xFF67DCEB), mv.secondaryAccent)
        assertEquals(Color(0xFFE7D4A5), mv.goldAccent)
        assertEquals(Color(0xFFF5F3FF), mv.textPrimary)
        assertEquals(Color(0xFFB3B0C9), mv.textSecondary)

        assertEquals(8, BuiltInWallpaperCatalog.wallpapers.size)
    }

    @Test
    fun resolveStudioPaletteAppliesCustomAccentsTransparencyGradientAndIconStyle() {
        val custom = AppearancePreferences(
            themeId = "ocean_blue",
            customPrimaryHex = 0xFFE7D4A5,
            customSecondaryHex = 0xFF34D399,
            cardTransparency = 0.62f,
            backgroundGradientEnabled = false,
            cardCornerRadiusDp = 24f,
            interfaceBrightness = 1.12f,
            iconAccentStyle = IconAccentStyle.DUOTONE_GRADIENT.id
        )
        val resolved = resolveStudioPalette(custom)
        assertEquals(Color(0xFFE7D4A5), resolved.primary)
        assertEquals(Color(0xFF34D399), resolved.secondary)
        assertEquals(0.62f, resolved.cardSurface.alpha, 0.01f)
        assertEquals(0f, resolved.glowPrimary.alpha, 0.001f)
        assertEquals(24f, resolved.cardCornerRadiusDp, 0.01f)
        assertEquals(IconAccentStyle.DUOTONE_GRADIENT, resolved.iconAccentStyle)
    }

    @Test
    fun preferencesStorePersistsAllThemesAdjustmentsAndRestartState() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store1 = AppearancePreferencesStore(ctx)
        store1.resetAllToDefaults()

        // Verify each of the 8 themes persists
        for (theme in StudioThemeCatalog.themes) {
            store1.applyTheme(theme.id)
            val saved = store1.appearanceFlow.first()
            assertEquals(theme.id, saved.themeId)
            assertEquals(theme.defaultWallpaperId, saved.builtinWallpaperId)
        }

        // Persist custom appearance + wallpaper adjustments
        val customPrefs = AppearancePreferences(
            themeId = "emerald_forest",
            customPrimaryHex = 0xFF67DCEB,
            customSecondaryHex = 0xFFE7D4A5,
            cardTransparency = 0.54f,
            backgroundGradientEnabled = false,
            cardCornerRadiusDp = 26f,
            interfaceBrightness = 0.92f,
            iconAccentStyle = IconAccentStyle.OUTLINED_MINIMAL.id,
            wallpaperSource = WallpaperSource.BUILTIN.id,
            builtinWallpaperId = "wp_cosmic_nebula",
            wallpaperOpacity = 0.72f,
            wallpaperBlurDp = 14f,
            wallpaperBrightness = 1.10f,
            wallpaperDarkOverlay = 0.36f
        )
        store1.saveAppearance(customPrefs)

        // Simulate restart with fresh store instance
        val store2 = AppearancePreferencesStore(ctx)
        val reloaded = store2.appearanceFlow.first()
        assertEquals("emerald_forest", reloaded.themeId)
        assertEquals(0xFF67DCEBL, reloaded.customPrimaryHex)
        assertEquals(0xFFE7D4A5L, reloaded.customSecondaryHex)
        assertEquals(0.54f, reloaded.cardTransparency, 0.01f)
        assertFalse(reloaded.backgroundGradientEnabled)
        assertEquals(26f, reloaded.cardCornerRadiusDp, 0.01f)
        assertEquals(0.92f, reloaded.interfaceBrightness, 0.01f)
        assertEquals(IconAccentStyle.OUTLINED_MINIMAL.id, reloaded.iconAccentStyle)
        assertEquals("wp_cosmic_nebula", reloaded.builtinWallpaperId)
        assertEquals(0.72f, reloaded.wallpaperOpacity, 0.01f)
        assertEquals(14f, reloaded.wallpaperBlurDp, 0.01f)
        assertEquals(1.10f, reloaded.wallpaperBrightness, 0.01f)
        assertEquals(0.36f, reloaded.wallpaperDarkOverlay, 0.01f)

        store2.resetAllToDefaults()
    }

    @Test
    fun customWallpaperImportPortraitLandscapeRemoveAndResetWork() {
        runBlocking {
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            val store = AppearancePreferencesStore(ctx)
            store.resetAllToDefaults()

            // Create portrait PNG fixture
            val portraitFile = File(ctx.cacheDir, "test_portrait_wp.png")
            createSolidPng(portraitFile, 300, 600, AndroidColor.rgb(36, 35, 61))
            val portraitResult = store.importWallpaperFromUri(Uri.fromFile(portraitFile))
            assertTrue(portraitResult.isSuccess)
            val importedPortraitPath = portraitResult.getOrThrow()
            assertTrue(File(importedPortraitPath).exists())

            var current = store.appearanceFlow.first()
            assertEquals(WallpaperSource.CUSTOM_FILE.id, current.wallpaperSource)
            assertEquals(importedPortraitPath, current.customWallpaperPath)

            // Create landscape PNG fixture and verify replacement
            val landscapeFile = File(ctx.cacheDir, "test_landscape_wp.png")
            createSolidPng(landscapeFile, 800, 400, AndroidColor.rgb(16, 20, 38))
            val landscapeResult = store.importWallpaperFromUri(Uri.fromFile(landscapeFile))
            assertTrue(landscapeResult.isSuccess)
            val importedLandscapePath = landscapeResult.getOrThrow()
            assertTrue(File(importedLandscapePath).exists())
            assertFalse(File(importedPortraitPath).exists()) // old file cleaned up

            // Remove custom wallpaper
            store.removeCustomWallpaper()
            current = store.appearanceFlow.first()
            assertEquals(WallpaperSource.NONE.id, current.wallpaperSource)
            assertEquals("", current.customWallpaperPath)
            assertFalse(File(importedLandscapePath).exists())

            // Adjust sliders then reset to default
            store.updateWallpaperAdjustments(opacity = 0.9f, blurDp = 18f, brightness = 1.2f, darkOverlay = 0.2f)
            store.resetWallpaperToDefault()
            current = store.appearanceFlow.first()
            assertEquals(WallpaperSource.BUILTIN.id, current.wallpaperSource)
            assertEquals(0.58f, current.wallpaperOpacity, 0.01f)
            assertEquals(0f, current.wallpaperBlurDp, 0.01f)
            assertEquals(0.88f, current.wallpaperBrightness, 0.01f)
            assertEquals(0.48f, current.wallpaperDarkOverlay, 0.01f)

            portraitFile.delete()
            landscapeFile.delete()
        }
    }

    @Test
    fun blurFallbackProducesValidBitmap() {
        val src = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        canvas.drawColor(AndroidColor.rgb(16, 20, 38))
        val blurred = WallpaperBlurFallback.blurDownscaled(src, 16f)
        assertNotNull(blurred)
        assertTrue(blurred.width > 0 && blurred.height > 0)
        assertFalse(blurred.isRecycled)
        if (blurred !== src) blurred.recycle()
        src.recycle()
    }

    @Test
    fun themeAndWallpaperStudioUiSupportsThemeApplyWallpaperPreviewAndCustomizeTabs() {
        var appliedTheme = ""
        var selectedWp = ""
        val currentAppearance = AppearancePreferences()

        composeRule.setContent {
            ProEditorTheme(appearance = currentAppearance) {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    ThemeAndWallpaperStudioSection(
                        appearance = currentAppearance,
                        onApplyTheme = { appliedTheme = it },
                        onSelectBuiltInWallpaper = { selectedWp = it },
                        onImportWallpaperUri = {},
                        onUpdateWallpaperAdjustments = { _, _, _, _ -> },
                        onRemoveCustomWallpaper = {},
                        onResetWallpaper = {},
                        onSaveAppearance = {},
                        onResetAllDefaults = {}
                    )
                }
            }
        }

        // Select Ocean Blue theme preview & apply
        composeRule.onNodeWithTag("theme_card_ocean_blue").performScrollTo().performClick()
        composeRule.onNodeWithTag("apply_theme_button").performScrollTo().assertIsEnabled().performClick()
        assertEquals("ocean_blue", appliedTheme)

        // Switch to Wallpaper tab, pick built-in wallpaper & open fullscreen preview
        composeRule.onNodeWithTag("studio_tab_wallpaper").performScrollTo().performClick()
        composeRule.onNodeWithTag("builtin_wp_wp_ocean_aura").performScrollTo().performClick()
        assertEquals("wp_ocean_aura", selectedWp)
        composeRule.onNodeWithTag("wallpaper_fullscreen_preview_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("wallpaper_fullscreen_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_preview_close_button").performClick()

        // Switch to Customize tab and confirm controls render
        composeRule.onNodeWithTag("studio_tab_customize").performScrollTo().performClick()
        composeRule.onNodeWithTag("appearance_gradient_switch").performScrollTo().assertIsDisplayed()
    }

    private fun createSolidPng(out: File, w: Int, h: Int, color: Int) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(color)
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
    }
}
