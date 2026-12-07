package com.oldsoul.aichat.ui.crorepati

import com.oldsoul.aichat.data.Question
import com.oldsoul.aichat.data.prizes

sealed interface CrorepatiScreen {
    data object Topic : CrorepatiScreen
    data object Question : CrorepatiScreen
    data object Result : CrorepatiScreen
}

data class ReportedQuestion(
    val topic: String,
    val question: com.oldsoul.aichat.data.Question
)

val defaultPresetTopics = listOf(
    "Cricket",
    "Bollywood",
    "Space",
    "Indian history",
    "Food",
    "Geography"
)

data class CrorepatiUiState(
    val screen: CrorepatiScreen = CrorepatiScreen.Topic,
    val presetTopics: List<String> = defaultPresetTopics,
    val selectedTopic: String? = "Cricket",
    val customTopic: String = "",
    val isLoading: Boolean = false,
    val error: Error? = null,
    val questions: List<Question> = emptyList(),
    val prizeLadder: List<String> = prizes,
    val currentQuestionIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val eliminatedOptionIndices: Set<Int> = emptySet(),
    val fiftyFiftyUsed: Boolean = false,
    val askAiUsed: Boolean = false,
    val isHintLoading: Boolean = false,
    val aiHint: String? = null,
    val hintError: Error? = null,
    val reportedCurrentQuestion: Boolean = false,
    val wonAmount: String = "₹0",
    val missedQuestion: Question? = null
) {
    data class Error(val message: String)

    val errorMessage: String?
        get() = error?.message
    val activeTopic: String
        get() = customTopic.trim().ifEmpty { selectedTopic.orEmpty() }

    val canStartGame: Boolean
        get() = activeTopic.isNotBlank() && !isLoading

    val currentQuestion: Question?
        get() = questions.getOrNull(currentQuestionIndex)

    val currentPrize: String
        get() = prizeLadder.getOrElse(currentQuestionIndex) { prizeLadder.lastOrNull() ?: "₹0" }

    val isAnswerRevealed: Boolean
        get() = selectedOptionIndex != null

    val isCurrentAnswerCorrect: Boolean
        get() = selectedOptionIndex != null && selectedOptionIndex == currentQuestion?.answer

    val isLastQuestion: Boolean
        get() = currentQuestionIndex >= questions.lastIndex
}
