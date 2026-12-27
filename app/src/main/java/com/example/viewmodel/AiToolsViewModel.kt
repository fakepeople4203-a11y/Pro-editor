package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiColorSuggestion
import com.example.data.AiStudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

class AiToolsViewModel(
    private val aiRepository: AiStudioRepository = AiStudioRepository()
) : ViewModel() {

    private val _textState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val textState: StateFlow<AiTextUiState> = _textState.asStateFlow()

    private val _gradeState = MutableStateFlow<AiGradeUiState>(AiGradeUiState.Idle)
    val gradeState: StateFlow<AiGradeUiState> = _gradeState.asStateFlow()

    private val _imageState = MutableStateFlow<AiImageUiState>(AiImageUiState.Idle)
    val imageState: StateFlow<AiImageUiState> = _imageState.asStateFlow()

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
