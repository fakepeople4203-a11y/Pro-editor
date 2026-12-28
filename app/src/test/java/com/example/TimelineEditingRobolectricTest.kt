package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectStore
import com.example.engine.VideoExportEngine
import com.example.model.AudioTrackLayer
import com.example.model.ShapeKind
import com.example.model.VideoClipItem
import com.example.ui.editor.MultiTrackTimeline
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.TimelineTarget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TimelineEditingRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun seedVideoClip(vm: EditorViewModel, clip: VideoClipItem) {
        val rec = vm.buildLocalProjectRecord().copy(
            clips = vm.state.value.clips + clip
        )
        vm.loadLocalProject(context, rec)
        vm.selectClip(clip.id)
    }

    @Test
    fun `video left and right edge trimming anchor edges preserve source media and clamp invalid durations`() {
        val vm = EditorViewModel()
        val uri = Uri.parse("content://media/video/501")
        val clip = VideoClipItem(
            id = "v_trim_1",
            uri = uri,
            label = "Main Shot",
            originalDurationMs = 10_000L,
            trimStartMs = 1_000L,
            trimEndMs = 7_000L,
            startOffsetMs = 2_000L
        )
        seedVideoClip(vm, clip)
        val initialRightEdge = 2_000L + 6_000L

        // Drag left edge inward by +1,500ms -> startOffsetMs shifts right so right edge stays locked at 8,000ms
        vm.trimVideoClipEdge(clip.id, newTrimStartMs = 2_500L, newTrimEndMs = 7_000L, anchorRightEdge = true)
        val afterLeftIn = vm.state.value.clips.first()
        assertEquals(2_500L, afterLeftIn.trimStartMs)
        assertEquals(3_500L, afterLeftIn.startOffsetMs)
        assertEquals(initialRightEdge, afterLeftIn.startOffsetMs + afterLeftIn.trimmedDurationMs)
        assertEquals(10_000L, afterLeftIn.originalDurationMs)
        assertEquals(uri, afterLeftIn.uri)

        // Prevent invalid negative / tiny duration on left edge
        vm.trimVideoClipEdge(clip.id, newTrimStartMs = 9_999L, newTrimEndMs = 7_000L, anchorRightEdge = true)
        val clampedLeft = vm.state.value.clips.first()
        assertTrue(clampedLeft.trimEndMs - clampedLeft.trimStartMs >= 300L)

        // Extend right edge back out to original source max and clamp overflow
        vm.trimVideoClipEdge(clip.id, newTrimStartMs = clampedLeft.trimStartMs, newTrimEndMs = 15_000L, anchorRightEdge = false)
        val afterRightOut = vm.state.value.clips.first()
        assertEquals(10_000L, afterRightOut.trimEndMs)
        assertEquals(uri, afterRightOut.uri)
    }

    @Test
    fun `audio left and right edge trimming anchor edges clamp minimum span and preserve original duration`() {
        val vm = EditorViewModel()
        val uri = Uri.parse("content://media/audio/701")
        val track = AudioTrackLayer(
            id = "a_trim_1",
            title = "Voiceover",
            uri = uri,
            durationMs = 8_000L,
            trimStartMs = 500L,
            trimEndMs = 5_500L,
            startOffsetMs = 1_500L
        )
        vm.addAudioTrack(track)
        val rightEdge = 1_500L + 5_000L

        vm.trimAudioClipEdge(track.id, newTrimStartMs = 1_500L, newTrimEndMs = 5_500L, anchorRightEdge = true)
        val afterLeft = vm.state.value.audioTracks.first()
        assertEquals(1_500L, afterLeft.trimStartMs)
        assertEquals(2_500L, afterLeft.startOffsetMs)
        assertEquals(rightEdge, afterLeft.startOffsetMs + afterLeft.trimmedDurationMs)
        assertEquals(8_000L, afterLeft.durationMs)
        assertEquals(uri, afterLeft.uri)

        // Clamp negative/tiny span on right edge
        vm.trimAudioClipEdge(track.id, newTrimStartMs = 1_500L, newTrimEndMs = 200L, anchorRightEdge = false)
        val clampedRight = vm.state.value.audioTracks.first()
        assertTrue(clampedRight.trimEndMs - clampedRight.trimStartMs >= 250L)
    }

    @Test
    fun `moving video and audio clips snaps to playhead and transfers across V1 V2 and A1 A2 tracks`() {
        val vm = EditorViewModel()
        val c1 = VideoClipItem(
            id = "v_move_1",
            uri = Uri.parse("content://media/video/1"),
            label = "A",
            originalDurationMs = 5_000L,
            trimEndMs = 3_000L,
            startOffsetMs = 0L,
            trackIndex = 0
        )
        val c2 = VideoClipItem(
            id = "v_move_2",
            uri = Uri.parse("content://media/video/2"),
            label = "B",
            originalDurationMs = 5_000L,
            trimEndMs = 2_000L,
            startOffsetMs = 4_000L,
            trackIndex = 0
        )
        val rec = vm.buildLocalProjectRecord().copy(clips = listOf(c1, c2))
        vm.loadLocalProject(context, rec)

        // Move c2 near c1's end (3,000ms) -> snaps cleanly and reports alignment guide at 3,000ms
        val guide = vm.moveVideoClipTiming("v_move_2", deltaMs = -920L, targetTrackIndex = 1, snapEnabled = true, thresholdMs = 180L)
        assertEquals(3_000L, guide)
        val updatedC2 = vm.state.value.clips.first { it.id == "v_move_2" }
        assertEquals(3_000L, updatedC2.startOffsetMs)
        assertEquals(1, updatedC2.trackIndex)

        // Audio move to playhead snap + A1 -> A2 transfer
        val a1 = AudioTrackLayer(
            id = "a_move_1",
            title = "Beat",
            uri = Uri.parse("content://media/audio/1"),
            durationMs = 6_000L,
            trimEndMs = 4_000L,
            startOffsetMs = 0L,
            trackIndex = 0
        )
        vm.addAudioTrack(a1)
        vm.seekPlayheadTo(2_000L)
        val audioGuide = vm.moveAudioTrackTiming("a_move_1", deltaMs = 1_910L, targetTrackIndex = 1, snapEnabled = true, thresholdMs = 180L)
        assertEquals(2_000L, audioGuide)
        val updatedA1 = vm.state.value.audioTracks.first()
        assertEquals(2_000L, updatedA1.startOffsetMs)
        assertEquals(1, updatedA1.trackIndex)
    }

    @Test
    fun `split duplicate delete and undo redo work cleanly across video audio and overlay layers`() {
        val vm = EditorViewModel()
        val clip = VideoClipItem(
            id = "v_split",
            uri = Uri.parse("content://media/video/10"),
            label = "Scene",
            originalDurationMs = 8_000L,
            trimEndMs = 8_000L,
            startOffsetMs = 2_000L,
            trackIndex = 1
        )
        seedVideoClip(vm, clip)
        vm.seekPlayheadTo(5_000L)
        assertEquals(TimelineTarget.VIDEO, vm.state.value.activeTimelineTarget)

        // Split active video at 5,000ms -> [2,000..5,000] and [5,000..10,000], both on V2 (trackIndex = 1)
        vm.splitActiveTimelineItemAtPlayhead()
        assertEquals(2, vm.state.value.clips.size)
        val first = vm.state.value.clips[0]
        val second = vm.state.value.clips[1]
        assertEquals(2_000L, first.startOffsetMs)
        assertEquals(3_000L, first.trimmedDurationMs)
        assertEquals(5_000L, second.startOffsetMs)
        assertEquals(5_000L, second.trimmedDurationMs)
        assertEquals(1, second.trackIndex)

        // Undo split restores single clip
        vm.undo()
        assertEquals(1, vm.state.value.clips.size)
        // Redo restores split
        vm.redo()
        assertEquals(2, vm.state.value.clips.size)

        // Duplicate & delete active audio track
        val audio = AudioTrackLayer(
            id = "a_split",
            title = "Loop",
            uri = Uri.parse("content://media/audio/10"),
            durationMs = 6_000L,
            trimEndMs = 6_000L,
            startOffsetMs = 1_000L,
            trackIndex = 0
        )
        vm.addAudioTrack(audio)
        vm.selectAudioTrack(audio.id)
        vm.seekPlayheadTo(3_500L)
        vm.splitActiveTimelineItemAtPlayhead()
        assertEquals(2, vm.state.value.audioTracks.size)
        vm.duplicateActiveTimelineItem()
        assertEquals(3, vm.state.value.audioTracks.size)
        vm.deleteActiveTimelineItem()
        assertEquals(2, vm.state.value.audioTracks.size)

        // Split overlay layer at playhead
        vm.addShapeLayer(ShapeKind.CIRCLE, 0xFF38BDF8)
        val layerId = vm.state.value.selectedLayerId!!
        vm.trimLayerTiming(layerId, 1_000L, 6_000L)
        vm.seekPlayheadTo(3_000L)
        vm.splitActiveTimelineItemAtPlayhead()
        assertEquals(2, vm.state.value.layers.size)
    }

    @Test
    fun `trimmed timeline edits persist across save and reopen and export schedule computes exact gaps`() {
        val vm = EditorViewModel()
        val c1 = VideoClipItem(
            id = "p_c1",
            uri = Uri.parse("content://media/video/101"),
            label = "Opening",
            originalDurationMs = 9_000L,
            trimStartMs = 500L,
            trimEndMs = 3_500L,
            startOffsetMs = 1_000L,
            trackIndex = 0
        )
        val c2 = VideoClipItem(
            id = "p_c2",
            uri = Uri.parse("content://media/video/102"),
            label = "Outro",
            originalDurationMs = 9_000L,
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            startOffsetMs = 6_000L,
            trackIndex = 0
        )
        val audio = AudioTrackLayer(
            id = "p_a1",
            title = "SFX",
            uri = Uri.parse("content://media/audio/201"),
            durationMs = 5_000L,
            trimStartMs = 250L,
            trimEndMs = 3_250L,
            startOffsetMs = 2_000L,
            trackIndex = 1
        )
        vm.loadLocalProject(context, vm.buildLocalProjectRecord().copy(id = "tl_save_test", clips = listOf(c2, c1)))
        vm.addAudioTrack(audio)

        // Verify export schedule sorts chronologically and inserts exact lead-in and inter-clip gaps
        val schedule = VideoExportEngine.computeVideoTrackSchedule(vm.state.value.clips)
        assertEquals("p_c1", schedule[0].second.id)
        assertEquals(1_000L, schedule[0].first) // 1s lead-in gap before clip 1
        assertEquals("p_c2", schedule[1].second.id)
        assertEquals(2_000L, schedule[1].first) // clip 1 ends at 4,000ms; clip 2 starts at 6,000ms

        // Save and reload via LocalProjectStore
        val saved = vm.buildLocalProjectRecord()
        val store = LocalProjectStore(context)
        runBlocking { store.saveOrUpdate(saved) }
        val reloaded = store.getById("tl_save_test")
        assertNotNull(reloaded)

        val vm2 = EditorViewModel()
        vm2.loadLocalProject(context, reloaded!!)
        val rc1 = vm2.state.value.clips.first { it.id == "p_c1" }
        assertEquals(1_000L, rc1.startOffsetMs)
        assertEquals(500L, rc1.trimStartMs)
        assertEquals(3_500L, rc1.trimEndMs)
        val ra1 = vm2.state.value.audioTracks.first { it.id == "p_a1" }
        assertEquals(2_000L, ra1.startOffsetMs)
        assertEquals(250L, ra1.trimStartMs)
        assertEquals(3_250L, ra1.trimEndMs)
        assertEquals(1, ra1.trackIndex)
    }

    @Test
    fun `multiTrackTimeline renders V1 V2 A1 A2 tracks trim handles ruler and toolbar controls`() {
        val vm = EditorViewModel()
        val clip = VideoClipItem(
            id = "ui_v1",
            uri = Uri.parse("content://media/video/99"),
            label = "UI Clip",
            originalDurationMs = 8_000L,
            trimEndMs = 4_000L,
            startOffsetMs = 0L,
            trackIndex = 0
        )
        seedVideoClip(vm, clip)
        val audio = AudioTrackLayer(
            id = "ui_a1",
            title = "UI Audio",
            uri = Uri.parse("content://media/audio/99"),
            durationMs = 8_000L,
            trimEndMs = 3_500L,
            startOffsetMs = 200L,
            trackIndex = 0
        )
        vm.addAudioTrack(audio)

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

        composeRule.onNodeWithTag("timeline_split_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_duplicate_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_delete_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_undo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_redo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_ruler").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_track_v1").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_track_v2").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_track_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("timeline_track_a2").assertIsDisplayed()
        composeRule.onNodeWithTag("video_clip_block_ui_v1").assertIsDisplayed()
        composeRule.onNodeWithTag("video_trim_left_ui_v1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("video_trim_right_ui_v1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("audio_clip_block_ui_a1").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_trim_left_ui_a1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("audio_trim_right_ui_a1", useUnmergedTree = true).assertIsDisplayed()
    }
}
