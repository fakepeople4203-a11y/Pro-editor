package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalProjectRecord
import com.example.data.ProjectXmlCodec
import com.example.data.StudioLibraryStore
import com.example.engine.AdvancedEffectsGlEffect
import com.example.engine.AiImageProcessingEngine
import com.example.engine.BgReplaceMode
import com.example.engine.CaptionSegment
import com.example.engine.PremiumUrduCaptionPresets
import com.example.engine.UrduCaptionsEngine
import com.example.model.BlendModeType
import com.example.model.BuiltInStudioCatalog
import com.example.model.ColorGradeState
import com.example.model.EasingType
import com.example.model.LayerType
import com.example.model.TextDirectionMode
import com.example.model.TextScriptFont
import com.example.model.VideoClipItem
import com.example.model.VideoEffectType
import com.example.viewmodel.EditorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProMasterUpgradeTest {

    private val sampleAlightMotionXml = """
        <scene title="Punjab Sunset Reel" width="1080" height="1920" fps="30" totalTime="10000" amver="1024">
            <media uri="amproj://clip_sunset.mp4" id="m_vid" type="video" filename="clip_sunset.mp4" duration="8000" width="1080" height="1920"/>
            <media uri="amproj://song.mp3" id="m_aud" type="audio" filename="song.mp3" duration="10000"/>
            <media uri="amproj://logo.png" id="m_img" type="image" filename="logo.png" width="512" height="512"/>
            <video id="v1" label="Main Sunset" src="amproj://clip_sunset.mp4" startTime="0" endTime="8000" speed="1.25">
                <location value="540,960"/>
                <scale value="1.1,1.1"/>
                <rotation value="0"/>
                <opacity value="1.0"/>
                <effect id="com.alightcreative.effects.vignette">
                    <property name="strength" value="0.6"/>
                </effect>
                <effect id="com.alightcreative.effects.proprietarywarp">
                    <property name="amount" value="0.9"/>
                </effect>
            </video>
            <image id="i1" label="Brand Logo" src="amproj://logo.png" startTime="500" endTime="6000" blending="screen">
                <location value="540,300">
                    <kf t="0.0" v="540,300" e="cubicBezier 0.25 0.1 0.25 1.0"/>
                    <kf t="1.0" v="540,480" e="cubicBezier 0.42 0.0 0.58 1.0"/>
                </location>
                <opacity value="0.9"/>
            </image>
            <text id="t1" label="Urdu Title" startTime="1000" endTime="7000">
                <content>خاموشی کی آواز</content>
                <font name="Jameel Noori Nastaliq"/>
                <size value="36"/>
                <fillColor value="#F2EEE7"/>
                <stroke color="#171717" width="3"/>
                <location value="540,1450"/>
            </text>
            <shape id="s1" label="Badge Box" s="roundrect" startTime="0" endTime="5000" hidden="true">
                <fillColor value="#D58B72"/>
                <size value="400,120"/>
                <location value="540,1500"/>
            </shape>
            <audio id="a1" label="BG Music" src="amproj://song.mp3" startTime="0" endTime="10000" volume="0.8"/>
            <camera id="cam1"/>
        </scene>
    """.trimIndent()

    @Test
    fun alightMotionXmlParser_reconstructsAllLayerTypesKeyframesAndCompatibilityReport() {
        val res = ProjectXmlCodec.analyzeAndImportXml(sampleAlightMotionXml)
        assertTrue("Expected Alight Motion XML parse success: ${res.exceptionOrNull()}", res.isSuccess)
        val bundle = res.getOrThrow()

        // Verbatim original XML preserved
        assertEquals(sampleAlightMotionXml, bundle.originalXml)
        assertEquals("Punjab Sunset Reel", bundle.project.title)
        assertEquals("Alight Motion XML", bundle.report.sourceFormat)
        assertEquals("1024", bundle.report.sourceVersion)

        // All 5 layer types reconstructed
        assertEquals(1, bundle.project.clips.size)
        assertEquals(1, bundle.project.audioTracks.size)
        assertEquals(3, bundle.project.layers.size)
        assertEquals(1, bundle.report.importedVideoCount)
        assertEquals(1, bundle.report.importedAudioCount)
        assertEquals(1, bundle.report.importedImageCount)
        assertEquals(1, bundle.report.importedTextCount)
        assertEquals(1, bundle.report.importedShapeCount)

        // Supported effect mapped, unsupported effect & camera reported honestly
        val videoClip = bundle.project.clips.first()
        assertTrue(videoClip.effects.any { it.type == VideoEffectType.VIGNETTE })
        assertTrue(bundle.report.unsupportedEffects.any { it.contains("proprietarywarp", ignoreCase = true) })
        assertTrue(bundle.report.unsupportedElements.any { it.contains("Camera", ignoreCase = true) })

        // Image layer keyframes + cubic bezier + blend mode
        val imgLayer = bundle.project.layers.first { it.type == LayerType.IMAGE }
        assertEquals(BlendModeType.SCREEN, imgLayer.blendMode)
        assertEquals(2, imgLayer.keyframes.size)
        assertEquals(EasingType.CUBIC_BEZIER, imgLayer.keyframes.first().easing)

        // Urdu text layer detected as RTL
        val textLayer = bundle.project.layers.first { it.type == LayerType.TEXT }
        assertTrue(textLayer.isRtl)
        assertEquals(TextScriptFont.URDU, textLayer.font)
        assertEquals(TextDirectionMode.RTL, textLayer.textDirection)

        // Hidden shape visibility preserved
        val shapeLayer = bundle.project.layers.first { it.type == LayerType.SHAPE }
        assertFalse(shapeLayer.visible)

        // Missing media report finds unresolved assets
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val missing = ProjectXmlCodec.inspectMissingMedia(bundle.project, ctx)
        assertTrue("Expected missing video/audio/image entries", missing.size >= 3)
    }

    @Test
    fun projectXmlCodec_rejectsXxeAndHandlesNativeRoundTrip() {
        val xxe = """<!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><scene amver="1024"/>"""
        assertTrue(ProjectXmlCodec.analyzeAndImportXml(xxe).isFailure)

        val nativeProj = LocalProjectRecord(
            id = "nat_1",
            title = "Native Check",
            projectType = "VIDEO",
            aspectRatio = "9:16"
        )
        val xml = ProjectXmlCodec.exportToXml(nativeProj)
        val bundle = ProjectXmlCodec.analyzeAndImportXml(xml).getOrThrow()
        assertTrue(bundle.report.isNativeFormat)
        assertEquals("Native Check", bundle.project.title)

        val premiereXml = """<xmeml version="5"><project><name>External</name></project></xmeml>"""
        assertTrue(ProjectXmlCodec.analyzeAndImportXml(premiereXml).isFailure)
    }

    @Test
    fun filterCatalog_hasAll7CategoriesIntensityBlendAndGlShaderParity() {
        val expectedCats = listOf("Cinematic", "Dark", "Aesthetic", "HDR", "Punjab", "Nature", "Sky")
        assertEquals(listOf("All") + expectedCats, BuiltInStudioCatalog.filterCategories)
        expectedCats.forEach { cat ->
            val count = BuiltInStudioCatalog.filters.count { it.category == cat }
            assertTrue("Expected >= 7 filters in $cat, found $count", count >= 7)
        }
        assertTrue("Expected >= 55 total filters", BuiltInStudioCatalog.filters.size >= 55)

        val target = BuiltInStudioCatalog.filters.first { it.id == "punjabi_cinema" }.grade
        val zero = target.blendWithIntensity(0f)
        val half = target.blendWithIntensity(0.5f)
        val full = target.blendWithIntensity(1f)
        assertEquals(1f, zero.contrast, 0.001f)
        assertEquals((1f + target.contrast) * 0.5f, half.contrast, 0.001f)
        assertEquals(target.contrast, full.contrast, 0.001f)

        // Ensure vignette, sharpen, grain, and fade individually activate GPU GL shader
        assertFalse(AdvancedEffectsGlEffect(emptyList(), globalVignette = 0.4f).isNoOp(1080, 1920))
        assertFalse(AdvancedEffectsGlEffect(emptyList(), globalSharpen = 0.4f).isNoOp(1080, 1920))
        assertFalse(AdvancedEffectsGlEffect(emptyList(), globalGrain = 0.25f).isNoOp(1080, 1920))
        assertFalse(AdvancedEffectsGlEffect(emptyList(), globalFade = 0.2f).isNoOp(1080, 1920))
    }

    @Test
    fun templatesCatalog_has12TemplatesAndApplyPreservesUserVideoClips() {
        assertTrue("Expected >= 12 templates", BuiltInStudioCatalog.templates.size >= 12)
        val vm = EditorViewModel()
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val clip1 = VideoClipItem(
            id = "c1", uri = Uri.parse("content://media/1"), label = "Clip1",
            originalDurationMs = 5_000L, trimStartMs = 0L, trimEndMs = 5_000L
        )
        val clip2 = VideoClipItem(
            id = "c2", uri = Uri.parse("content://media/2"), label = "Clip2",
            originalDurationMs = 4_000L, trimStartMs = 0L, trimEndMs = 4_000L
        )
        vm.loadLocalProject(ctx, vm.buildLocalProjectRecord().copy(clips = listOf(clip1, clip2)))

        val urduTmpl = BuiltInStudioCatalog.templates.first { it.id == "tmpl_urdu_poetry" }
        vm.applyTemplate(urduTmpl)

        assertEquals(2, vm.state.value.clips.size)
        assertEquals(urduTmpl.aspectRatio, vm.state.value.aspectRatio)
        assertEquals(urduTmpl.filterPreset.grade.presetName, vm.state.value.grade.presetName)
        assertTrue(vm.state.value.layers.any { it.isRtl && it.text == urduTmpl.defaultCaption })
    }

    @Test
    fun aiImageProcessingEngine_enhancesRemovesBgAndAnalyzesHistogram() {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val inSubject = x in 20..44 && y in 20..44
                src.setPixel(x, y, if (inSubject) Color.rgb(190, 80, 50) else Color.WHITE)
            }
        }

        // 1) Enhancer 2x upscale & pixel processing
        val enhanced = AiImageProcessingEngine.enhancePhoto(src, upscale2x = true, denoise = true, sharpen = true, autoLight = true, portraitBoost = true)
        assertEquals(128, enhanced.width)
        assertEquals(128, enhanced.height)
        assertNotEquals(src.getPixel(32, 32), enhanced.getPixel(64, 64))

        // 2) Background remover makes corner transparent & preserves center subject
        val bgRes = AiImageProcessingEngine.removeBackground(src, BgReplaceMode.TRANSPARENT, Color.BLACK, null, 0.22f)
        assertEquals(0, Color.alpha(bgRes.cutoutBitmap.getPixel(0, 0)))
        assertTrue("Center subject should remain opaque", Color.alpha(bgRes.cutoutBitmap.getPixel(32, 32)) > 200)
        assertTrue(bgRes.foregroundCoveragePercent in 5..50)

        // 3) Local histogram color grade produces valid bounded values
        val grade = AiImageProcessingEngine.analyzeImageColorGrade(src, "Punjab Golden Hour")
        assertTrue(grade.contrast in 0.85f..1.5f)
        assertTrue(grade.brightness in -0.3f..0.3f)
        assertTrue(grade.temperature > 0f)
    }

    @Test
    fun urduCaptionsEngine_presetsDevanagariGuardSrtVttAndLayers() {
        assertEquals(9, PremiumUrduCaptionPresets.presets.size)
        assertTrue(UrduCaptionsEngine.containsDevanagari("नमस्ते"))
        assertFalse(UrduCaptionsEngine.containsDevanagari("خاموشی کی آواز"))

        val segments = listOf(
            CaptionSegment(id = "s1", startMs = 0L, endMs = 2_500L, text = "خاموشی کی آواز", englishText = "Sound of silence", isRtl = true),
            CaptionSegment(id = "s2", startMs = 2_600L, endMs = 5_000L, text = "پنجاب کی صبح", englishText = "Morning in Punjab", isRtl = true)
        )
        val srt = UrduCaptionsEngine.toSrt(segments, useEnglish = false)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,500"))
        assertTrue(srt.contains("خاموشی کی آواز"))

        val vtt = UrduCaptionsEngine.toVtt(segments, useEnglish = true)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:02.600 --> 00:00:05.000"))
        assertTrue(vtt.contains("Morning in Punjab"))

        val layers = UrduCaptionsEngine.toStudioLayers(segments, PremiumUrduCaptionPresets.presets.first())
        assertEquals(2, layers.size)
        assertTrue(layers.all { it.isRtl && it.textDirection == TextDirectionMode.RTL && it.font == TextScriptFont.URDU })
    }

    @Test
    fun studioLibraryStore_renameFontPersistsCleanly() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val tempDir = File(ctx.cacheDir, "rename_test_${System.currentTimeMillis()}").apply { mkdirs() }
        val storageDir = File(ctx.cacheDir, "store_rename_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val resFont = File(tempDir, "test_valid_font.ttf")
            // Copy real bundled TTF font from APK resources
            ctx.resources.openRawResource(R.font.space_grotesk).use { input ->
                resFont.outputStream().use { output -> input.copyTo(output) }
            }
            val store = StudioLibraryStore(storageDir)
            val imported = store.importFontFromUri(ctx, Uri.fromFile(resFont)).getOrThrow()
            val renamed = store.renameFont(imported.id, "Jameel Custom").getOrThrow()
            assertEquals("Jameel Custom", renamed.displayName)

            // Verify atomic disk persistence via fresh store instance
            val reloaded = StudioLibraryStore(storageDir)
            val fonts = reloaded.fonts.first()
            assertEquals("Jameel Custom", fonts.firstOrNull { it.id == imported.id }?.displayName)

            assertTrue(reloaded.deleteFont(imported.id))
            assertTrue(reloaded.fonts.first().none { it.id == imported.id })
        } finally {
            tempDir.deleteRecursively()
            storageDir.deleteRecursively()
        }
    }
}
