package com.oldsoul.aichat.ui.sampling

/**
 * Represents a single candidate word, its softmax probability, and whether it survives
 * the current Top-K and Top-P shortlist.
 */
data class WordProbabilityItem(
    val word: String,
    val probability: Double,
    val isIncluded: Boolean
)

/**
 * Immutable UI state for [SamplingPlaygroundScreen].
 */
data class SamplingPlaygroundUiState(
    val temperature: Float = 1.0f,
    val topK: Int = 6,
    val topP: Float = 0.9f,
    val words: List<WordProbabilityItem> = emptyList(),
    val pickCounts: Map<String, Int> = emptyMap(),
    val totalPicks: Int = 0
)
