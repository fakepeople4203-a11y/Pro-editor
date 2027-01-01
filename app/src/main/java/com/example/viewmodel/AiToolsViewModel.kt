package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiColorSuggestion
import com.example.data.AiStudioRepository
import com.example.engine.AiImageProcessingEngine
import com.example.engine.BgRemovalResult
import com.example.engine.BgReplaceMode
import com.example.engine.CaptionSegment
import com.example.model.ColorGradeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AiToolsViewModel"

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val text: String) : AiTextUiState
    data class Success(val text: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

sealed interface AiGradeUiState {
    data object Idle : AiGradeUiState
    data object Loading : AiGradeUiState
    data class Success(val suggestion: AiColorSuggestion) : AiGradeUiState
    data class Error(val message: String) : AiGradeUiState
}

sealed interface AiImageUiState {
    data object Idle : AiImageUiState
    data object Loading : AiImageUiState
    data class Success(val bitmap: Bitmap, val prompt: String) : AiImageUiState
    data class Error(val message: String) : AiImageUiState
}

sealed interface AiEnhanceUiState {
    data object Idle : AiEnhanceUiState
    data object Processing : AiEnhanceUiState
    data class Success(val original: Bitmap, val enhanced: Bitmap) : AiEnhanceUiState
    data class Error(val message: String) : AiEnhanceUiState
}

sealed interface AiBgRemovalUiState {
    data object Idle : AiBgRemovalUiState
    data object Processing : AiBgRemovalUiState
    data class Success(val original: Bitmap, val result: BgRemovalResult, val bgMode: BgReplaceMode) : AiBgRemovalUiState
    data class Error(val message: String) : AiBgRemovalUiState
}

sealed interface AiCaptionsUiState {
    data object Idle : AiCaptionsUiState
    data object Loading : AiCaptionsUiState
    data class Success(
        val segments: List<CaptionSegment>,
        val detectedLanguage: String,
        val warning: String? = null
    ) : AiCaptionsUiState
    data class Error(val message: String) : AiCaptionsUiState
}

class AiToolsViewModel(
    private val aiRepository: AiStudioRepository = AiStudioRepository()
) : ViewModel() {

    private val _textState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val textState: StateFlow<AiTextUiState> = _textState.asStateFlow()

    private val _gradeState = MutableStateFlow<AiGradeUiState>(AiGradeUiState.Idle)
    val gradeState: StateFlow<AiGradeUiState> = _gradeState.asStateFlow()

    private val _imageState = MutableStateFlow<AiImageUiState>(AiImageUiState.Idle)
    val imageState: StateFlow<AiImageUiState> = _imageState.asStateFlow()

    private val _enhanceState = MutableStateFlow<AiEnhanceUiState>(AiEnhanceUiState.Idle)
    val enhanceState: StateFlow<AiEnhanceUiState> = _enhanceState.asStateFlow()

    private val _bgRemovalState = MutableStateFlow<AiBgRemovalUiState>(AiBgRemovalUiState.Idle)
    val bgRemovalState: StateFlow<AiBgRemovalUiState> = _bgRemovalState.asStateFlow()

    private val _captionsState = MutableStateFlow<AiCaptionsUiState>(AiCaptionsUiState.Idle)
    val captionsState: StateFlow<AiCaptionsUiState> = _captionsState.asStateFlow()

    fun runAiTextTool(prompt: String, onSuccessCredit: () -> Unit = {}) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _textState.value = AiTextUiState.Loading
            var finalText = ""
            try {
                aiRepository.streamEditingAdvice(prompt).collect { partial ->
                    finalText = partial
                    _textState.value = AiTextUiState.Streaming(partial)
                }
                if (finalText.isNotBlank()) {
                    _textState.value = AiTextUiState.Success(finalText)
                    onSuccessCredit()
                } else {
                    _textState.value = AiTextUiState.Error("No text was returned by the AI model.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI text generation timed out", e)
                _textState.value = AiTextUiState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI text generation failed", e)
                _textState.value = AiTextUiState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun analyzePhotoForColorGrade(bitmap: Bitmap, styleGoal: String, onSuccessCredit: () -> Unit = {}) {
        viewModelScope.launch {
            _gradeState.value = AiGradeUiState.Loading
            try {
                val suggestion = aiRepository.analyzePhotoForGrade(bitmap, styleGoal)
                _gradeState.value = AiGradeUiState.Success(suggestion)
                onSuccessCredit()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI photo analysis timed out", e)
                _gradeState.value = AiGradeUiState.Error("Analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI photo analysis failed", e)
                _gradeState.value = AiGradeUiState.Error(e.localizedMessage ?: "Photo analysis failed.")
            }
        }
    }

    fun analyzePhotoLocallyForColorGrade(bitmap: Bitmap, styleGoal: String) {
        viewModelScope.launch {
            _gradeState.value = AiGradeUiState.Loading
            try {
                val grade = withContext(Dispatchers.IO) {
                    AiImageProcessingEngine.analyzeImageColorGrade(bitmap, styleGoal)
                }
                val summary = "On-device histogram analysis: balanced exposure, contrast & white balance for \"$styleGoal\"."
                _gradeState.value = AiGradeUiState.Success(
                    AiColorSuggestion(
                        presetName = grade.presetName,
                        summary = summary,
                        grade = grade
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local histogram color grade failed", e)
                _gradeState.value = AiGradeUiState.Error(e.localizedMessage ?: "Could not analyze image.")
            }
        }
    }

    fun updateSuggestedGrade(grade: ColorGradeState) {
        val current = _gradeState.value
        if (current is AiGradeUiState.Success) {
            _gradeState.value = current.copy(suggestion = current.suggestion.copy(grade = grade))
        }
    }

    fun runPhotoEnhancer(
        bitmap: Bitmap,
        upscale2x: Boolean,
        denoise: Boolean,
        sharpen: Boolean,
        autoLight: Boolean,
        portraitBoost: Boolean
    ) {
        viewModelScope.launch {
            _enhanceState.value = AiEnhanceUiState.Processing
            try {
                val enhanced = withContext(Dispatchers.IO) {
                    AiImageProcessingEngine.enhancePhoto(
                        src = bitmap,
                        upscale2x = upscale2x,
                        denoise = denoise,
                        sharpen = sharpen,
                        autoLight = autoLight,
                        portraitBoost = portraitBoost
                    )
                }
                _enhanceState.value = AiEnhanceUiState.Success(bitmap, enhanced)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo enhance failed", e)
                _enhanceState.value = AiEnhanceUiState.Error(e.localizedMessage ?: "Photo enhancement failed.")
            }
        }
    }

    fun runBackgroundRemoval(
        bitmap: Bitmap,
        bgMode: BgReplaceMode,
        solidColor: Int,
        customBg: Bitmap?,
        tolerance: Float
    ) {
        viewModelScope.launch {
            _bgRemovalState.value = AiBgRemovalUiState.Processing
            try {
                val result = withContext(Dispatchers.IO) {
                    AiImageProcessingEngine.removeBackground(
                        src = bitmap,
                        bgMode = bgMode,
                        solidColor = solidColor,
                        customBg = customBg,
                        tolerance = tolerance
                    )
                }
                _bgRemovalState.value = AiBgRemovalUiState.Success(bitmap, result, bgMode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Background removal failed", e)
                _bgRemovalState.value = AiBgRemovalUiState.Error(e.localizedMessage ?: "Background removal failed.")
            }
        }
    }

    fun generateCaptionsFromAudio(
        audioBytes: ByteArray,
        mimeType: String,
        targetLanguage: String,
        onSuccessCredit: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _captionsState.value = AiCaptionsUiState.Loading
            try {
                val result = aiRepository.generateCaptionsFromAudio(audioBytes, mimeType, targetLanguage)
                _captionsState.value = AiCaptionsUiState.Success(
                    segments = result.segments,
                    detectedLanguage = result.detectedLanguage,
                    warning = result.warning
                )
                onSuccessCredit()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio caption generation timed out", e)
                _captionsState.value = AiCaptionsUiState.Error("Caption generation timed out. Try a shorter clip.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio caption generation failed", e)
                _captionsState.value = AiCaptionsUiState.Error(
                    e.localizedMessage ?: "Caption generation failed. Check network connection or audio format."
                )
            }
        }
    }

    fun updateCaptionSegment(id: String, updater: (CaptionSegment) -> CaptionSegment) {
        val current = _captionsState.value
        if (current is AiCaptionsUiState.Success) {
            _captionsState.value = current.copy(
                segments = current.segments.map { if (it.id == id) updater(it) else it }
            )
        }
    }

    fun removeCaptionSegment(id: String) {
        val current = _captionsState.value
        if (current is AiCaptionsUiState.Success) {
            _captionsState.value = current.copy(
                segments = current.segments.filterNot { it.id == id }
            )
        }
    }

    fun addManualCaptionSegment(startMs: Long = 0L, durationMs: Long = 2500L, text: String = "نیا کیپشن", isRtl: Boolean = true) {
        val current = _captionsState.value
        val existing = (current as? AiCaptionsUiState.Success)?.segments.orEmpty()
        val nextStart = if (existing.isEmpty()) startMs else (existing.maxOf { it.endMs } + 100L)
        val newSeg = CaptionSegment(
            startMs = nextStart,
            endMs = nextStart + durationMs,
            text = text,
            englishText = "",
            isRtl = isRtl
        )
        _captionsState.value = AiCaptionsUiState.Success(
            segments = existing + newSeg,
            detectedLanguage = (current as? AiCaptionsUiState.Success)?.detectedLanguage ?: "Urdu",
            warning = null
        )
    }

    fun generateAiImage(prompt: String, onSuccessCredit: () -> Unit = {}) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageState.value = AiImageUiState.Loading
            try {
                val bmp = aiRepository.generateImage(prompt)
                _imageState.value = AiImageUiState.Success(bmp, prompt)
                onSuccessCredit()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI image gen timed out", e)
                _imageState.value = AiImageUiState.Error("Image generation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image generation failed", e)
                _imageState.value = AiImageUiState.Error(
                    e.localizedMessage ?: "AI image generation unavailable (may require Firebase Blaze plan)."
                )
            }
        }
    }

    fun editAiImage(inputBitmap: Bitmap, instruction: String, onSuccessCredit: () -> Unit = {}) {
        if (instruction.isBlank()) return
        viewModelScope.launch {
            _imageState.value = AiImageUiState.Loading
            try {
                val bmp = aiRepository.editImage(inputBitmap, instruction)
                _imageState.value = AiImageUiState.Success(bmp, instruction)
                onSuccessCredit()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI image edit timed out", e)
                _imageState.value = AiImageUiState.Error("Image editing timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI image editing failed", e)
                _imageState.value = AiImageUiState.Error(
                    e.localizedMessage ?: "AI image editing unavailable (may require Firebase Blaze plan)."
                )
            }
        }
    }
}
