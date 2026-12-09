package com.oldsoul.aichat.ui.ondevice

sealed interface NanoReadyState {
    data object Checking : NanoReadyState
    data class Downloading(val progress: Float) : NanoReadyState
    data object Ready : NanoReadyState
    data object Unavailable : NanoReadyState
}

data class OfflineSummariserUiState(
    val nanoState: NanoReadyState = NanoReadyState.Checking,
    val cloudAllowed: Boolean = true,
    val articleText: String = "",
    val isRunning: Boolean = false,
    val sourceLabel: String? = null,
    val isOnDeviceSource: Boolean = false,
    val summaryText: String = "",
    val firstWordsMs: Long? = null,
    val doneMs: Long? = null,
    val blockedReason: String? = null,
    val errorMessage: String? = null
) {
    val characterCount: Int
        get() = articleText.length

    val estimatedTokens: Int
        get() = estimateTokens(articleText)

    val willUseCloudForLength: Boolean
        get() = estimatedTokens > 3_500
}
