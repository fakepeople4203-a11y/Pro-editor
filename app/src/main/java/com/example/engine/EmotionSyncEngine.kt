package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.model.AudioTrackLayer
import com.example.model.ColorGradeState
import com.example.model.LayerType
import com.example.model.StudioLayer
import com.example.model.TextAnimationStyle
import com.example.model.TextDirectionMode
import com.example.model.TextInAnimation
import com.example.model.TextLoopAnimation
import com.example.model.TextOutAnimation
import com.example.model.TextScriptFont
import com.example.model.TransitionStyle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class EmotionCategory(
    val id: String,
    val label: String,
    val defaultAccentHex: Long,
    val recommendedTransition: TransitionStyle,
    val recommendedInAnim: TextInAnimation,
    val recommendedOutAnim: TextOutAnimation,
    val recommendedLoopAnim: TextLoopAnimation,
    val recommendedInMs: Long,
    val recommendedOutMs: Long,
    val pauseBetweenLinesMs: Long,
    val suggestedFont: TextScriptFont,
    val visualGuidance: String
) {
    SAD(
        "SAD", "Sad", 0xFF7B8EC8,
        TransitionStyle.FADE_BLACK, TextInAnimation.FADE_IN, TextOutAnimation.FADE_OUT, TextLoopAnimation.NONE,
        900L, 850L, 650L, TextScriptFont.URDU,
        "Soft fade transitions, slower pauses, muted shadows & gentle contrast."
    ),
    EMOTIONAL(
        "EMOTIONAL", "Emotional", 0xFFA78BFA,
        TransitionStyle.CROSS_DISSOLVE, TextInAnimation.BLUR_REVEAL, TextOutAnimation.FADE_OUT, TextLoopAnimation.FLOAT,
        800L, 750L, 550L, TextScriptFont.URDU,
        "Warm soft highlights, breathing pauses & delicate dissolving cuts."
    ),
    ROMANTIC(
        "ROMANTIC", "Romantic", 0xFFF472B6,
        TransitionStyle.CROSS_DISSOLVE, TextInAnimation.BLUR_REVEAL, TextOutAnimation.FADE_OUT, TextLoopAnimation.GLOW_PULSE,
        750L, 700L, 500L, TextScriptFont.CLEAN,
        "Soft warm glow, smooth dissolves & elegant floating typography."
    ),
    HAPPY(
        "HAPPY", "Happy", 0xFFFDE047,
        TransitionStyle.ZOOM_IN, TextInAnimation.POP, TextOutAnimation.ZOOM_OUT, TextLoopAnimation.BOUNCE,
        360L, 320L, 280L, TextScriptFont.CLEAN,
        "Bright balanced warmth, upbeat pop-ins & lively cut pacing."
    ),
    MOTIVATIONAL(
        "MOTIVATIONAL", "Motivational", 0xFF67DCEB,
        TransitionStyle.WHIP_PAN, TextInAnimation.SLIDE_UP, TextOutAnimation.SLIDE_UP, TextLoopAnimation.PULSE,
        380L, 300L, 300L, TextScriptFont.DISPLAY,
        "Bold high-contrast headlines, crisp slide timing & energetic transitions."
    ),
    CINEMATIC(
        "CINEMATIC", "Cinematic", 0xFFE7D4A5,
        TransitionStyle.CROSS_DISSOLVE, TextInAnimation.FADE_IN, TextOutAnimation.FADE_OUT, TextLoopAnimation.WAVE,
        700L, 650L, 480L, TextScriptFont.DISPLAY,
        "Controlled motion, deep vignette, atmospheric letter spacing & timed cuts."
    ),
    DRAMATIC(
        "DRAMATIC", "Dramatic", 0xFFFF6B6B,
        TransitionStyle.GLITCH_FLASH, TextInAnimation.ZOOM_IN, TextOutAnimation.SHRINK, TextLoopAnimation.PULSE,
        340L, 320L, 380L, TextScriptFont.DISPLAY,
        "High contrast shadows, impactful zoom reveals & punchy transition accents."
    ),
    CALM(
        "CALM", "Calm", 0xFF6EE7B7,
        TransitionStyle.CROSS_DISSOLVE, TextInAnimation.FADE_IN, TextOutAnimation.FADE_OUT, TextLoopAnimation.NONE,
        950L, 900L, 700L, TextScriptFont.CLEAN,
        "Airy spacing, gentle exposure & minimal motion distraction."
    ),
    INSPIRATIONAL(
        "INSPIRATIONAL", "Inspirational", 0xFFC084FC,
        TransitionStyle.CROSS_DISSOLVE, TextInAnimation.SLIDE_UP, TextOutAnimation.FADE_OUT, TextLoopAnimation.GLOW_PULSE,
        550L, 500L, 420L, TextScriptFont.DISPLAY,
        "Uplifting clarity, golden highlight lift & rising line entrances."
    );

    companion object {
        fun fromId(id: String?): EmotionCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CINEMATIC
    }
}

enum class EmotionContentType(val id: String, val label: String) {
    POETRY("POETRY", "Poetry"),
    REEL("REEL", "Reel / Short"),
    STORY("STORY", "Story"),
    VLOG("VLOG", "Vlog"),
    PROMO("PROMO", "Promo"),
    STATUS("STATUS", "Status")
}

data class EmotionTextAnalysisResult(
    val primaryEmotion: EmotionCategory,
    val secondaryEmotion: EmotionCategory?,
    val confidence: Float, // 0f..1f proportional to matched cue strength
    val matchedCues: List<String>,
    val lineCount: Int,
    val isRtlScript: Boolean,
    val notes: String
)

data class AudioSilenceSegment(
    val startMs: Long,
    val endMs: Long
)

data class AudioAnalysisReport(
    val available: Boolean,
    val sourceLabel: String = "",
    val durationMs: Long = 0L,
    val beatTimestampsMs: List<Long> = emptyList(),
    val intensityShiftTimestampsMs: List<Long> = emptyList(),
    val silenceSegments: List<AudioSilenceSegment> = emptyList(),
    val energyEnvelope: List<Float> = emptyList(), // normalized 0f..1f across windows
    val estimatedBpm: Int? = null,
    val note: String = ""
)

data class EmotionTimelineSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val lineIndex: Int,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val pauseAfterMs: Long,
    val inAnimation: TextInAnimation,
    val outAnimation: TextOutAnimation,
    val loopAnimation: TextLoopAnimation,
    val inDurationMs: Long,
    val outDurationMs: Long,
    val font: TextScriptFont,
    val colorHex: Long,
    val syncedToBeat: Boolean,
    val rationale: String
)

data class EmotionSyncPlan(
    val emotion: EmotionCategory,
    val contentType: EmotionContentType,
    val suggestedTransition: TransitionStyle,
    val suggestedTransitionDurationMs: Long,
    val suggestedGrade: ColorGradeState,
    val visualNotes: String,
    val lineSuggestions: List<EmotionTimelineSuggestion>,
    val transitionEventTimestampsMs: List<Long>
)

/**
 * Real on-device Emotion Sync Engine:
 * - Deterministic multilingual text/poetry tone analyzer (EN / UR / Roman Urdu / AR).
 * - Real MediaExtractor + MediaCodec PCM RMS audio analyzer for beats, intensity shifts,
 *   silences, and median-interval BPM (never invents fake beat results!).
 */
object EmotionSyncEngine {

    private val keywordMap: Map<EmotionCategory, List<String>> = mapOf(
        EmotionCategory.SAD to listOf(
            "sad", "alone", "lonely", "tears", "cry", "broken", "hurt", "miss", "goodbye", "pain", "empty", "lost", "dark", "rain", "silent", "fade",
            "dukh", "dard", "udaas", "tanhai", "aansu", "alvida", "yaad", "khamosh", "gham", "toot", "bichhad",
            "دکھ", "درد", "اداس", "تنہائی", "آنسو", "خاموش", "غم", "یاد", "جدائی", "حزين", "وداع", "دموع", "وحدة"
        ),
        EmotionCategory.EMOTIONAL to listOf(
            "heart", "soul", "feel", "memory", "memories", "forever", "deep", "story", "tears", "sorry", "forgive", "home", "mother", "father",
            "dil", "jazbaat", "ehsaas", "zindagi", "maa", "baap", "rishta", "mohabbat", "dua", "waqt",
            "دل", "جذبات", "احساس", "زندگی", "ماں", "دعا", "وقت", "مشاعر", "قلب", "ذكريات"
        ),
        EmotionCategory.ROMANTIC to listOf(
            "love", "kiss", "rose", "darling", "baby", "sweetheart", "yours", "moon", "together", "hug", "beautiful", "eyes", "stars",
            "ishq", "pyar", "mohabbat", "chaand", "saath", "humsafar", "sanam", "dilruba", "nazar", "khubsurat",
            "عشق", "پیار", "محبت", "چاند", "ہمسفر", "نظر", "خوبصورت", "حب", "حبيبي", "قمر", "رومانس"
        ),
        EmotionCategory.HAPPY to listOf(
            "happy", "smile", "laugh", "fun", "party", "yay", "joy", "sunshine", "celebrate", "dance", "bright", "weekend", "awesome", "friends",
            "khushi", "muskan", "hansi", "jashn", "maza", "eid", "dost", "mubarak",
            "خوشی", "مسکان", "ہنسی", "جشن", "مبارک", "دوست", "سعيد", "فرح", "ابتسامة"
        ),
        EmotionCategory.MOTIVATIONAL to listOf(
            "never", "give up", "rise", "grind", "work", "focus", "win", "champion", "strong", "power", "hustle", "build", "discipline", "goal", "achieve", "success", "push",
            "mehnat", "jeet", "himmat", "kamyabi", "junoon", "hausla", "irada", "waqt badlega",
            "محنت", "جیت", "ہمت", "کامیابی", "جنون", "حوصلہ", "ارادہ", "نجاح", "قوة", "هدف"
        ),
        EmotionCategory.CINEMATIC to listOf(
            "cinema", "film", "night", "horizon", "shadow", "city", "lights", "road", "journey", "ocean", "sky", "storm", "sunset", "mountains", "epic",
            "raat", "safar", "shaam", "manzar", "asman", "samandar", "pahad", "siyah",
            "رات", "سفر", "شام", "منظر", "آسمان", "سمندر", "سينما", "ليل", "طريق"
        ),
        EmotionCategory.DRAMATIC to listOf(
            "war", "fire", "thunder", "warning", "truth", "betray", "revenge", "shock", "clash", "blood", "battle", "danger", "destiny", "silence before", "collapse",
            "aag", "toofan", "jung", "sach", "dhoka", "inteqam", "khatra", "taqdeer",
            "آگ", "طوفان", "جنگ", "سچ", "تقدیر", "عاصفة", "معركة", "نار"
        ),
        EmotionCategory.CALM to listOf(
            "calm", "peace", "breathe", "quiet", "slow", "gentle", "nature", "morning", "breeze", "forest", "tea", "coffee", "relax", "still", "soft",
            "sukoon", "shanti", "subah", "hawa", "chaye", "aaram", "fiza",
            "سکون", "صبح", "ہوا", "چائے", "آرام", "سلام", "هدوء", "صباح", "طبيعة"
        ),
        EmotionCategory.INSPIRATIONAL to listOf(
            "dream", "hope", "believe", "shine", "inspire", "future", "light", "grace", "blessed", "grateful", "thankful", "magic", "grow", "faith",
            "umeed", "khwab", "roshni", "shukr", "yaqeen", "behtareen", "barkat", "dua",
            "امید", "خواب", "روشنی", "شکر", "یقین", "برکت", "أمل", "حلم", "نور"
        )
    )

    fun analyzeText(rawText: String, fallbackEmotion: EmotionCategory = EmotionCategory.CINEMATIC): EmotionTextAnalysisResult {
        val text = rawText.trim()
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val isRtl = FontFileValidator.containsArabicOrUrdu(text)
        if (text.isEmpty()) {
            return EmotionTextAnalysisResult(
                primaryEmotion = fallbackEmotion,
                secondaryEmotion = null,
                confidence = 0f,
                matchedCues = emptyList(),
                lineCount = 0,
                isRtlScript = false,
                notes = "Enter lyrics, poetry, or captions above to run tone analysis."
            )
        }

        val lower = text.lowercase()
        val scores = mutableMapOf<EmotionCategory, Int>()
        val cuesByEmotion = mutableMapOf<EmotionCategory, MutableList<String>>()

        keywordMap.forEach { (cat, words) ->
            words.forEach { word ->
                val hit = if (word.all { it.code < 128 && it.isLetter() } && !word.contains(' ')) {
                    Regex("""\b${Regex.escape(word)}\b""").containsMatchIn(lower)
                } else {
                    lower.contains(word)
                }
                if (hit) {
                    scores[cat] = (scores[cat] ?: 0) + 2
                    cuesByEmotion.getOrPut(cat) { mutableListOf() }.add(word)
                }
            }
        }

        // Punctuation & structure cues
        val exclamations = text.count { it == '!' }
        val ellipses = Regex("""\.{2,}|…""").findAll(text).count()
        if (exclamations >= 1) {
            scores[EmotionCategory.MOTIVATIONAL] = (scores[EmotionCategory.MOTIVATIONAL] ?: 0) + 1
            scores[EmotionCategory.HAPPY] = (scores[EmotionCategory.HAPPY] ?: 0) + 1
        }
        if (ellipses >= 1) {
            scores[EmotionCategory.SAD] = (scores[EmotionCategory.SAD] ?: 0) + 1
            scores[EmotionCategory.EMOTIONAL] = (scores[EmotionCategory.EMOTIONAL] ?: 0) + 1
        }
        if (isRtl && lines.size >= 2) {
            scores[EmotionCategory.EMOTIONAL] = (scores[EmotionCategory.EMOTIONAL] ?: 0) + 1
        }

        val ranked = scores.entries.sortedByDescending { it.value }
        if (ranked.isEmpty()) {
            return EmotionTextAnalysisResult(
                primaryEmotion = fallbackEmotion,
                secondaryEmotion = null,
                confidence = 0.15f,
                matchedCues = emptyList(),
                lineCount = lines.size,
                isRtlScript = isRtl,
                notes = "No strong emotional keywords matched; defaulting to ${fallbackEmotion.label}. You can pick any mood manually."
            )
        }

        val primary = ranked[0].key
        val primaryScore = ranked[0].value
        val secondary = ranked.getOrNull(1)?.takeIf { it.value >= 2 }?.key
        val totalScore = ranked.sumOf { it.value }.coerceAtLeast(1)
        val confidence = ((primaryScore.toFloat() / totalScore.toFloat()) * 0.65f + (primaryScore.coerceAtMost(8) / 8f) * 0.35f)
            .coerceIn(0.20f, 0.96f)
        val cues = cuesByEmotion[primary].orEmpty().distinct().take(6)

        val notes = buildString {
            append("Detected ${primary.label}")
            if (secondary != null) append(" with ${secondary.label} undertones")
            if (cues.isNotEmpty()) append(" from cues: ${cues.joinToString(", ")}.")
            else append(" from punctuation & line cadence.")
        }

        return EmotionTextAnalysisResult(
            primaryEmotion = primary,
            secondaryEmotion = secondary,
            confidence = confidence,
            matchedCues = cues,
            lineCount = lines.size,
            isRtlScript = isRtl,
            notes = notes
        )
    }

    /**
     * Pure DSP analysis of mono/interleaved PCM float samples (-1f..1f).
     * Shared by real MediaCodec decoding AND deterministic Robolectric unit tests.
     */
    fun analyzePcmSamples(
        samples: FloatArray,
        sampleRate: Int,
        durationMs: Long,
        sourceLabel: String = "Audio Track"
    ): AudioAnalysisReport {
        if (samples.isEmpty() || sampleRate <= 0 || durationMs <= 0L) {
            return AudioAnalysisReport(
                available = false,
                sourceLabel = sourceLabel,
                note = "No PCM audio samples available for analysis."
            )
        }
        val windowMs = 100L
        val windowSize = max(64, ((sampleRate * windowMs) / 1000L).toInt())
        val windowRms = mutableListOf<Float>()

        var pos = 0
        while (pos < samples.size) {
            val end = min(samples.size, pos + windowSize)
            var sumSq = 0.0
            for (i in pos until end) {
                val v = samples[i].toDouble()
                sumSq += v * v
            }
            windowRms.add(sqrt(sumSq / max(1, end - pos)).toFloat())
            pos = end
        }
        if (windowRms.isEmpty()) {
            return AudioAnalysisReport(available = false, sourceLabel = sourceLabel, note = "Audio buffer was empty.")
        }

        val maxRms = windowRms.maxOrNull()?.takeIf { it > 0.0005f }
            ?: return AudioAnalysisReport(
                available = true,
                sourceLabel = sourceLabel,
                durationMs = durationMs,
                energyEnvelope = List(min(32, windowRms.size)) { 0f },
                silenceSegments = listOf(AudioSilenceSegment(0L, durationMs)),
                estimatedBpm = null,
                note = "Track is nearly silent; no beats detected."
            )

        val norm = windowRms.map { (it / maxRms).coerceIn(0f, 1f) }
        val meanEnergy = norm.average().toFloat()

        // 1. Detect real onset / beat peaks (energy exceeds local average * 1.38 and rises over previous window)
        val beats = mutableListOf<Long>()
        val minBeatSpacingMs = 280L
        for (i in 1 until norm.size - 1) {
            val lo = max(0, i - 4)
            val hi = min(norm.size, i + 5)
            var localSum = 0f
            for (j in lo until hi) localSum += norm[j]
            val localMean = localSum / (hi - lo)
            val v = norm[i]
            val isLocalPeak = v >= norm[i - 1] && v >= norm[i + 1]
            if (isLocalPeak && v > max(0.38f, localMean * 1.32f) && (v - norm[i - 1]) > 0.08f) {
                val tMs = i * windowMs
                if (beats.isEmpty() || tMs - beats.last() >= minBeatSpacingMs) {
                    beats.add(tMs)
                }
            }
        }

        // 2. Estimate BPM from median inter-beat interval (null if fewer than 3 rhythmic peaks)
        val bpm = if (beats.size >= 3) {
            val intervals = beats.zipWithNext { a, b -> b - a }.filter { it in 280L..1600L }.sorted()
            if (intervals.size >= 2) {
                val medianMs = intervals[intervals.size / 2]
                (60_000f / medianMs.toFloat()).toInt().coerceIn(45, 210)
            } else null
        } else null

        // 3. Detect major intensity shifts (drops / swells > 0.32 delta across 400ms)
        val shifts = mutableListOf<Long>()
        val shiftStep = 4
        for (i in shiftStep until norm.size) {
            val delta = abs(norm[i] - norm[i - shiftStep])
            val tMs = i * windowMs
            if (delta >= 0.34f && (shifts.isEmpty() || tMs - shifts.last() >= 1_200L)) {
                shifts.add(tMs)
            }
        }

        // 4. Detect silence / pause segments (< 0.09 normalized RMS for >= 250ms)
        val silences = mutableListOf<AudioSilenceSegment>()
        var silStartIdx = -1
        for (i in norm.indices) {
            val silent = norm[i] < 0.09f
            if (silent && silStartIdx == -1) {
                silStartIdx = i
            } else if (!silent && silStartIdx != -1) {
                val startMs = silStartIdx * windowMs
                val endMs = i * windowMs
                if (endMs - startMs >= 250L) silences.add(AudioSilenceSegment(startMs, endMs))
                silStartIdx = -1
            }
        }
        if (silStartIdx != -1) {
            val startMs = silStartIdx * windowMs
            if (durationMs - startMs >= 250L) silences.add(AudioSilenceSegment(startMs, durationMs))
        }

        // Downsample envelope to 36 bars for lightweight Timeline Preview UI
        val targetBars = 36
        val downsampled = if (norm.size <= targetBars) norm else {
            List(targetBars) { b ->
                val s = (b * norm.size) / targetBars
                val e = max(s + 1, ((b + 1) * norm.size) / targetBars)
                norm.subList(s, min(e, norm.size)).average().toFloat()
            }
        }

        val note = buildString {
            append("Measured ${beats.size} beat peak${if (beats.size == 1) "" else "s"}")
            if (bpm != null) append(" (~$bpm BPM)") else append(" (tempo inconclusive)")
            append(", ${shifts.size} intensity shift${if (shifts.size == 1) "" else "s"}, ")
            append("${silences.size} pause${if (silences.size == 1) "" else "s"}.")
            if (meanEnergy < 0.2f) append(" Overall low volume.")
        }

        return AudioAnalysisReport(
            available = true,
            sourceLabel = sourceLabel,
            durationMs = durationMs,
            beatTimestampsMs = beats,
            intensityShiftTimestampsMs = shifts,
            silenceSegments = silences,
            energyEnvelope = downsampled,
            estimatedBpm = bpm,
            note = note
        )
    }

    /**
     * Decodes up to the first 30 seconds of a real Android audio URI via MediaExtractor + MediaCodec
     * and runs genuine RMS / onset / silence / BPM analysis.
     */
    fun analyzeAudioUri(context: Context, uri: Uri, label: String): AudioAnalysisReport {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    format = f
                    break
                }
            }
            if (audioTrackIdx == -1 || format == null) {
                return AudioAnalysisReport(available = false, sourceLabel = label, note = "No audio stream found in selected file.")
            }

            extractor.selectTrack(audioTrackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
            val maxAnalyzeUs = min(if (durationUs > 0) durationUs else 30_000_000L, 30_000_000L)

            val c = MediaCodec.createDecoderByType(mime)
            codec = c
            c.configure(format, null, null, 0)
            c.start()

            val info = MediaCodec.BufferInfo()
            val collected = ArrayList<Float>(min(sampleRate * 8, 250_000))
            val decimate = max(1, (sampleRate / 4000).coerceAtLeast(1)) // ~4kHz mono sufficient for beat RMS
            var sampleCursor = 0
            var inputDone = false
            var outputDone = false
            var loops = 0

            while (!outputDone && loops < 3000) {
                loops++
                if (!inputDone) {
                    val inIdx = c.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = c.getInputBuffer(inIdx)
                        if (buf != null) {
                            val size = extractor.readSampleData(buf, 0)
                            val pts = extractor.sampleTime
                            if (size < 0 || (pts > maxAnalyzeUs && pts > 0)) {
                                c.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                c.queueInputBuffer(inIdx, 0, size, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIdx = c.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    val outBuf: ByteBuffer? = c.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shorts = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frameStep = max(1, channels)
                        var idx = 0
                        while (idx + frameStep <= shorts.remaining() && collected.size < 250_000) {
                            if (sampleCursor % decimate == 0) {
                                collected.add(shorts.get(idx) / 32768f)
                            }
                            sampleCursor++
                            idx += frameStep
                        }
                    }
                    c.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
            }

            val effRate = max(100, sampleRate / decimate)
            val measuredDurMs = if (durationUs > 0L) durationUs / 1000L else ((collected.size * 1000L) / effRate)
            analyzePcmSamples(collected.toFloatArray(), effRate, measuredDurMs, label)
        } catch (e: Exception) {
            AudioAnalysisReport(
                available = false,
                sourceLabel = label,
                note = "Could not decode audio stream (${e.message ?: "unsupported codec"})."
            )
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    /** Fallback envelope-based analysis for in-app synthesized/recorded tracks without a decodable URI. */
    fun analyzeAudioTrackFallback(track: AudioTrackLayer): AudioAnalysisReport {
        val env = track.waveform.ifEmpty { return AudioAnalysisReport(available = false, sourceLabel = track.title, note = "No waveform data stored on track.") }
        val dur = track.trimmedDurationMs.coerceAtLeast(1000L)
        val windowMs = max(100L, dur / env.size)
        val peaks = mutableListOf<Long>()
        for (i in 1 until env.size - 1) {
            if (env[i] > 0.65f && env[i] >= env[i - 1] && env[i] >= env[i + 1]) {
                val t = track.startOffsetMs + i * windowMs
                if (peaks.isEmpty() || t - peaks.last() >= 350L) peaks.add(t)
            }
        }
        return AudioAnalysisReport(
            available = true,
            sourceLabel = "${track.title} (waveform envelope)",
            durationMs = dur,
            beatTimestampsMs = peaks,
            intensityShiftTimestampsMs = peaks.filterIndexed { idx, _ -> idx % 3 == 0 },
            silenceSegments = emptyList(),
            energyEnvelope = env,
            estimatedBpm = null,
            note = "Derived ${peaks.size} peak marker${if (peaks.size == 1) "" else "s"} from stored track waveform (BPM requires decodable audio file)."
        )
    }

    fun suggestedGradeForEmotion(emotion: EmotionCategory): ColorGradeState = when (emotion) {
        EmotionCategory.SAD -> ColorGradeState("Sad Mood", brightness = -0.06f, contrast = 1.06f, saturation = 0.72f, temperature = -0.22f, fade = 0.16f, vignette = 0.36f)
        EmotionCategory.EMOTIONAL -> ColorGradeState("Emotional Tone", brightness = -0.03f, contrast = 1.12f, saturation = 0.88f, temperature = 0.12f, fade = 0.14f, vignette = 0.28f)
        EmotionCategory.ROMANTIC -> ColorGradeState("Romantic Glow", brightness = 0.05f, contrast = 1.06f, saturation = 1.10f, temperature = 0.20f, tint = 0.14f, fade = 0.10f, vignette = 0.20f)
        EmotionCategory.HAPPY -> ColorGradeState("Happy Lift", brightness = 0.07f, contrast = 1.14f, saturation = 1.24f, temperature = 0.18f, vibrance = 0.22f)
        EmotionCategory.MOTIVATIONAL -> ColorGradeState("Motivational Punch", brightness = 0.02f, contrast = 1.26f, saturation = 1.14f, sharpen = 0.25f, vignette = 0.22f)
        EmotionCategory.CINEMATIC -> ColorGradeState("Cinematic Balance", brightness = -0.04f, contrast = 1.22f, saturation = 0.96f, temperature = 0.06f, vignette = 0.34f, grain = 0.08f)
        EmotionCategory.DRAMATIC -> ColorGradeState("Dramatic Depth", brightness = -0.08f, contrast = 1.38f, saturation = 0.90f, shadows = -0.20f, vignette = 0.44f, sharpen = 0.22f)
        EmotionCategory.CALM -> ColorGradeState("Calm Serenity", brightness = 0.04f, contrast = 0.96f, saturation = 0.88f, temperature = -0.08f, fade = 0.12f)
        EmotionCategory.INSPIRATIONAL -> ColorGradeState("Inspirational Gold", brightness = 0.05f, contrast = 1.16f, saturation = 1.18f, temperature = 0.24f, highlights = 0.08f, vignette = 0.16f)
    }

    /**
     * Builds a reviewable, non-destructive timeline sync plan pairing text lines
     * with measured audio events & pauses (or even pacing when no audio is present).
     */
    fun generatePlan(
        rawText: String,
        emotion: EmotionCategory,
        contentType: EmotionContentType,
        totalDurationMs: Long,
        audioReport: AudioAnalysisReport?,
        animationIntensity: Float = 1f,
        beatSyncEnabled: Boolean = true,
        customFontOverride: TextScriptFont? = null,
        customColorOverride: Long? = null,
        customInAnimOverride: TextInAnimation? = null,
        customOutAnimOverride: TextOutAnimation? = null
    ): EmotionSyncPlan {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("Your story begins here") }

        val targetTotalMs = max(
            totalDurationMs.coerceAtLeast(0L),
            (audioReport?.takeIf { it.available }?.durationMs ?: 0L)
        ).coerceAtLeast((lines.size * 3_200L).coerceAtLeast(6_000L))

        val isRtl = FontFileValidator.containsArabicOrUrdu(rawText)
        val intensity = animationIntensity.coerceIn(0.4f, 1.4f)
        val inAnim = customInAnimOverride ?: emotion.recommendedInAnim
        val outAnim = customOutAnimOverride ?: emotion.recommendedOutAnim
        val loopAnim = if (intensity < 0.7f) TextLoopAnimation.NONE else emotion.recommendedLoopAnim
        val inDur = (emotion.recommendedInMs / intensity).toLong().coerceIn(220L, 1400L)
        val outDur = (emotion.recommendedOutMs / intensity).toLong().coerceIn(200L, 1200L)
        val pauseMs = when (contentType) {
            EmotionContentType.POETRY -> (emotion.pauseBetweenLinesMs * 1.15f).toLong()
            EmotionContentType.REEL -> (emotion.pauseBetweenLinesMs * 0.65f).toLong()
            EmotionContentType.PROMO -> (emotion.pauseBetweenLinesMs * 0.55f).toLong()
            else -> emotion.pauseBetweenLinesMs
        }.coerceIn(150L, 1200L)

        val font = customFontOverride ?: if (isRtl) TextScriptFont.URDU else emotion.suggestedFont
        val colorHex = customColorOverride ?: 0xFFF5F3FF

        val usableBeats = if (beatSyncEnabled && audioReport?.available == true) audioReport.beatTimestampsMs else emptyList()
        val usableShifts = if (beatSyncEnabled && audioReport?.available == true) audioReport.intensityShiftTimestampsMs else emptyList()

        val totalPauseBudget = pauseMs * (lines.size - 1).coerceAtLeast(0)
        val avgLineMs = ((targetTotalMs - totalPauseBudget) / lines.size).coerceAtLeast(1_200L)

        val suggestions = mutableListOf<EmotionTimelineSuggestion>()
        var cursor = 250L
        lines.forEachIndexed { idx, line ->
            var syncedToBeat = false
            val targetStart = if (usableBeats.isNotEmpty() && idx > 0) {
                val snapped = usableBeats.firstOrNull { it >= cursor - 350L && it <= cursor + 650L }
                if (snapped != null) {
                    syncedToBeat = true
                    snapped
                } else cursor
            } else if (usableBeats.isNotEmpty() && idx == 0) {
                val firstBeat = usableBeats.firstOrNull { it <= 900L }
                if (firstBeat != null) {
                    syncedToBeat = true
                    firstBeat
                } else cursor
            } else cursor

            val endMs = (targetStart + avgLineMs).coerceAtMost(targetTotalMs)
            val rationale = buildString {
                if (syncedToBeat) append("Aligned to detected audio beat peak. ")
                else append("Evenly paced for ${contentType.label.lowercase()}. ")
                append("${inAnim.label} (${inDur}ms) → ${outAnim.label} (${outDur}ms).")
            }

            suggestions.add(
                EmotionTimelineSuggestion(
                    lineIndex = idx,
                    text = line,
                    startMs = targetStart,
                    endMs = max(targetStart + 900L, endMs),
                    pauseAfterMs = if (idx < lines.lastIndex) pauseMs else 0L,
                    inAnimation = inAnim,
                    outAnimation = outAnim,
                    loopAnimation = loopAnim,
                    inDurationMs = inDur,
                    outDurationMs = outDur,
                    font = font,
                    colorHex = colorHex,
                    syncedToBeat = syncedToBeat,
                    rationale = rationale
                )
            )
            cursor = max(targetStart + 900L, endMs) + pauseMs
        }

        val transitionDur = when (emotion) {
            EmotionCategory.SAD, EmotionCategory.CALM -> 750L
            EmotionCategory.EMOTIONAL, EmotionCategory.ROMANTIC -> 600L
            EmotionCategory.DRAMATIC, EmotionCategory.MOTIVATIONAL -> 320L
            else -> 480L
        }

        return EmotionSyncPlan(
            emotion = emotion,
            contentType = contentType,
            suggestedTransition = emotion.recommendedTransition,
            suggestedTransitionDurationMs = transitionDur,
            suggestedGrade = suggestedGradeForEmotion(emotion),
            visualNotes = emotion.visualGuidance,
            lineSuggestions = suggestions,
            transitionEventTimestampsMs = usableShifts.ifEmpty { usableBeats.filterIndexed { i, _ -> i % 4 == 0 }.take(6) }
        )
    }

    /**
     * Converts selected review suggestions into non-destructive StudioLayers ready to insert
     * onto the editor timeline inside an undoable snapshot.
     */
    fun buildLayersFromPlan(
        plan: EmotionSyncPlan,
        selectedIds: Set<String>
    ): List<StudioLayer> {
        val chosen = plan.lineSuggestions.filter { it.id in selectedIds }
        return chosen.mapIndexed { idx, s ->
            val isRtl = FontFileValidator.containsArabicOrUrdu(s.text)
            StudioLayer(
                name = "${plan.emotion.label} #${idx + 1}",
                type = LayerType.TEXT,
                text = s.text,
                startMs = s.startMs,
                endMs = s.endMs,
                posX = 0.5f,
                posY = 0.74f,
                font = s.font,
                fontSizeSp = if (isRtl) 30f else 26f,
                fontWeightBold = !isRtl && plan.emotion in listOf(EmotionCategory.MOTIVATIONAL, EmotionCategory.DRAMATIC),
                lineHeightMultiplier = if (isRtl) 1.45f else 1.22f,
                textDirection = if (isRtl) TextDirectionMode.RTL else TextDirectionMode.AUTO,
                colorHex = s.colorHex,
                outlineEnabled = plan.emotion in listOf(EmotionCategory.MOTIVATIONAL, EmotionCategory.DRAMATIC),
                strokeColorHex = 0xFF101426,
                strokeWidthDp = 2.2f,
                shadowEnabled = true,
                shadowOpacity = 0.78f,
                animation = TextAnimationStyle.FADE,
                inAnimation = s.inAnimation,
                inDurationMs = s.inDurationMs,
                outAnimation = s.outAnimation,
                outDurationMs = s.outDurationMs,
                loopAnimation = s.loopAnimation,
                isRtl = isRtl
            )
        }
    }
}
