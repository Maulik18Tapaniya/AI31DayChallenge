package com.oldsoul.aichat.ui.chat

/**
 * Represents a single message bubble displayed in the chat list.
 *
 * Note: Each user prompt is sent independently to Gemini without
 * sending prior messages as conversation history.
 */
data class ChatMessage(
    val id: Long,
    val text: String,
    val isUser: Boolean,
    val totalTokens: Int? = null,
    val ttftMs: Long? = null,
    val totalTimeSeconds: Double? = null
)

/**
 * Immutable UI state for [ChatScreen].
 */
data class ChatUiState(
    val promptInput: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val error: Error? = null
) {
    data class Error(val message: String)
}
