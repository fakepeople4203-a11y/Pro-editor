package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.text.Spanned
import android.text.style.ImageSpan
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.StudioPreferences
import com.example.data.CustomEmojiStore
import com.example.data.EmojiAssetFormat
import com.example.data.LocalLayerJsonCodec
import com.example.engine.CustomEmojiRenderer
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.UserProfile
import com.example.ui.screens.CustomEmojiStudioScreen
import com.example.ui.screens.UserProfileScreen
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinalProductionAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTempDir(name: String): File {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return File(ctx.cacheDir, "${name}_${System.nanoTime()}").apply { mkdirs() }
    }

    private fun createSamplePngFile(dir: File, name: String): File {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.MAGENTA)
        val out = File(dir, name)
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return out
    }

    @Test
    fun starterPacksFavoritesRecentsAndPackCrudPersistAcrossRestart() = runBlocking {
        val dir = createTempDir("emoji_store_crud")
        try {
            val store1 = CustomEmojiStore(dir)
            assertEquals(4, store1.packs.value.size)
            assertEquals(48, store1.allEmojis().size)
            assertTrue(store1.searchEmojis("crescent").any { it.unicodeGlyph == "🌙" })

            val targetEmoji = store1.allEmojis().first()
            assertTrue(store1.toggleFavorite(targetEmoji.id))
            store1.recordRecentlyUsed(targetEmoji.id)

            val created = store1.createPack("My Studio Pack", "Yaseen", "Testing CRUD", "Vlogs").getOrThrow()
            val updated = store1.updatePackMetadata(created.id, "Renamed Pack", "Yaseen Pro", "Updated desc", "Cinema").getOrThrow()
            assertEquals("Renamed Pack", updated.name)

            // Re-open store simulating app restart
            val store2 = CustomEmojiStore(dir)
            assertTrue(targetEmoji.id in store2.favoriteIds.value)
            assertEquals(targetEmoji.id, store2.recentIds.value.firstOrNull())
            assertTrue(store2.packs.value.any { it.id == created.id && it.name == "Renamed Pack" })

            // Cannot delete built-in pack
            assertTrue(store2.deletePack("starter_reactions").isFailure)
            // Can delete user pack
            assertTrue(store2.deletePack(created.id).isSuccess)
            assertFalse(store2.packs.value.any { it.id == created.id })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun importPngLottieZipAndRejectInvalidOrZipSlipEntries() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = createTempDir("emoji_store_import")
        try {
            val store = CustomEmojiStore(dir)
            val pack = store.createPack("Imported Pack", "Creator", "Assets", "Custom").getOrThrow()

            // PNG import
            val pngFile = createSamplePngFile(dir, "spark.png")
            val pngAsset = store.importEmojiAssetFromUri(ctx, Uri.fromFile(pngFile), pack.id, "Sparkle Badge", "Custom").getOrThrow()
            assertEquals(EmojiAssetFormat.PNG, pngAsset.format)
            assertTrue(pngAsset.isLocalFileAvailable())
            assertEquals("[ce:${pngAsset.id}]", pngAsset.inlineToken())

            // Valid Lottie JSON import
            val validLottie = File(dir, "pulse.json").apply {
                writeText("""{"v":"5.7.0","fr":30,"ip":0,"op":45,"w":256,"h":256,"layers":[{"nm":"dot"}]}""")
            }
            val lottieAsset = store.importEmojiAssetFromUri(ctx, Uri.fromFile(validLottie), pack.id, "Pulse", "Animated").getOrThrow()
            assertEquals(EmojiAssetFormat.LOTTIE, lottieAsset.format)
            assertTrue(lottieAsset.isAnimated)
            assertTrue(lottieAsset.lottieDurationMs >= 1000L)

            // Invalid Lottie JSON rejected
            val invalidLottie = File(dir, "bad.json").apply { writeText("""{"hello":"world"}""") }
            assertTrue(store.importEmojiAssetFromUri(ctx, Uri.fromFile(invalidLottie), pack.id).isFailure)

            // ZIP pack import with pack.json manifest + malicious Zip-Slip entry name
            val pngBytes = pngFile.readBytes()
            val zipFile = File(dir, "pack_bundle.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                zos.putNextEntry(ZipEntry("pack.json"))
                zos.write("""{"name":"Bundle Vibes","author":"Studio QA","description":"Verified ZIP","category":"Stickers"}""".toByteArray())
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("../evil_escape.png"))
                zos.write(pngBytes)
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("happy_star.png"))
                zos.write(pngBytes)
                zos.closeEntry()
            }
            val zipPack = store.importEmojiPackZip(ctx, Uri.fromFile(zipFile)).getOrThrow()
            assertEquals("Bundle Vibes", zipPack.name)
            assertEquals("Studio QA", zipPack.author)
            assertTrue(zipPack.emojis.isNotEmpty())
            // Verify no file escaped storageDir
            assertFalse(File(dir.parentFile, "evil_escape.png").exists())

            // Verify GIF animated header detector
            val singleGif = "GIF89a".toByteArray() + ByteArray(20) { 0x00 }
            assertFalse(CustomEmojiStore.detectAnimatedGif(singleGif))
            val multiGif = "GIF89a".toByteArray() + ByteArray(10) { 0x00 } + byteArrayOf(0x2C, 0x00, 0x2C, 0x00)
            assertTrue(CustomEmojiStore.detectAnimatedGif(multiGif))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun rendererResolvesInlineTokensAndLottieBadgeAndCodecRoundTrips() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dir = createTempDir("emoji_render_codec")
        try {
            val store = CustomEmojiStore(dir)
            val pack = store.createPack("Render Pack", "QA", "", "Custom").getOrThrow()
            val pngFile = createSamplePngFile(dir, "badge.png")
            val pngAsset = store.importEmojiAssetFromUri(ctx, Uri.fromFile(pngFile), pack.id, "Badge").getOrThrow()

            val lottieFile = File(dir, "orb.json").apply {
                writeText("""{"fr":30,"ip":0,"op":60,"w":128,"h":128,"layers":[{}]}""")
            }
            val lottieAsset = store.importEmojiAssetFromUri(ctx, Uri.fromFile(lottieFile), pack.id, "Orb").getOrThrow()

            val styled = CustomEmojiRenderer.buildStyledCharSequence(
                rawText = "Hello ${pngAsset.inlineToken()} World",
                textSizePx = 32f,
                timeMs = 120L,
                store = store
            )
            assertTrue(styled is Spanned)
            val spans = (styled as Spanned).getSpans(0, styled.length, ImageSpan::class.java)
            assertEquals(1, spans.size)

            val lottieBmp = CustomEmojiRenderer.decodeAssetBitmap(lottieAsset, timeMs = 300L, maxDim = 96)
            assertNotNull(lottieBmp)
            assertTrue(lottieBmp!!.width >= 48)

            // Layer JSON codec persistence check for sticker imageUri & inline text token
            val layers = listOf(
                StudioLayer(
                    name = "Custom Badge",
                    type = LayerType.STICKER,
                    imageUri = Uri.fromFile(File(pngAsset.filePath)),
                    stickerText = "Badge"
                ),
                StudioLayer(
                    name = "Caption",
                    type = LayerType.TEXT,
                    text = "Intro ${pngAsset.inlineToken()}"
                )
            )
            val encoded = LocalLayerJsonCodec.encodeLayers(layers)
            val decoded = LocalLayerJsonCodec.decodeLayers(encoded)
            assertEquals(2, decoded.size)
            assertEquals(pngAsset.filePath, decoded[0].imageUri?.path)
            assertEquals("Intro ${pngAsset.inlineToken()}", decoded[1].text)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun languagePrivacyAndNotificationPrefsPersist() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = StudioPreferences(ctx)
        prefs.setAppLanguage("ur")
        prefs.setPrivacyLocalOnly(true)
        prefs.setCrashRecoveryEnabled(false)
        prefs.setNotifyExports(false)
        prefs.setNotifyAutoSave(false)
        prefs.setNotifyCommunity(true)

        val freshPrefs = StudioPreferences(ctx)
        assertEquals("ur", freshPrefs.appLanguage.first())
        assertTrue(freshPrefs.privacyLocalOnly.first())
        assertFalse(freshPrefs.crashRecoveryEnabled.first())
        assertFalse(freshPrefs.notifyExports.first())
        assertFalse(freshPrefs.notifyAutoSave.first())
        assertTrue(freshPrefs.notifyCommunity.first())
    }

    @Test
    fun customEmojiStudioScreenRendersAndCreatesPack() {
        val dir = createTempDir("emoji_ui")
        try {
            val store = CustomEmojiStore(dir)
            composeRule.setContent {
                ProEditorTheme {
                    CustomEmojiStudioScreen(
                        store = store,
                        onBack = {},
                        onAddStickerToEditor = {},
                        onCopyInlineToken = {}
                    )
                }
            }

            composeRule.onNodeWithText("Custom Emoji Studio").assertIsDisplayed()
            composeRule.onNodeWithTag("emoji_create_pack_button").assertIsDisplayed().performClick()
            composeRule.onNodeWithTag("emoji_pack_name_input").performTextInput("QA Pack")
            composeRule.onNodeWithTag("emoji_pack_confirm_button").performClick()
            composeRule.waitForIdle()

            assertTrue(store.packs.value.any { it.name == "QA Pack" })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun userProfileShowsContinueWithGoogleAndRequiresLogoutConfirmation() {
        var signOutCount = 0
        val fakeProfile = UserProfile(
            id = "u1",
            userId = "u1",
            displayName = "Yaseen QA",
            handle = "@yaseen",
            bio = "Creator"
        )
        composeRule.setContent {
            ProEditorTheme {
                UserProfileScreen(
                    isGuestMode = false,
                    profile = fakeProfile,
                    email = "yaseen@example.com",
                    projectCount = 4,
                    adminAccess = false,
                    isEmailVerified = true,
                    onUpdateProfile = { _, _, _, _ -> },
                    onOpenPremium = {},
                    onOpenSettings = {},
                    onOpenAboutCreator = {},
                    onOpenAdmin = {},
                    onSignInWithGoogle = {},
                    onSignOut = { signOutCount++ }
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, signOutCount)
        composeRule.onNodeWithTag("confirm_sign_out_button").assertIsDisplayed().performClick()
        assertEquals(1, signOutCount)
    }
}
