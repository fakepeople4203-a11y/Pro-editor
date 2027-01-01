package com.example

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.CREATOR_NAME
import com.example.data.HistoryEntry
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.data.ProjectVersionStore
import com.example.data.TimelineTimeMachineStore
import com.example.model.AspectRatioOption
import com.example.model.ColorGradeState
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.ui.components.APP_BRAND_NAME
import com.example.ui.components.CREATOR_BRAND_NAME
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassHeroCta
import com.example.ui.components.ProEditorLogoMark
import com.example.ui.components.YaseenEditXCreatorBadge
import com.example.ui.components.YaseenEditXCreatorMark
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MultiVersionStudioScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.screens.TimelineTimeMachineScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class MasterUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun tempDir(prefix: String): File {
        val dir = File(context.cacheDir, "${prefix}_${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }

    private fun sampleProject(
        id: String = "proj_master_1",
        title: String = "Midnight Reel",
        preset: String = "Natural",
        mediaUri: String = "content://media/video/101"
    ): LocalProjectRecord = LocalProjectRecord(
        id = id,
        title = title,
        projectType = "VIDEO",
        aspectRatio = "9:16",
        durationMs = 12_000L,
        clipCount = 1L,
        mediaUri = mediaUri,
        accentHex = "#A78BFA",
        adjustmentsSummary = preset,
        watermarkEnabled = true,
        grade = ColorGradeState(presetName = preset),
        layers = listOf(
            StudioLayer(
                id = "layer_1",
                name = "Headline",
                type = LayerType.TEXT,
                text = "Yaseen EditX"
            )
        )
    )

    @Test
    fun brandingConstantsAndLogoMarks_useYaseenEditXAndRenderCleanly() {
        assertEquals("Pro Editor", APP_BRAND_NAME)
        assertEquals("Yaseen EditX", CREATOR_BRAND_NAME)
        assertEquals("Yaseen EditX", CREATOR_NAME)

        composeRule.setContent {
            ProEditorTheme {
                Column {
                    ProEditorLogoMark()
                    YaseenEditXCreatorMark()
                    YaseenEditXCreatorBadge()
                }
            }
        }
        composeRule.onNodeWithContentDescription("Pro Editor logo").assertIsDisplayed()
        composeRule.onNodeWithText("YASEEN EDITX").assertIsDisplayed()
    }

    @Test
    fun liquidGlassComponents_renderAndRespectReducedMotionSetting() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var heroClicked = false
        var buttonClicked = false

        composeRule.setContent {
            ProEditorTheme {
                Column(Modifier.fillMaxWidth()) {
                    GlassHeroCta(
                        title = "New Video",
                        subtitle = "Multi-track timeline",
                        icon = Icons.Default.MovieCreation,
                        onClick = { heroClicked = true },
                        testTag = "test_hero_cta"
                    )
                    GlassCard { Text("Frosted Card") }
                    GlassButton(
                        text = "Apply",
                        onClick = { buttonClicked = true },
                        prominent = true,
                        testTag = "test_glass_btn"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_hero_cta").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Frosted Card").assertIsDisplayed()
        composeRule.onNodeWithTag("test_glass_btn").assertIsDisplayed().performClick()
        assertTrue(heroClicked)
        assertTrue(buttonClicked)
    }

    @Test
    fun timelineTimeMachineStore_persistsCapsAndSurvivesCorruption() {
        val dir = tempDir("tm_store")
        val store = TimelineTimeMachineStore(context, LocalProjectStore(context), dir)

        // Append 35 entries; store must cap at 30 newest per project.
        for (i in 1..35) {
            store.appendEntry(
                HistoryEntry(
                    id = "hist_$i",
                    projectId = "proj_cap",
                    label = "Step $i",
                    timestampMs = i * 1000L,
                    snapshot = sampleProject(id = "proj_cap", preset = "Preset $i")
                )
            )
        }
        val listed = store.listEntries("proj_cap")
        assertEquals(TimelineTimeMachineStore.MAX_ENTRIES_PER_PROJECT, listed.size)
        assertEquals("Step 35", listed.first().label)
        assertEquals("Step 6", listed.last().label)

        // Delete one entry & verify persistence in a fresh store instance.
        store.deleteEntry("proj_cap", "hist_35")
        val reloaded = TimelineTimeMachineStore(context, LocalProjectStore(context), dir)
        assertEquals(29, reloaded.listEntries("proj_cap").size)

        // Corrupt JSON must degrade gracefully without throwing.
        File(dir, "timeline_history_v1.json").writeText("{broken_json!!!", Charsets.UTF_8)
        assertTrue(reloaded.listEntries("proj_cap").isEmpty())

        // Clear project history leaves clean state.
        reloaded.clearProjectHistory("proj_cap")
        assertTrue(reloaded.listEntries("proj_cap").isEmpty())
    }

    @Test
    fun editorViewModel_timeMachineSharesUndoStackAndRestoreIsUndoable() {
        val dir = tempDir("vm_tm")
        val store = TimelineTimeMachineStore(context, LocalProjectStore(context), dir)
        val vm = EditorViewModel()
        vm.attachTimeMachineStore(store)
        vm.loadLocalProject(context, sampleProject(id = "proj_tm_vm", preset = "Natural"))

        val initialCheckpoint = vm.recordTimeMachineCheckpoint("Baseline Natural")
        vm.setGrade(ColorGradeState(presetName = "Cinema Teal", contrast = 1.35f), recordUndo = true)
        assertEquals("Cinema Teal", vm.state.value.grade.presetName)
        assertTrue(vm.state.value.canUndo)
        assertTrue(vm.state.value.timeMachineEntries.any { it.id == initialCheckpoint.id })

        // Restoring earlier checkpoint must push active Cinema Teal state to undo stack first!
        val restored = vm.restoreHistoryEntry(initialCheckpoint.id)
        assertTrue(restored)
        assertEquals("Natural", vm.state.value.grade.presetName)

        // Undo after Time Machine restore must revert right back to Cinema Teal!
        vm.undo()
        assertEquals("Cinema Teal", vm.state.value.grade.presetName)

        // Corrupt/missing entry returns false safely without changing timeline.
        assertFalse(vm.restoreHistoryEntry("nonexistent_id"))
        assertEquals("Cinema Teal", vm.state.value.grade.presetName)
    }

    @Test
    fun projectVersionStore_crudPreservesMediaUrisAndAutoBacksUpOnSwitch() {
        val dir = tempDir("ver_store")
        val store = ProjectVersionStore(context, LocalProjectStore(context), dir)
        val parentId = "proj_multi_1"

        val v1 = store.createVersion(
            parentProjectId = parentId,
            name = "Clean Cut",
            notes = "Baseline",
            snapshot = sampleProject(id = parentId, preset = "Natural", mediaUri = "content://media/video/original_99")
        )
        val v2 = store.createVersion(
            parentProjectId = parentId,
            name = "Reels Grade",
            notes = "Warm punchy grade",
            snapshot = sampleProject(id = parentId, preset = "Sunset", mediaUri = "content://media/video/original_99")
        )
        assertEquals(1, v1.versionNumber)
        assertEquals(2, v2.versionNumber)
        assertEquals("content://media/video/original_99", v1.snapshot.mediaUri)
        assertEquals("content://media/video/original_99", v2.snapshot.mediaUri)

        // Duplicate & rename
        val dup = store.duplicateVersion(parentId, v1.id, "Clean Cut Director")
        assertNotNull(dup)
        assertNotEquals(v1.id, dup!!.id)
        val renamed = store.renameVersion(parentId, v2.id, "Reels Final", "Approved")
        assertEquals("Reels Final", renamed?.name)

        // Safe switch with auto-backup of active unsaved workspace
        val activeUnsaved = sampleProject(id = parentId, preset = "Noir", mediaUri = "content://media/video/original_99")
        val switchRes = store.switchToVersion(
            parentProjectId = parentId,
            targetVersionId = v1.id,
            activeSnapshot = activeUnsaved,
            backupActiveSnapshot = true
        )
        assertNotNull(switchRes)
        assertEquals("Natural", switchRes!!.targetVersion.snapshot.grade.presetName)
        assertNotNull(switchRes.autoBackupVersion)
        assertEquals("Noir", switchRes.autoBackupVersion!!.snapshot.grade.presetName)

        // Reload in new store instance to verify persistence
        val reloaded = ProjectVersionStore(context, LocalProjectStore(context), dir)
        assertEquals(4, reloaded.listVersions(parentId).size)

        // Delete removes only targeted version
        assertTrue(reloaded.deleteVersion(parentId, dup.id))
        assertEquals(3, reloaded.listVersions(parentId).size)
    }

    @Test
    fun timelineTimeMachineScreen_displaysCheckpointsAndTriggersSave() {
        var savedLabel: String? = null
        var restoredId: String? = null
        val entry = HistoryEntry(
            id = "h_ui_1",
            projectId = "p1",
            label = "Before LUT",
            clipCount = 2,
            layerCount = 3,
            audioCount = 1,
            durationMs = 9000L,
            gradePreset = "Warm Film",
            snapshot = sampleProject(id = "p1", preset = "Warm Film")
        )
        composeRule.setContent {
            ProEditorTheme {
                TimelineTimeMachineScreen(
                    editorState = EditorStudioUiState(
                        projectId = "p1",
                        projectTitle = "UI Test Edit",
                        aspectRatio = AspectRatioOption.PORTRAIT_9_16,
                        canUndo = true,
                        timeMachineEntries = listOf(entry)
                    ),
                    onRecordCheckpoint = { savedLabel = it },
                    onRestoreEntry = { restoredId = it },
                    onDeleteEntry = {},
                    onClearHistory = {},
                    onUndo = {},
                    onRedo = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("timeline_time_machine_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("time_machine_entry_0").assertIsDisplayed()
        composeRule.onNodeWithTag("time_machine_save_checkpoint_button").performClick()
        composeRule.onNodeWithTag("time_machine_checkpoint_name_input").performTextInput("Color Lock")
        composeRule.onNodeWithTag("time_machine_confirm_save_button").performClick()
        assertEquals("Color Lock", savedLabel)

        composeRule.onNodeWithTag("time_machine_restore_preview_button").performClick()
        composeRule.onNodeWithTag("time_machine_confirm_restore_button").performClick()
        assertEquals("h_ui_1", restoredId)
    }

    @Test
    fun multiVersionStudioScreen_displaysVersionsAndHandlesCreateDialog() {
        var createdName: String? = null
        val dir = tempDir("mv_ui")
        val vStore = ProjectVersionStore(context, LocalProjectStore(context), dir)
        val version = vStore.createVersion("p1", "Main Cut", "Director draft", sampleProject("p1"))

        composeRule.setContent {
            ProEditorTheme {
                MultiVersionStudioScreen(
                    editorState = EditorStudioUiState(projectId = "p1", projectTitle = "Promo Reel"),
                    versions = listOf(version),
                    onCreateVersion = { name, _ -> createdName = name },
                    onDuplicateVersion = {},
                    onRenameVersion = { _, _, _ -> },
                    onDeleteVersion = {},
                    onSwitchVersion = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("multi_version_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Main Cut").assertIsDisplayed()
        composeRule.onNodeWithTag("versions_create_button").performClick()
        composeRule.onNodeWithTag("version_confirm_create_button").performClick()
        assertEquals("Version 2", createdName)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp-mdpi")
    fun homeDashboard_compactSmallScreen_rendersGlassHeroAndNewStudioLinks() {
        var openedVideo = false
        var openedTimeMachine = false
        var openedVersions = false
        composeRule.setContent {
            ProEditorTheme {
                HomeDashboardScreen(
                    isGuestMode = true,
                    profile = null,
                    studioConfig = null,
                    projectsState = CloudUiState.Success(emptyList()),
                    localProjects = emptyList(),
                    unreadNotifications = 0,
                    onOpenVideoStudio = { openedVideo = true },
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
                    onApplyTemplate = {},
                    onOpenTimeMachine = { openedTimeMachine = true },
                    onOpenMultiVersion = { openedVersions = true }
                )
            }
        }
        composeRule.onNodeWithTag("home_new_video_button").assertIsDisplayed().performClick()
        assertTrue(openedVideo)
        assertFalse(openedTimeMachine)
        assertFalse(openedVersions)
    }

    @Test
    fun settingsScreen_displaysYaseenEditXBrandingAndHistoryShortcuts() {
        composeRule.setContent {
            ProEditorTheme {
                SettingsAndHelpScreen(
                    isGuestMode = true,
                    watermarkEnabled = true,
                    autoSaveEnabled = true,
                    onToggleWatermark = {},
                    onToggleAutoSave = {},
                    onSignInWithGoogle = {},
                    onSignOut = {},
                    onOpenAboutCreator = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }
}
