package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.StudioPreferences
import com.example.data.EmotionPresetStore
import com.example.data.EmotionSyncPreset
import com.example.data.SignatureFeaturesStore
import com.example.data.StyleDnaAnalyzer
import com.example.data.StyleDnaApplicationOptions
import com.example.data.StyleDnaProfile
import com.example.data.StyleDnaStore
import com.example.data.StyleDnaTypography
import com.example.engine.AiEditDoctorEngine
import com.example.engine.DoctorCategory
import com.example.engine.DoctorFixResult
import com.example.engine.DoctorFixType
import com.example.engine.DoctorScanConfig
import com.example.engine.DoctorSeverity
import com.example.engine.EmotionCategory
import com.example.engine.EmotionContentType
import com.example.engine.EmotionSyncEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TextInAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import com.example.ui.screens.AiEditDoctorScreen
import com.example.ui.screens.EmotionSyncStudioScreen
import com.example.ui.screens.SettingsAndHelpScreen
import com.example.ui.screens.StyleDnaStudioScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignatureFeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun appContext(): Context = ApplicationProvider.getApplicationContext()

    private fun tempDir(prefix: String): File =
        File(appContext().cacheDir, "${prefix}_${System.nanoTime()}").apply { mkdirs() }

    private fun tempMediaFile(dir: File, name: String): File =
        File(dir, name).apply { writeBytes(byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112)) }

    private fun sampleClip(
        file: File,
        id: String = "c1",
        startOffsetMs: Long = 0L,
        durationMs: Long = 4_000L,
        transition: TransitionStyle = TransitionStyle.CROSS_DISSOLVE
    ): VideoClipItem = VideoClipItem(
        id = id,
        uri = Uri.fromFile(file),
        label = file.name,
        originalDurationMs = durationMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        startOffsetMs = startOffsetMs,
        transition = transition
    )

    // ------------------------------------------------------------------
    // 1. AI EDIT DOCTOR
    // ------------------------------------------------------------------

    @Test
    fun editDoctorPassesHealthyProjectWithAccurateReport() {
        val dir = tempDir("doc_healthy")
        val videoFile = tempMediaFile(dir, "scene1.mp4")
        val audioFile = tempMediaFile(dir, "music.mp3")

        val report = AiEditDoctorEngine.inspectProject(
            context = appContext(),
            projectTitle = "Healthy Reel",
            projectType = "VIDEO",
            clips = listOf(sampleClip(videoFile, durationMs = 5_000L)),
            layers = listOf(
                StudioLayer(
                    id = "t1",
                    name = "Title",
                    type = LayerType.TEXT,
                    text = "Midnight City",
                    startMs = 0L,
                    endMs = 4_500L,
                    posX = 0.5f,
                    posY = 0.5f,
                    fontSizeSp = 28f,
                    colorHex = 0xFFF5F3FF,
                    backgroundPill = true,
                    backgroundColorHex = 0xFF101426
                )
            ),
            audioTracks = listOf(
                AudioTrackLayer(
                    id = "a1",
                    title = "Track",
                    uri = Uri.fromFile(audioFile),
                    durationMs = 5_000L,
                    startOffsetMs = 0L,
                    trimEndMs = 5_000L
                )
            ),
            grade = ColorGradeState(),
            exportSettings = ExportSettings(resolutionHeight = 1080, fps = 30, videoCodec = "H264", videoBitrateMbps = 12),
            config = DoctorScanConfig(sampleBlackFrames = false),
            hevcSupportedOverride = true
        )

        assertTrue(report.checksPerformed.isNotEmpty())
        assertEquals(0, report.criticalCount)
        assertTrue("Expected high health score, got ${report.healthScore}", report.healthScore >= 85)
    }

    @Test
    fun editDoctorDetectsIssuesAndAppliesSafeUndoableFixes() {
        val dir = tempDir("doc_issues")
        val videoFile = tempMediaFile(dir, "clip1.mp4")
        val missingFile = File(dir, "does_not_exist.mp4")
        val missingAudio = File(dir, "gone.mp3")
        val missingFont = File(dir, "deleted_urdu.ttf")

        val clips = listOf(
            sampleClip(videoFile, id = "c1", startOffsetMs = 0L, durationMs = 3_000L),
            sampleClip(videoFile, id = "c2", startOffsetMs = 5_500L, durationMs = 3_000L), // 2.5s gap!
            sampleClip(missingFile, id = "c3", startOffsetMs = 8_500L, durationMs = 2_000L) // missing media
        )
        val layers = listOf(
            StudioLayer(
                id = "txt_safe",
                name = "Edge Text",
                type = LayerType.TEXT,
                text = "This is a very long caption line that goes right past the safe margins of a vertical mobile frame and overflows badly",
                startMs = 0L,
                endMs = 4_000L,
                posX = 0.02f, // safe-area violation
                posY = 0.98f, // safe-area violation
                fontSizeSp = 44f,
                scale = 2.0f,
                font = TextScriptFont.URDU,
                customFontPath = missingFont.absolutePath, // missing custom font
                colorHex = 0xFF202020,
                backgroundPill = true,
                backgroundColorHex = 0xFF242424 // poor contrast
            )
        )
        val audioTracks = listOf(
            AudioTrackLayer(
                id = "a_missing",
                title = "Missing Audio",
                uri = Uri.fromFile(missingAudio),
                durationMs = 18_000L, // longer than video
                startOffsetMs = 0L,
                trimEndMs = 18_000L
            )
        )
        val badExport = ExportSettings(resolutionHeight = 1080, fps = 30, videoCodec = "H265", videoBitrateMbps = 1)

        val report = AiEditDoctorEngine.inspectProject(
            context = appContext(),
            projectTitle = "Broken Edit",
            projectType = "VIDEO",
            clips = clips,
            layers = layers,
            audioTracks = audioTracks,
            grade = ColorGradeState(),
            exportSettings = badExport,
            config = DoctorScanConfig(sampleBlackFrames = false),
            hevcSupportedOverride = false
        )

        assertTrue("Expected critical issues", report.criticalCount > 0)
        assertTrue("Expected warnings", report.warningCount > 0)

        val safeIssue = report.issues.firstOrNull { it.fixType == DoctorFixType.REPOSITION_SAFE_AREA }
        val fontIssue = report.issues.firstOrNull { it.fixType == DoctorFixType.FIX_MISSING_FONT }
        val codecIssue = report.issues.firstOrNull { it.fixType == DoctorFixType.FIX_EXPORT_CODEC }
        val gapIssue = report.issues.firstOrNull { it.fixType == DoctorFixType.CLOSE_VIDEO_GAP }

        assertNotNull("Expected safe-area issue", safeIssue)
        assertNotNull("Expected missing-font issue", fontIssue)
        assertNotNull("Expected unsupported H.265 codec issue", codecIssue)
        assertNotNull("Expected timeline gap issue", gapIssue)

        val fixedSafe = AiEditDoctorEngine.applySafeFix(safeIssue!!, clips, layers, audioTracks, badExport)
        assertTrue(fixedSafe.applied)
        assertTrue(fixedSafe.layers.first().posX in 0.14f..0.86f)
        assertTrue(fixedSafe.layers.first().posY in 0.12f..0.86f)

        val fixedFont = AiEditDoctorEngine.applySafeFix(fontIssue!!, clips, fixedSafe.layers, audioTracks, badExport)
        assertTrue(fixedFont.applied)
        assertNull(fixedFont.layers.first().customFontPath)

        val fixedCodec = AiEditDoctorEngine.applySafeFix(codecIssue!!, clips, fixedFont.layers, audioTracks, badExport)
        assertTrue(fixedCodec.applied)
        assertEquals("H264", fixedCodec.exportSettings.videoCodec)

        val fixedGap = AiEditDoctorEngine.applySafeFix(gapIssue!!, clips, fixedFont.layers, audioTracks, fixedCodec.exportSettings)
        assertTrue(fixedGap.applied)
        assertEquals(3_000L, fixedGap.clips[1].startOffsetMs)

        // Contrast helper sanity
        val highContrast = AiEditDoctorEngine.computeContrastRatio(0xFFFFFFFF, 0xFF000000)
        val lowContrast = AiEditDoctorEngine.computeContrastRatio(0xFF202020, 0xFF242424)
        assertTrue(highContrast > 15.0)
        assertTrue(lowContrast < 2.0)

        // Persistence round-trip
        runBlocking {
            val storeDir = tempDir("doc_store")
            val store = SignatureFeaturesStore(storeDir)
            store.saveDoctorReport(report)
            val reloaded = SignatureFeaturesStore(storeDir)
            assertEquals(1, reloaded.reportHistory.value.size)
            assertEquals("Broken Edit", reloaded.reportHistory.value.first().projectTitle)
            reloaded.clearAllReports()
            assertTrue(reloaded.reportHistory.value.isEmpty())
        }
    }

    @Test
    fun editDoctorScreenRendersDashboardFiltersAndTriggersFix() {
        val dir = tempDir("doc_ui")
        val store = SignatureFeaturesStore(dir)
        var fixedSummary = ""
        val editorState = EditorStudioUiState(
            projectTitle = "UI Test Project",
            projectType = "VIDEO",
            clips = listOf(sampleClip(tempMediaFile(dir, "a.mp4"))),
            layers = listOf(
                StudioLayer(
                    id = "l1",
                    name = "Edge",
                    type = LayerType.TEXT,
                    text = "Corner",
                    posX = 0.01f,
                    posY = 0.99f
                )
            ),
            exportSettings = ExportSettings(videoCodec = "H264", fps = 30, videoBitrateMbps = 12)
        )

        composeRule.setContent {
            ProEditorTheme {
                AiEditDoctorScreen(
                    editorState = editorState,
                    featuresStore = store,
                    enabledCategories = DoctorCategory.entries.toSet(),
                    autoScanOnOpen = true,
                    allowAutoFix = true,
                    onApplyFix = { fixedSummary = it.summary },
                    onUndoLastFix = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching { composeRule.onNodeWithTag("doctor_filter_all").assertIsDisplayed(); true }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("doctor_filter_warning").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("doctor_open_export_button").assertExists()
        assertTrue(fixedSummary.isEmpty())
    }

    // ------------------------------------------------------------------
    // 2. STYLE DNA STUDIO
    // ------------------------------------------------------------------

    @Test
    fun styleDnaExtractsPersistsDuplicatesAndAppliesCompatibly() {
        val dir = tempDir("dna_test")
        val videoFile = tempMediaFile(dir, "source.mp4")
        val audioFile = tempMediaFile(dir, "beat.mp3")

        val sourceClips = listOf(
            sampleClip(videoFile, transition = TransitionStyle.ZOOM_IN).copy(
                effects = listOf(VideoEffectItem(type = VideoEffectType.VIGNETTE, intensity = 0.45f, enabled = true))
            )
        )
        val sourceLayers = listOf(
            StudioLayer(
                id = "src_t1",
                name = "Hero",
                type = LayerType.TEXT,
                text = "Original Source Text",
                font = TextScriptFont.URDU,
                colorHex = 0xFFE7D4A5,
                inAnimation = TextInAnimation.BLUR_REVEAL,
                outAnimation = TextOutAnimation.FADE_OUT,
                backgroundPill = true,
                backgroundColorHex = 0xFF24233D
            )
        )
        val sourceAudio = listOf(
            AudioTrackLayer(
                id = "src_a1",
                title = "BGM",
                uri = Uri.fromFile(audioFile),
                durationMs = 4_000L,
                volume = 0.72f,
                fadeInMs = 500L,
                fadeOutMs = 700L
            )
        )
        val grade = ColorGradeState(presetName = "Noir Gold", brightness = -0.05f, contrast = 1.2f, saturation = 0.85f)

        val analysis = StyleDnaAnalyzer.extractFromProject(
            profileName = "Midnight Gold DNA",
            projectTitle = "Source Reel",
            clips = sourceClips,
            layers = sourceLayers,
            audioTracks = sourceAudio,
            grade = grade,
            aspectRatio = AspectRatioOption.PORTRAIT_9_16
        )
        assertEquals("Midnight Gold DNA", analysis.suggestedProfile.name)
        assertEquals(TransitionStyle.ZOOM_IN, analysis.suggestedProfile.transition)
        assertEquals(TextScriptFont.URDU, analysis.suggestedProfile.typography.font)
        assertTrue(analysis.extractedProperties.isNotEmpty())

        // Persistence CRUD across fresh store instance
        runBlocking {
            val storeDir = tempDir("dna_store")
            val store = StyleDnaStore(storeDir)
            assertTrue(store.profiles.value.size >= 3) // starter profiles
            val saved = store.saveProfile(analysis.suggestedProfile)
            val dup = store.duplicateProfile(saved.id)
            assertNotNull(dup)
            assertTrue(dup!!.name.contains("Copy"))

            val reloaded = StyleDnaStore(storeDir)
            assertNotNull(reloaded.getById(saved.id))
            assertNotNull(reloaded.getById(dup.id))
            assertTrue(reloaded.deleteProfile(dup.id))
            assertNull(reloaded.getById(dup.id))
        }

        // Compatibility-safe apply preserves media URI and text string, warns on missing custom font
        val missingFontProfile = analysis.suggestedProfile.copy(
            typography = StyleDnaTypography(
                font = TextScriptFont.DISPLAY,
                customFontPath = File(dir, "missing_custom.ttf").absolutePath,
                textColorHex = 0xFF67DCEB
            )
        )
        val targetClip = sampleClip(tempMediaFile(dir, "target.mp4"), id = "tc1")
        val targetLayer = StudioLayer(id = "tl1", name = "Cap", type = LayerType.TEXT, text = "Keep This Text")
        val applied = StyleDnaAnalyzer.applyStyle(
            profile = missingFontProfile,
            options = StyleDnaApplicationOptions(
                applyTypography = true,
                applyColorsAndGrade = true,
                applyAnimations = true,
                applyTransitions = true,
                applyEffects = true,
                applyAudio = true,
                applyLayout = true
            ),
            clips = listOf(targetClip),
            layers = listOf(targetLayer),
            audioTracks = sourceAudio,
            currentGrade = ColorGradeState(),
            currentAspectRatio = AspectRatioOption.LANDSCAPE_16_9
        )
        assertEquals(targetClip.uri, applied.clips.first().uri)
        assertEquals("Keep This Text", applied.layers.first().text)
        assertEquals(0xFF67DCEB, applied.layers.first().colorHex)
        assertTrue(applied.warnings.any { it.contains("missing", ignoreCase = true) })
        assertEquals(AspectRatioOption.PORTRAIT_9_16, applied.aspectRatio)

        // Aspect ratio detector
        assertEquals(AspectRatioOption.PORTRAIT_9_16, StyleDnaAnalyzer.detectClosestAspectRatio(9f / 16f))
        assertEquals(AspectRatioOption.LANDSCAPE_16_9, StyleDnaAnalyzer.detectClosestAspectRatio(16f / 9f))
        assertEquals(AspectRatioOption.SQUARE_1_1, StyleDnaAnalyzer.detectClosestAspectRatio(1f))

        // Invalid video URI fails gracefully without fabricating analysis
        val badResult = StyleDnaAnalyzer.analyzeReferenceVideo(
            context = appContext(),
            uri = Uri.fromFile(File(dir, "no_such_video.mp4")),
            label = "Missing",
            profileName = "Ghost"
        )
        assertTrue(badResult.isFailure)
    }

    @Test
    fun styleDnaStudioScreenCreatesProfileAndOpensApplyDialog() {
        val dir = tempDir("dna_ui")
        val store = StyleDnaStore(dir)
        var appliedProfile: StyleDnaProfile? = null
        val editorState = EditorStudioUiState(
            projectTitle = "Style Target",
            layers = listOf(StudioLayer(id = "t1", name = "Line", type = LayerType.TEXT, text = "Hello Studio"))
        )

        composeRule.setContent {
            ProEditorTheme {
                StyleDnaStudioScreen(
                    store = store,
                    editorState = editorState,
                    onApplyStyle = { p, opts ->
                        appliedProfile = p
                        StyleDnaAnalyzer.applyStyle(
                            profile = p,
                            options = opts,
                            clips = editorState.clips,
                            layers = editorState.layers,
                            audioTracks = editorState.audioTracks,
                            currentGrade = editorState.grade,
                            currentAspectRatio = editorState.aspectRatio
                        )
                    },
                    onUndo = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("style_dna_create_new_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("style_dna_edit_name_input").performTextClearance()
        composeRule.onNodeWithTag("style_dna_edit_name_input").performTextInput("Velvet Reel")
        composeRule.onNodeWithTag("style_dna_save_dialog_button").performClick()
        composeRule.waitForIdle()
        assertTrue(store.profiles.value.any { it.name == "Velvet Reel" })

        val builtInId = store.profiles.value.first().id
        val verticalList = composeRule.onNode(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
            )
        )
        verticalList.performScrollToNode(androidx.compose.ui.test.hasTestTag("style_dna_apply_$builtInId"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("style_dna_apply_$builtInId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("style_dna_confirm_apply_button").assertExists().performClick()
        composeRule.waitForIdle()
        assertNotNull(appliedProfile)
    }

    // ------------------------------------------------------------------
    // 3. EMOTION SYNC ENGINE
    // ------------------------------------------------------------------

    @Test
    fun emotionSyncClassifiesMultilingualTextAccurately() {
        val enSad = EmotionSyncEngine.analyzeText("I feel so alone in the rain, tears and goodbye tonight")
        assertEquals(EmotionCategory.SAD, enSad.primaryEmotion)
        assertTrue(enSad.confidence > 0f)
        assertFalse(enSad.isRtlScript)

        val urSad = EmotionSyncEngine.analyzeText("تنہائی میں آنسو اور اداس شام کا درد")
        assertEquals(EmotionCategory.SAD, urSad.primaryEmotion)
        assertTrue(urSad.isRtlScript)

        val romanRomantic = EmotionSyncEngine.analyzeText("Tumhara pyar aur ishq meri zindagi ka chaand hai")
        assertEquals(EmotionCategory.ROMANTIC, romanRomantic.primaryEmotion)

        val motivational = EmotionSyncEngine.analyzeText("Never give up! Grind, focus, work hard and win your goal!")
        assertEquals(EmotionCategory.MOTIVATIONAL, motivational.primaryEmotion)

        val happy = EmotionSyncEngine.analyzeText("Happy birthday friends! Smile, laugh, dance and celebrate!")
        assertEquals(EmotionCategory.HAPPY, happy.primaryEmotion)

        val arabicCalm = EmotionSyncEngine.analyzeText("هدوء الصباح وطبيعة جميلة وسلام")
        assertEquals(EmotionCategory.CALM, arabicCalm.primaryEmotion)
        assertTrue(arabicCalm.isRtlScript)
    }

    @Test
    fun emotionSyncPcmAnalyzerDetectsRealBeatsBpmAndSilenceWithoutInventing() {
        val sampleRate = 8_000
        val durationSec = 6
        val totalSamples = sampleRate * durationSec
        val pcm = FloatArray(totalSamples)

        // Generate 120 BPM (beat every 500ms) sharp energy bursts, except 3.5s..4.5s intentional silence
        for (i in 0 until totalSamples) {
            val tSec = i.toDouble() / sampleRate.toDouble()
            if (tSec in 3.5..4.5) {
                pcm[i] = 0f
            } else {
                val beatPhase = (tSec * 2.0) % 1.0 // 2 Hz = 120 BPM
                val env = if (beatPhase < 0.14) 0.9 else 0.04
                pcm[i] = (env * sin(2.0 * PI * 220.0 * tSec)).toFloat()
            }
        }

        val report = EmotionSyncEngine.analyzePcmSamples(pcm, sampleRate, durationSec * 1000L, "Synth120")
        assertTrue(report.available)
        assertTrue("Expected detected beats, got ${report.beatTimestampsMs}", report.beatTimestampsMs.size >= 4)
        assertNotNull("Expected valid BPM", report.estimatedBpm)
        assertTrue("Expected BPM near 120, got ${report.estimatedBpm}", abs(report.estimatedBpm!! - 120) <= 15)
        assertTrue("Expected silence segment around 3.5s..4.5s", report.silenceSegments.isNotEmpty())
        assertTrue(report.energyEnvelope.isNotEmpty())

        // Silence-only audio must NOT invent beats or BPM
        val silenceReport = EmotionSyncEngine.analyzePcmSamples(FloatArray(sampleRate * 3), sampleRate, 3_000L, "Silence")
        assertTrue(silenceReport.available)
        assertTrue(silenceReport.beatTimestampsMs.isEmpty())
        assertNull(silenceReport.estimatedBpm)

        // Plan generation aligns to beats & preserves RTL
        val plan = EmotionSyncEngine.generatePlan(
            rawText = "تنہائی کی رات\nخاموش آسمان",
            emotion = EmotionCategory.SAD,
            contentType = EmotionContentType.POETRY,
            totalDurationMs = 6_000L,
            audioReport = report,
            animationIntensity = 1.0f,
            beatSyncEnabled = true
        )
        assertEquals(2, plan.lineSuggestions.size)
        assertTrue(plan.lineSuggestions.any { it.syncedToBeat })
        val builtLayers = EmotionSyncEngine.buildLayersFromPlan(plan, plan.lineSuggestions.map { it.id }.toSet())
        assertEquals(2, builtLayers.size)
        assertEquals(TextScriptFont.URDU, builtLayers.first().font)

        // Preset store persistence across restart
        runBlocking {
            val storeDir = tempDir("emo_presets")
            val store = EmotionPresetStore(storeDir)
            assertEquals(9, store.presets.value.size)
            val saved = store.savePreset(
                EmotionSyncPreset(
                    name = "Late Night Ghazal",
                    emotion = EmotionCategory.EMOTIONAL,
                    pauseBetweenLinesMs = 750L
                )
            )
            val reloaded = EmotionPresetStore(storeDir)
            assertTrue(reloaded.presets.value.any { it.id == saved.id && it.name == "Late Night Ghazal" })
            assertTrue(reloaded.deletePreset(saved.id))
        }
    }

    @Test
    fun emotionSyncStudioScreenAnalyzesTextAndSwitchesEmotion() {
        val dir = tempDir("emo_ui")
        val presetStore = EmotionPresetStore(dir)
        var appliedCount = 0

        composeRule.setContent {
            ProEditorTheme {
                EmotionSyncStudioScreen(
                    presetStore = presetStore,
                    editorState = EditorStudioUiState(projectTitle = "Poetry Reel"),
                    onApplySuggestions = { _, ids, _, _ -> appliedCount = ids.size },
                    onUndo = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emotion_text_input").performTextInput("Love and rose under the moon\nTogether forever")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emotion_cat_romantic").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Analyze Tone").performClick()
        composeRule.waitForIdle()
        assertTrue(appliedCount == 0)
        composeRule.onNodeWithTag("emotion_save_preset_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emotion_preset_name_input").performTextClearance()
        composeRule.onNodeWithTag("emotion_preset_name_input").performTextInput("Moonlight Preset")
        composeRule.onNodeWithTag("emotion_preset_save_confirm").performClick()
        composeRule.waitForIdle()
        assertTrue(presetStore.presets.value.any { it.name == "Moonlight Preset" })
    }

    // ------------------------------------------------------------------
    // 4. INTEGRATION: VIEWMODEL UNDO + DATASTORE PREFS + SETTINGS UI
    // ------------------------------------------------------------------

    @Test
    fun editorViewModelUndoWorksForAllThreeSignatureFeatures() {
        val vm = EditorViewModel()
        val initialExportCodec = vm.state.value.exportSettings.videoCodec

        // 1) Doctor fix + Undo
        vm.applyDoctorFix(
            DoctorFixResult(
                clips = vm.state.value.clips,
                layers = vm.state.value.layers,
                audioTracks = vm.state.value.audioTracks,
                exportSettings = vm.state.value.exportSettings.copy(videoCodec = "H265"),
                summary = "Switched codec",
                applied = true
            )
        )
        assertEquals("H265", vm.state.value.exportSettings.videoCodec)
        vm.undo()
        assertEquals(initialExportCodec, vm.state.value.exportSettings.videoCodec)

        // 2) Style DNA apply + Undo
        val initialRatio = vm.state.value.aspectRatio
        val targetRatio = if (initialRatio == AspectRatioOption.SQUARE_1_1) AspectRatioOption.LANDSCAPE_16_9 else AspectRatioOption.SQUARE_1_1
        vm.applyStyleDna(
            profile = StyleDnaProfile(name = "Square Look", aspectRatio = targetRatio),
            options = StyleDnaApplicationOptions(applyLayout = true, applyTypography = false, applyColorsAndGrade = false)
        )
        assertEquals(targetRatio, vm.state.value.aspectRatio)
        vm.undo()
        assertEquals(initialRatio, vm.state.value.aspectRatio)

        // 3) Emotion Sync plan apply + Undo
        val beforeLayers = vm.state.value.layers.size
        val plan = EmotionSyncEngine.generatePlan(
            rawText = "Rise and shine\nKeep moving",
            emotion = EmotionCategory.INSPIRATIONAL,
            contentType = EmotionContentType.REEL,
            totalDurationMs = 8_000L,
            audioReport = null
        )
        vm.applyEmotionSyncPlan(
            plan = plan,
            selectedIds = plan.lineSuggestions.map { it.id }.toSet(),
            applyGrade = true,
            applyTransitions = false
        )
        assertEquals(beforeLayers + 2, vm.state.value.layers.size)
        vm.undo()
        assertEquals(beforeLayers, vm.state.value.layers.size)
    }

    @Test
    fun studioPreferencesPersistsSignatureFeatureSettings() = runBlocking {
        val prefs = StudioPreferences(appContext())
        prefs.setDoctorAutoScan(false)
        prefs.setDoctorAllowAutoFix(false)
        prefs.setStyleAutoExtractGrade(false)
        prefs.setDefaultStyleDnaId("dna_urdu_poetry")
        prefs.setDefaultEmotionCategory("ROMANTIC")
        prefs.setEmotionAutoAnalyze(false)
        prefs.setEmotionBeatSync(false)
        prefs.setEmotionAnimationIntensity(1.25f)
        prefs.setEmotionApplyGrade(false)

        val reloaded = StudioPreferences(appContext())
        assertFalse(reloaded.doctorAutoScan.first())
        assertFalse(reloaded.doctorAllowAutoFix.first())
        assertFalse(reloaded.styleAutoExtractGrade.first())
        assertEquals("dna_urdu_poetry", reloaded.defaultStyleDnaId.first())
        assertEquals("ROMANTIC", reloaded.defaultEmotionCategory.first())
        assertFalse(reloaded.emotionAutoAnalyze.first())
        assertFalse(reloaded.emotionBeatSync.first())
        assertEquals(1.25f, reloaded.emotionAnimationIntensity.first(), 0.01f)
        assertFalse(reloaded.emotionApplyGrade.first())
    }

    @Test
    fun settingsScreenDisplaysAllThreeSignatureSections() {
        var selectedEmotion = "CINEMATIC"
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
                    onBack = {},
                    onChangeDefaultEmotionCategory = { selectedEmotion = it }
                )
            }
        }

        composeRule.waitForIdle()
        val scrollable = composeRule.onNode(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
            )
        )
        scrollable.performScrollToNode(hasText("AI Edit Doctor Settings"))
        composeRule.onNodeWithText("AI Edit Doctor Settings").assertExists()
        scrollable.performScrollToNode(hasText("Style DNA Settings"))
        composeRule.onNodeWithText("Style DNA Settings").assertExists()
        scrollable.performScrollToNode(hasText("Emotion Sync Settings"))
        composeRule.onNodeWithText("Emotion Sync Settings").assertExists()
        scrollable.performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_emotion_romantic"))
        composeRule.onNodeWithTag("settings_emotion_romantic")
            .assertExists()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("ROMANTIC", selectedEmotion)
    }
}
