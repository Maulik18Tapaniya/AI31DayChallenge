package com.oldsoul.aichat.ui.roast

import com.oldsoul.aichat.data.Style

/**
 * Structured roast output parsed from Gemini's labeled response.
 */
data class ParsedRoast(
    val roast: String,
    val fix: String,
    val score: Int
)

/**
 * Immutable UI state for [RoastScreen].
 */
data class RoastUiState(
    val codeInput: String = "",
    val submittedCode: String = "",
    val selectedStyle: Style = Style.EXAMPLES,
    val rawReply: String = "",
    val parsedRoast: ParsedRoast? = null,
    val isLoading: Boolean = false,
    val error: Error? = null
) {
    data class Error(val message: String)
}
