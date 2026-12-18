package com.oldsoul.aichat.ui.yaad

import java.util.UUID

data class ComparedPair(
    val id: String = UUID.randomUUID().toString(),
    val textA: String,
    val textB: String,
    val score: Float,
    val sameMeaning: Boolean = false
)

data class MeaningLabUiState(
    val textA: String = "",
    val textB: String = "",
    val currentScore: Float? = null,
    val isComparing: Boolean = false,
    val history: List<ComparedPair> = emptyList(),
    val modelMissing: Boolean = false,
    val modelFileName: String = "embeddinggemma-2-text-270m.litertlm",
    val packageName: String = "",
    val copiedMessage: String? = null
) {
    val lowestSameScore: Float?
        get() = history.filter { it.sameMeaning }.minOfOrNull { it.score }

    val highestDiffScore: Float?
        get() = history.filterNot { it.sameMeaning }.maxOfOrNull { it.score }
}
