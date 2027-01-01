package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.media3.transformer.ExportException
import androidx.test.core.app.ApplicationProvider
import com.example.core.SocialAuthProvider
import com.example.core.formatProviderAuthError
import com.example.core.getLinkedProviderIds
import com.example.core.isBenignUserCancellation
import com.example.core.providerDisplayLabel
import com.example.engine.AdvancedEffectsGlEffect
import com.example.engine.ClipTrackSegment
import com.example.engine.DeviceExportCapabilities
import com.example.engine.ExportCodecSupport
import com.example.engine.VideoExportEngine
import com.example.model.ExportSettings
import com.example.model.ExportUiState
import com.example.model.UserProfile
import com.example.model.VideoClipItem
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.theme.ProEditorTheme
import com.example.viewmodel.EditorStudioUiState
import com.example.viewmodel.EditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportAndMultiAuthRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun evenDimensionSupports480pThrough4k() {
        assertEquals(480, VideoExportEngine.evenDimension(480, 480, 2160))
        assertEquals(720, VideoExportEngine.evenDimension(721, 480, 2160))
        assertEquals(1080, VideoExportEngine.evenDimension(1080, 480, 2160))
        assertEquals(2160, VideoExportEngine.evenDimension(2160, 480, 2160))
        assertEquals(480, VideoExportEngine.evenDimension(240, 480, 2160))
    }

    @Test
    fun shouldIncludeAudioTrackReflectsMuteReverseAndRemoveAudio() {
        val normalClip = VideoClipItem(
            id = "c1",
            uri = Uri.parse("content://media/video/1"),
            label = "Main",
            originalDurationMs = 4000L,
            trimStartMs = 0L,
            trimEndMs = 4000L,
            muted = false
        )
        val mutedClip = normalClip.copy(id = "c2", muted = true)
        val reversedClip = normalClip.copy(
            id = "c3",
            reversed = true,
            reversedUri = Uri.parse("file:///cache/rev.mp4")
        )
        val seg = { c: VideoClipItem -> ClipTrackSegment(gapMs = 0L, clip = c) }

        assertTrue(VideoExportEngine.shouldIncludeAudioTrack(listOf(seg(normalClip)), removeAudio = false))
        assertFalse(VideoExportEngine.shouldIncludeAudioTrack(listOf(seg(normalClip)), removeAudio = true))
        assertFalse(VideoExportEngine.shouldIncludeAudioTrack(listOf(seg(mutedClip)), removeAudio = false))
        assertFalse(VideoExportEngine.shouldIncludeAudioTrack(listOf(seg(reversedClip)), removeAudio = false))
        assertTrue(VideoExportEngine.shouldIncludeAudioTrack(listOf(seg(mutedClip), seg(normalClip)), removeAudio = false))
    }

    @Test
    fun verifyPlayableVideoRejectsMissingTinyAndCorruptFiles() {
        val missing = File(context.cacheDir, "does_not_exist_${System.nanoTime()}.mp4")
        assertTrue(VideoExportEngine.verifyPlayableVideo(context, missing).isFailure)

        val tiny = File(context.cacheDir, "tiny_${System.nanoTime()}.mp4").apply { writeBytes(ByteArray(128)) }
        try {
            assertTrue(VideoExportEngine.verifyPlayableVideo(context, tiny).isFailure)
        } finally {
            tiny.delete()
        }

        val corrupt = File(context.cacheDir, "corrupt_${System.nanoTime()}.mp4").apply { writeBytes(ByteArray(4096) { 0x42 }) }
        try {
            assertTrue(VideoExportEngine.verifyPlayableVideo(context, corrupt).isFailure)
        } finally {
            corrupt.delete()
        }
    }

    @Test
    fun cancelActiveExportDeletesPartialOutputFile() {
        val partial = File(context.cacheDir, "partial_export_${System.nanoTime()}.mp4").apply {
            writeBytes(ByteArray(2048))
        }
        assertTrue(partial.exists())
        VideoExportEngine.setActiveOutputFileForTest(partial)
        VideoExportEngine.cancelActiveExport()
        assertFalse("Partial output file must be deleted on cancel", partial.exists())
    }

    @Test
    fun mapExportErrorMessageCoversAllCommonCodes() {
        assertTrue(
            VideoExportEngine.mapExportErrorMessage(
                ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
                "ERROR_CODE_ENCODER_INIT_FAILED",
                null
            ).contains("encoder", ignoreCase = true)
        )
        assertTrue(
            VideoExportEngine.mapExportErrorMessage(
                ExportException.ERROR_CODE_DECODING_FAILED,
                "ERROR_CODE_DECODING_FAILED",
                null
            ).contains("decode", ignoreCase = true)
        )
        assertTrue(
            VideoExportEngine.mapExportErrorMessage(
                ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
                "ERROR_CODE_IO_FILE_NOT_FOUND",
                null
            ).contains("read", ignoreCase = true)
        )
        assertTrue(
            VideoExportEngine.mapExportErrorMessage(
                ExportException.ERROR_CODE_MUXING_FAILED,
                "ERROR_CODE_MUXING_FAILED",
                null
            ).contains("muxing", ignoreCase = true)
        )
    }

    @Test
    fun encodingProgressAndPlaybackIntentHelpersWork() {
        assertTrue(VideoExportEngine.encodingProgressStage(10, "H.264").contains("Compositing"))
        assertTrue(VideoExportEngine.encodingProgressStage(60, "H.264").contains("H.264"))
        assertTrue(VideoExportEngine.encodingProgressStage(95, "H.264").contains("Muxing"))
        assertEquals(-90f, VideoExportEngine.singleTrackRotationDegrees(90))
        assertEquals(0f, VideoExportEngine.singleTrackRotationDegrees(360))

        val dummyFile = File(context.cacheDir, "dummy.mp4")
        val galleryUri = Uri.parse("content://media/external/video/media/99")
        val intent = VideoExportEngine.buildPlaybackPreviewIntent(context, dummyFile, galleryUri)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("video/mp4", intent.type)
        assertEquals(galleryUri, intent.data)
        assertTrue((intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    @Test
    fun fragmentShaderDoesNotUseReservedGlslStepKeyword() {
        val shader = AdvancedEffectsGlEffect.FRAGMENT_SHADER
        assertFalse("GLSL ES 2.0 reserves 'step'; use 'texStep'", shader.contains("vec2 step ="))
        assertTrue(shader.contains("vec2 texStep ="))
    }

    @Test
    fun exportCodecCapabilitiesHandleBoundsSafely() {
        val caps = ExportCodecSupport.queryCapabilities(preferHevc = false)
        assertTrue(caps.maxSupportedHeight >= 480)
        assertTrue(caps.isResolutionSupported(480))

        val strict = DeviceExportCapabilities(
            h264Supported = true,
            hevcSupported = false,
            aacSupported = true,
            maxSupportedHeight = 1080,
            supports60FpsAt1080p = false
        )
        assertTrue(strict.isResolutionSupported(720))
        assertTrue(strict.isResolutionSupported(1080))
        assertFalse(strict.isResolutionSupported(2160))
        assertTrue(strict.isFpsSupported(1080, 30))
        assertFalse(strict.isFpsSupported(1080, 60))
    }

    @Test
    fun exportScreenShows480pIncludeAudioToggleAndSuccessActions() {
        val vm = EditorViewModel()
        val tempFile = File(context.cacheDir, "verified_${System.nanoTime()}.mp4").apply {
            writeBytes(ByteArray(4096))
        }
        try {
            val state = EditorStudioUiState(
                projectTitle = "Studio Reel",
                exportSettings = ExportSettings(format = "MP4", resolutionHeight = 720, fps = 30),
                exportState = ExportUiState.Success(
                    outputPath = tempFile.absolutePath,
                    fileSizeBytes = tempFile.length(),
                    galleryUri = Uri.parse("content://media/external/video/media/42"),
                    mimeType = "video/mp4",
                    message = "Saved real MP4 to Movies/ProEditor"
                )
            )
            composeRule.setContent {
                ProEditorTheme {
                    ExportScreen(
                        state = state,
                        editorViewModel = vm,
                        onExportSuccessNotify = {},
                        onBack = {}
                    )
                }
            }
            composeRule.onNodeWithTag("export_res_480").assertIsDisplayed()
            composeRule.onNodeWithTag("export_include_audio_switch").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("export_include_audio_switch").performClick()
            assertTrue(vm.state.value.removeVideoAudio)

            composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("preview_exported_video_button"))
            composeRule.onNodeWithTag("preview_exported_video_button").assertIsDisplayed()
            composeRule.onNodeWithTag("open_in_gallery_button").assertIsDisplayed()
            composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("share_exported_media_button"))
            composeRule.onNodeWithTag("share_exported_media_button").assertIsDisplayed()
            composeRule.onNodeWithTag("export_done_button").assertIsDisplayed()
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun exportScreenErrorShowsRecoveryAndRetry() {
        val vm = EditorViewModel()
        val state = EditorStudioUiState(
            projectTitle = "Failed Reel",
            exportState = ExportUiState.Error("Hardware encoder failed to initialize.")
        )
        composeRule.setContent {
            ProEditorTheme {
                ExportScreen(
                    state = state,
                    editorViewModel = vm,
                    onExportSuccessNotify = {},
                    onBack = {}
                )
            }
        }
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("Hardware encoder failed to initialize."))
        composeRule.onNodeWithText("Hardware encoder failed to initialize.").assertIsDisplayed()
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasTestTag("export_retry_button"))
        composeRule.onNodeWithTag("export_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_dismiss_error_button").assertIsDisplayed()
    }

    @Test
    fun socialAuthProviderMetadataAndErrorMappingWork() {
        assertEquals("google.com", SocialAuthProvider.GOOGLE.providerId)
        assertEquals("apple.com", SocialAuthProvider.APPLE.providerId)
        assertEquals("facebook.com", SocialAuthProvider.FACEBOOK.providerId)
        assertEquals("microsoft.com", SocialAuthProvider.MICROSOFT.providerId)
        assertEquals("Apple", providerDisplayLabel("apple.com"))
        assertEquals("Facebook", providerDisplayLabel("facebook.com"))
        assertEquals("Microsoft", providerDisplayLabel("microsoft.com"))
        assertTrue(getLinkedProviderIds(null).isEmpty())

        val disabled = formatProviderAuthError(
            provider = SocialAuthProvider.APPLE,
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "The given sign-in provider is disabled."
        )
        assertTrue(disabled.contains("Apple"))
        assertTrue(disabled.contains("firebaseapp.com/__/auth/handler"))

        val collision = formatProviderAuthError(
            provider = SocialAuthProvider.FACEBOOK,
            errorCode = "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL",
            rawMessage = "Account exists",
            isCollision = true
        )
        assertTrue(collision.contains("already exists", ignoreCase = true))
        assertTrue(collision.contains("link Facebook", ignoreCase = true))

        val expired = formatProviderAuthError(
            provider = SocialAuthProvider.MICROSOFT,
            errorCode = "ERROR_USER_TOKEN_EXPIRED",
            rawMessage = "Token expired"
        )
        assertTrue(expired.contains("expired", ignoreCase = true))

        val network = formatProviderAuthError(
            provider = SocialAuthProvider.APPLE,
            errorCode = "ERROR_NETWORK_REQUEST_FAILED",
            rawMessage = "network error"
        )
        assertTrue(network.contains("Network", ignoreCase = true))

        val cancelErr = GetCredentialCancellationException("User canceled")
        assertTrue(isBenignUserCancellation(cancelErr))
        val devErr = GetCredentialCancellationException("Developer console error 28444")
        assertFalse(isBenignUserCancellation(devErr))
    }

    @Test
    fun googleAuthScreenRendersAllFourProvidersAndBrand() {
        composeRule.setContent {
            ProEditorTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    configWarning = "Test mode"
                )
            }
        }
        composeRule.onNodeWithContentDescription("Pro Editor logo").assertIsDisplayed()
        composeRule.onNodeWithText("PRO EDITOR").assertIsDisplayed()
        composeRule.onNodeWithText("Created by Yaseen EditX").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("apple_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("facebook_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("microsoft_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun userProfileScreenRendersLinkedProvidersAndLinkButtons() {
        composeRule.setContent {
            ProEditorTheme {
                UserProfileScreen(
                    isGuestMode = false,
                    profile = UserProfile(
                        userId = "u1",
                        displayName = "Yaseen EditX",
                        handle = "yaseeneditx"
                    ),
                    email = "creator@example.com",
                    projectCount = 4,
                    adminAccess = false,
                    linkedProviderIds = setOf("google.com"),
                    onUpdateProfile = { _, _, _, _ -> },
                    onOpenPremium = {},
                    onOpenSettings = {},
                    onOpenAboutCreator = {},
                    onOpenAdmin = {},
                    onSignInWithGoogle = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.onNodeWithTag("profile_linked_providers_card").assertIsDisplayed()
        composeRule.onNodeWithText("GOOGLE").assertIsDisplayed()
        composeRule.onNodeWithTag("link_apple_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_facebook_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_microsoft_button").assertIsDisplayed()
    }
}
