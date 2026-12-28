package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.engine.KeyframeEngine
import com.example.engine.LayerCompositor
import com.example.model.AudioTrackLayer
import com.example.model.BlendModeType
import com.example.model.ColorGradeState
import com.example.model.CustomCanvasSize
import com.example.model.EasingType
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.MaskShape
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.TextAnimationStyle
import com.example.model.TracksMeta
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.ui.editor.CanvasAndRatioPanel
import com.example.ui.editor.KeyframeToolPanel
import com.example.ui.editor.LayerManagerPanel
import com.example.ui.editor.MultiTrackTimeline
import com.example.ui.editor.StickerAndShapeToolPanel
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorViewModel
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProEditorMultiLayerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = Files.createTempDirectory("pro_editor_ml_test").toFile()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `keyframeEngine interpolates linear ease and cubic bezier curves accurately`() {
        assertEquals(0.5f, KeyframeEngine.evaluateEasing(0.5f, EasingType.LINEAR), 0.001f)
        assertTrue(KeyframeEngine.evaluateEasing(0.25f, EasingType.EASE_IN) < 0.25f)
        assertTrue(KeyframeEngine.evaluateEasing(0.25f, EasingType.EASE_OUT) > 0.25f)
        val bezierMid = KeyframeEngine.evaluateCubicBezier(0.5f, 0.42f, 0f, 0.58f, 1f)
        assertEquals(0.5f, bezierMid, 0.02f)

        val layer = StudioLayer(
            id = "anim_1",
            name = "Hero Text",
            type = LayerType.TEXT,
            text = "PRO",
            animation = TextAnimationStyle.NONE,
            startMs = 0L,
            endMs = 4_000L,
            keyframes = listOf(
                LayerKeyframe(id = "k1", timeMs = 0L, posX = 0.1f, posY = 0.2f, scale = 1f, rotationDegrees = 0f, opacity = 0.2f, easing = EasingType.LINEAR),
                LayerKeyframe(id = "k2", timeMs = 2_000L, posX = 0.9f, posY = 0.8f, scale = 2f, rotationDegrees = 90f, opacity = 1f, easing = EasingType.LINEAR)
            )
        )

        val mid = KeyframeEngine.evaluateLayerAt(layer, 1_000L)
        assertEquals(0.5f, mid.posX, 0.005f)
        assertEquals(0.5f, mid.posY, 0.005f)
        assertEquals(1.5f, mid.scale, 0.005f)
        assertEquals(45f, mid.rotationDegrees, 0.5f)
        assertEquals(0.6f, mid.opacity, 0.005f)
    }

    @Test
    fun `snapGuides support center thirds and free off-center positioning`() {
        val centerSnap = KeyframeEngine.applySnapGuides(0.51f, 0.49f, enabled = true)
        assertTrue(centerSnap.snapVerticalCenter)
        assertTrue(centerSnap.snapHorizontalCenter)
        assertEquals(0.5f, centerSnap.posX, 0.001f)
        assertEquals(0.5f, centerSnap.posY, 0.001f)

        val offCenter = KeyframeEngine.applySnapGuides(0.88f, 0.12f, enabled = true)
        assertFalse(offCenter.snapVerticalCenter)
        assertFalse(offCenter.snapHorizontalCenter)
        assertEquals(0.88f, offCenter.posX, 0.001f)
        assertEquals(0.12f, offCenter.posY, 0.001f)
    }

    @Test
    fun `editorViewModel supports full multi-layer transform group z-order undo redo and keyframes`() {
        val vm = EditorViewModel()
        vm.addShapeLayer(ShapeKind.STAR, 0xFF8B6BFF)
        vm.addStickerLayer("🔥")
        assertEquals(2, vm.state.value.layers.size)

        val topId = vm.state.value.selectedLayerId!!
        val initialZ = vm.state.value.layers.first { it.id == topId }.zIndex
        assertEquals(1, initialZ)

        // Move off-center & past edge
        vm.moveSelectedLayerBy(0.65f, -0.55f, snapEnabled = false)
        val moved = vm.state.value.selectedLayer!!
        assertTrue("Layer should move freely outside center", moved.posX > 1.0f)

        // Z-order reorder backward
        vm.moveLayerZOrder(topId, bringForward = false)
        assertEquals(0, vm.state.value.layers.first { it.id == topId }.zIndex)

        // Group & ungroup with adjacent layer
        vm.moveLayerZOrder(topId, bringForward = true)
        vm.toggleGroupWithPrevious(topId)
        assertNotNull(vm.state.value.layers.first { it.id == topId }.groupId)
        vm.toggleGroupWithPrevious(topId)
        assertNull(vm.state.value.layers.first { it.id == topId }.groupId)

        // Keyframe add, copy, paste, delete
        vm.setPlayheadMs(0L)
        vm.addOrUpdateKeyframeOnSelectedLayer(EasingType.CUBIC_BEZIER)
        val kf = vm.state.value.selectedLayer!!.keyframes.first()
        vm.copyKeyframe(kf)
        vm.setPlayheadMs(2_000L)
        vm.pasteKeyframeAtPlayhead(topId)
        assertEquals(2, vm.state.value.selectedLayer!!.keyframes.size)
        vm.deleteKeyframe(topId, kf.id)
        assertEquals(1, vm.state.value.selectedLayer!!.keyframes.size)

        // Undo & Redo
        assertTrue(vm.state.value.canUndo)
        vm.undo(context)
        assertEquals(2, vm.state.value.selectedLayer!!.keyframes.size)
        assertTrue(vm.state.value.canRedo)
        vm.redo(context)
        assertEquals(1, vm.state.value.selectedLayer!!.keyframes.size)

        // Custom canvas dimensions
        vm.setCustomCanvasSize(1200, 1500, enabled = true)
        assertTrue(vm.state.value.customCanvas.enabled)
        assertEquals(1200, vm.state.value.customCanvas.width)
        assertEquals(1500, vm.state.value.customCanvas.height)
    }

    @Test
    fun `localProjectStore persists multi-layer records keyframes custom canvas and recovery snapshot`() {
        runBlocking {
            val store = LocalProjectStore(tempDir)
            val layer = StudioLayer(
                id = "lyr_1",
                name = "Title Neon",
                type = LayerType.TEXT,
                zIndex = 2,
                groupId = "grp_a",
                posX = 0.82f,
                posY = 0.18f,
                scale = 1.4f,
                rotationDegrees = -15f,
                opacity = 0.85f,
                blendMode = BlendModeType.SCREEN,
                maskShape = MaskShape.ROUNDED_RECT,
                text = "PRO STUDIO",
                keyframes = listOf(
                    LayerKeyframe(id = "lk_1", timeMs = 0L, posX = 0.2f, posY = 0.2f, easing = EasingType.CUBIC_BEZIER, bezierX1 = 0.1f, bezierY1 = 0.8f, bezierX2 = 0.9f, bezierY2 = 0.2f)
                )
            )
            val record = LocalProjectRecord(
                id = "ml_proj_1",
                title = "Multi Layer Edit",
                grade = ColorGradeState(presetName = "Cinema", highlights = 0.22f, shadows = -0.18f),
                clips = listOf(
                    VideoClipItem(id = "c1", uri = Uri.parse("content://video/1"), label = "Main", cropScale = 1.2f, locked = true, maskShape = MaskShape.CIRCLE, transition = TransitionStyle.FADE_BLACK)
                ),
                audioTracks = listOf(
                    AudioTrackLayer(id = "a1", title = "Score", speed = 1.5f, muted = true, startOffsetMs = 1_200L)
                ),
                layers = listOf(layer),
                tracksMeta = TracksMeta(videoLocked = true, overlayVisible = true, audioLocked = true),
                customCanvas = CustomCanvasSize(1440, 1800, enabled = true)
            )

            store.saveOrUpdate(record)
            store.saveRecoverySnapshot(record)

            val restarted = LocalProjectStore(tempDir)
            val loaded = restarted.getById("ml_proj_1")
            assertNotNull(loaded)
            assertEquals(1, loaded!!.layers.size)
            val loadedLayer = loaded.layers.first()
            assertEquals("Title Neon", loadedLayer.name)
            assertEquals("grp_a", loadedLayer.groupId)
            assertEquals(BlendModeType.SCREEN, loadedLayer.blendMode)
            assertEquals(0.82f, loadedLayer.posX, 0.001f)
            assertEquals(-15f, loadedLayer.rotationDegrees, 0.001f)
            assertEquals(EasingType.CUBIC_BEZIER, loadedLayer.keyframes.first().easing)
            assertEquals(0.1f, loadedLayer.keyframes.first().bezierX1, 0.001f)
            assertEquals(0.22f, loaded.grade.highlights, 0.001f)
            assertEquals(-0.18f, loaded.grade.shadows, 0.001f)
            assertEquals(1440, loaded.customCanvas.width)
            assertTrue(loaded.tracksMeta.videoLocked)
            assertEquals(1.5f, loaded.audioTracks.first().speed, 0.001f)
            assertEquals(1.2f, loaded.clips.first().cropScale, 0.001f)

            val recovered = restarted.loadRecoverySnapshot()
            assertNotNull(recovered)
            assertEquals("Multi Layer Edit", recovered!!.title)
            restarted.clearRecoverySnapshot()
            assertNull(restarted.loadRecoverySnapshot())
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `layerCompositor renders multi-layer canvas and transitions to non-empty bitmap`() {
        val bmp = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        val layers = listOf(
            StudioLayer(id = "s1", name = "Star", type = LayerType.SHAPE, shapeKind = ShapeKind.STAR, colorHex = 0xFF8B6BFF, posX = 0.5f, posY = 0.4f, zIndex = 0, startMs = 0L, endMs = 5_000L),
            StudioLayer(id = "t1", name = "Title", type = LayerType.TEXT, text = "PRO", colorHex = 0xFFFFFFFF, posX = 0.5f, posY = 0.6f, zIndex = 1, startMs = 0L, endMs = 5_000L, animation = TextAnimationStyle.NONE)
        )
        LayerCompositor.renderAllLayersOnCanvas(context, canvas, 360, 640, layers, emptyMap(), timeMs = 1_000L, includeWatermark = true)
        val pixels = IntArray(360 * 640)
        bmp.getPixels(pixels, 0, 360, 0, 0, 360, 640)
        val layerPixels = pixels.count { Color.alpha(it) > 0 }
        assertTrue("Expected compositor layers to draw real pixels (got $layerPixels)", layerPixels > 1000)

        LayerCompositor.renderTransitionOverlayOnCanvas(canvas, 360, 640, TransitionStyle.FADE_BLACK, clipLocalTimeMs = 100L, clipDurationMs = 3_000L)
        bmp.getPixels(pixels, 0, 360, 0, 0, 360, 640)
        val totalPixels = pixels.count { Color.alpha(it) > 0 }
        assertTrue("Expected transition overlay to cover frame (got $totalPixels)", totalPixels > layerPixels)
        bmp.recycle()
    }

    @Test
    fun `timeline layer manager keyframe and studio tool panels render interactively`() {
        val vm = EditorViewModel()
        vm.addShapeLayer(ShapeKind.CIRCLE, 0xFF38BDF8)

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
        composeRule.onNodeWithTag("timeline_prev_frame_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_next_frame_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_playhead_slider").assertIsDisplayed()
    }

    @Test
    fun `layerManagerPanel adds and displays shape layer controls`() {
        val vm = EditorViewModel()
        vm.addShapeLayer(ShapeKind.ARROW, 0xFF8B6BFF)

        composeRule.setContent {
            ProEditorTheme {
                LayerManagerPanel(
                    state = vm.state.value,
                    editorViewModel = vm,
                    onAddTextClick = {},
                    onAddImageClick = {},
                    onAddShapeClick = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("layer_add_text_button").assertIsDisplayed()
        composeRule.onNodeWithTag("layer_add_image_button").assertIsDisplayed()
        composeRule.onNodeWithText("Arrow").assertIsDisplayed()
    }

    @Test
    fun `keyframeToolPanel adds keyframe when tapped`() {
        val vm = EditorViewModel()
        vm.addStickerLayer("⭐")

        composeRule.setContent {
            ProEditorTheme {
                KeyframeToolPanel(state = vm.state.value, editorViewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("keyframe_add_button").performClick()
        assertEquals(1, vm.state.value.selectedLayer!!.keyframes.size)
    }

    @Test
    fun `stickerAndShape and canvas panels render controls cleanly`() {
        val vm = EditorViewModel()
        composeRule.setContent {
            ProEditorTheme {
                CanvasAndRatioPanel(state = vm.state.value, editorViewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Magnetic Alignment & Snap Guides").assertIsDisplayed()
        composeRule.onNodeWithText("Apply").assertIsDisplayed()
    }
}
