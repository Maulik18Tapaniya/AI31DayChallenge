package com.oldsoul.aichat.ui.roast

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.FirebaseAIException
import com.oldsoul.aichat.data.Style
import com.oldsoul.aichat.data.modelFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the Roast My Code screen.
 * Creates and caches one [GenerativeModel] per [Style] and streams replies.
 */
class RoastViewModel : ViewModel() {

    private val models: Map<Style, GenerativeModel> =
        Style.entries.associateWith { style -> modelFor(style) }

    private val _uiState = MutableStateFlow(RoastUiState())
    val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()

    private var roastJob: Job? = null

    fun onCodeChanged(newCode: String) {
        _uiState.update { state ->
            state.copy(
                codeInput = newCode,
                errorMessage = if (newCode.isNotBlank()) null else state.errorMessage
            )
        }
    }

    fun onStyleSelected(style: Style) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun roastCode() {
        val currentState = _uiState.value
        val trimmedCode = currentState.codeInput.trim()
        if (trimmedCode.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please paste some Kotlin code to roast.") }
            return
        }

        roastJob?.cancel()
        val model = models.getValue(currentState.selectedStyle)

        _uiState.update { state ->
            state.copy(
                submittedCode = trimmedCode,
                rawReply = "",
                parsedRoast = null,
                isLoading = true,
                errorMessage = null
            )
        }

        roastJob = viewModelScope.launch {
            val replyBuilder = StringBuilder()
            try {
                model.generateContentStream(trimmedCode).collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) {
                        replyBuilder.append(text)
                        val updatedReply = replyBuilder.toString()
                        _uiState.update { state ->
                            state.copy(
                                rawReply = updatedReply,
                                parsedRoast = RoastParser.parse(updatedReply)
                            )
                        }
                    }
                }

                if (replyBuilder.isBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = "Gemini returned an empty response."
                        )
                    }
                } else {
                    val finalReply = replyBuilder.toString()
                    _uiState.update { state ->
                        state.copy(
                            rawReply = finalReply,
                            parsedRoast = RoastParser.parse(finalReply),
                            isLoading = false
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseAIException) {
                Log.e(TAG, "FirebaseAIException during roast: ${e.message}", e)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Firebase AI error occurred."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error during roast: ${e.message}", e)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to roast code. Please try again."
                    )
                }
            } finally {
                roastJob = null
            }
        }
    }

    private companion object {
        const val TAG = "RoastViewModel"
    }
}
