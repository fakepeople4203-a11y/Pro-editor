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
import org.json.JSONObject

private const val TAG = "AiStudioRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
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
                "You are a senior colorist inside Pro Editor by Yaseen Edits. " +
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
