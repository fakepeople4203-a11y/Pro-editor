package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExportHistoryRecord
import com.example.data.ImportCategory
import com.example.data.ImportedAssetRecord
import com.example.data.LocalProjectRecord
import com.example.data.ProjectXmlCodec
import com.example.data.StorageUtils
import com.example.data.StudioLibraryStore
import com.example.data.UserTemplateRecord
import com.example.model.AspectRatioOption
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.CloudUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MasterRedesignRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studioLibraryStore_importsDeduplicatesPersistsAndDeletesAllLibraries() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = File(ctx.cacheDir, "studio_lib_test_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val store = StudioLibraryStore(tempDir)

            // Reject unsupported font extension
            val badFont = File(tempDir, "notes.txt").apply { writeText("not a font") }
            val badRes = store.importFontFromUri(ctx, Uri.fromFile(badFont), "Custom")
            assertTrue("Expected unsupported font extension failure", badRes.isFailure)

            // Reject corrupt garbage disguised as .ttf
            val corruptFont = File(tempDir, "fake.ttf").apply { writeBytes(ByteArray(256) { 0x42 }) }
            val corruptRes = store.importFontFromUri(ctx, Uri.fromFile(corruptFont), "Custom")
            assertTrue("Expected corrupt TTF binary rejection", corruptRes.isFailure)

            // Import valid minimal sfnt .ttf file
            val fontFile = File(tempDir, "Inter_Bold.ttf").apply { writeBytes(buildMinimalTtfBytes("Inter Bold")) }
            val okRes = store.importFontFromUri(ctx, Uri.fromFile(fontFile), "Sans")
            assertTrue("Expected valid TTF import success, got ${okRes.exceptionOrNull()}", okRes.isSuccess)
            val fontRec = okRes.getOrThrow()
            assertEquals("Inter Bold", fontRec.displayName)
            assertEquals("TTF", fontRec.extension)
            assertTrue(File(fontRec.filePath).exists())

            // Duplicate font rejected
            val dupRes = store.importFontFromUri(ctx, Uri.fromFile(fontFile), "Sans")
            assertTrue("Expected duplicate font rejection", dupRes.isFailure)

            // Asset deduplication
            val videoUri = "content://media/external/video/101"
            store.recordImportAsset(ImportedAssetRecord(category = ImportCategory.VIDEO, displayName = "clip.mp4", uriString = videoUri))
            store.recordImportAsset(ImportedAssetRecord(category = ImportCategory.VIDEO, displayName = "clip.mp4", uriString = videoUri))
            assertEquals(1, store.imports.value.count { it.category == ImportCategory.VIDEO })

            // Export history
            val exp = ExportHistoryRecord(
                fileName = "reel.mp4",
                filePath = "/tmp/reel.mp4",
                mediaType = "VIDEO",
                mimeType = "video/mp4",
                resolutionLabel = "1080p",
                fps = 30,
                codec = "H.264",
                sizeBytes = 1024_000L
            )
            store.recordExport(exp)

            // User template
            val tpl = UserTemplateRecord(
                title = "Cinema Opening",
                category = "Cinema",
                aspectRatio = AspectRatioOption.CINEMA_21_9.label,
                durationMs = 12_000L,
                summary = "21:9 letterbox cut"
            )
            store.saveUserTemplate(tpl)

            // Reload fresh store from disk to prove atomic persistence
            val reloaded = StudioLibraryStore(tempDir)
            assertEquals(1, reloaded.fonts.value.size)
            assertEquals(2, reloaded.imports.value.size) // 1 mirrored font + 1 video
            assertEquals(1, reloaded.exportHistory.value.size)
            assertEquals("reel.mp4", reloaded.exportHistory.value.first().fileName)
            assertEquals(1, reloaded.userTemplates.value.size)
            assertEquals("21:9", reloaded.userTemplates.value.first().aspectRatio)

            // Delete operations
            assertTrue(reloaded.deleteFont(fontRec.id))
            assertFalse("Font binary should be removed from storage", File(fontRec.filePath).exists())
            assertTrue(reloaded.deleteExportRecord(exp.id))
            assertTrue(reloaded.deleteUserTemplate(tpl.id))
            assertTrue(reloaded.fonts.value.isEmpty())
            assertTrue(reloaded.exportHistory.value.isEmpty())
            assertTrue(reloaded.userTemplates.value.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun aspectRatios_classic4x3AndCinema21x9RoundTripViaXml() {
        assertEquals("4:3", AspectRatioOption.CLASSIC_4_3.label)
        assertEquals(4f / 3f, AspectRatioOption.CLASSIC_4_3.ratioWidth / AspectRatioOption.CLASSIC_4_3.ratioHeight, 0.001f)
        assertEquals("21:9", AspectRatioOption.CINEMA_21_9.label)
        assertEquals(21f / 9f, AspectRatioOption.CINEMA_21_9.ratioWidth / AspectRatioOption.CINEMA_21_9.ratioHeight, 0.001f)

        val record = LocalProjectRecord(
            id = "cinema_test",
            title = "Wide Film",
            projectType = "VIDEO",
            aspectRatio = AspectRatioOption.CINEMA_21_9.label,
            durationMs = 8000L
        )
        val xml = ProjectXmlCodec.exportToXml(record)
        val imported = ProjectXmlCodec.importFromXml(xml)
        assertTrue("Expected valid XML import", imported.isSuccess)
        assertEquals("21:9", imported.getOrThrow().aspectRatio)
    }

    @Test
    fun storageUtils_includesStudioLibraryJson() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val libFile = File(ctx.filesDir, "studio_library_v1.json").apply {
            parentFile?.mkdirs()
            writeText("""{"fonts":[]}""")
        }
        try {
            val bytes = StorageUtils.computeLocalProjectsFileBytes(ctx)
            assertTrue("Expected storage bytes >= ${libFile.length()}, got $bytes", bytes >= libFile.length())
        } finally {
            libFile.delete()
        }
    }

    @Test
    fun homeDashboard_displaysFourCoreStudioCards() {
        composeRule.setContent {
            ProEditorTheme {
                HomeDashboardScreen(
                    isGuestMode = true,
                    profile = null,
                    studioConfig = null,
                    projectsState = CloudUiState.Success(emptyList()),
                    localProjects = emptyList(),
                    unreadNotifications = 0,
                    onOpenVideoStudio = {},
                    onOpenPhotoStudio = {},
                    onOpenAiTools = {},
                    onOpenEffectsStore = {},
                    onOpenTemplates = {},
                    onOpenProjects = {},
                    onOpenLocalProject = {},
                    onOpenNotifications = {},
                    onOpenSettings = {},
                    onOpenPremium = {},
                    onOpenAboutCreator = {},
                    onApplyTemplate = {}
                )
            }
        }
        composeRule.onNodeWithTag("home_new_video_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_new_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_collab_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_upload_xml_button").assertIsDisplayed()
        composeRule.onNodeWithText("New Video").assertIsDisplayed()
        composeRule.onNodeWithText("NEO PHOTO").assertIsDisplayed()
        composeRule.onNodeWithText("COLLAB").assertIsDisplayed()
        composeRule.onNodeWithText("UPLOAD XML").assertIsDisplayed()
    }

    @Test
    fun myProjectsScreen_displaysProjectAndFilterControls() {
        val sample = LocalProjectRecord(
            id = "p_1",
            title = "Beach Reel",
            projectType = "VIDEO",
            durationMs = 15_000L,
            aspectRatio = "9:16"
        )
        composeRule.setContent {
            ProEditorTheme {
                MyProjectsScreen(
                    isGuestMode = true,
                    projectsState = CloudUiState.Success(emptyList()),
                    localProjects = listOf(sample),
                    onBack = {},
                    onNewVideo = {},
                    onNewPhoto = {},
                    onOpenLocalProject = {},
                    onRenameLocalProject = { _, _ -> },
                    onDuplicateLocalProject = {},
                    onDeleteLocalProject = {},
                    onDeleteCloudProject = {},
                    showBackButton = false
                )
            }
        }
        composeRule.onNodeWithText("Beach Reel").assertIsDisplayed()
        composeRule.onNodeWithTag("projects_search_input").assertIsDisplayed()
        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithText("Recent").assertIsDisplayed()
        composeRule.onNodeWithText("Video").assertIsDisplayed()

        // Search filters results in real time
        composeRule.onNodeWithTag("projects_search_input").performTextInput("NoSuchProject")
        composeRule.onNodeWithText("No matching projects").assertIsDisplayed()
        composeRule.onNodeWithTag("projects_search_input").performTextClearance()
        composeRule.onNodeWithText("Beach Reel").assertIsDisplayed()
    }

    private fun buildMinimalTtfBytes(familyName: String): ByteArray {
        val headTable = ByteArray(54)
        val nameBytes = familyName.toByteArray(Charsets.UTF_16BE)
        val nameBaos = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(nameBaos).use { dos ->
            dos.writeShort(0); dos.writeShort(1); dos.writeShort(18)
            dos.writeShort(3); dos.writeShort(1); dos.writeShort(0x0409)
            dos.writeShort(1); dos.writeShort(nameBytes.size); dos.writeShort(0)
            dos.write(nameBytes)
        }
        val nameTable = nameBaos.toByteArray()

        val segs = listOf(0x0041 to 0x005A, 0xFFFF to 0xFFFF)
        val subLen = 14 + segs.size * 2 + 2 + segs.size * 6
        val cmapBaos = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(cmapBaos).use { dos ->
            dos.writeShort(0); dos.writeShort(1)
            dos.writeShort(3); dos.writeShort(1); dos.writeInt(12)
            dos.writeShort(4); dos.writeShort(subLen); dos.writeShort(0)
            dos.writeShort(segs.size * 2); dos.writeShort(0); dos.writeShort(0); dos.writeShort(0)
            segs.forEach { dos.writeShort(it.second) }
            dos.writeShort(0)
            segs.forEach { dos.writeShort(it.first) }
            segs.forEach { dos.writeShort(0) }
            segs.forEach { dos.writeShort(0) }
        }
        val cmapTable = cmapBaos.toByteArray()

        val tables = listOf("cmap" to cmapTable, "head" to headTable, "name" to nameTable)
        var cursor = 12 + tables.size * 16
        val offsets = tables.map { (_, data) -> cursor.also { cursor += data.size } }
        val out = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(out).use { dos ->
            dos.writeInt(0x00010000)
            dos.writeShort(tables.size); dos.writeShort(32); dos.writeShort(1); dos.writeShort(16)
            tables.forEachIndexed { i, (tag, data) ->
                dos.write(tag.toByteArray(java.nio.charset.StandardCharsets.US_ASCII))
                dos.writeInt(0); dos.writeInt(offsets[i]); dos.writeInt(data.size)
            }
            tables.forEach { (_, data) -> dos.write(data) }
        }
        return out.toByteArray()
    }
}
