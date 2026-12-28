package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.net.Uri
import androidx.media3.transformer.ExportException
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectStore
import com.example.data.ProjectXmlCodec
import com.example.engine.ClipThumbnailCache
import com.example.engine.VideoCompositorEngine
import com.example.engine.VideoExportEngine
import com.example.model.AudioTrackLayer
import com.example.model.EasingType
import com.example.model.LayerKeyframe
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4StabilityOptimizationRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ClipThumbnailCache.clear()
    }

    @Test
    fun `totalDurationMs does not double-count overlapping V1 and V2 clips`() {
        val v1 = VideoClipItem(
            id = "v1_main",
            uri = Uri.parse("content://media/video/101"),
            label = "Base Track",
            originalDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L,
            startOffsetMs = 0L,
            trackIndex = 0
        )
        val v2 = VideoClipItem(
            id = "v2_overlay",
            uri = Uri.parse("content://media/video/102"),
            label = "Overlay Track",
            originalDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L,
            startOffsetMs = 0L,
            trackIndex = 1
        )

        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(clips = listOf(v1, v2)))

        // Overlapping 10s V1 + 10s V2 must report 10s total timeline duration, NOT 20s
        assertEquals(10_000L, vm.state.value.totalDurationMs)

        // Extending V2 past V1 by 2.5s yields 12.5s
        vm.moveVideoClipTiming(v2.id, deltaMs = 2_500L, targetTrackIndex = 1, snapEnabled = false)
        assertEquals(12_500L, vm.state.value.totalDurationMs)

        // Verify compositor plan matches timeline duration
        val plan = VideoCompositorEngine.buildCompositorPlan(vm.state.value.clips)
        assertEquals(12_500L, plan.totalDurationMs)
        assertTrue(plan.isDualTrack)
        assertTrue(plan.hasSimultaneousOverlap)
    }

    @Test
    fun `ClipThumbnailCache handles trimMemory and clear safely`() {
        assertEquals(0, ClipThumbnailCache.size())
        ClipThumbnailCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
        assertEquals(0, ClipThumbnailCache.size())
        ClipThumbnailCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        assertEquals(0, ClipThumbnailCache.size())
        ClipThumbnailCache.clear()
        assertEquals(0, ClipThumbnailCache.size())
    }

    @Test
    fun `resolveOverlayWidthCap enforces safe bounds for 4GB RAM targets`() {
        val cap1080 = VideoExportEngine.resolveOverlayWidthCap(context, 1080)
        assertTrue("Expected cap <= 1080, got $cap1080", cap1080 <= 1080)
        assertTrue("Expected cap >= 360, got $cap1080", cap1080 >= 360)

        val cap4k = VideoExportEngine.resolveOverlayWidthCap(context, 3840)
        assertTrue("Expected 4K overlay cap <= 1080, got $cap4k", cap4k <= 1080)

        val capSmall = VideoExportEngine.resolveOverlayWidthCap(context, 200)
        assertEquals(360, capSmall)
    }

    @Test
    fun `mapExportErrorMessage produces clear diagnostics for Media3 error codes`() {
        val encMsg = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            "ERROR_CODE_ENCODER_INIT_FAILED",
            null
        )
        assertTrue(encMsg.contains("encoder", ignoreCase = true))
        assertTrue(encMsg.contains("720p", ignoreCase = true))

        val decMsg = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_DECODING_FAILED,
            "ERROR_CODE_DECODING_FAILED",
            null
        )
        assertTrue(decMsg.contains("decode", ignoreCase = true))

        val ioMsg = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
            "ERROR_CODE_IO_FILE_NOT_FOUND",
            null
        )
        assertTrue(ioMsg.contains("read", ignoreCase = true) || ioMsg.contains("moved", ignoreCase = true))

        val muxMsg = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_MUXING_FAILED,
            "ERROR_CODE_MUXING_FAILED",
            null
        )
        assertTrue(muxMsg.contains("muxing", ignoreCase = true))

        val fallback = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_UNSPECIFIED,
            "ERROR_CODE_UNSPECIFIED",
            "Custom codec failure"
        )
        assertEquals("Custom codec failure", fallback)

        val defaultFallback = VideoExportEngine.mapExportErrorMessage(
            ExportException.ERROR_CODE_UNSPECIFIED,
            "ERROR_CODE_UNSPECIFIED",
            null
        )
        assertTrue(defaultFallback.contains("ERROR_CODE_UNSPECIFIED"))
    }

    @Test
    fun `LocalProjectStore recovery snapshot round-trips and clears cleanly`() = runBlocking {
        val store = LocalProjectStore(context)
        store.clearRecoverySnapshot()
        assertNull(store.loadRecoverySnapshot())

        val vm = EditorViewModel()
        val v1 = VideoClipItem(
            id = "rec_v1",
            uri = Uri.parse("content://media/video/301"),
            label = "Recovery Base",
            originalDurationMs = 8_000L,
            trimStartMs = 500L,
            trimEndMs = 6_500L,
            startOffsetMs = 0L,
            trackIndex = 0,
            chromaKeyEnabled = true,
            chromaKeySimilarity = 0.42f
        )
        val v2 = VideoClipItem(
            id = "rec_v2",
            uri = Uri.parse("content://media/video/302"),
            label = "Recovery PiP",
            originalDurationMs = 5_000L,
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            startOffsetMs = 1_000L,
            trackIndex = 1,
            posX = 0.72f,
            posY = 0.28f,
            cropScale = 0.55f,
            opacity = 0.85f
        )
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(title = "Crash Test", clips = listOf(v1, v2)))
        assertTrue(vm.hasEditableContent())

        val snapshot = vm.buildLocalProjectRecord()
        store.saveRecoverySnapshot(snapshot)

        val restored = store.loadRecoverySnapshot()
        assertNotNull(restored)
        assertEquals("Crash Test", restored!!.title)
        assertEquals(2, restored.clips.size)
        val restoredV1 = restored.clips.first { it.id == "rec_v1" }
        val restoredV2 = restored.clips.first { it.id == "rec_v2" }
        assertTrue(restoredV1.chromaKeyEnabled)
        assertEquals(0.42f, restoredV1.chromaKeySimilarity, 0.001f)
        assertEquals(0.72f, restoredV2.posX, 0.001f)
        assertEquals(0.28f, restoredV2.posY, 0.001f)
        assertEquals(0.55f, restoredV2.cropScale, 0.001f)
        assertEquals(0.85f, restoredV2.opacity, 0.001f)

        store.clearRecoverySnapshot()
        assertNull(store.loadRecoverySnapshot())
    }

    @Test
    fun `Phase 1-4 regression edits, keyframes, XML round-trip, and undo-redo stay consistent`() {
        val v1 = VideoClipItem(
            id = "reg_v1",
            uri = Uri.parse("content://media/video/401"),
            label = "Main Clip",
            originalDurationMs = 9_000L,
            trimEndMs = 9_000L,
            startOffsetMs = 0L,
            trackIndex = 0,
            transition = TransitionStyle.CROSS_DISSOLVE
        )
        val v2 = VideoClipItem(
            id = "reg_v2",
            uri = Uri.parse("content://media/video/402"),
            label = "Overlay Clip",
            originalDurationMs = 6_000L,
            trimEndMs = 6_000L,
            startOffsetMs = 1_500L,
            trackIndex = 1,
            posX = 0.65f,
            posY = 0.35f,
            cropScale = 0.6f,
            opacity = 0.8f,
            rotationDegrees = 12,
            chromaKeyEnabled = true
        )
        val textLayer = StudioLayer(
            id = "reg_txt",
            name = "Title",
            type = LayerType.TEXT,
            text = "Phase 4 OK",
            startMs = 500L,
            endMs = 5_500L,
            zIndex = 20,
            keyframes = listOf(
                LayerKeyframe(timeMs = 500L, posX = 0.2f, posY = 0.5f, scale = 0.8f, opacity = 0.2f, easing = EasingType.EASE_IN_OUT),
                LayerKeyframe(timeMs = 3_000L, posX = 0.5f, posY = 0.5f, scale = 1.2f, opacity = 1f, easing = EasingType.EASE_IN_OUT)
            )
        )
        val audio = AudioTrackLayer(
            id = "reg_aud",
            title = "BG Score",
            uri = Uri.parse("content://media/audio/403"),
            durationMs = 8_000L,
            trimStartMs = 0L,
            trimEndMs = 8_000L,
            startOffsetMs = 500L,
            volume = 0.75f
        )

        val vm = EditorViewModel()
        vm.loadLocalProject(
            context,
            vm.buildLocalProjectRecord().copy(
                title = "Regression Project",
                clips = listOf(v1, v2),
                layers = listOf(textLayer),
                audioTracks = listOf(audio)
            )
        )

        // Trim V1 and verify duration updates, then split at playhead
        vm.trimVideoClipEdge(v1.id, newTrimStartMs = 1_000L, newTrimEndMs = 8_000L, anchorRightEdge = false, snapEnabled = false)
        vm.seekPlayheadTo(3_500L)
        vm.selectClip(v1.id)
        vm.splitSelectedClipAtPlayheadOrMidpoint()
        assertEquals(3, vm.state.value.clips.size)

        // Undo split restores 2 clips; redo re-applies split
        assertTrue(vm.state.value.canUndo)
        vm.undo(context)
        assertEquals(2, vm.state.value.clips.size)
        assertTrue(vm.state.value.canRedo)
        vm.redo(context)
        assertEquals(3, vm.state.value.clips.size)

        // Export & re-import XML and ensure V2 transforms, chroma key, keyframes, and audio survive
        val xml = vm.exportProjectXml()
        val parsed = ProjectXmlCodec.importFromXml(xml).getOrThrow()
        assertEquals("Regression Project", parsed.title)
        assertEquals(3, parsed.clips.size)
        val parsedV2 = parsed.clips.first { it.id == "reg_v2" }
        assertEquals(0.65f, parsedV2.posX, 0.001f)
        assertEquals(0.35f, parsedV2.posY, 0.001f)
        assertEquals(0.6f, parsedV2.cropScale, 0.001f)
        assertEquals(0.8f, parsedV2.opacity, 0.001f)
        assertEquals(12, parsedV2.rotationDegrees)
        assertTrue(parsedV2.chromaKeyEnabled)

        val parsedLayer = parsed.layers.first { it.id == "reg_txt" }
        assertEquals(2, parsedLayer.keyframes.size)
        assertEquals(20, parsedLayer.zIndex)

        val parsedAudio = parsed.audioTracks.first { it.id == "reg_aud" }
        assertEquals(500L, parsedAudio.startOffsetMs)
        assertEquals(0.75f, parsedAudio.volume, 0.001f)
    }
}
