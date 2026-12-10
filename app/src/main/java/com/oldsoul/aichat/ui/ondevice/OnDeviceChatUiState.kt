package com.oldsoul.aichat.ui.ondevice

sealed interface ModelStatus {
    data object NotLoaded : ModelStatus
    data object Loading : ModelStatus
    data class Loaded(val backend: String, val loadTimeMs: Long) : ModelStatus
}

data class OnDeviceChatMessage(
    val id: Long,
    val text: String,
    val isUser: Boolean,
    val stats: ReplyStats? = null
)

data class OnDeviceChatUiState(
    val modelStatus: ModelStatus = ModelStatus.NotLoaded,
    val isFileMissing: Boolean = false,
    val adbPushCommand: String = "",
    val promptInput: String = "",
    val messages: List<OnDeviceChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val errorMessage: String? = null
)
