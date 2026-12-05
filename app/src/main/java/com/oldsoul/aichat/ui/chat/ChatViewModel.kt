package com.oldsoul.aichat.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.data.GeminiRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

/**
 * ViewModel managing chat UI state and coordinating independent streaming prompt requests
 * through [GeminiRepository].
 */
class ChatViewModel(
    private val repository: GeminiRepository = GeminiRepository(),
    private val timeSource: TimeSource = TimeSource.Monotonic
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var nextMessageId = 1L
    private var streamingJob: Job? = null

    fun onPromptChanged(newPrompt: String) {
        _uiState.update { state ->
            state.copy(
                promptInput = newPrompt,
                errorMessage = if (newPrompt.isNotBlank()) null else state.errorMessage
            )
        }
    }

    fun sendPrompt() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        val prompt = currentState.promptInput.trim()
        if (prompt.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please enter a prompt before sending.") }
            return
        }

        val userMessage = ChatMessage(
            id = nextMessageId++,
            text = prompt,
            isUser = true
        )
        val aiMessageId = nextMessageId++

        _uiState.update { state ->
            state.copy(
                promptInput = "",
                messages = state.messages + userMessage,
                isLoading = true,
                errorMessage = null
            )
        }

        streamingJob = viewModelScope.launch {
            val startMark = timeSource.markNow()
            var ttftMs: Long? = null
            var totalTokens: Int? = null
            val responseBuilder = StringBuilder()

            try {
                repository.generateResponseStream(prompt).collect { chunk ->
                    if (chunk.totalTokens != null) {
                        totalTokens = chunk.totalTokens
                    }

                    val chunkText = chunk.text
                    if (!chunkText.isNullOrEmpty()) {
                        if (ttftMs == null) {
                            ttftMs = startMark.elapsedNow().inWholeMilliseconds
                        }
                        responseBuilder.append(chunkText)
                        val updatedText = responseBuilder.toString()

                        _uiState.update { state ->
                            val hasAiMessage = state.messages.any { it.id == aiMessageId }
                            val updatedMessages = if (hasAiMessage) {
                                state.messages.map { message ->
                                    if (message.id == aiMessageId) {
                                        message.copy(text = updatedText)
                                    } else {
                                        message
                                    }
                                }
                            } else {
                                state.messages + ChatMessage(
                                    id = aiMessageId,
                                    text = updatedText,
                                    isUser = false
                                )
                            }
                            state.copy(messages = updatedMessages)
                        }
                    }
                }

                val totalTimeSeconds = startMark.elapsedNow().toDouble(DurationUnit.SECONDS)
                if (responseBuilder.isEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = "Gemini returned an empty response."
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val updatedMessages = state.messages.map { message ->
                            if (message.id == aiMessageId) {
                                message.copy(
                                    totalTokens = totalTokens,
                                    ttftMs = ttftMs,
                                    totalTimeSeconds = totalTimeSeconds
                                )
                            } else {
                                message
                            }
                        }
                        state.copy(
                            messages = updatedMessages,
                            isLoading = false
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage
                            ?: "Failed to get a response from Gemini. Please try again."
                    )
                }
            } finally {
                streamingJob = null
            }
        }
    }

    fun cancelStreaming() {
        streamingJob?.cancel()
        streamingJob = null
        _uiState.update { it.copy(isLoading = false) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
