package com.oldsoul.aichat.ui.crorepati

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.data.fiftyFifty
import com.oldsoul.aichat.data.newGame
import com.oldsoul.aichat.data.prizes
import com.oldsoul.aichat.ui.productionsafe.OFFLINE_ERROR_MESSAGE
import com.oldsoul.aichat.ui.productionsafe.isDeviceOnline
import com.oldsoul.aichat.ui.productionsafe.toAiError
import com.oldsoul.aichat.ui.productionsafe.withRetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QuizViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CrorepatiUiState())
    val uiState: StateFlow<CrorepatiUiState> = _uiState.asStateFlow()

    private val _reportedQuestions = mutableListOf<ReportedQuestion>()
    val reportedQuestions: List<ReportedQuestion>
        get() = _reportedQuestions.toList()

    private var lastTopic: String? = null

    fun selectTopic(topic: String) {
        _uiState.update {
            it.copy(
                selectedTopic = topic,
                customTopic = "",
                error = null
            )
        }
    }

    fun updateCustomTopic(text: String) {
        _uiState.update {
            it.copy(
                customTopic = text,
                selectedTopic = if (text.isNotBlank()) null else it.selectedTopic,
                error = null
            )
        }
    }

    fun start(topic: String = _uiState.value.activeTopic) {
        val trimmedTopic = topic.trim()
        if (trimmedTopic.isBlank() || _uiState.value.isLoading) return

        lastTopic = trimmedTopic

        if (!isDeviceOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = CrorepatiUiState.Error(OFFLINE_ERROR_MESSAGE)
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null
            )
        }

        viewModelScope.launch {
            try {
                val questions = newGame(trimmedTopic)
                if (questions == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = CrorepatiUiState.Error("Those questions didn't pass our checks. Try again.")
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            screen = CrorepatiScreen.Question,
                            isLoading = false,
                            error = null,
                            questions = questions,
                            currentQuestionIndex = 0,
                            selectedOptionIndex = null,
                            eliminatedOptionIndices = emptySet(),
                            fiftyFiftyUsed = false,
                            askAiUsed = false,
                            isHintLoading = false,
                            aiHint = null,
                            hintError = null,
                            reportedCurrentQuestion = false,
                            wonAmount = "₹0",
                            missedQuestion = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = CrorepatiUiState.Error(e.toAiError().message)
                    )
                }
            }
        }
    }

    fun retryStart() {
        val topic = lastTopic ?: _uiState.value.activeTopic
        start(topic)
    }

    fun answer(index: Int) {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.isAnswerRevealed || index in state.eliminatedOptionIndices) return

        val isCorrect = index == question.answer
        val earnedSoFar = if (isCorrect) {
            prizes.getOrElse(state.currentQuestionIndex) { prizes.last() }
        } else if (state.currentQuestionIndex > 0) {
            prizes[state.currentQuestionIndex - 1]
        } else {
            "₹0"
        }

        _uiState.update {
            it.copy(
                selectedOptionIndex = index,
                wonAmount = earnedSoFar,
                missedQuestion = if (isCorrect) null else question
            )
        }
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.isCurrentAnswerCorrect && !state.isLastQuestion) {
            _uiState.update {
                it.copy(
                    currentQuestionIndex = it.currentQuestionIndex + 1,
                    selectedOptionIndex = null,
                    eliminatedOptionIndices = emptySet(),
                    isHintLoading = false,
                    aiHint = null,
                    hintError = null,
                    reportedCurrentQuestion = false
                )
            }
        } else {
            _uiState.update {
                it.copy(screen = CrorepatiScreen.Result)
            }
        }
    }

    fun useFiftyFifty() {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.fiftyFiftyUsed || state.isAnswerRevealed) return

        _uiState.update {
            it.copy(
                fiftyFiftyUsed = true,
                eliminatedOptionIndices = question.fiftyFifty()
            )
        }
    }

    fun askAi() {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.isAnswerRevealed || state.isHintLoading) return
        if (state.askAiUsed && state.hintError == null) return

        if (!isDeviceOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isHintLoading = false,
                    hintError = CrorepatiUiState.Error(OFFLINE_ERROR_MESSAGE)
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                askAiUsed = true,
                isHintLoading = true,
                aiHint = null,
                hintError = null
            )
        }

        val correctAnswer = question.options.getOrNull(question.answer).orEmpty()
        val prompt = """
            Question: ${question.question}
            Options: ${question.options.joinToString(", ")}
            Correct answer (do NOT name or quote this): $correctAnswer
            Give a one-line hint without naming or quoting the answer.
        """.trimIndent()

        viewModelScope.launch {
            try {
                val hint = withRetry { hintModel.generateContent(prompt) }.text?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "Think carefully about the key fact in the question."

                _uiState.update {
                    it.copy(
                        isHintLoading = false,
                        aiHint = hint,
                        hintError = null
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isHintLoading = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isHintLoading = false,
                        hintError = CrorepatiUiState.Error(e.toAiError().message)
                    )
                }
            }
        }
    }

    fun reportWrongAnswer() {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.reportedCurrentQuestion) return

        _reportedQuestions.add(
            ReportedQuestion(
                topic = state.activeTopic,
                question = question
            )
        )
        _uiState.update {
            it.copy(reportedCurrentQuestion = true)
        }
    }

    fun playAgain() {
        val state = _uiState.value
        _uiState.update {
            CrorepatiUiState(
                selectedTopic = state.selectedTopic ?: "Cricket",
                customTopic = if (state.selectedTopic == null) state.customTopic else ""
            )
        }
    }
}
