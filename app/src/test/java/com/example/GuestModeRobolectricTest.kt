package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.StudioPreferences
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.data.migrateLocalProjectsToCloud
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.EditorProject
import com.example.model.ExportSettings
import com.example.model.KeyframePoint
import com.example.model.TextAnimationStyle
import com.example.model.TextOverlayLayer
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.navigation.ProEditorAppRoot
import com.example.ui.screens.ChatAndNotificationsScreen
import com.example.ui.screens.CreatorCommunityScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.EditorViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestModeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        FirebaseApp.getApps(context).forEach { it.delete() }
        tempDir = Files.createTempDirectory("pro_editor_guest_test").toFile()
    }

    @After
    fun tearDown() {
        FirebaseApp.getApps(context).forEach { it.delete() }
        tempDir.deleteRecursively()
    }

    @Test
    fun `localProjectStore persists save rename duplicate delete across restarts`() = runBlocking {
        val store = LocalProjectStore(tempDir)
        val original = LocalProjectRecord(
            id = "local_alpha",
            title = "Travel Reel",
            projectType = "VIDEO",
            aspectRatio = AspectRatioOption.PORTRAIT_9_16.label,
            durationMs = 12_500L,
            clipCount = 1L,
            mediaUri = "content://media/video/101",
            grade = ColorGradeState(presetName = "Cinema", contrast = 1.25f, saturation = 1.1f),
            clips = listOf(
                VideoClipItem(
                    id = "c1",
                    uri = Uri.parse("content://media/video/101"),
                    label = "Intro Clip",
                    originalDurationMs = 15_000L,
                    trimStartMs = 1_000L,
                    trimEndMs = 13_500L,
                    speed = 1.25f,
                    transition = TransitionStyle.FADE_BLACK
                )
            ),
            textLayers = listOf(
                TextOverlayLayer(
                    id = "t1",
                    text = "Hello World",
                    font = TextScriptFont.DISPLAY,
                    animation = TextAnimationStyle.SLIDE_UP,
                    startMs = 0L,
                    endMs = 4_000L
                )
            ),
            audioTracks = listOf(
                AudioTrackLayer(
                    id = "a1",
                    title = "Beat Drop",
                    durationMs = 10_000L,
                    trimStartMs = 0L,
                    trimEndMs = 10_000L,
                    volume = 0.8f
                )
            ),
            keyframes = listOf(
                KeyframePoint(id = "k1", timeMs = 500L, scale = 1.15f, opacity = 0.9f)
            ),
            exportSettings = ExportSettings(resolutionHeight = 1080, fps = 60, qualityPercent = 90)
        )

        store.saveOrUpdate(original)
        store.saveCustomPreset("Night Neon", ColorGradeState(contrast = 1.3f, temperature = -0.2f))

        // Simulate app restart with a brand new store instance reading from disk.
        val restartedStore = LocalProjectStore(tempDir)
        val loaded = restartedStore.getById("local_alpha")
        assertNotNull("Expected saved project to survive restart", loaded)
        assertEquals("Travel Reel", loaded!!.title)
        assertEquals(1, loaded.clips.size)
        assertEquals(1_000L, loaded.clips.first().trimStartMs)
        assertEquals(1.25f, loaded.clips.first().speed, 0.001f)
        assertEquals(TransitionStyle.FADE_BLACK, loaded.clips.first().transition)
        assertEquals("Hello World", loaded.textLayers.first().text)
        assertEquals("Beat Drop", loaded.audioTracks.first().title)
        assertEquals(1.15f, loaded.keyframes.first().scale, 0.001f)
        assertEquals(60, loaded.exportSettings.fps)

        // Rename
        val renamed = restartedStore.rename("local_alpha", "Summer Vlog Final").getOrThrow()
        assertEquals("Summer Vlog Final", renamed.title)

        // Duplicate
        val copy = restartedStore.duplicate("local_alpha").getOrThrow()
        assertNotEquals("local_alpha", copy.id)
        assertTrue(copy.title.contains("(Copy)"))
        assertEquals(2, restartedStore.currentProjects().size)
        assertNull(copy.migratedToUid)

        // Delete duplicate, original remains intact across restart
        restartedStore.delete(copy.id).getOrThrow()
        val afterDeleteRestart = LocalProjectStore(tempDir)
        assertEquals(1, afterDeleteRestart.currentProjects().size)
        assertEquals("Summer Vlog Final", afterDeleteRestart.getById("local_alpha")?.title)

        // Custom preset persisted
        assertEquals(1, afterDeleteRestart.presets.firstOrNull().orEmpty().size)
    }

    @Test
    fun `editorViewModel round-trips full local project record`() = runBlocking {
        val store = LocalProjectStore(tempDir)
        val sourceRecord = LocalProjectRecord(
            id = "local_roundtrip",
            title = "Cinematic Edit",
            projectType = "VIDEO",
            aspectRatio = AspectRatioOption.LANDSCAPE_16_9.label,
            clips = listOf(
                VideoClipItem(
                    id = "clip_1",
                    uri = Uri.parse("content://media/video/42"),
                    label = "Scene 1",
                    originalDurationMs = 9_000L,
                    trimStartMs = 500L,
                    trimEndMs = 8_500L,
                    speed = 1.5f
                )
            ),
            grade = ColorGradeState(presetName = "Moody", brightness = -0.1f, vignette = 0.4f),
            textLayers = listOf(TextOverlayLayer(id = "txt_1", text = "Chapter 1")),
            exportSettings = ExportSettings(resolutionHeight = 2160, fps = 30, includeCreatorWatermark = false)
        )
        store.saveOrUpdate(sourceRecord)

        val vm = EditorViewModel()
        vm.loadLocalProject(context, sourceRecord)
        assertTrue(vm.hasEditableContent())

        val rebuilt = vm.buildLocalProjectRecord()
        assertEquals("local_roundtrip", rebuilt.id)
        assertEquals("Cinematic Edit", rebuilt.title)
        assertEquals(AspectRatioOption.LANDSCAPE_16_9.label, rebuilt.aspectRatio)
        assertEquals(1, rebuilt.clips.size)
        assertEquals(1.5f, rebuilt.clips.first().speed, 0.001f)
        assertEquals("Chapter 1", rebuilt.textLayers.first().text)
        assertFalse(rebuilt.exportSettings.includeCreatorWatermark)
        assertEquals(-0.1f, rebuilt.grade.brightness, 0.001f)
    }

    @Test
    fun `migrateLocalProjectsToCloud preserves locals skips duplicates and handles failures safely`() = runBlocking {
        val store = LocalProjectStore(tempDir)
        val p1 = store.saveOrUpdate(LocalProjectRecord(id = "l1", title = "Guest Cut 1", projectType = "VIDEO"))
        val p2 = store.saveOrUpdate(LocalProjectRecord(id = "l2", title = "Existing Cloud Edit", projectType = "VIDEO"))
        val p3 = store.saveOrUpdate(LocalProjectRecord(id = "l3", title = "Will Fail Offline", projectType = "PHOTO"))

        val existingCloud = listOf(
            EditorProject(id = "cloud_existing_1", userId = "uid_123", title = "existing cloud edit", projectType = "VIDEO")
        )
        val uploadedTitles = mutableListOf<String>()

        val summary = migrateLocalProjectsToCloud(
            uid = "uid_123",
            store = store,
            existingCloudProjects = existingCloud,
            saveCloudProject = { local ->
                if (local.id == p3.id) {
                    Result.failure(RuntimeException("Offline network error"))
                } else {
                    uploadedTitles.add(local.title)
                    Result.success("cloud_${local.id}")
                }
            }
        )

        assertEquals(3, summary.attempted)
        assertEquals(1, summary.migrated)
        assertEquals(1, summary.skippedDuplicates)
        assertEquals(1, summary.failed)
        assertEquals(listOf("Guest Cut 1"), uploadedTitles)

        // All local copies remain safe on device!
        assertEquals(3, store.currentProjects().size)
        assertEquals("uid_123", store.getById(p1.id)?.migratedToUid)
        assertEquals("cloud_l1", store.getById(p1.id)?.cloudProjectId)
        assertNull("Duplicate must not overwrite or falsely link", store.getById(p2.id)?.migratedToUid)
        assertNull("Failed item must remain pending for safe retry", store.getById(p3.id)?.migratedToUid)

        // Idempotent retry when back online: p1 is NOT uploaded twice; p3 now succeeds!
        uploadedTitles.clear()
        val retrySummary = migrateLocalProjectsToCloud(
            uid = "uid_123",
            store = store,
            existingCloudProjects = existingCloud + EditorProject(id = "cloud_l1", userId = "uid_123", title = "Guest Cut 1", projectType = "VIDEO"),
            saveCloudProject = { local ->
                uploadedTitles.add(local.title)
                Result.success("cloud_${local.id}")
            }
        )
        assertEquals(1, retrySummary.migrated)
        assertEquals(listOf("Will Fail Offline"), uploadedTitles)
        assertEquals("cloud_l3", store.getById(p3.id)?.cloudProjectId)
    }

    @Test
    fun `proEditorAppRoot opens directly into Guest Mode without mandatory login gate`() {
        runBlocking {
            val prefs = StudioPreferences(context)
            prefs.setOnboardingCompleted(true)
        }

        composeRule.setContent {
            ProEditorTheme {
                ProEditorAppRoot()
            }
        }
        composeRule.mainClock.advanceTimeBy(2500L)
        composeRule.waitForIdle()

        // Should land directly on HomeDashboardScreen in Guest Mode (no mandatory AuthScreen).
        composeRule.onNodeWithText("GUEST • LOCAL").assertIsDisplayed()
        composeRule.onNodeWithTag("home_new_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_profile").assertIsDisplayed()
    }

    @Test
    fun `profile exposes optional Google Sign-In and auth errors in Guest Mode`() {
        var profileSignInClicks = 0
        val errorMsg = "Sample auth diagnostic error"

        composeRule.setContent {
            ProEditorTheme {
                UserProfileScreen(
                    isGuestMode = true,
                    profile = null,
                    email = "",
                    projectCount = 2,
                    adminAccess = false,
                    authError = errorMsg,
                    onUpdateProfile = { _, _, _, _ -> },
                    onOpenPremium = {},
                    onOpenSettings = {},
                    onOpenAboutCreator = {},
                    onOpenAdmin = {},
                    onSignInWithGoogle = { profileSignInClicks++ },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(errorMsg).assertIsDisplayed()
        composeRule.onNodeWithTag("profile_google_sign_in_button").performClick()
        assertEquals(1, profileSignInClicks)
    }

    @Test
    fun `settings exposes optional Google Sign-In in Guest Mode`() {
        var settingsSignInClicks = 0

        composeRule.setContent {
            ProEditorTheme {
                SettingsAndHelpScreen(
                    isGuestMode = true,
                    watermarkEnabled = true,
                    autoSaveEnabled = true,
                    onToggleWatermark = {},
                    onToggleAutoSave = {},
                    onSignInWithGoogle = { settingsSignInClicks++ },
                    onSignOut = {},
                    onOpenAboutCreator = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_google_sign_in_button").performClick()
        assertEquals(1, settingsSignInClicks)
    }

    @Test
    fun `projects screen renders local actions in Guest Mode`() {
        val localProject = LocalProjectRecord(id = "loc_1", title = "Offline Reel", projectType = "VIDEO")
        var renameRequested = false
        var duplicateRequested = false

        composeRule.setContent {
            ProEditorTheme {
                MyProjectsScreen(
                    isGuestMode = true,
                    projectsState = CloudUiState.Success(emptyList()),
                    localProjects = listOf(localProject),
                    onBack = {},
                    onNewVideo = {},
                    onNewPhoto = {},
                    onOpenLocalProject = {},
                    onRenameLocalProject = { _, _ -> renameRequested = true },
                    onDuplicateLocalProject = { duplicateRequested = true },
                    onDeleteLocalProject = {},
                    onDeleteCloudProject = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Offline Reel").assertIsDisplayed()
        composeRule.onNodeWithTag("project_duplicate_button").performClick()
        assertTrue(duplicateRequested)
        assertFalse(renameRequested)
    }

    @Test
    fun `community screen shows optional sign-in card in Guest Mode`() {
        composeRule.setContent {
            ProEditorTheme {
                CreatorCommunityScreen(
                    isGuestMode = true,
                    postsState = CloudUiState.Success(emptyList()),
                    cloudVm = null,
                    onOpenChat = {},
                    onSignInWithGoogle = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("community_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun `inbox screen shows optional sign-in card in Guest Mode`() {
        composeRule.setContent {
            ProEditorTheme {
                ChatAndNotificationsScreen(
                    isGuestMode = true,
                    messagesState = CloudUiState.Success(emptyList()),
                    notificationsState = CloudUiState.Success(emptyList()),
                    onSendMessage = { _, _ -> },
                    onSignInWithGoogle = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
    }
}
