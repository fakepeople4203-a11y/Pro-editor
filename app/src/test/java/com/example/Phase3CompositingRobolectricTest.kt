package com.example

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.Size
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectStore
import com.example.data.ProjectXmlCodec
import com.example.engine.VideoCompositorEngine
import com.example.model.AudioTrackLayer
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TransitionStyle
import com.example.model.VideoClipItem
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Phase3CompositingRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `V1-only plan schedules base sequence with gaps and playhead lookups`() {
        val v1a = VideoClipItem(
            id = "v1a",
            uri = Uri.parse("content://media/video/1"),
            label = "Base A",
            originalDurationMs = 5_000L,
            trimEndMs = 3_000L,
            startOffsetMs = 1_000L,
            trackIndex = 0
        )
        val v1b = VideoClipItem(
            id = "v1b",
            uri = Uri.parse("content://media/video/2"),
            label = "Base B",
            originalDurationMs = 5_000L,
            trimEndMs = 2_000L,
            startOffsetMs = 6_000L,
            trackIndex = 0
        )

        val plan = VideoCompositorEngine.buildCompositorPlan(listOf(v1b, v1a))
        assertEquals(0, plan.v1SequenceIndex)
        assertEquals(-1, plan.v2SequenceIndex)
        assertFalse(plan.isDualTrack)
        assertFalse(plan.hasSimultaneousOverlap)
        assertEquals(1_000L, plan.v1Segments[0].gapMs)
        assertEquals(2_000L, plan.v1Segments[1].gapMs)
        assertEquals(8_000L, plan.totalDurationMs)

        // Check active clip lookups across lead-in gap, clip A, inter-clip gap, clip B
        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(clips = listOf(v1a, v1b)))
        vm.seekPlayheadTo(500L)
        assertNull(vm.state.value.activeV1ClipAtPlayhead)
        assertNull(vm.state.value.activeV2ClipAtPlayhead)
        vm.seekPlayheadTo(2_000L)
        assertEquals("v1a", vm.state.value.activeV1ClipAtPlayhead?.id)
        vm.seekPlayheadTo(4_500L)
        assertNull(vm.state.value.activeV1ClipAtPlayhead)
        vm.seekPlayheadTo(6_500L)
        assertEquals("v1b", vm.state.value.activeV1ClipAtPlayhead?.id)
    }

    @Test
    fun `V2-only plan assigns V2 to sequence zero and preserves transform settings`() {
        val v2 = VideoClipItem(
            id = "v2_only",
            uri = Uri.parse("content://media/video/20"),
            label = "Overlay Only",
            originalDurationMs = 6_000L,
            trimEndMs = 4_000L,
            startOffsetMs = 500L,
            trackIndex = 1,
            posX = 0.75f,
            posY = 0.25f,
            cropScale = 0.6f,
            rotationDegrees = 15,
            opacity = 0.7f
        )

        val plan = VideoCompositorEngine.buildCompositorPlan(listOf(v2))
        assertEquals(-1, plan.v1SequenceIndex)
        assertEquals(0, plan.v2SequenceIndex)
        assertFalse(plan.isDualTrack)
        assertEquals(1, plan.videoSequenceCount)
        assertEquals(500L, plan.v2Segments.first().gapMs)

        val compositor = VideoCompositorEngine.createVideoCompositorSettings(plan, 1080, 1920)
        assertEquals(Size(1080, 1920), compositor.getOutputSize(listOf(Size(640, 360))))

        // Gap frame at 200ms must be fully transparent
        val gapOverlay = compositor.getOverlaySettings(0, 200_000L)
        assertEquals(0f, gapOverlay.alphaScale, 0.001f)

        // Active frame at 1,500ms applies exact transform & opacity
        val activeOverlay = compositor.getOverlaySettings(0, 1_500_000L)
        assertEquals(0.7f, activeOverlay.alphaScale, 0.001f)
        assertEquals(0.5f, activeOverlay.backgroundFrameAnchor.first, 0.001f)   // 0.75*2 - 1
        assertEquals(0.5f, activeOverlay.backgroundFrameAnchor.second, 0.001f)  // 1 - 0.25*2
        assertEquals(0.6f, activeOverlay.scale.first, 0.001f)
        assertEquals(-15f, activeOverlay.rotationDegrees, 0.001f)               // CCW flip

        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(clips = listOf(v2)))
        vm.seekPlayheadTo(1_000L)
        assertNull(vm.state.value.activeV1ClipAtPlayhead)
        assertEquals("v2_only", vm.state.value.activeV2ClipAtPlayhead?.id)
    }

    @Test
    fun `overlapping V1 and V2 clips build genuine dual-track compositor plan with gaps and priority`() {
        val v1 = VideoClipItem(
            id = "base_v1",
            uri = Uri.parse("content://media/video/101"),
            label = "Base",
            originalDurationMs = 10_000L,
            trimEndMs = 8_000L,
            startOffsetMs = 0L,
            trackIndex = 0,
            transition = TransitionStyle.FADE_BLACK
        )
        val v2 = VideoClipItem(
            id = "pip_v2",
            uri = Uri.parse("content://media/video/202"),
            label = "PiP",
            originalDurationMs = 6_000L,
            trimEndMs = 4_000L,
            startOffsetMs = 2_000L,
            trackIndex = 1,
            posX = 0.8f,
            posY = 0.8f,
            cropScale = 0.45f,
            rotationDegrees = -10,
            opacity = 0.85f,
            transition = TransitionStyle.GLITCH_FLASH
        )
        val layer = StudioLayer(
            id = "txt_1",
            name = "Title",
            type = LayerType.TEXT,
            startMs = 1_000L,
            endMs = 9_500L,
            zIndex = 3
        )
        val audio = AudioTrackLayer(
            id = "aud_1",
            title = "Score",
            uri = Uri.parse("content://media/audio/1"),
            durationMs = 12_000L,
            trimEndMs = 10_000L,
            startOffsetMs = 500L
        )

        val plan = VideoCompositorEngine.buildCompositorPlan(listOf(v1, v2), listOf(layer), listOf(audio))
        assertTrue(plan.isDualTrack)
        assertTrue(plan.hasSimultaneousOverlap)
        assertEquals(0, plan.v1SequenceIndex)
        assertEquals(1, plan.v2SequenceIndex)
        assertEquals(10_500L, plan.totalDurationMs) // audio ends at 10,500ms

        val compositor = VideoCompositorEngine.createVideoCompositorSettings(plan, 1080, 1920)
        // At 1,000ms: V1 active, V2 in lead-in gap (transparent)
        assertEquals(1f, compositor.getOverlaySettings(0, 1_000_000L).alphaScale, 0.001f)
        assertEquals(0f, compositor.getOverlaySettings(1, 1_000_000L).alphaScale, 0.001f)
        // At 3,500ms: BOTH V1 and V2 active simultaneously!
        assertEquals(1f, compositor.getOverlaySettings(0, 3_500_000L).alphaScale, 0.001f)
        val v2Active = compositor.getOverlaySettings(1, 3_500_000L)
        assertEquals(0.85f, v2Active.alphaScale, 0.001f)
        assertEquals(0.6f, v2Active.backgroundFrameAnchor.first, 0.001f)
        assertEquals(-0.6f, v2Active.backgroundFrameAnchor.second, 0.001f)
        assertEquals(0.45f, v2Active.scale.first, 0.001f)
        assertEquals(10f, v2Active.rotationDegrees, 0.001f)
        // At 7,000ms: V1 active, V2 finished (transparent)
        assertEquals(1f, compositor.getOverlaySettings(0, 7_000_000L).alphaScale, 0.001f)
        assertEquals(0f, compositor.getOverlaySettings(1, 7_000_000L).alphaScale, 0.001f)

        // Transitions prioritize V2 over V1
        val windows = VideoCompositorEngine.collectTransitionWindows(plan)
        assertEquals(2, windows.size)
        assertEquals(1, windows[0].trackIndex)
        assertEquals(TransitionStyle.GLITCH_FLASH, windows[0].transition)

        // ViewModel simultaneously exposes BOTH active clips at 3,500ms
        val vm = EditorViewModel()
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(clips = listOf(v1, v2), layers = listOf(layer)))
        vm.seekPlayheadTo(3_500L)
        assertEquals("base_v1", vm.state.value.activeV1ClipAtPlayhead?.id)
        assertEquals("pip_v2", vm.state.value.activeV2ClipAtPlayhead?.id)
        assertEquals("pip_v2", vm.state.value.activeVideoClipAtPlayhead?.id)
    }

    @Test
    fun `overlapping V1 clips spill safely into V2 without exceeding 2 simultaneous decoders`() {
        val c1 = VideoClipItem(
            id = "o1",
            uri = Uri.parse("content://media/video/1"),
            label = "First",
            originalDurationMs = 5_000L,
            trimEndMs = 5_000L,
            startOffsetMs = 0L,
            trackIndex = 0
        )
        val c2 = VideoClipItem(
            id = "o2",
            uri = Uri.parse("content://media/video/2"),
            label = "Second",
            originalDurationMs = 5_000L,
            trimEndMs = 4_000L,
            startOffsetMs = 2_000L,
            trackIndex = 0
        )

        val plan = VideoCompositorEngine.buildCompositorPlan(listOf(c1, c2))
        assertTrue(plan.isDualTrack)
        assertTrue(plan.hasSimultaneousOverlap)
        assertEquals(VideoCompositorEngine.MAX_SIMULTANEOUS_VIDEO_DECODERS, plan.videoSequenceCount)
        assertEquals("o1", plan.v1Segments.first().clip.id)
        assertEquals("o2", plan.v2Segments.first().clip.id)
    }

    @Test
    fun `coordinate mapping flips Y axis and clamps anchors cleanly`() {
        assertEquals(0f to 0f, VideoCompositorEngine.normalizedToMedia3Anchor(0.5f, 0.5f))
        assertEquals(-1f to 1f, VideoCompositorEngine.normalizedToMedia3Anchor(0f, 0f))
        assertEquals(1f to -1f, VideoCompositorEngine.normalizedToMedia3Anchor(1f, 1f))
        assertEquals(-1f to -1f, VideoCompositorEngine.normalizedToMedia3Anchor(0f, 1f))
        assertEquals(1f to 1f, VideoCompositorEngine.normalizedToMedia3Anchor(1f, 0f))
    }

    @Test
    fun `clip transform fields persist across LocalProjectStore and ProjectXmlCodec and support undo`() {
        val vm = EditorViewModel()
        val clip = VideoClipItem(
            id = "t_clip",
            uri = Uri.parse("content://media/video/303"),
            label = "PiP Cam",
            originalDurationMs = 7_000L,
            trimEndMs = 5_000L,
            startOffsetMs = 1_000L,
            trackIndex = 0
        )
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(id = "phase3_proj", clips = listOf(clip)))
        vm.selectClip(clip.id)

        vm.setSelectedClipTrack(1)
        vm.setSelectedClipTransform(posX = 0.22f, posY = 0.78f, cropScale = 0.55f, rotationDegrees = 25, opacity = 0.68f, recordUndo = true)

        val updated = vm.state.value.selectedClip!!
        assertEquals(1, updated.trackIndex)
        assertEquals(0.22f, updated.posX, 0.001f)
        assertEquals(0.78f, updated.posY, 0.001f)
        assertEquals(0.55f, updated.cropScale, 0.001f)
        assertEquals(25, updated.rotationDegrees)
        assertEquals(0.68f, updated.opacity, 0.001f)

        // LocalProjectStore round-trip
        val store = LocalProjectStore(context)
        val record = vm.buildLocalProjectRecord()
        runBlocking { store.saveOrUpdate(record) }
        val reloaded = store.getById("phase3_proj")
        assertNotNull(reloaded)
        val rc = reloaded!!.clips.first()
        assertEquals(1, rc.trackIndex)
        assertEquals(0.22f, rc.posX, 0.001f)
        assertEquals(0.78f, rc.posY, 0.001f)
        assertEquals(0.55f, rc.cropScale, 0.001f)
        assertEquals(25, rc.rotationDegrees)
        assertEquals(0.68f, rc.opacity, 0.001f)

        // XML round-trip
        val xml = ProjectXmlCodec.exportToXml(record)
        val parsed = ProjectXmlCodec.importFromXml(xml)
        assertTrue(parsed.isSuccess)
        val xc = parsed.getOrThrow().clips.first()
        assertEquals(0.22f, xc.posX, 0.001f)
        assertEquals(0.78f, xc.posY, 0.001f)
        assertEquals(0.55f, xc.cropScale, 0.001f)
        assertEquals(25, xc.rotationDegrees)
        assertEquals(0.68f, xc.opacity, 0.001f)

        // Reset + undo restores previous transform
        vm.resetSelectedClipTransform()
        assertEquals(0.5f, vm.state.value.selectedClip!!.posX, 0.001f)
        assertEquals(1f, vm.state.value.selectedClip!!.opacity, 0.001f)
        vm.undo()
        assertEquals(0.22f, vm.state.value.selectedClip!!.posX, 0.001f)
        assertEquals(0.68f, vm.state.value.selectedClip!!.opacity, 0.001f)
    }
}
