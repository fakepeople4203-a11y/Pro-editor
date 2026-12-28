package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectStore
import com.example.data.ProjectXmlCodec
import com.example.engine.AudioEnvelopeEngine
import com.example.engine.LayerCompositor
import com.example.engine.VideoCompositorEngine
import com.example.model.AudioTrackLayer
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase5ProfessionalEngineRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `clip and layer flips, anchor points, and resets support full undo-redo`() {
        val clip = VideoClipItem(
            id = "p5_clip",
            uri = Uri.parse("content://media/video/501"),
            label = "Hero Clip",
            originalDurationMs = 8_000L,
            trimEndMs = 8_000L
        )
        val layer = StudioLayer(
            id = "p5_layer",
            name = "Title",
            type = LayerType.TEXT,
            text = "PRO",
            startMs = 0L,
            endMs = 6_000L
        )
        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(clips = listOf(clip), layers = listOf(layer)))

        vm.selectClip(clip.id)
        vm.toggleSelectedClipFlip(horizontal = true)
        assertTrue(vm.state.value.selectedClip!!.flipHorizontal)
        vm.setSelectedClipTransform(anchorX = 0.2f, anchorY = 0.8f, recordUndo = true)
        assertEquals(0.2f, vm.state.value.selectedClip!!.anchorX, 0.001f)
        assertEquals(0.8f, vm.state.value.selectedClip!!.anchorY, 0.001f)

        vm.undo(context)
        assertEquals(0.5f, vm.state.value.selectedClip!!.anchorX, 0.001f)
        vm.undo(context)
        assertFalse(vm.state.value.selectedClip!!.flipHorizontal)
        vm.redo(context)
        assertTrue(vm.state.value.selectedClip!!.flipHorizontal)

        vm.resetSelectedClipTransform()
        assertFalse(vm.state.value.selectedClip!!.flipHorizontal)
        assertEquals(0.5f, vm.state.value.selectedClip!!.anchorX, 0.001f)

        vm.selectLayer(layer.id)
        vm.toggleLayerFlip(layer.id, horizontal = false)
        assertTrue(vm.state.value.selectedLayer!!.flipVertical)
        vm.resetLayerTransform(layer.id)
        assertFalse(vm.state.value.selectedLayer!!.flipVertical)
        assertEquals(0.5f, vm.state.value.selectedLayer!!.anchorY, 0.001f)
    }

    @Test
    fun `VideoCompositorEngine maps flips, anchor offsets, and custom transition duration`() {
        val v1 = VideoClipItem(
            id = "c_v1",
            uri = Uri.parse("content://media/video/511"),
            label = "Base",
            originalDurationMs = 6_000L,
            trimEndMs = 6_000L,
            trackIndex = 0,
            transition = TransitionStyle.FADE_BLACK,
            transitionDurationMs = 950L
        )
        val v2 = VideoClipItem(
            id = "c_v2",
            uri = Uri.parse("content://media/video/512"),
            label = "Overlay",
            originalDurationMs = 4_000L,
            trimEndMs = 4_000L,
            trackIndex = 1,
            cropScale = 0.8f,
            anchorX = 0.25f,
            anchorY = 0.75f,
            flipHorizontal = true,
            flipVertical = true
        )

        val settings = VideoCompositorEngine.buildOverlaySettingsForClip(v2)
        assertEquals(-0.8f, settings.scale.first, 0.001f)
        assertEquals(-0.8f, settings.scale.second, 0.001f)
        assertEquals(-0.5f, settings.overlayFrameAnchor.first, 0.001f)
        assertEquals(-0.5f, settings.overlayFrameAnchor.second, 0.001f)

        val plan = VideoCompositorEngine.buildCompositorPlan(listOf(v1, v2))
        val windows = VideoCompositorEngine.collectTransitionWindows(plan)
        assertEquals(1, windows.size)
        assertEquals(950L, windows.first().transitionDurationMs)
    }

    @Test
    fun `AudioEnvelopeEngine computes fade-in, sustain, fade-out, and overlap clamping`() {
        assertEquals(0f, AudioEnvelopeEngine.computeGain(-10L, 4_000L, 1f, 500L, 500L), 0.001f)
        assertEquals(0f, AudioEnvelopeEngine.computeGain(0L, 4_000L, 0.8f, 1_000L, 1_000L), 0.001f)
        assertEquals(0.4f, AudioEnvelopeEngine.computeGain(500L, 4_000L, 0.8f, 1_000L, 1_000L), 0.001f)
        assertEquals(0.8f, AudioEnvelopeEngine.computeGain(2_000L, 4_000L, 0.8f, 1_000L, 1_000L), 0.001f)
        assertEquals(0.4f, AudioEnvelopeEngine.computeGain(3_500L, 4_000L, 0.8f, 1_000L, 1_000L), 0.001f)
        assertEquals(0f, AudioEnvelopeEngine.computeGain(4_000L, 4_000L, 0.8f, 1_000L, 1_000L), 0.001f)

        // When fadeIn + fadeOut > duration, both scale cleanly without exceeding peak volume
        val mid = AudioEnvelopeEngine.computeGain(500L, 1_000L, 1f, 2_000L, 2_000L)
        assertEquals(1f, mid, 0.02f)
    }

    @Test
    fun `updateKeyframeProperties clamps time, sorts chronologically, and persists`() {
        val kfA = LayerKeyframe(id = "kf_a", timeMs = 1_000L, posX = 0.2f, scale = 0.8f, opacity = 0.5f)
        val kfB = LayerKeyframe(id = "kf_b", timeMs = 4_000L, posX = 0.8f, scale = 1.4f, opacity = 1f)
        val layer = StudioLayer(
            id = "kf_layer",
            name = "Animated",
            type = LayerType.TEXT,
            text = "Move",
            startMs = 500L,
            endMs = 5_000L,
            keyframes = listOf(kfA, kfB)
        )
        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(layers = listOf(layer)))

        vm.updateKeyframeProperties(
            layerId = layer.id,
            keyframeId = "kf_a",
            timeMs = 99_999L, // should clamp to layer.endMs (5000ms) and sort after kf_b
            posX = 0.65f,
            scale = 1.8f,
            rotationDegrees = 45f,
            opacity = 0.9f,
            recordUndo = true
        )

        val kfs = vm.state.value.layers.first().keyframes
        assertEquals(listOf("kf_b", "kf_a"), kfs.map { it.id })
        val updated = kfs.last()
        assertEquals(5_000L, updated.timeMs)
        assertEquals(0.65f, updated.posX, 0.001f)
        assertEquals(1.8f, updated.scale, 0.001f)
        assertEquals(45f, updated.rotationDegrees, 0.001f)
        assertEquals(0.9f, updated.opacity, 0.001f)
    }

    @Test
    fun `JSON and XML round-trips preserve Phase 5 fields and overlapping duration`() = runBlocking<Unit> {
        val v1 = VideoClipItem(
            id = "j_v1",
            uri = Uri.parse("content://media/video/521"),
            label = "V1",
            originalDurationMs = 10_000L,
            trimEndMs = 10_000L,
            startOffsetMs = 0L,
            trackIndex = 0,
            anchorX = 0.3f,
            anchorY = 0.7f,
            flipHorizontal = true,
            transition = TransitionStyle.FADE_BLACK,
            transitionDurationMs = 1_200L
        )
        val v2 = VideoClipItem(
            id = "j_v2",
            uri = Uri.parse("content://media/video/522"),
            label = "V2",
            originalDurationMs = 10_000L,
            trimEndMs = 10_000L,
            startOffsetMs = 0L,
            trackIndex = 1,
            flipVertical = true
        )
        val textLayer = StudioLayer(
            id = "j_txt",
            name = "Styled",
            type = LayerType.TEXT,
            text = "Phase 5",
            anchorX = 0.1f,
            anchorY = 0.9f,
            flipHorizontal = true,
            backgroundPill = true,
            backgroundOpacity = 0.42f
        )
        val audio = AudioTrackLayer(
            id = "j_aud",
            title = "Score",
            uri = Uri.parse("content://media/audio/523"),
            durationMs = 6_000L,
            trimEndMs = 6_000L,
            fadeInMs = 800L,
            fadeOutMs = 1_100L
        )

        val vm = EditorViewModel()
        vm.loadLocalProject(
            context,
            vm.buildLocalProjectRecord().copy(
                title = "Phase 5 Save",
                clips = listOf(v1, v2),
                layers = listOf(textLayer),
                audioTracks = listOf(audio)
            )
        )

        // JSON persistence round-trip
        val store = LocalProjectStore(context)
        val saved = store.saveOrUpdate(vm.buildLocalProjectRecord())
        val loaded = store.getById(saved.id)!!
        val loadedV1 = loaded.clips.first { it.id == "j_v1" }
        val loadedV2 = loaded.clips.first { it.id == "j_v2" }
        val loadedTxt = loaded.layers.first { it.id == "j_txt" }
        assertEquals(0.3f, loadedV1.anchorX, 0.001f)
        assertEquals(0.7f, loadedV1.anchorY, 0.001f)
        assertTrue(loadedV1.flipHorizontal)
        assertEquals(1_200L, loadedV1.transitionDurationMs)
        assertTrue(loadedV2.flipVertical)
        assertEquals(0.1f, loadedTxt.anchorX, 0.001f)
        assertEquals(0.9f, loadedTxt.anchorY, 0.001f)
        assertTrue(loadedTxt.flipHorizontal)
        assertEquals(0.42f, loadedTxt.backgroundOpacity, 0.001f)

        // XML persistence round-trip (must also NOT double-count overlapping 10s V1 + 10s V2)
        val xml = ProjectXmlCodec.exportToXml(loaded)
        val parsed = ProjectXmlCodec.importFromXml(xml).getOrThrow()
        assertEquals(10_000L, parsed.durationMs)
        val xmlV1 = parsed.clips.first { it.id == "j_v1" }
        val xmlTxt = parsed.layers.first { it.id == "j_txt" }
        assertEquals(1_200L, xmlV1.transitionDurationMs)
        assertTrue(xmlV1.flipHorizontal)
        assertEquals(0.42f, xmlTxt.backgroundOpacity, 0.001f)
        assertEquals(800L, parsed.audioTracks.first().fadeInMs)
        assertEquals(1_100L, parsed.audioTracks.first().fadeOutMs)

        store.delete(saved.id)
    }

    @Test
    fun `renderTransitionOverlayOnCanvas respects custom transitionDurationMs window`() {
        val bmpIn = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bmpIn.eraseColor(Color.WHITE)
        LayerCompositor.renderTransitionOverlayOnCanvas(
            canvas = Canvas(bmpIn),
            width = 120,
            height = 120,
            transition = TransitionStyle.FADE_BLACK,
            clipLocalTimeMs = 800L,
            clipDurationMs = 5_000L,
            transitionDurationMs = 1_200L
        )
        // At 800ms inside a 1200ms fade-in, the frame must still be darkened
        assertTrue("Expected darkened pixel inside 1200ms transition", Color.red(bmpIn.getPixel(60, 60)) < 250)

        val bmpOut = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bmpOut.eraseColor(Color.WHITE)
        LayerCompositor.renderTransitionOverlayOnCanvas(
            canvas = Canvas(bmpOut),
            width = 120,
            height = 120,
            transition = TransitionStyle.FADE_BLACK,
            clipLocalTimeMs = 800L,
            clipDurationMs = 5_000L,
            transitionDurationMs = 400L
        )
        // At 800ms outside a 400ms fade-in, the frame must remain completely untouched
        assertEquals(255, Color.red(bmpOut.getPixel(60, 60)))

        bmpIn.recycle()
        bmpOut.recycle()
    }
}
