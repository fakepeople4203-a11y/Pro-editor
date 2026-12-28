package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.core.PreviewQuality
import com.example.data.LocalProjectRecord
import com.example.data.StorageUtils
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.EditorViewModel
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase7UiPolishRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storageUtils_measuresAndClearsCacheWithoutTouchingProjects() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val projectsFile = File(ctx.filesDir, "local_projects_v1.json").apply {
            parentFile?.mkdirs()
            writeText("""[{"id":"safe"}]""")
        }
        val exportCacheDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val dummyMp4 = File(exportCacheDir, "temp_render.mp4").apply { writeBytes(ByteArray(4096) { 1 }) }
        val reverseCacheDir = File(ctx.cacheDir, "reversed").apply { mkdirs() }
        File(reverseCacheDir, "rev.mp4").writeBytes(ByteArray(2048) { 2 })

        val cacheBefore = StorageUtils.computeExportCacheBytes(ctx)
        assertTrue("Expected cache >= 6144 bytes, got $cacheBefore", cacheBefore >= 6144L)
        assertTrue(StorageUtils.computeLocalProjectsFileBytes(ctx) > 0L)

        val freed = StorageUtils.clearExportCache(ctx)
        assertTrue("Expected freed >= 6144 bytes, got $freed", freed >= 6144L)
        assertEquals(0L, StorageUtils.computeExportCacheBytes(ctx))
        assertFalse(dummyMp4.exists())
        assertTrue("Saved projects file must remain untouched", projectsFile.exists())
        assertEquals("0 B", StorageUtils.formatBytes(0L))
        assertEquals("4 KB", StorageUtils.formatBytes(4096L))
    }

    @Test
    fun previewQuality_mapsToExpectedDecodeCaps() {
        assertEquals(360, PreviewQuality.fromId("LOW").maxDecodePx)
        assertEquals(540, PreviewQuality.fromId("MEDIUM").maxDecodePx)
        assertEquals(720, PreviewQuality.fromId("HIGH").maxDecodePx)
        assertEquals(PreviewQuality.HIGH, PreviewQuality.fromId("UNKNOWN"))
    }

    @Test
    fun editorViewModel_unsavedChangesLifecycleAndStudioDefaults() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = EditorViewModel()
        assertFalse(vm.state.value.hasUnsavedChanges)

        vm.applyStudioPreferences(
            snapGuides = false,
            timelineZoom = 1.6f,
            resolutionHeight = 2160,
            fps = 60,
            videoCodec = "H265",
            videoBitrateMbps = 22,
            watermarkEnabled = false
        )
        assertFalse(vm.state.value.snapGuidesEnabled)
        assertEquals(1.6f, vm.state.value.timelineZoom, 0.01f)
        assertEquals(2160, vm.state.value.exportSettings.resolutionHeight)
        assertEquals(60, vm.state.value.exportSettings.fps)
        assertEquals("H265", vm.state.value.exportSettings.videoCodec)
        assertEquals(22, vm.state.value.exportSettings.videoBitrateMbps)
        assertFalse(vm.state.value.exportSettings.includeCreatorWatermark)

        vm.recordUndoCheckpoint()
        assertTrue(vm.state.value.hasUnsavedChanges)

        // When unsaved edits exist, applyStudioPreferences should not clobber timeline/export resolution
        vm.applyStudioPreferences(
            snapGuides = true,
            timelineZoom = 0.8f,
            resolutionHeight = 720,
            fps = 24,
            videoCodec = "H264",
            videoBitrateMbps = 6,
            watermarkEnabled = true
        )
        assertEquals(2160, vm.state.value.exportSettings.resolutionHeight)
        assertEquals(60, vm.state.value.exportSettings.fps)

        vm.markProjectSaved(timestampMs = 123456L, message = "Saved")
        assertFalse(vm.state.value.hasUnsavedChanges)
        assertNotNull(vm.state.value.lastSavedAtMs)

        vm.recordUndoCheckpoint()
        assertTrue(vm.state.value.hasUnsavedChanges)

        vm.loadLocalProject(ctx, LocalProjectRecord(id = "p_load", title = "Loaded Edit", projectType = "VIDEO", aspectRatio = "9:16"))
        assertFalse(vm.state.value.hasUnsavedChanges)
    }

    @Test
    fun homeDashboard_rendersImportActionAndEmptyState() {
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
                    onImportMedia = {},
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
        composeRule.onNodeWithTag("home_import_media_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_new_photo_button").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_rendersRealPreferenceSections() {
        composeRule.setContent {
            ProEditorTheme {
                SettingsAndHelpScreen(
                    isGuestMode = true,
                    watermarkEnabled = true,
                    autoSaveEnabled = true,
                    hapticsEnabled = true,
                    previewQualityId = PreviewQuality.MEDIUM.id,
                    defaultSnapGuides = true,
                    defaultTimelineZoom = 1.2f,
                    localProjectCount = 2,
                    onToggleWatermark = {},
                    onToggleAutoSave = {},
                    onSignInWithGoogle = {},
                    onSignOut = {},
                    onOpenAboutCreator = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("settings_google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_autosave_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_watermark_switch").assertIsDisplayed()
    }
}
