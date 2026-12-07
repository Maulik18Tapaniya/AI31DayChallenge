package com.oldsoul.aichat.ui.interviewer

/**
 * Navigation destinations within the Mock Interviewer flow.
 */
sealed interface InterviewDestination {
    data object Setup : InterviewDestination
    data object Interview : InterviewDestination
    data object Scorecard : InterviewDestination
}

data class InterviewMessage(
    val id: Long,
    val text: String,
    val isInterviewer: Boolean
)

data class RequestTokenBar(
    val requestIndex: Int,
    val tokens: Int
)

data class ParsedScorecard(
    val score: Int,
    val strongestAnswer: String,
    val weakestAnswer: String,
    val studyNext: String
)

data class MemoryScorecard(
    val label: String,
    val inputTokens: Int,
    val parsed: ParsedScorecard?,
    val rawReply: String
)

data class ScorecardData(
    val fullMemory: MemoryScorecard? = null,
    val lastThreeTurns: MemoryScorecard? = null
)

/**
 * Single immutable UI state for the entire Mock Interviewer flow.
 */
data class MockInterviewerUiState(
    val destination: InterviewDestination = InterviewDestination.Setup,
    val availableTopics: List<String> = DEFAULT_TOPICS,
    val selectedTopics: Set<String> = setOf("Compose", "Coroutines"),
    val availableLevels: List<String> = DEFAULT_LEVELS,
    val selectedLevel: String = "Mid",
    val currentQuestion: Int = 1,
    val totalQuestions: Int = 5,
    val totalTokens: Int = 0,
    val estimatedCostUsd: Double = 0.0,
    val tokenBars: List<RequestTokenBar> = emptyList(),
    val messages: List<InterviewMessage> = emptyList(),
    val answerInput: String = "",
    val isWaitingForReply: Boolean = false,
    val error: Error? = null,
    val canRetry: Boolean = false,
    val scorecard: ScorecardData = ScorecardData()
) {
    data class Error(val message: String)

    val errorMessage: String?
        get() = error?.message

    companion object {
        val DEFAULT_TOPICS = listOf(
            "Compose",
            "Coroutines",
            "Architecture",
            "Performance",
            "Testing"
        )
        val DEFAULT_LEVELS = listOf("Junior", "Mid", "Senior")
    }
}
