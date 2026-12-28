package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.StorageUtils
import com.example.engine.PhotoProcessingEngine
import com.example.engine.VideoCompositorEngine
import com.example.engine.VideoExportEngine
import com.example.model.AspectRatioOption
import com.example.model.ColorGradeState
import com.example.model.VideoClipItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinalMasterRegressionTest {

    @Test
    fun singleTrackRotationMatchesDualTrackCompositorSign() {
        listOf(0, 15, -25, 90, -180, 270).forEach { deg ->
            val clip = VideoClipItem(
                id = "rot_$deg",
                uri = Uri.parse("content://media/video/1"),
                label = "Rot",
                originalDurationMs = 5_000L,
                trimEndMs = 4_000L,
                rotationDegrees = deg
            )
            val dual = VideoCompositorEngine.buildOverlaySettingsForClip(clip).rotationDegrees
            val single = VideoExportEngine.singleTrackRotationDegrees(deg)
            assertEquals("Rotation mismatch for $deg deg", dual, single, 0.001f)
        }
        assertEquals(-30f, VideoExportEngine.singleTrackRotationDegrees(390), 0.001f)
    }

    @Test
    fun exportProgressStageReportsActualCodecLabel() {
        val hevc = VideoExportEngine.encodingProgressStage(50, "H.265/HEVC")
        val avc = VideoExportEngine.encodingProgressStage(50, "H.264")
        assertTrue(hevc.contains("H.265/HEVC"))
        assertFalse(hevc.contains("H.264"))
        assertTrue(avc.contains("H.264"))
        assertTrue(VideoExportEngine.encodingProgressStage(10, "H.265/HEVC").contains("Compositing"))
        assertTrue(VideoExportEngine.encodingProgressStage(90, "H.265/HEVC").contains("Muxing"))
    }

    @Test
    fun storageUtilsSumsAllRealProjectAndPresetFiles() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val realFiles = listOf(
            "local_projects_v1.json" to 120,
            "local_presets_v1.json" to 80,
            "recovery_snapshot_v1.json" to 60,
            "pro_editor_presets_v2.json" to 100
        )
        realFiles.forEach { (name, size) ->
            File(ctx.filesDir, name).apply {
                parentFile?.mkdirs()
                writeBytes(ByteArray(size) { 7 })
            }
        }
        val unrelated = File(ctx.filesDir, "unrelated_other.bin").apply { writeBytes(ByteArray(500) { 1 }) }
        try {
            assertEquals(360L, StorageUtils.computeLocalProjectsFileBytes(ctx))
        } finally {
            realFiles.forEach { (name, _) -> File(ctx.filesDir, name).delete() }
            unrelated.delete()
        }
    }

    @Test
    fun photoRenderEditedBitmapWithBlurAndSharpenPreservesSource() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val source = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(80, 120, 200))
        }
        val grade = ColorGradeState(
            brightness = 0.05f,
            contrast = 1.1f,
            saturation = 1.2f,
            blurRadius = 2.0f,
            sharpen = 0.4f
        )
        val result = PhotoProcessingEngine.renderEditedBitmap(
            context = ctx,
            source = source,
            grade = grade,
            aspectRatio = AspectRatioOption.SQUARE_1_1,
            rotationDegrees = 90,
            flipHorizontal = true,
            textLayers = emptyList(),
            stickerLabel = null,
            includeWatermark = false,
            targetMaxWidth = 100
        )
        assertFalse("Caller source bitmap must stay unrecycled", source.isRecycled)
        assertFalse("Returned bitmap must be unrecycled", result.isRecycled)
        assertEquals(100, result.width)
        assertEquals(100, result.height)
        source.recycle()
        result.recycle()
    }
}
