package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectRecord
import com.example.data.ProjectXmlCodec
import com.example.engine.ChromaKeyGlEffect
import com.example.engine.VideoExportEngine
import com.example.engine.VideoReverseEngine
import com.example.model.AudioTrackLayer
import com.example.model.BlendModeType
import com.example.model.ColorGradeState
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
import com.example.model.ExportSettings
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.ui.editor.MultiTrackTimeline
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2EngineRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `projectXmlCodec round-trips full multi-layer project with keyframes audio and chroma key`() {
        val original = LocalProjectRecord(
            id = "xml_proj_42",
            title = "Phase 2 Cinema Edit",
            projectType = "VIDEO",
            aspectRatio = "9:16",
            customCanvas = CustomCanvasSize(width = 1080, height = 1920, enabled = true),
            grade = ColorGradeState(presetName = "Obsidian Neon", contrast = 1.3f, highlights = 0.2f, shadows = -0.15f),
            tracksMeta = TracksMeta(videoLocked = false, overlayLocked = true, audioVisible = true),
            exportSettings = ExportSettings(resolutionHeight = 1080, fps = 60, qualityPercent = 90),
            clips = listOf(
                VideoClipItem(
                    id = "c1",
                    uri = Uri.parse("content://media/video/101"),
                    label = "Intro Clip",
                    originalDurationMs = 12_000L,
                    trimStartMs = 1_000L,
                    trimEndMs = 9_000L,
                    speed = 1.5f,
                    transition = TransitionStyle.FADE_BLACK,
                    maskShape = MaskShape.ROUNDED_RECT,
                    chromaKeyEnabled = true,
                    chromaKeyColorHex = 0xFF00D146,
                    chromaKeySimilarity = 0.34f,
                    chromaKeySmoothness = 0.14f
                )
            ),
            layers = listOf(
                StudioLayer(
                    id = "l1",
                    name = "Hero Text",
                    type = LayerType.TEXT,
                    text = "PRO EDITOR",
                    zIndex = 2,
                    posX = 0.78f,
                    posY = 0.22f,
                    scale = 1.4f,
                    rotationDegrees = -12f,
                    opacity = 0.85f,
                    blendMode = BlendModeType.SCREEN,
                    startMs = 1_000L,
                    endMs = 7_500L,
                    keyframes = listOf(
                        LayerKeyframe(id = "k1", timeMs = 1_000L, posX = 0.2f, opacity = 0f, easing = EasingType.CUBIC_BEZIER, bezierX1 = 0.15f, bezierY1 = 0.8f, bezierX2 = 0.4f, bezierY2 = 1f),
                        LayerKeyframe(id = "k2", timeMs = 5_000L, posX = 0.8f, opacity = 1f, easing = EasingType.EASE_OUT)
                    )
                )
            ),
            audioTracks = listOf(
                AudioTrackLayer(
                    id = "a1",
                    title = "Beat Drop",
                    uri = Uri.parse("content://media/audio/77"),
                    durationMs = 10_000L,
                    trimStartMs = 500L,
                    trimEndMs = 8_500L,
                    startOffsetMs = 2_500L,
                    speed = 1.25f,
                    volume = 0.75f
                )
            )
        )

        val xml = ProjectXmlCodec.exportToXml(original)
        assertTrue(xml.contains("<proEditorProject"))
        assertTrue(xml.contains("schemaVersion=\"1\""))

        val parsedResult = ProjectXmlCodec.importFromXml(xml)
        assertTrue("Expected valid XML import: ${parsedResult.exceptionOrNull()}", parsedResult.isSuccess)
        val loaded = parsedResult.getOrThrow()

        assertEquals("xml_proj_42", loaded.id)
        assertEquals("Phase 2 Cinema Edit", loaded.title)
        assertEquals(60, loaded.exportSettings.fps)
        assertTrue(loaded.tracksMeta.overlayLocked)
        assertEquals(1.3f, loaded.grade.contrast, 0.001f)
        assertEquals(1, loaded.clips.size)
        assertTrue(loaded.clips.first().chromaKeyEnabled)
        assertEquals(0.34f, loaded.clips.first().chromaKeySimilarity, 0.001f)
        assertEquals(1.5f, loaded.clips.first().speed, 0.001f)
        assertEquals(1, loaded.layers.size)
        assertEquals(0.78f, loaded.layers.first().posX, 0.001f)
        assertEquals(2, loaded.layers.first().keyframes.size)
        assertEquals(EasingType.CUBIC_BEZIER, loaded.layers.first().keyframes.first().easing)
        assertEquals(2_500L, loaded.audioTracks.first().startOffsetMs)
        assertEquals(1.25f, loaded.audioTracks.first().speed, 0.001f)
    }

    @Test
    fun `projectXmlCodec rejects empty malformed wrong-root unsupported-version and XXE payloads`() {
        assertTrue(ProjectXmlCodec.importFromXml("").isFailure)
        assertTrue(ProjectXmlCodec.importFromXml("<broken").isFailure)
        assertTrue(ProjectXmlCodec.importFromXml("<otherRoot/>").isFailure)
        assertTrue(ProjectXmlCodec.importFromXml("<proEditorProject schemaVersion=\"99\"/>").isFailure)
        val xxe = """<!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]><proEditorProject>&xxe;</proEditorProject>"""
        assertTrue(ProjectXmlCodec.importFromXml(xxe).isFailure)
    }

    @Test
    fun `editorViewModel undo checkpoints restore layer drag timing and selection cleanly`() {
        val vm = EditorViewModel()
        vm.addShapeLayer(ShapeKind.STAR, 0xFF8B6BFF)
        val id = vm.state.value.selectedLayerId!!
        val startX = vm.state.value.selectedLayer!!.posX
        val startMs = vm.state.value.selectedLayer!!.startMs

        // Simulate continuous canvas drag with one undo checkpoint
        vm.recordUndoCheckpoint()
        val snap = vm.moveSelectedLayerBy(0.24f, -0.18f, snapEnabled = false)
        assertEquals(startX + 0.24f, snap.posX, 0.001f)
        assertEquals(startX + 0.24f, vm.state.value.selectedLayer!!.posX, 0.001f)

        // Undo reverts entire drag in one step and preserves selection
        vm.undo()
        assertEquals(id, vm.state.value.selectedLayerId)
        assertEquals(startX, vm.state.value.selectedLayer!!.posX, 0.001f)
        assertTrue(vm.state.value.canRedo)

        // Redo reapplies drag
        vm.redo()
        assertEquals(startX + 0.24f, vm.state.value.selectedLayer!!.posX, 0.001f)

        // Simulate timeline bar move and trim
        vm.recordUndoCheckpoint()
        vm.moveLayerTiming(id, 2_000L)
        assertEquals(startMs + 2_000L, vm.state.value.selectedLayer!!.startMs)
        vm.trimLayerTiming(id, 1_500L, 12_000L)
        assertEquals(12_000L, vm.state.value.totalDurationMs)

        vm.undo()
        assertEquals(startMs, vm.state.value.selectedLayer!!.startMs)
    }

    @Test
    fun `editorViewModel audio offset trim seek sync and chroma key parameters work accurately`() {
        val vm = EditorViewModel()
        val track = AudioTrackLayer(title = "SFX", uri = Uri.parse("content://media/audio/1"), durationMs = 10_000L, trimEndMs = 8_000L)
        vm.addAudioTrack(track)
        vm.moveAudioTrackTiming(track.id, 3_000L)
        assertEquals(3_000L, vm.state.value.audioTracks.first().startOffsetMs)
        assertEquals(11_000L, vm.state.value.totalDurationMs)

        vm.trimAudioTrack(track.id, 1_000L, 6_000L)
        assertEquals(5_000L, vm.state.value.audioTracks.first().trimmedDurationMs)

        vm.seekPlayheadTo(4_500L)
        assertEquals(4_500L, vm.state.value.playheadMs)
        assertEquals(4_500L, vm.state.value.pendingSeekMs)
        vm.consumePendingSeek()
        assertNull(vm.state.value.pendingSeekMs)

        // Import XML directly into ViewModel
        val xml = vm.exportProjectXml()
        val imported = vm.importProjectXml(context, xml)
        assertTrue(imported.isSuccess)
        assertEquals(3_000L, vm.state.value.audioTracks.first().startOffsetMs)
    }

    @Test
    fun `chromaKeyGlEffect videoReverseEngine and videoExportEngine helpers behave safely for 4GB RAM`() {
        val effect = ChromaKeyGlEffect(keyColorHex = 0xFF00D146, similarity = 0.3f, smoothness = 0.12f)
        assertFalse(effect.isNoOp(1080, 1920))
        val noop = ChromaKeyGlEffect(similarity = 0f)
        assertTrue(noop.isNoOp(1080, 1920))

        // Reverse encoder caps long edge to 720px even dimensions for 4GB RAM devices
        val (rw, rh) = VideoReverseEngine.computeTargetDimensions(3840, 2160)
        assertTrue(rw <= 720 && rh <= 720)
        assertEquals(0, rw % 2)
        assertEquals(0, rh % 2)

        val speedProvider = VideoExportEngine.createConstantSpeedProvider(2f)
        assertEquals(2f, speedProvider.getSpeed(0L), 0.001f)
        assertEquals(1080, VideoExportEngine.evenDimension(1081, 720, 2160))

        // Export rejects clip marked reversed without a rendered reversedUri instead of exporting forward silently
        var capturedError: String? = null
        val badClip = VideoClipItem(
            uri = Uri.parse("content://media/video/9"),
            label = "Unrendered Rev",
            reversed = true,
            reversedUri = null
        )
        VideoExportEngine.startRealExport(
            context = context,
            clips = listOf(badClip),
            grade = ColorGradeState(),
            aspectRatio = com.example.model.AspectRatioOption.PORTRAIT_9_16,
            exportSettings = ExportSettings(),
            removeAudio = false,
            onProgress = { _, _ -> },
            onSuccess = {},
            onError = { capturedError = it }
        )
        assertNotNull(capturedError)
        assertTrue(capturedError!!.contains("reversed", ignoreCase = true))
    }

    @Test
    fun `multiTrackTimeline renders separate horizontal lanes for multiple overlay layers`() {
        val vm = EditorViewModel()
        vm.addShapeLayer(ShapeKind.CIRCLE, 0xFF38BDF8)
        val l1 = vm.state.value.selectedLayerId!!
        vm.addStickerLayer("PRO")
        val l2 = vm.state.value.selectedLayerId!!

        composeRule.setContent {
            ProEditorTheme {
                MultiTrackTimeline(
                    state = vm.state.value,
                    editorViewModel = vm,
                    onAddVideoClick = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timeline_layer_lane_$l1").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_layer_lane_$l2").assertIsDisplayed()
    }
}
