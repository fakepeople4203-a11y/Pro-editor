package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ColorGradeState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import com.example.engine.CaptionSegment
import com.example.engine.UrduCaptionsEngine
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiStudioRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val AUDIO_TIMEOUT_MS = 60_000L
private const val MAX_INLINE_AUDIO_BYTES = 20L * 1024L * 1024L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiColorSuggestion(
    val presetName: String,
    val summary: String,
    val grade: ColorGradeState
)

data class AiCaptionsResult(
    val segments: List<CaptionSegment>,
    val detectedLanguage: String,
    val warning: String? = null
)

class AiStudioRepository {
    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val gradeSchema = Schema.obj(
        properties = mapOf(
            "presetName" to Schema.string(description = "Short creative LUT name"),
            "summary" to Schema.string(description = "One-sentence editing suggestion"),
            "brightness" to Schema.double(description = "Value between -0.4 and 0.4"),
            "contrast" to Schema.double(description = "Value between 0.7 and 1.6"),
            "saturation" to Schema.double(description = "Value between 0.0 and 1.6"),
            "temperature" to Schema.double(description = "Value between -0.6 and 0.6"),
            "tint" to Schema.double(description = "Value between -0.4 and 0.4"),
            "vignette" to Schema.double(description = "Value between 0.0 and 0.7"),
            "fade" to Schema.double(description = "Value between 0.0 and 0.4")
        )
    )

    private fun gradeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = gradeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryGradeModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", gradeConfig(ThinkingLevel.LOW))
    }

    private val fallbackGradeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", gradeConfig(ThinkingLevel.MINIMAL))
    }

    private val captionSegmentSchema = Schema.obj(
        properties = mapOf(
            "startMs" to Schema.integer(description = "Segment start time in milliseconds"),
            "endMs" to Schema.integer(description = "Segment end time in milliseconds"),
            "text" to Schema.string(description = "Transcribed caption line in requested script (Urdu Nastaliq Arabic script when Urdu is requested; NEVER Devanagari/Hindi)"),
            "englishText" to Schema.string(description = "Optional concise English subtitle translation")
        )
    )

    private val captionsResponseSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected spoken language name"),
            "segments" to Schema.array(
                items = captionSegmentSchema,
                description = "Ordered list of timestamped subtitle segments"
            )
        )
    )

    private fun captionsConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = captionsResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryCaptionsModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", captionsConfig(ThinkingLevel.LOW))
    }

    private val fallbackCaptionsModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", captionsConfig(ThinkingLevel.MINIMAL))
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        timeoutMs: Long = PRIMARY_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(timeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(maxOf(FALLBACK_TIMEOUT_MS, timeoutMs)) { block(fallback) }
    }

    fun streamEditingAdvice(prompt: String): Flow<String> = flow {
        val full = runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    emit(sb.toString())
                }
            }
            sb.toString()
        }
        if (full.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }
    }

    suspend fun analyzePhotoForGrade(bitmap: Bitmap, styleGoal: String): AiColorSuggestion {
        val scaled = scaleBitmapForAi(bitmap, maxDim = 1024)
        val promptContent = content {
            image(scaled)
            text(
                "You are a senior colorist inside Pro Editor by Yaseen EditX. " +
                    "Analyze lighting, subject mood, and color balance of this photo. " +
                    "Target look: $styleGoal. Return JSON color grading values."
            )
        }
        val rawJson = runWithFallback(primaryGradeModel, fallbackGradeModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("Model returned empty grading JSON.")
        }
        val json = JSONObject(rawJson)
        val presetName = json.optString("presetName", "AI Grade").take(30)
        val summary = json.optString("summary", "Balanced tones tailored to your frame.")
        val grade = ColorGradeState(
            presetName = presetName,
            brightness = json.optDouble("brightness", 0.0).toFloat().coerceIn(-0.4f, 0.4f),
            contrast = json.optDouble("contrast", 1.1).toFloat().coerceIn(0.7f, 1.6f),
            saturation = json.optDouble("saturation", 1.05).toFloat().coerceIn(0f, 1.6f),
            temperature = json.optDouble("temperature", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
            tint = json.optDouble("tint", 0.0).toFloat().coerceIn(-0.4f, 0.4f),
            vignette = json.optDouble("vignette", 0.15).toFloat().coerceIn(0f, 0.7f),
            fade = json.optDouble("fade", 0.05).toFloat().coerceIn(0f, 0.4f)
        )
        return AiColorSuggestion(presetName, summary, grade)
    }

    /**
     * Transcribes audio bytes into timestamped captions via Firebase AI Logic (Gemini multimodal).
     * When targetLanguage is Urdu (or Punjabi in Urdu script), strictly instructs Arabic/Nastaliq script
     * and flags any Devanagari characters instead of silently displaying Hindi.
     */
    suspend fun generateCaptionsFromAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguage: String = "Urdu"
    ): AiCaptionsResult {
        if (audioBytes.isEmpty()) {
            throw IllegalArgumentException("Selected audio file is empty.")
        }
        if (audioBytes.size.toLong() > MAX_INLINE_AUDIO_BYTES) {
            throw IllegalArgumentException(
                "Audio file exceeds 20 MB inline upload limit (${audioBytes.size / (1024 * 1024)} MB). Please trim or compress the clip first."
            )
        }
        val safeMime = mimeType.ifBlank { "audio/mpeg" }
        val isUrduMode = targetLanguage.equals("Urdu", ignoreCase = true) ||
            targetLanguage.contains("Punjabi", ignoreCase = true)

        val instruction = buildString {
            append("Transcribe the spoken audio accurately into short, natural video subtitle segments with startMs and endMs timestamps in milliseconds. ")
            if (isUrduMode) {
                append("CRITICAL SCRIPT RULE: Output ALL caption 'text' strictly in Urdu Nastaliq (Arabic-Persian Unicode script, e.g. اردو). ")
                append("NEVER output Hindi or Devanagari characters (U+0900..U+097F). ")
                append("Also provide a concise English translation in 'englishText'. ")
            } else if (targetLanguage.equals("Arabic", ignoreCase = true)) {
                append("Output caption 'text' strictly in Arabic script and provide a concise English translation in 'englishText'. ")
            } else {
                append("Output caption 'text' in $targetLanguage. ")
            }
            append("Keep each subtitle segment concise (4–10 words). Do not invent dialogue if there is only music or silence.")
        }

        val promptContent = content {
            inlineData(audioBytes, safeMime)
            text(instruction)
        }

        val rawJson = runWithFallback(
            primary = primaryCaptionsModel,
            fallback = fallbackCaptionsModel,
            timeoutMs = AUDIO_TIMEOUT_MS
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned empty caption output.")
        }
        val root = JSONObject(rawJson)
        val detectedLang = root.optString("detectedLanguage", targetLanguage)
        val arr = root.optJSONArray("segments") ?: JSONArray()
        val parsed = mutableListOf<CaptionSegment>()
        var devanagariFlagged = false

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val text = obj.optString("text", "").trim()
            if (text.isBlank()) continue
            if (isUrduMode && UrduCaptionsEngine.containsDevanagari(text)) {
                devanagariFlagged = true
            }
            val startMs = obj.optLong("startMs", (i * 2500L)).coerceAtLeast(0L)
            val endMs = obj.optLong("endMs", startMs + 2200L).coerceAtLeast(startMs + 350L)
            val eng = obj.optString("englishText", "").trim()
            val rtl = isUrduMode || targetLanguage.equals("Arabic", ignoreCase = true) ||
                text.any { it in '\u0600'..'\u06FF' }
            parsed.add(
                CaptionSegment(
                    startMs = startMs,
                    endMs = endMs,
                    text = text,
                    englishText = eng,
                    isRtl = rtl
                )
            )
        }

        if (parsed.isEmpty()) {
            throw IllegalStateException("No speech segments were detected in this audio clip.")
        }

        val warning = if (devanagariFlagged) {
            "Some segments contained Devanagari (Hindi) script. Please edit or regenerate to ensure pure Urdu Nastaliq script."
        } else null

        return AiCaptionsResult(
            segments = parsed.sortedBy { it.startMs },
            detectedLanguage = detectedLang,
            warning = warning
        )
    }

    suspend fun generateImage(prompt: String): Bitmap {
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageModel.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("No image returned by Gemini model.")
    }

    suspend fun editImage(inputBitmap: Bitmap, instruction: String): Bitmap {
        val scaled = scaleBitmapForAi(inputBitmap, maxDim = 1024)
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageModel.generateContent(
                content {
                    image(scaled)
                    text(instruction)
                }
            )
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("No edited image returned by Gemini model.")
    }

    private fun scaleBitmapForAi(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }
}
