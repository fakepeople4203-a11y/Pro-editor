package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.Spanned
import android.text.style.ImageSpan
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.StudioPreferences
import com.example.data.CustomEmojiStore
import com.example.data.EmojiAssetFormat
import com.example.data.EmojiStyleMode
import com.example.data.IosStyleEmojiCatalog
import com.example.data.LocalLayerJsonCodec
import com.example.engine.CustomEmojiRenderer
import com.example.engine.IosStyleEmojiRenderer
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.ui.screens.CustomEmojiPickerSheet
import com.example.ui.screens.CustomEmojiStudioScreen
import com.example.ui.theme.ProEditorTheme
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DualEmojiStyleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTempDir(name: String): File {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return File(ctx.cacheDir, "${name}_${System.nanoTime()}").apply { mkdirs() }
    }

    private fun createSamplePngFile(dir: File, name: String): File {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.CYAN)
        val out = File(dir, name)
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return out
    }

    private fun countNonTransparentPixels(bmp: Bitmap): Int {
        var count = 0
        for (y in 0 until bmp.height step 2) {
            for (x in 0 until bmp.width step 2) {
                if ((bmp.getPixel(x, y) ushr 24) > 10) count++
            }
        }
        return count
    }

    @Test
    fun catalogCoversAllEightCategoriesWithUniqueIdsAndLosslessRoundTrip() {
        val expectedCategories = listOf(
            "Faces", "Hearts", "Hands", "Animals", "Nature", "Food", "Objects", "Symbols"
        )
        assertEquals(112, IosStyleEmojiCatalog.entries.size)
        assertEquals(112, IosStyleEmojiCatalog.entries.map { it.id }.toSet().size)

        expectedCategories.forEach { cat ->
            val items = IosStyleEmojiCatalog.search("", cat)
            assertTrue("Category $cat should have entries", items.isNotEmpty())
        }

        // Search filters
        assertTrue(IosStyleEmojiCatalog.search("pizza", "Food").any { it.unicodeGlyph == "🍕" })
        assertTrue(IosStyleEmojiCatalog.search("cool").any { it.id == "face_cool" })
        assertTrue(IosStyleEmojiCatalog.search("sunglasses").any { it.id == "face_cool" })

        // Lossless Unicode <-> [ios:<id>] conversion
        val sample = "Editing night \uD83D\uDD25\u2764\uFE0F\uD83D\uDE0E!"
        val tokenized = IosStyleEmojiCatalog.convertUnicodeToIosTokens(sample)
        assertTrue(tokenized.contains("[ios:nature_fire]"))
        assertTrue(tokenized.contains("[ios:face_cool]"))
        val restored = IosStyleEmojiCatalog.convertIosTokensToUnicode(tokenized)
        assertFalse(restored.contains("[ios:"))
        assertTrue(restored.contains("🔥"))
        assertTrue(restored.contains("😎"))
    }

    @Test
    fun rendererDrawsEveryCategoryAndExportsLocalPng() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val categories = listOf("Faces", "Hearts", "Hands", "Animals", "Nature", "Food", "Objects", "Symbols")

        categories.forEach { cat ->
            val items = IosStyleEmojiCatalog.search("", cat)
            assertTrue("Category $cat must not be empty", items.isNotEmpty())
            items.forEach { entry ->
                val bmp = IosStyleEmojiRenderer.renderBitmap(entry, sizePx = 96)
                assertEquals(96, bmp.width)
                assertEquals(96, bmp.height)
                assertTrue(
                    "Rendered bitmap for category $cat (${entry.id}) must have visible pixels",
                    countNonTransparentPixels(bmp) > 50
                )
            }
        }

        val fireEntry = IosStyleEmojiCatalog.byUnicode("🔥")
        assertNotNull(fireEntry)
        val exported = IosStyleEmojiRenderer.exportToLocalPng(ctx, fireEntry!!, sizePx = 128)
        assertTrue(exported.exists() && exported.length() > 100L)
        val decoded = BitmapFactory.decodeFile(exported.absolutePath)
        assertNotNull(decoded)
        assertEquals(128, decoded.width)
        assertEquals(128, decoded.height)
    }

    @Test
    fun androidAndIosStylesCoexistIndependentlyInTextRenderer() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = createTempDir("dual_render")
        try {
            val store = CustomEmojiStore(dir)
            val png = createSamplePngFile(dir, "badge.png")
            val customPack = store.createPack("Custom", "Tester", "", "General").getOrThrow()
            val customAsset = store.importEmojiAssetFromUri(ctx, Uri.fromFile(png), customPack.id, "Badge", "Custom").getOrThrow()

            // 1. ANDROID mode: native Unicode stays native (0 ImageSpans)
            val androidSeq = CustomEmojiRenderer.buildStyledCharSequence(
                rawText = "Hot 🔥 Love ❤️",
                textSizePx = 42f,
                timeMs = 0L,
                store = store,
                emojiStyle = EmojiStyleMode.ANDROID.id
            )
            val androidSpans = (androidSeq as? Spanned)?.getSpans(0, androidSeq.length, ImageSpan::class.java) ?: emptyArray()
            assertEquals("Android mode must preserve native Unicode emoji rendering", 0, androidSpans.size)

            // 2. ANDROID mode with explicit [ios:face_cool] token still renders glossy bitmap
            val androidExplicit = CustomEmojiRenderer.buildStyledCharSequence(
                rawText = "Mix 🔥 [ios:face_cool]",
                textSizePx = 42f,
                timeMs = 0L,
                store = store,
                emojiStyle = EmojiStyleMode.ANDROID.id
            ) as Spanned
            assertEquals(1, androidExplicit.getSpans(0, androidExplicit.length, ImageSpan::class.java).size)

            // 3. IOS_INSPIRED mode: plain Unicode 🔥 and ❤️ automatically render glossy ImageSpans
            val iosSeq = CustomEmojiRenderer.buildStyledCharSequence(
                rawText = "Hot 🔥 Love ❤️",
                textSizePx = 42f,
                timeMs = 0L,
                store = store,
                emojiStyle = EmojiStyleMode.IOS_INSPIRED.id
            ) as Spanned
            assertEquals(2, iosSeq.getSpans(0, iosSeq.length, ImageSpan::class.java).size)

            // 4. Mixed custom [ce:...] + [ios:...] + native Unicode in IOS_INSPIRED mode
            val mixedSeq = CustomEmojiRenderer.buildStyledCharSequence(
                rawText = "Pro ${customAsset.inlineToken()} [ios:face_cool] 🔥",
                textSizePx = 42f,
                timeMs = 0L,
                store = store,
                emojiStyle = EmojiStyleMode.IOS_INSPIRED.id
            ) as Spanned
            assertEquals(3, mixedSeq.getSpans(0, mixedSeq.length, ImageSpan::class.java).size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun layerJsonCodecAndPreferencesAndStorePersistAcrossRestart() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = createTempDir("dual_persist")
        try {
            // Layer JSON codec round-trips emojiStyle
            val iosLayer = StudioLayer(
                name = "iOS Caption",
                type = LayerType.TEXT,
                text = "Vibes 🔥 [ios:face_cool]",
                emojiStyle = EmojiStyleMode.IOS_INSPIRED.id
            )
            val androidLayer = StudioLayer(
                name = "Android Caption",
                type = LayerType.TEXT,
                text = "Classic 😎",
                emojiStyle = EmojiStyleMode.ANDROID.id
            )
            val encoded = LocalLayerJsonCodec.encodeLayers(listOf(iosLayer, androidLayer))
            val decoded = LocalLayerJsonCodec.decodeLayers(encoded)
            assertEquals(2, decoded.size)
            assertEquals(EmojiStyleMode.IOS_INSPIRED.id, decoded[0].emojiStyle)
            assertEquals(EmojiStyleMode.ANDROID.id, decoded[1].emojiStyle)

            // StudioPreferences persists emoji style mode
            val prefs1 = StudioPreferences(ctx)
            prefs1.setEmojiStyleMode(EmojiStyleMode.IOS_INSPIRED.id)
            assertEquals(EmojiStyleMode.IOS_INSPIRED.id, prefs1.emojiStyleMode.first())

            val prefs2 = StudioPreferences(ctx)
            assertEquals(EmojiStyleMode.IOS_INSPIRED.id, prefs2.emojiStyleMode.first())

            // Reset back to ANDROID default
            prefs2.setEmojiStyleMode(EmojiStyleMode.ANDROID.id)
            assertEquals(EmojiStyleMode.ANDROID.id, prefs2.emojiStyleMode.first())

            // CustomEmojiStore persists ios: favorites & recents
            val store1 = CustomEmojiStore(dir)
            assertTrue(store1.toggleFavorite("ios:face_cool"))
            store1.recordRecentlyUsed("ios:nature_fire")
            val store2 = CustomEmojiStore(dir)
            assertTrue("ios:face_cool" in store2.favoriteIds.value)
            assertEquals("ios:nature_fire", store2.recentIds.value.firstOrNull())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pickerSwitchesBetweenAndroidUnicodeAndIosStyleTokens() = runBlocking {
        val dir = createTempDir("picker_dual_ui")
        try {
            val store = CustomEmojiStore(dir)
            var activeMode by mutableStateOf(EmojiStyleMode.ANDROID)
            val inserted = mutableListOf<String>()

            composeRule.setContent {
                ProEditorTheme {
                    CustomEmojiPickerSheet(
                        store = store,
                        selectedStyleMode = activeMode,
                        onSelectStyleMode = { activeMode = it },
                        onInsertInline = { inserted.add(it) }
                    )
                }
            }

            composeRule.onNodeWithTag("emoji_style_android").assertIsDisplayed()
            composeRule.onNodeWithTag("emoji_style_ios").assertIsDisplayed()

            // Search and tap Cool in Android mode -> inserts native Unicode 😎
            composeRule.onNodeWithTag("dual_emoji_search_input").performTextInput("cool")
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("dual_emoji_item_android_face_cool").performClick()
            composeRule.waitForIdle()
            assertEquals("😎", inserted.lastOrNull())

            // Switch to iOS Style mode -> inserts [ios:face_cool] token
            composeRule.onNodeWithTag("emoji_style_ios").performClick()
            composeRule.waitForIdle()
            assertEquals(EmojiStyleMode.IOS_INSPIRED, activeMode)
            composeRule.onNodeWithTag("dual_emoji_item_ios_inspired_face_cool").performClick()
            composeRule.waitForIdle()
            assertEquals("[ios:face_cool]", inserted.lastOrNull())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun customEmojiStudioScreenHostsDualStyleBrowserSafely() {
        val dir = createTempDir("studio_dual_ui")
        try {
            val store = CustomEmojiStore(dir)
            var selectedStyle = EmojiStyleMode.IOS_INSPIRED.id

            composeRule.setContent {
                ProEditorTheme {
                    CustomEmojiStudioScreen(
                        store = store,
                        onBack = {},
                        defaultEmojiStyle = selectedStyle,
                        onChangeEmojiStyle = { selectedStyle = it }
                    )
                }
            }

            composeRule.onNodeWithTag("emoji_style_android").assertIsDisplayed()
            composeRule.onNodeWithTag("emoji_style_ios").assertIsDisplayed()
            composeRule.onNodeWithTag("emoji_style_android").performClick()
            composeRule.waitForIdle()
            assertEquals(EmojiStyleMode.ANDROID.id, selectedStyle)
        } finally {
            dir.deleteRecursively()
        }
    }
}
