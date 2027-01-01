package com.example

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.model.VideoClipItem
import com.example.ui.editor.ContextualClipEditingToolbar
import com.example.ui.editor.PrimaryBottomEditingToolbar
import com.example.ui.editor.StudioPlaybackControlBar
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MobileStudioLayoutRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleClip() = VideoClipItem(
        id = "clip_1",
        uri = Uri.parse("content://media/external/video/1"),
        label = "Intro.mp4",
        originalDurationMs = 10_000L,
        trimStartMs = 0L,
        trimEndMs = 10_000L,
        volume = 0.8f
    )

    @Test
    fun primaryBottomToolbar_displaysCoreToolsAndDispatchesKeys() {
        val clicked = mutableListOf<String>()
        composeRule.setContent {
            ProEditorTheme {
                PrimaryBottomEditingToolbar(
                    activeTool = "TEXT",
                    onSelectTool = { clicked.add(it) }
                )
            }
        }
        composeRule.onNodeWithTag("primary_editing_toolbar").assertIsDisplayed()
        listOf(
            "tool_tab_ratio" to "RATIO",
            "tool_tab_audio" to "AUDIO",
            "tool_tab_stickers" to "STICKERS",
            "tool_tab_text" to "TEXT",
            "tool_tab_fx_stack" to "FX_STACK",
            "tool_tab_grade" to "GRADE",
            "tool_tab_fx" to "FX"
        ).forEach { (tag, expectedKey) ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed().performClick()
            assertEquals(expectedKey, clicked.last())
        }
    }

    @Test
    fun contextualClipToolbar_displaysAllActionsAndInvokesCallbacks() {
        val fired = mutableListOf<String>()
        composeRule.setContent {
            ProEditorTheme {
                ContextualClipEditingToolbar(
                    selectedClip = sampleClip(),
                    activeSubPanel = null,
                    isReversing = false,
                    onDismissContext = { fired.add("close") },
                    onSplit = { fired.add("split") },
                    onToggleTrim = { fired.add("trim") },
                    onCopy = { fired.add("copy") },
                    onDelete = { fired.add("delete") },
                    onRotate = { fired.add("rotate") },
                    onFreeze = { fired.add("freeze") },
                    onToggleSpeed = { fired.add("speed") },
                    onToggleVolume = { fired.add("volume") },
                    onReverse = { fired.add("reverse") },
                    onToggleTransform = { fired.add("transform") },
                    onOpenMasks = { fired.add("mask") },
                    onMoveLeft = { fired.add("left") },
                    onMoveRight = { fired.add("right") }
                )
            }
        }
        composeRule.onNodeWithTag("contextual_clip_toolbar").assertIsDisplayed()
        composeRule.onNodeWithTag("ctx_clip_close").performClick()
        listOf(
            "ctx_clip_split" to "split",
            "ctx_clip_trim" to "trim",
            "ctx_clip_copy" to "copy",
            "ctx_clip_delete" to "delete",
            "ctx_clip_rotate" to "rotate",
            "ctx_clip_freeze" to "freeze",
            "ctx_clip_speed" to "speed",
            "ctx_clip_volume" to "volume"
        ).forEach { (tag, name) ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed().performClick()
            assertTrue("Expected $name to fire", fired.contains(name))
        }
        assertTrue(fired.contains("close"))
    }

    @Test
    fun playbackControlBar_rendersTimecodeAndTogglesPlayAndFullscreen() {
        var played = false
        var fullscreen = false
        composeRule.setContent {
            ProEditorTheme {
                StudioPlaybackControlBar(
                    playheadMs = 2_500L,
                    totalDurationMs = 15_000L,
                    fps = 30,
                    playing = false,
                    canPlay = true,
                    canUndo = true,
                    canRedo = false,
                    fullscreenPreview = false,
                    onStepBack = {},
                    onTogglePlay = { played = true },
                    onStepForward = {},
                    onUndo = {},
                    onRedo = {},
                    onToggleFullscreen = { fullscreen = true }
                )
            }
        }
        composeRule.onNodeWithText("/ ${formatDuration(15_000L)}").assertIsDisplayed()
        composeRule.onNodeWithTag("video_play_pause_button").performClick()
        composeRule.onNodeWithTag("video_workspace_preset_button").performClick()
        assertTrue(played)
        assertTrue(fullscreen)
    }

    @Test
    fun editorViewModel_setSelectedClipVolumeClampsAndAutoMutes() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = EditorViewModel()
        val clip = sampleClip()
        vm.loadLocalProject(ctx, vm.buildLocalProjectRecord().copy(clips = listOf(clip)))
        vm.selectClip(clip.id)

        vm.setSelectedClipVolume(0.45f, recordUndo = true)
        assertEquals(0.45f, vm.state.value.selectedClip!!.volume, 0.001f)
        assertFalse(vm.state.value.selectedClip!!.muted)

        vm.setSelectedClipVolume(0f)
        assertEquals(0f, vm.state.value.selectedClip!!.volume, 0.001f)
        assertTrue(vm.state.value.selectedClip!!.muted)

        vm.undo()
        assertEquals(0.8f, vm.state.value.selectedClip!!.volume, 0.001f)
    }
}
