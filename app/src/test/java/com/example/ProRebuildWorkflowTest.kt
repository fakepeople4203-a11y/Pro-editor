package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows
import com.example.data.LocalLayerJsonCodec
import com.example.data.LocalProjectRecord
import com.example.data.LocalProjectStore
import com.example.data.ProjectXmlCodec
import com.example.data.StudioLibraryStore
import com.example.engine.FontFileValidator
import com.example.engine.KeyframeEngine
import com.example.engine.LayerCompositor
import com.example.engine.PhotoProcessingEngine
import com.example.engine.VideoExportEngine
import com.example.model.AspectRatioOption
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.LayerType
import com.example.model.ShapeKind
import com.example.model.StudioLayer
import com.example.model.StudioTextAlign
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.VideoClipItem
import com.example.viewmodel.EditorViewModel
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProRebuildWorkflowTest {

    private lateinit var app: Application
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        tempDir = File(app.cacheDir, "pro_rebuild_test_${System.nanoTime()}").apply { mkdirs() }
    }

    /** 1. Multi-video batch import rejects corrupt/unsupported files honestly and resets progress. */
    @Test
    fun workflow01_multiVideoImportRejectsCorruptAndResetsProgress() {
        val vm = EditorViewModel()
        val fakeBad1 = File(tempDir, "broken1.mp4").apply { writeText("not a video") }
        val fakeBad2 = File(tempDir, "broken2.mp4").apply { writeBytes(byteArrayOf(0, 1, 2, 3)) }

        vm.importVideoUris(app, listOf(Uri.fromFile(fakeBad1), Uri.fromFile(fakeBad2)))
        // Allow background IO coroutine and main looper updates to finish
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (vm.state.value.statusMessage != null && !vm.state.value.isImportingMedia) break
            Thread.sleep(25)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val st = vm.state.value
        assertEquals(0, st.importProgressTotal)
        assertEquals(0, st.clips.size)
        val status = st.statusMessage
        assertNotNull(status)
        assertTrue(
            "Expected honest rejection summary, got: $status",
            status!!.contains("skipped", ignoreCase = true) ||
                status.contains("unsupported", ignoreCase = true) ||
                status.contains("could not", ignoreCase = true) ||
                status.contains("no videos", ignoreCase = true)
        )

        val probe = VideoExportEngine.probeVideoMetadata(app, Uri.fromFile(fakeBad1))
        assertTrue("Corrupt file should fail probeVideoMetadata", probe.isFailure)
    }

    /** 2. Project creation and persistence round-trip preserving all new StudioLayer fields. */
    @Test
    fun workflow02_projectPersistenceRoundTripPreservesNewTextFields() = runTest {
        val store = LocalProjectStore(tempDir)
        val urduLayer = StudioLayer(
            id = "urdu_1",
            type = LayerType.TEXT,
            name = "Poetry Line",
            text = "خاموشی کی آواز دل کی زباں ہے",
            font = TextScriptFont.URDU,
            fontSizeSp = 36f,
            colorHex = 0xFFF2EEE7,
            gradientEndHex = 0xFFD58B72,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 3f,
            outlineEnabled = true,
            shadowEnabled = true,
            shadowOpacity = 0.72f,
            shadowBlurRadius = 10f,
            shadowOffsetY = 5f,
            backgroundPill = true,
            backgroundColorHex = 0xFF292725,
            backgroundOpacity = 0.65f,
            cornerRadiusDp = 14f,
            textAlign = StudioTextAlign.CENTER,
            textDirection = TextDirectionMode.RTL,
            inAnimation = TextInAnimation.SLIDE_RIGHT,
            inDurationMs = 700L,
            outAnimation = TextOutAnimation.FADE_OUT,
            outDurationMs = 600L,
            loopAnimation = TextLoopAnimation.GLOW_PULSE,
            loopSpeed = 1.4f,
            animationDelayMs = 200L,
            startMs = 500L,
            endMs = 6500L,
            isRtl = true
        )

        val record = LocalProjectRecord(
            id = "proj_urdu_poetry",
            title = "Urdu Poetry Edit",
            layers = listOf(urduLayer)
        )
        store.saveOrUpdate(record)

        // Reload fresh instance from disk
        val reloaded = LocalProjectStore(tempDir).getById("proj_urdu_poetry")
        assertNotNull(reloaded)
        assertEquals(1, reloaded!!.layers.size)
        val l = reloaded.layers.first()
        assertEquals("خاموشی کی آواز دل کی زباں ہے", l.text)
        assertEquals(TextDirectionMode.RTL, l.textDirection)
        assertTrue(l.resolvedIsRtl())
        assertEquals(TextInAnimation.SLIDE_RIGHT, l.inAnimation)
        assertEquals(700L, l.inDurationMs)
        assertEquals(TextOutAnimation.FADE_OUT, l.outAnimation)
        assertEquals(600L, l.outDurationMs)
        assertEquals(TextLoopAnimation.GLOW_PULSE, l.loopAnimation)
        assertEquals(1.4f, l.loopSpeed, 0.01f)
        assertEquals(200L, l.animationDelayMs)
        assertEquals(0xFF292725, l.backgroundColorHex)
        assertEquals(0.72f, l.shadowOpacity, 0.01f)
        assertEquals(10f, l.shadowBlurRadius, 0.01f)
        assertEquals(5f, l.shadowOffsetY, 0.01f)
        assertEquals(0xFFD58B72L, l.gradientEndHex)
    }

    /** 3. Urdu, Arabic, English & Mixed BiDi detection and letter-spacing protection. */
    @Test
    fun workflow03_urduArabicMixedBidiAndLetterSpacingGuard() {
        val urdu = "خاموشی کی آواز دل کی زباں ہے"
        val arabic = "السلام عليكم ورحمة الله"
        val mixed = "Pro Editor — اردو شاعری"
        val english = "Cinematic Opening Title"

        assertTrue(FontFileValidator.containsArabicOrUrdu(urdu))
        assertTrue(FontFileValidator.containsArabicOrUrdu(arabic))
        assertTrue(FontFileValidator.containsArabicOrUrdu(mixed))
        assertFalse(FontFileValidator.containsArabicOrUrdu(english))

        assertTrue(FontFileValidator.resolveIsRtl(urdu, TextDirectionMode.AUTO))
        assertTrue(FontFileValidator.resolveIsRtl(arabic, TextDirectionMode.AUTO))
        assertFalse(FontFileValidator.resolveIsRtl(english, TextDirectionMode.AUTO))
        assertTrue(FontFileValidator.resolveIsRtl(english, TextDirectionMode.RTL))
        assertFalse(FontFileValidator.resolveIsRtl(urdu, TextDirectionMode.LTR))

        // Joining scripts must always force letterSpacing = 0f
        assertEquals(0f, FontFileValidator.safeLetterSpacing(urdu, 0.25f, true), 0.0001f)
        assertEquals(0f, FontFileValidator.safeLetterSpacing(mixed, 0.15f, false), 0.0001f)
        assertEquals(0.18f, FontFileValidator.safeLetterSpacing(english, 0.18f, false), 0.0001f)
    }

    /** 4. Real sfnt font validation, corrupt rejection, favourite persistence & missing font detection. */
    @Test
    fun workflow04_fontValidationFavoritesAndMissingDetection() = runTest {
        // Corrupt garbage file must be rejected
        val corruptBytes = "NOT_A_FONT_FILE_1234567890".toByteArray()
        val corruptResult = FontFileValidator.inspectFontBytes(corruptBytes)
        assertFalse(corruptResult.isValid)
        assertNotNull(corruptResult.errorMessage)

        // Synthetic valid TTF with head, name ("Noor Poetry"), and cmap covering Latin + Arabic/Urdu
        val validTtfBytes = buildMinimalTtf(familyName = "Noor Poetry", includeArabicRange = true)
        val validResult = FontFileValidator.inspectFontBytes(validTtfBytes)
        assertTrue("Expected valid TTF, got error=${validResult.errorMessage}", validResult.isValid)
        assertEquals("TTF", validResult.formatLabel)
        assertEquals("Noor Poetry", validResult.familyName)
        assertTrue(validResult.supportsLatin)
        assertTrue(validResult.supportsArabicUrdu)

        val validFontFile = File(tempDir, "noor_poetry.ttf").apply { writeBytes(validTtfBytes) }
        assertTrue(FontFileValidator.hasValidMagicBytes(validFontFile))

        val corruptFontFile = File(tempDir, "broken_font.ttf").apply { writeBytes(corruptBytes) }
        val libStore = StudioLibraryStore(tempDir)
        val reject = libStore.importFontFromUri(app, Uri.fromFile(corruptFontFile))
        assertTrue("StudioLibraryStore must reject corrupt font files", reject.isFailure)

        val accept = libStore.importFontFromUri(app, Uri.fromFile(validFontFile))
        assertTrue("StudioLibraryStore should accept valid sfnt font: ${accept.exceptionOrNull()}", accept.isSuccess)
        val rec = accept.getOrThrow()
        assertEquals("Noor Poetry", rec.fontFamily)
        assertTrue(rec.supportsArabicUrdu)
        assertTrue(rec.isFileAvailable())

        // Toggle favorite and confirm persistence across store reload
        val favNow = libStore.toggleFavoriteFont(rec.id)
        assertTrue(favNow)
        val reloadedLib = StudioLibraryStore(tempDir)
        assertTrue(rec.id in reloadedLib.favoriteFontIds.value)
        assertTrue(reloadedLib.fonts.value.first { it.id == rec.id }.isFavorite)

        // Delete font file on disk -> missing font detection
        File(rec.filePath).delete()
        assertFalse(reloadedLib.fonts.value.first { it.id == rec.id }.isFileAvailable())
    }

    /** 5. Full text styling round-trip through JSON codec. */
    @Test
    fun workflow05_textStyleJsonCodecRoundTrip() {
        val original = StudioLayer(
            id = "styled_1",
            type = LayerType.TEXT,
            name = "Gold Title",
            text = "EDITORIAL",
            colorHex = 0xFFD4B483,
            gradientEndHex = 0xFFD58B72,
            outlineEnabled = true,
            strokeColorHex = 0xFF171717,
            strokeWidthDp = 4.5f,
            shadowEnabled = true,
            shadowOpacity = 0.8f,
            shadowBlurRadius = 12f,
            shadowOffsetY = 6f,
            glowEnabled = true,
            backgroundPill = true,
            backgroundColorHex = 0xFF292725,
            backgroundOpacity = 0.7f,
            cornerRadiusDp = 16f,
            inAnimation = TextInAnimation.POP,
            outAnimation = TextOutAnimation.SHRINK,
            loopAnimation = TextLoopAnimation.PULSE
        )
        val encoded = LocalLayerJsonCodec.encodeLayers(listOf(original))
        val decoded = LocalLayerJsonCodec.decodeLayers(encoded)
        assertEquals(1, decoded.size)
        val d = decoded.first()
        assertEquals(original.colorHex, d.colorHex)
        assertEquals(original.gradientEndHex, d.gradientEndHex)
        assertEquals(original.outlineEnabled, d.outlineEnabled)
        assertEquals(original.strokeWidthDp, d.strokeWidthDp, 0.01f)
        assertEquals(original.shadowOpacity, d.shadowOpacity, 0.01f)
        assertEquals(original.shadowBlurRadius, d.shadowBlurRadius, 0.01f)
        assertEquals(original.shadowOffsetY, d.shadowOffsetY, 0.01f)
        assertEquals(original.glowEnabled, d.glowEnabled)
        assertEquals(original.backgroundColorHex, d.backgroundColorHex)
        assertEquals(original.backgroundOpacity, d.backgroundOpacity, 0.01f)
        assertEquals(TextInAnimation.POP, d.inAnimation)
        assertEquals(TextOutAnimation.SHRINK, d.outAnimation)
        assertEquals(TextLoopAnimation.PULSE, d.loopAnimation)
    }

    /** 6. Independent IN, OUT, and LOOP animations evaluated accurately across timeline timestamps. */
    @Test
    fun workflow06_independentInOutLoopAnimationsEvaluateCorrectly() {
        val layer = StudioLayer(
            id = "anim_1",
            type = LayerType.TEXT,
            text = "Hello World",
            startMs = 1_000L,
            endMs = 6_000L,
            animationDelayMs = 200L,
            inAnimation = TextInAnimation.SLIDE_LEFT,
            inDurationMs = 800L,
            outAnimation = TextOutAnimation.FADE_OUT,
            outDurationMs = 600L,
            loopAnimation = TextLoopAnimation.GLOW_PULSE,
            loopSpeed = 1.5f
        )

        val duringDelay = KeyframeEngine.evaluateLayerAt(layer, 1_100L)
        assertTrue("Before delay finishes, opacity should be hidden", duringDelay.opacity <= 0.01f)

        val midIn = KeyframeEngine.evaluateLayerAt(layer, 1_450L)
        assertTrue("SLIDE_LEFT enters from right (+X) toward 0 mid-IN, got ${midIn.extraTranslateXFraction}", midIn.extraTranslateXFraction > 0.02f)

        val duringLoop = KeyframeEngine.evaluateLayerAt(layer, 3_200L)
        assertTrue("Loop opacity should be visible", duringLoop.opacity > 0.9f)
        assertTrue("Glow pulse factor should stay valid", duringLoop.glowPulseFactor in 0.4f..1.8f)

        val nearOut = KeyframeEngine.evaluateLayerAt(layer, 5_950L)
        assertTrue("FADE_OUT should reduce opacity near endMs, got ${nearOut.opacity}", nearOut.opacity < 0.4f)

        // Typewriter clipping check
        val typewriterLayer = layer.copy(
            inAnimation = TextInAnimation.TYPEWRITER,
            outAnimation = TextOutAnimation.NONE,
            loopAnimation = TextLoopAnimation.NONE
        )
        val midType = KeyframeEngine.evaluateLayerAt(typewriterLayer, 1_600L)
        assertNotNull(midType.typewriterVisibleChars)
        assertTrue(midType.typewriterVisibleChars!! in 1 until typewriterLayer.text.length)

        // Sticker supports IN/OUT/LOOP animations too
        val sticker = StudioLayer(
            id = "stk_anim",
            type = LayerType.STICKER,
            text = "★",
            startMs = 0L,
            endMs = 3_000L,
            inAnimation = TextInAnimation.POP,
            inDurationMs = 400L,
            outAnimation = TextOutAnimation.SHRINK,
            outDurationMs = 400L
        )
        val stickerEnd = KeyframeEngine.evaluateLayerAt(sticker, 2_950L)
        assertTrue("SHRINK should reduce sticker scale near end, got ${stickerEnd.scale}", stickerEnd.scale < 0.6f)
        assertTrue("SHRINK should fade sticker opacity near end, got ${stickerEnd.opacity}", stickerEnd.opacity < 0.45f)
        val stickerFinal = KeyframeEngine.evaluateLayerAt(sticker, 2_990L)
        assertTrue("SHRINK should shrink further at 2990ms, got ${stickerFinal.scale}", stickerFinal.scale < 0.4f)
    }

    /** 7 & 8. Multiple independent layers, timing trim, Z-order reorder, lock/hide, duplicate, delete. */
    @Test
    fun workflow07And08_multiLayerManagementTimingReorderDuplicateDelete() {
        val vm = EditorViewModel()
        val l1 = StudioLayer(id = "t1", type = LayerType.TEXT, name = "Title", text = "First", zIndex = 0, startMs = 0L, endMs = 4000L)
        val l2 = StudioLayer(id = "t2", type = LayerType.TEXT, name = "Subtitle", text = "Second", zIndex = 1, startMs = 1000L, endMs = 5000L, visible = false)
        vm.addStudioLayer(l1)
        vm.addStudioLayer(l2)

        assertFalse(vm.state.value.layers.first { it.id == "t2" }.isActiveAt(2000L))
        assertTrue(vm.state.value.layers.first { it.id == "t1" }.isActiveAt(2000L))

        // Trim timing
        vm.trimLayerTiming("t1", newStartMs = 500L, newEndMs = 3200L)
        val trimmed = vm.state.value.layers.first { it.id == "t1" }
        assertEquals(500L, trimmed.startMs)
        assertEquals(3200L, trimmed.endMs)

        // Z-order reorder
        val beforeZ = vm.state.value.layers.first { it.id == "t1" }.zIndex
        vm.moveLayerZOrder("t1", bringForward = true)
        val afterZ = vm.state.value.layers.first { it.id == "t1" }.zIndex
        assertTrue("Expected zIndex to rise after bringForward", afterZ >= beforeZ)

        // Duplicate & Delete
        vm.duplicateLayer("t1")
        assertEquals(3, vm.state.value.layers.size)
        vm.deleteLayer("t2")
        assertEquals(2, vm.state.value.layers.size)
        assertTrue(vm.state.value.layers.none { it.id == "t2" })
    }

    /** 9. XML round-trip, XXE rejection, external XML detection, and multi-asset missing media inspection. */
    @Test
    fun workflow09_xmlRoundTripSecurityExternalDetectionAndMissingMedia() {
        val missingVideo = Uri.parse("file:///nonexistent_path/clip_missing.mp4")
        val missingAudio = Uri.parse("file:///nonexistent_path/audio_missing.mp3")
        val missingImg = Uri.parse("file:///nonexistent_path/pip_missing.png")
        val missingFont = "/nonexistent_path/urdu_font_missing.ttf"

        val project = LocalProjectRecord(
            id = "xml_rebuild_1",
            title = "XML Rebuild Test",
            clips = listOf(VideoClipItem(id = "v1", uri = missingVideo, label = "Main Clip", originalDurationMs = 5000L, trimEndMs = 5000L)),
            audioTracks = listOf(AudioTrackLayer(id = "a1", title = "BGM", uri = missingAudio, durationMs = 5000L, trimEndMs = 5000L)),
            layers = listOf(
                StudioLayer(
                    id = "tx1",
                    type = LayerType.TEXT,
                    name = "Urdu XML",
                    text = "خاموشی",
                    customFontPath = missingFont,
                    textDirection = TextDirectionMode.RTL,
                    inAnimation = TextInAnimation.FADE_IN,
                    outAnimation = TextOutAnimation.SLIDE_DOWN,
                    loopAnimation = TextLoopAnimation.FLOAT,
                    shadowOpacity = 0.6f,
                    shadowBlurRadius = 9f,
                    backgroundColorHex = 0xFF292725,
                    backgroundOpacity = 0.8f
                ),
                StudioLayer(
                    id = "img1",
                    type = LayerType.IMAGE,
                    name = "Logo Overlay",
                    imageUri = missingImg
                )
            )
        )

        val xml = ProjectXmlCodec.exportToXml(project)
        val parsedResult = ProjectXmlCodec.importFromXml(xml)
        assertTrue("XML re-import failed: ${parsedResult.exceptionOrNull()}", parsedResult.isSuccess)
        val parsed = parsedResult.getOrThrow()
        val parsedText = parsed.layers.first { it.id == "tx1" }
        assertEquals("خاموشی", parsedText.text)
        assertEquals(TextDirectionMode.RTL, parsedText.textDirection)
        assertEquals(TextInAnimation.FADE_IN, parsedText.inAnimation)
        assertEquals(TextOutAnimation.SLIDE_DOWN, parsedText.outAnimation)
        assertEquals(TextLoopAnimation.FLOAT, parsedText.loopAnimation)
        assertEquals(0.6f, parsedText.shadowOpacity, 0.01f)
        assertEquals(9f, parsedText.shadowBlurRadius, 0.01f)
        assertEquals(0xFF292725, parsedText.backgroundColorHex)
        assertEquals(missingFont, parsedText.customFontPath)

        // Multi-asset missing media inspection MUST catch video, audio, image/PiP, AND custom font
        val missing = ProjectXmlCodec.inspectMissingMedia(parsed, app)
        val kinds = missing.map { it.kind }.toSet()
        assertTrue("Expected VIDEO_CLIP missing", ProjectXmlCodec.MissingMediaKind.VIDEO_CLIP in kinds)
        assertTrue("Expected AUDIO_TRACK missing", ProjectXmlCodec.MissingMediaKind.AUDIO_TRACK in kinds)
        assertTrue("Expected LAYER_IMAGE missing", ProjectXmlCodec.MissingMediaKind.LAYER_IMAGE in kinds)
        assertTrue("Expected CUSTOM_FONT missing", ProjectXmlCodec.MissingMediaKind.CUSTOM_FONT in kinds)

        // XXE security rejection
        val xxe = "<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><proEditorProject/>"
        assertTrue(ProjectXmlCodec.importFromXml(xxe).isFailure)

        // External format honest detection
        assertEquals("Alight Motion", ProjectXmlCodec.detectUnsupportedExternalXmlFormat("<scene amver=\"1024\"/>"))
        assertEquals("Premiere Pro / Final Cut 7 (xmeml)", ProjectXmlCodec.detectUnsupportedExternalXmlFormat("<xmeml version=\"5\"/>"))
        assertEquals("Final Cut Pro (fcpxml)", ProjectXmlCodec.detectUnsupportedExternalXmlFormat("<fcpxml version=\"1.9\"/>"))
        assertEquals("MLT / Shotcut", ProjectXmlCodec.detectUnsupportedExternalXmlFormat("<mlt title=\"shot\"/>"))
        assertTrue(ProjectXmlCodec.importFromXml("<scene amver=\"1024\"/>").isFailure)
    }

    /** 10. Adding audio track, sticker, and shape layers works in EditorViewModel. */
    @Test
    fun workflow10_audioStickerAndShapeLayersAdded() {
        val vm = EditorViewModel()
        vm.addAudioTrack(AudioTrackLayer(title = "Acoustic Beat", durationMs = 12_000L, trimEndMs = 12_000L))
        vm.addStickerLayer("★")
        vm.addShapeLayer(ShapeKind.STAR)

        assertEquals(1, vm.state.value.audioTracks.size)
        assertTrue(vm.state.value.layers.any { it.type == LayerType.STICKER })
        assertTrue(vm.state.value.layers.any { it.type == LayerType.SHAPE })
    }

    /** 11. Rendering Urdu text + gradient + outline + background + IN/OUT/LOOP via LayerCompositor & PhotoProcessingEngine. */
    @Test
    fun workflow11_renderUrduGradientOutlineAndBackgroundWithoutCrash() {
        val bmp = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#171717"))

        val layers = listOf(
            StudioLayer(
                id = "urdu_render",
                type = LayerType.TEXT,
                text = "خاموشی کی آواز دل کی زباں ہے",
                font = TextScriptFont.URDU,
                fontSizeSp = 30f,
                posX = 0.5f,
                posY = 0.5f,
                colorHex = 0xFFF2EEE7,
                gradientEndHex = 0xFFD58B72,
                outlineEnabled = true,
                strokeColorHex = 0xFF171717,
                strokeWidthDp = 2.5f,
                shadowEnabled = true,
                shadowOpacity = 0.7f,
                shadowBlurRadius = 8f,
                backgroundPill = true,
                backgroundColorHex = 0xFF292725,
                backgroundOpacity = 0.85f,
                cornerRadiusDp = 12f,
                textDirection = TextDirectionMode.RTL,
                inAnimation = TextInAnimation.FADE_IN,
                inDurationMs = 500L,
                outAnimation = TextOutAnimation.FADE_OUT,
                outDurationMs = 500L,
                loopAnimation = TextLoopAnimation.GLOW_PULSE,
                startMs = 0L,
                endMs = 5_000L
            )
        )

        LayerCompositor.renderAllLayersOnCanvas(app, canvas, 480, 480, layers, emptyMap(), 2_000L)
        val bgPixel = Color.parseColor("#171717")
        var drawnPixels = 0
        for (y in 0 until 480 step 4) {
            for (x in 0 until 480 step 4) {
                if (bmp.getPixel(x, y) != bgPixel) drawnPixels++
            }
        }
        assertTrue("Expected rendered Urdu layer to draw pixels, got $drawnPixels", drawnPixels > 10)

        // PhotoProcessingEngine parity smoke test
        val outPhoto = PhotoProcessingEngine.renderEditedBitmap(
            context = app,
            source = bmp,
            grade = ColorGradeState(),
            aspectRatio = AspectRatioOption.SQUARE_1_1,
            rotationDegrees = 0,
            flipHorizontal = false,
            textLayers = listOf(layers.first().toTextOverlayLayer()),
            stickerLabel = null,
            includeWatermark = true
        )
        assertEquals(480, outPhoto.width)
        assertEquals(480, outPhoto.height)
    }

    /** Helper constructing a real minimal binary sfnt TTF with head, cmap (format 4), and name tables. */
    private fun buildMinimalTtf(familyName: String, includeArabicRange: Boolean): ByteArray {
        val headTable = ByteArray(54)
        val nameBytes = familyName.toByteArray(Charsets.UTF_16BE)
        val nameTableBaos = ByteArrayOutputStream()
        DataOutputStream(nameTableBaos).use { dos ->
            dos.writeShort(0) // format
            dos.writeShort(1) // count
            dos.writeShort(6 + 12) // stringOffset
            // NameRecord (Windows Unicode BMP English, nameID=1 Family)
            dos.writeShort(3) // platformID
            dos.writeShort(1) // encodingID
            dos.writeShort(0x0409) // langID
            dos.writeShort(1) // nameID = Font Family
            dos.writeShort(nameBytes.size)
            dos.writeShort(0) // string offset relative to storage
            dos.write(nameBytes)
        }
        val nameTable = nameTableBaos.toByteArray()

        // cmap format 4 with 2 or 3 segments (Latin, optional Arabic/Urdu, sentinel 0xFFFF)
        val segs = mutableListOf(0x0041 to 0x005A)
        if (includeArabicRange) segs.add(0x0620 to 0x06D5)
        segs.add(0xFFFF to 0xFFFF)
        val segCount = segs.size
        val subLen = 14 + segCount * 2 + 2 + segCount * 6
        val cmapBaos = ByteArrayOutputStream()
        DataOutputStream(cmapBaos).use { dos ->
            dos.writeShort(0) // version
            dos.writeShort(1) // numTables
            dos.writeShort(3) // platformID
            dos.writeShort(1) // encodingID
            dos.writeInt(12)  // subtable offset
            dos.writeShort(4) // format 4
            dos.writeShort(subLen)
            dos.writeShort(0) // language
            dos.writeShort(segCount * 2) // segCountX2
            dos.writeShort(0); dos.writeShort(0); dos.writeShort(0)
            segs.forEach { dos.writeShort(it.second) } // endCodes
            dos.writeShort(0) // reservedPad
            segs.forEach { dos.writeShort(it.first) }  // startCodes
            segs.forEach { dos.writeShort(0) }         // idDeltas
            segs.forEach { dos.writeShort(0) }         // idRangeOffsets
        }
        val cmapTable = cmapBaos.toByteArray()

        val tables = listOf(
            "cmap" to cmapTable,
            "head" to headTable,
            "name" to nameTable
        )
        val headerSize = 12 + tables.size * 16
        var cursor = headerSize
        val offsets = tables.map { (_, data) ->
            val off = cursor
            cursor += data.size
            off
        }

        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            dos.writeInt(0x00010000) // TrueType sfnt version
            dos.writeShort(tables.size)
            dos.writeShort(32); dos.writeShort(1); dos.writeShort(16)
            tables.forEachIndexed { i, (tag, data) ->
                dos.write(tag.toByteArray(StandardCharsets.US_ASCII))
                dos.writeInt(0) // checksum
                dos.writeInt(offsets[i])
                dos.writeInt(data.size)
            }
            tables.forEach { (_, data) -> dos.write(data) }
        }
        return out.toByteArray()
    }
}
