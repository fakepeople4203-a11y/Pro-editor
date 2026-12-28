package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.example.data.CustomTransformPreset
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.data.ProjectXmlCodec
import com.example.data.StudioPresetStore
import com.example.engine.AdvancedEffectsGlEffect
import com.example.engine.MaskRenderer
import com.example.engine.MotionTrackerEngine
import com.example.engine.SpeedRampEngine
import com.example.model.ColorGradeState
import com.example.model.ExportSettings
import com.example.model.LayerType
import com.example.model.MaskItem
import com.example.model.MaskKeyframe
import com.example.model.MaskType
import com.example.model.MotionTrackData
import com.example.model.MotionTrackPoint
import com.example.model.SpeedRampPoint
import com.example.model.StudioLayer
import com.example.model.VideoClipItem
import com.example.model.VideoEffectItem
import com.example.model.VideoEffectType
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase6AdvancedFeaturesRobolectricTest {

    @Test
    fun speedRampEngine_smoothstepAndDurationIntegration() {
        val ramp = listOf(
            SpeedRampPoint(0f, 2f),
            SpeedRampPoint(0.5f, 0.5f),
            SpeedRampPoint(1f, 2f)
        )
        assertEquals(2f, SpeedRampEngine.sampleSpeedAtProgress(0f, 1f, ramp), 0.01f)
        assertEquals(0.5f, SpeedRampEngine.sampleSpeedAtProgress(0.5f, 1f, ramp), 0.01f)
        assertEquals(2f, SpeedRampEngine.sampleSpeedAtProgress(1f, 1f, ramp), 0.01f)

        // Smoothstep midpoint between 2.0 and 0.5 is 1.25
        assertEquals(1.25f, SpeedRampEngine.sampleSpeedAtProgress(0.25f, 1f, ramp), 0.05f)

        val rawDur = 10_000L
        val fastDur = SpeedRampEngine.computeOutputDurationMs(rawDur, 2f, emptyList())
        assertEquals(5_000L, fastDur)

        val rampDur = SpeedRampEngine.computeOutputDurationMs(rawDur, 1f, ramp)
        // Average slow-down around 0.5x makes output noticeably longer than 2x constant
        assertTrue("Expected rampDur ($rampDur) > 8500ms", rampDur > 8_500L)

        val clip = VideoClipItem(
            uri = Uri.parse("content://test/video.mp4"),
            label = "RampClip",
            originalDurationMs = rawDur,
            trimStartMs = 0L,
            trimEndMs = rawDur,
            speed = 1f,
            speedRamp = SpeedRampEngine.presetPoints("Hero Slow-Mo")
        )
        assertEquals(
            SpeedRampEngine.computeOutputDurationMs(rawDur, 1f, clip.speedRamp),
            clip.trimmedDurationMs
        )
    }

    @Test
    fun maskRenderer_keyframeInterpolationAndCanvasMasking() {
        val animatedMask = MaskItem(
            type = MaskType.RECTANGLE,
            centerX = 0.2f,
            centerY = 0.5f,
            width = 0.4f,
            height = 0.4f,
            opacity = 1f,
            inverted = false,
            feather = 0f,
            keyframes = listOf(
                MaskKeyframe(timeMs = 0L, centerX = 0.2f, centerY = 0.5f, width = 0.4f, height = 0.4f, opacity = 1f),
                MaskKeyframe(timeMs = 1000L, centerX = 0.8f, centerY = 0.5f, width = 0.6f, height = 0.4f, opacity = 0.5f)
            )
        )
        val mid = MaskRenderer.evaluateMaskAt(animatedMask, 500L)
        assertEquals(0.5f, mid.centerX, 0.01f)
        assertEquals(0.5f, mid.width, 0.01f)
        assertEquals(0.75f, mid.opacity, 0.01f)

        // Native Canvas DST_IN mask test: solid red layer masked by centered rectangle
        val bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val save = canvas.saveLayer(0f, 0f, 100f, 100f, null)
        canvas.drawColor(Color.RED)
        MaskRenderer.applyMasksToCanvasLayer(
            canvas = canvas,
            masks = listOf(
                MaskItem(
                    type = MaskType.RECTANGLE,
                    centerX = 0.5f,
                    centerY = 0.5f,
                    width = 0.4f,
                    height = 0.4f,
                    feather = 0f,
                    opacity = 1f,
                    inverted = false
                )
            ),
            bounds = RectF(0f, 0f, 100f, 100f),
            timeMs = 0L
        )
        canvas.restoreToCount(save)

        assertTrue("Center pixel should remain opaque", Color.alpha(bmp.getPixel(50, 50)) > 200)
        assertTrue("Corner pixel should be masked out", Color.alpha(bmp.getPixel(5, 5)) < 20)
        bmp.recycle()

        // Inverted mask (DST_OUT): center becomes transparent, corner remains opaque
        val invBmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val invCanvas = Canvas(invBmp)
        val invSave = invCanvas.saveLayer(0f, 0f, 100f, 100f, null)
        invCanvas.drawColor(Color.BLUE)
        MaskRenderer.applyMasksToCanvasLayer(
            canvas = invCanvas,
            masks = listOf(
                MaskItem(
                    type = MaskType.ELLIPSE,
                    centerX = 0.5f,
                    centerY = 0.5f,
                    width = 0.4f,
                    height = 0.4f,
                    feather = 0f,
                    opacity = 1f,
                    inverted = true
                )
            ),
            bounds = RectF(0f, 0f, 100f, 100f),
            timeMs = 0L
        )
        invCanvas.restoreToCount(invSave)
        assertTrue("Inverted center should be cut out", Color.alpha(invBmp.getPixel(50, 50)) < 20)
        assertTrue("Inverted corner should remain opaque", Color.alpha(invBmp.getPixel(5, 5)) > 200)
        invBmp.recycle()

        // Freehand mask builds valid non-empty path
        val freehand = MaskItem(
            type = MaskType.FREEHAND,
            points = listOf(0.2f to 0.2f, 0.8f to 0.2f, 0.5f to 0.8f)
        )
        val fhPath = MaskRenderer.buildMaskPath(freehand, MaskRenderer.evaluateMaskAt(freehand, 0L), RectF(0f, 0f, 100f, 100f))
        assertFalse(fhPath.isEmpty)
    }

    @Test
    fun motionTrackerEngine_tracksShiftedPatchAndDetectsOcclusion() {
        val w = 80
        val h = 60
        fun makeFrame(objX: Int, objY: Int, occluded: Boolean = false): IntArray {
            val luma = IntArray(w * h) { if (occluded) 240 else 20 }
            if (!occluded) {
                for (dy in -5..5) {
                    for (dx in -5..5) {
                        val px = objX + dx
                        val py = objY + dy
                        if (px in 0 until w && py in 0 until h) {
                            luma[py * w + px] = if (abs(dx) <= 2 && abs(dy) <= 2) 250 else 160
                        }
                    }
                }
            }
            return luma
        }

        val frame0 = makeFrame(30, 30)
        val template = MotionTrackerEngine.extractLumaPatch(frame0, w, h, 30, 30, 6)

        // Object shifts (+7, -4)
        val frame1 = makeFrame(37, 26)
        val (bx, by, conf) = MotionTrackerEngine.matchTemplateSad(frame1, w, h, template, 6, 30, 30, 16)
        assertTrue("Expected X near 37, got $bx", abs(bx - 37) <= 1)
        assertTrue("Expected Y near 26, got $by", abs(by - 26) <= 1)
        assertTrue("Expected high confidence (>0.95), got $conf", conf > 0.95f)

        // Occluded bright frame drops confidence below loss threshold (0.72)
        val frameOccluded = makeFrame(37, 26, occluded = true)
        val (_, _, occConf) = MotionTrackerEngine.matchTemplateSad(frameOccluded, w, h, template, 6, bx, by, 16)
        assertTrue("Expected occlusion confidence < 0.72, got $occConf", occConf < 0.72f)

        // Conversion to LayerKeyframe skips lost points when >= 2 valid points exist
        val track = MotionTrackData(
            sourceClipId = "clip_1",
            targetX = 0.4f,
            targetY = 0.5f,
            points = listOf(
                MotionTrackPoint(0L, 0.37f, 0.50f, 1.0f, false),
                MotionTrackPoint(180L, 0.37f, 0.50f, 0.20f, true),
                MotionTrackPoint(360L, 0.46f, 0.43f, 0.99f, false)
            )
        )
        val kfs = MotionTrackerEngine.toLayerKeyframes(track, baseScale = 1.4f, baseRotation = 12f, baseOpacity = 0.9f)
        assertEquals(2, kfs.size)
        assertEquals(0.46f, kfs[1].posX, 0.001f)
        assertEquals(1.4f, kfs[0].scale, 0.001f)
    }

    @Test
    fun advancedEffectsGlEffect_aggregatesStackAndDetectsNoOp() {
        val noOp = AdvancedEffectsGlEffect(emptyList(), vibrance = 0f, gamma = 1f, globalBlurRadius = 0f)
        assertTrue(noOp.isNoOp(1080, 1920))

        val fx = AdvancedEffectsGlEffect(
            effects = listOf(
                VideoEffectItem(type = VideoEffectType.GAUSSIAN_BLUR, intensity = 0.4f, enabled = true, order = 0),
                VideoEffectItem(type = VideoEffectType.SHARPEN, intensity = 0.6f, enabled = false, order = 1),
                VideoEffectItem(type = VideoEffectType.GLOW, intensity = 0.5f, enabled = true, order = 2),
                VideoEffectItem(type = VideoEffectType.VIBRANCE, intensity = 0.5f, enabled = true, order = 3)
            ),
            vibrance = 0.2f,
            gamma = 1.3f
        )
        assertFalse(fx.isNoOp(1080, 1920))
        assertEquals(0.4f, fx.gaussianBlurStrength, 0.01f)
        assertEquals(0f, fx.sharpenStrength, 0.01f) // disabled
        assertEquals(0.5f, fx.glowStrength, 0.01f)
        assertEquals(0.6f, fx.effectiveVibrance, 0.01f)
        assertEquals(1.3f, fx.effectiveGamma, 0.01f)
    }

    @Test
    fun studioPresetStore_fullCrudPersistsAcrossReload() = runBlocking<Unit> {
        val tempDir: File = createTempDirectory("phase6_presets").toFile()
        val store1 = StudioPresetStore(tempDir)
        val cPreset = store1.saveColorPreset(
            "Cinema Teal",
            ColorGradeState(vibrance = 0.45f, gamma = 1.25f, redGain = 1.15f)
        )
        val fPreset = store1.saveEffectPreset(
            "Dream Glow",
            listOf(
                VideoEffectItem(type = VideoEffectType.GLOW, intensity = 0.6f, order = 0),
                VideoEffectItem(type = VideoEffectType.VIGNETTE, intensity = 0.35f, order = 1)
            )
        )
        val tPreset = store1.saveTransformPreset(
            CustomTransformPreset(name = "Corner PiP", posX = 0.82f, posY = 0.22f, scale = 0.4f, flipHorizontal = true)
        )

        assertTrue(store1.updateColorPreset(cPreset.id, "Cinema Teal v2"))
        assertTrue(store1.renameEffectPreset(fPreset.id, "Dream Glow Pro"))
        assertTrue(store1.renameTransformPreset(tPreset.id, "Top-Right PiP"))

        val reloaded = StudioPresetStore(tempDir)
        assertEquals("Cinema Teal v2", reloaded.colorPresets.value.first().name)
        assertEquals(0.45f, reloaded.colorPresets.value.first().grade.vibrance, 0.01f)
        assertEquals(1.25f, reloaded.colorPresets.value.first().grade.gamma, 0.01f)
        assertEquals("Dream Glow Pro", reloaded.effectPresets.value.first().name)
        assertEquals(2, reloaded.effectPresets.value.first().effects.size)
        assertEquals("Top-Right PiP", reloaded.transformPresets.value.first().name)
        assertTrue(reloaded.transformPresets.value.first().flipHorizontal)

        assertTrue(reloaded.deleteColorPreset(cPreset.id))
        assertTrue(reloaded.deleteEffectPreset(fPreset.id))
        assertTrue(reloaded.deleteTransformPreset(tPreset.id))

        val emptyAgain = StudioPresetStore(tempDir)
        assertTrue(emptyAgain.colorPresets.value.isEmpty())
        assertTrue(emptyAgain.effectPresets.value.isEmpty())
        assertTrue(emptyAgain.transformPresets.value.isEmpty())
        tempDir.deleteRecursively()
    }

    @Test
    fun persistence_jsonAndXmlRoundTripAllPhase6Fields() = runBlocking<Unit> {
        val tempDir = createTempDirectory("phase6_roundtrip").toFile()
        val store = LocalProjectStore(tempDir)

        val clipMask = MaskItem(
            id = "cm1",
            type = MaskType.FREEHAND,
            feather = 0.12f,
            opacity = 0.85f,
            inverted = true,
            points = listOf(0.1f to 0.2f, 0.9f to 0.2f, 0.5f to 0.9f),
            keyframes = listOf(MaskKeyframe(id = "mk1", timeMs = 500L, centerX = 0.4f, centerY = 0.6f, width = 0.5f, height = 0.4f, opacity = 0.8f))
        )
        val layerMask = MaskItem(
            id = "lm1",
            type = MaskType.ELLIPSE,
            centerX = 0.5f,
            centerY = 0.5f,
            width = 0.7f,
            height = 0.5f
        )
        val clip = VideoClipItem(
            id = "clip_p6",
            uri = Uri.parse("content://media/video/6"),
            label = "Phase 6 Hero",
            originalDurationMs = 12_000L,
            trimStartMs = 0L,
            trimEndMs = 12_000L,
            masks = listOf(clipMask),
            speedRamp = listOf(SpeedRampPoint(0f, 2f), SpeedRampPoint(0.5f, 0.5f), SpeedRampPoint(1f, 2f)),
            effects = listOf(
                VideoEffectItem(id = "fx1", type = VideoEffectType.MOTION_BLUR, intensity = 0.35f, enabled = true, order = 0),
                VideoEffectItem(id = "fx2", type = VideoEffectType.COLOR_WASH, intensity = 0.55f, enabled = true, order = 1, paramHex = 0xFF38BDF8)
            ),
            motionTrack = MotionTrackData(
                id = "mt1",
                sourceClipId = "clip_p6",
                targetX = 0.5f,
                targetY = 0.45f,
                points = listOf(
                    MotionTrackPoint(0L, 0.5f, 0.45f, 1f, false),
                    MotionTrackPoint(180L, 0.55f, 0.42f, 0.92f, false)
                )
            )
        )
        val layer = StudioLayer(
            id = "layer_p6",
            name = "Tracked Title",
            type = LayerType.TEXT,
            text = "PRO",
            masks = listOf(layerMask)
        )
        val record = LocalProjectRecord(
            id = "proj_p6",
            title = "Phase 6 Full Project",
            clips = listOf(clip),
            layers = listOf(layer),
            grade = ColorGradeState(presetName = "P6 Grade", vibrance = 0.32f, gamma = 1.18f),
            exportSettings = ExportSettings(
                resolutionHeight = 1080,
                fps = 60,
                videoCodec = "H265",
                videoBitrateMbps = 18,
                audioBitrateKbps = 192
            )
        )

        // JSON persistence round-trip
        store.saveOrUpdate(record)
        val jsonLoaded = LocalProjectStore(tempDir).getById("proj_p6")
        assertNotNull(jsonLoaded)
        assertEquals(0.32f, jsonLoaded!!.grade.vibrance, 0.01f)
        assertEquals(1.18f, jsonLoaded.grade.gamma, 0.01f)
        assertEquals("H265", jsonLoaded.exportSettings.videoCodec)
        assertEquals(18, jsonLoaded.exportSettings.videoBitrateMbps)
        assertEquals(192, jsonLoaded.exportSettings.audioBitrateKbps)
        assertEquals(3, jsonLoaded.clips.first().speedRamp.size)
        assertEquals(2, jsonLoaded.clips.first().effects.size)
        assertEquals(MaskType.FREEHAND, jsonLoaded.clips.first().masks.first().type)
        assertEquals(3, jsonLoaded.clips.first().masks.first().points.size)
        assertEquals(1, jsonLoaded.clips.first().masks.first().keyframes.size)
        assertEquals(2, jsonLoaded.clips.first().motionTrack!!.points.size)
        assertEquals(MaskType.ELLIPSE, jsonLoaded.layers.first().masks.first().type)

        // XML export/import round-trip
        val xml = ProjectXmlCodec.exportToXml(record)
        val xmlRes = ProjectXmlCodec.importFromXml(xml)
        assertTrue("XML import failed: ${xmlRes.exceptionOrNull()}", xmlRes.isSuccess)
        val xmlLoaded = xmlRes.getOrThrow()
        assertEquals(0.32f, xmlLoaded.grade.vibrance, 0.01f)
        assertEquals(1.18f, xmlLoaded.grade.gamma, 0.01f)
        assertEquals("H265", xmlLoaded.exportSettings.videoCodec)
        assertEquals(18, xmlLoaded.exportSettings.videoBitrateMbps)
        assertEquals(192, xmlLoaded.exportSettings.audioBitrateKbps)
        assertEquals(3, xmlLoaded.clips.first().speedRamp.size)
        assertEquals(2, xmlLoaded.clips.first().effects.size)
        assertEquals(3, xmlLoaded.clips.first().masks.first().points.size)
        assertTrue(xmlLoaded.clips.first().masks.first().inverted)
        assertEquals(1, xmlLoaded.clips.first().masks.first().keyframes.size)
        assertEquals(2, xmlLoaded.clips.first().motionTrack!!.points.size)
        assertEquals(MaskType.ELLIPSE, xmlLoaded.layers.first().masks.first().type)

        tempDir.deleteRecursively()
    }

    @Test
    fun editorViewModel_effectStackReorderAndMaskUndoRedo() {
        val vm = EditorViewModel()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val rec = LocalProjectRecord(
            id = "vm_p6",
            clips = listOf(
                VideoClipItem(
                    id = "c1",
                    uri = Uri.parse("content://test/clip.mp4"),
                    label = "Main Clip"
                )
            ),
            layers = listOf(StudioLayer(id = "l1", name = "Title", type = LayerType.TEXT, text = "Hello"))
        )
        vm.loadLocalProject(ctx, rec)

        vm.addEffectToSelectedClip(VideoEffectType.GAUSSIAN_BLUR, 0.4f)
        vm.addEffectToSelectedClip(VideoEffectType.VIGNETTE, 0.7f)
        assertEquals(2, vm.state.value.selectedClip!!.effects.size)

        val secondId = vm.state.value.selectedClip!!.effects.sortedBy { it.order }[1].id
        vm.moveClipEffectOrder(secondId, moveUp = true)
        assertEquals(VideoEffectType.VIGNETTE, vm.state.value.selectedClip!!.effects.sortedBy { it.order }.first().type)

        vm.updateClipEffect(secondId, enabled = false, intensity = 0.25f)
        val toggled = vm.state.value.selectedClip!!.effects.first { it.id == secondId }
        assertFalse(toggled.enabled)
        assertEquals(0.25f, toggled.intensity, 0.01f)

        // Mask CRUD + Undo/Redo
        vm.addMaskToSelectedTarget(MaskType.RECTANGLE, isClip = false)
        assertEquals(1, vm.state.value.selectedLayer!!.masks.size)
        vm.undo()
        assertEquals(0, vm.state.value.selectedLayer!!.masks.size)
        vm.redo()
        assertEquals(1, vm.state.value.selectedLayer!!.masks.size)
    }
}
