package com.oldsoul.aichat.ui.roast

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.FirebaseAIException
import com.oldsoul.aichat.data.Style
import com.oldsoul.aichat.data.modelFor
import com.oldsoul.aichat.ui.productionsafe.OFFLINE_ERROR_MESSAGE
import com.oldsoul.aichat.ui.productionsafe.collectWithInitialRetry
import com.oldsoul.aichat.ui.productionsafe.isDeviceOnline
import com.oldsoul.aichat.ui.productionsafe.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the Roast My Code screen.
 * Creates and caches one [GenerativeModel] per [Style] and streams replies safely.
 */
class RoastViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val models: Map<Style, GenerativeModel> =
        Style.entries.associateWith { style -> modelFor(style) }

    private val _uiState = MutableStateFlow(RoastUiState())
    val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()

    private var roastJob: Job? = null
    private var lastCode: String? = null
    private var lastStyle: Style? = null

    fun onCodeChanged(newCode: String) {
        _uiState.update { state ->
            state.copy(
                codeInput = newCode,
                error = if (newCode.isNotBlank()) null else state.error
            )
        }
    }

    fun onStyleSelected(style: Style) {
        _uiState.update { it.copy(selectedStyle = style) }
    }

    fun roastCode() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        val trimmedCode = currentState.codeInput.trim()
        if (trimmedCode.isEmpty()) {
            _uiState.update { it.copy(error = RoastUiState.Error("Please paste some Kotlin code to roast.")) }
            return
        }

        lastCode = trimmedCode
        lastStyle = currentState.selectedStyle
        executeRoast(trimmedCode, currentState.selectedStyle)
    }

    fun retry() {
        if (_uiState.value.isLoading) return
        val code = lastCode ?: return
        val style = lastStyle ?: _uiState.value.selectedStyle
        executeRoast(code, style)
    }

    private fun executeRoast(trimmedCode: String, style: Style) {
        if (!isDeviceOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = RoastUiState.Error(OFFLINE_ERROR_MESSAGE)
                )
            }
            return
        }

        roastJob?.cancel()
        val model = models.getValue(style)

        _uiState.update { state ->
            state.copy(
                submittedCode = trimmedCode,
                rawReply = "",
                parsedRoast = null,
                isLoading = true,
                error = null
            )
        }

        roastJob = viewModelScope.launch {
            val replyBuilder = StringBuilder()
            try {
                model.generateContentStream(trimmedCode).collectWithInitialRetry(
                    hasReceivedText = { replyBuilder.isNotEmpty() }
                ) { chunk ->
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
                            error = RoastUiState.Error("Gemini returned an empty response. Tap Retry.")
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
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: FirebaseAIException) {
                Log.e(TAG, "FirebaseAIException during roast: ${e.message}", e)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = RoastUiState.Error(e.toAiError().message)
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error during roast: ${e.message}", e)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = RoastUiState.Error(e.toAiError().message)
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
