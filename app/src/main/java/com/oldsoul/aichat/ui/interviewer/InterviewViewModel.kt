package com.oldsoul.aichat.ui.interviewer

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.type.FirebaseAIException
import com.oldsoul.aichat.data.Usage
import com.oldsoul.aichat.data.usage
import com.oldsoul.aichat.ui.interview.Interview
import com.oldsoul.aichat.ui.interview.Memory
import com.oldsoul.aichat.ui.productionsafe.OFFLINE_ERROR_MESSAGE
import com.oldsoul.aichat.ui.productionsafe.isDeviceOnline
import com.oldsoul.aichat.ui.productionsafe.toAiError
import com.oldsoul.aichat.utils.modelFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel managing the 5-question Mock Interviewer session using [Interview]
 * and [StateFlow], surviving configuration changes and screen rotation.
 */
class InterviewViewModel(
    application: Application
) : AndroidViewModel(application) {

    private sealed interface PendingAction {
        data object Start : PendingAction
        data class SubmitAnswer(val questionNumber: Int, val answer: String) : PendingAction
    }

    private val _uiState = MutableStateFlow(MockInterviewerUiState())
    val uiState: StateFlow<MockInterviewerUiState> = _uiState.asStateFlow()

    private var interview: Interview? = null
    private var pendingAction: PendingAction? = null
    private var activeJob: Job? = null
    private var nextMessageId = 1L

    fun toggleTopic(topic: String) {
        _uiState.update { state ->
            val updated = if (topic in state.selectedTopics) {
                if (state.selectedTopics.size > 1) state.selectedTopics - topic else state.selectedTopics
            } else {
                state.selectedTopics + topic
            }
            state.copy(selectedTopics = updated)
        }
    }

    fun selectLevel(level: String) {
        _uiState.update { it.copy(selectedLevel = level) }
    }

    fun onAnswerChanged(newAnswer: String) {
        _uiState.update { state ->
            state.copy(answerInput = newAnswer)
        }
    }

    fun start(topic: String, level: String) {
        activeJob?.cancel()
        val model = modelFor(topic, level)
        interview = Interview(model)
        nextMessageId = 1L

        _uiState.update { state ->
            state.copy(
                destination = InterviewDestination.Interview,
                currentQuestion = 1,
                totalQuestions = 5,
                totalTokens = 0,
                estimatedCostUsd = 0.0,
                tokenBars = emptyList(),
                messages = emptyList(),
                answerInput = "",
                isWaitingForReply = true,
                error = null,
                canRetry = false,
                scorecard = ScorecardData()
            )
        }

        pendingAction = PendingAction.Start
        executePendingAction()
    }

    fun submit(answer: String) {
        if (_uiState.value.isWaitingForReply) return
        val trimmed = answer.trim()
        if (trimmed.isEmpty()) return

        val questionNumber = _uiState.value.currentQuestion
        pendingAction = PendingAction.SubmitAnswer(
            questionNumber = questionNumber,
            answer = trimmed
        )
        executePendingAction()
    }

    fun retry() {
        if (_uiState.value.isWaitingForReply || pendingAction == null) return
        executePendingAction()
    }

    fun newInterview() {
        activeJob?.cancel()
        interview = null
        pendingAction = null
        _uiState.update { state ->
            MockInterviewerUiState(
                selectedTopics = state.selectedTopics,
                selectedLevel = state.selectedLevel
            )
        }
    }

    private fun executePendingAction() {
        val action = pendingAction ?: return
        val session = interview ?: return

        if (!isDeviceOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isWaitingForReply = false,
                    error = MockInterviewerUiState.Error(OFFLINE_ERROR_MESSAGE),
                    canRetry = true
                )
            }
            return
        }

        activeJob?.cancel()
        _uiState.update {
            it.copy(
                isWaitingForReply = true,
                error = null,
                canRetry = false
            )
        }

        activeJob = viewModelScope.launch {
            try {
                when (action) {
                    is PendingAction.Start -> handleStart(session)
                    is PendingAction.SubmitAnswer -> handleSubmit(session, action)
                }
                pendingAction = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseAIException) {
                Log.e(
                    TAG,
                    "FirebaseAIException during interview [type=${e::class.java.simpleName}, message=${e.message}, cause=${e.cause}, causeMsg=${e.cause?.message}]",
                    e
                )
                _uiState.update {
                    it.copy(
                        isWaitingForReply = false,
                        error = MockInterviewerUiState.Error(e.toAiError().message),
                        canRetry = true
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during interview: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isWaitingForReply = false,
                        error = MockInterviewerUiState.Error(e.toAiError().message),
                        canRetry = true
                    )
                }
            } finally {
                activeJob = null
            }
        }
    }

    private suspend fun handleStart(session: Interview) {
        val prompt = START_MESSAGE
        val response = session.ask(prompt, Memory.FULL)
        val replyText = response.text?.trim().orEmpty()
        if (replyText.isEmpty()) {
            throw IllegalStateException("Interviewer returned an empty response.")
        }

        session.remember(prompt, response)
        val usage = response.usage()

        val aiMsg = InterviewMessage(
            id = nextMessageId++,
            text = replyText,
            isInterviewer = true
        )

        _uiState.update { state ->
            state.withAddedUsage(usage).copy(
                messages = state.messages + aiMsg,
                isWaitingForReply = false
            )
        }
    }

    private suspend fun handleSubmit(session: Interview, action: PendingAction.SubmitAnswer) {
        val formattedPrompt = "Answer ${action.questionNumber} of 5: ${action.answer}"

        if (action.questionNumber < _uiState.value.totalQuestions) {
            val response = session.ask(formattedPrompt, Memory.FULL)
            val replyText = response.text?.trim().orEmpty()
            if (replyText.isEmpty()) {
                throw IllegalStateException("Interviewer returned an empty response.")
            }

            session.remember(formattedPrompt, response)
            val usage = response.usage()

            val userMsg = InterviewMessage(
                id = nextMessageId++,
                text = action.answer,
                isInterviewer = false
            )
            val aiMsg = InterviewMessage(
                id = nextMessageId++,
                text = replyText,
                isInterviewer = true
            )

            _uiState.update { state ->
                state.withAddedUsage(usage).copy(
                    currentQuestion = action.questionNumber + 1,
                    messages = state.messages + userMsg + aiMsg,
                    answerInput = "",
                    isWaitingForReply = false
                )
            }
        } else {
            val fullResponse = session.ask(formattedPrompt, Memory.FULL)
            val fullUsage = fullResponse.usage()
            val fullRaw = fullResponse.text?.trim().orEmpty()

            val last3Response = session.ask(formattedPrompt, Memory.LAST_3)
            val last3Usage = last3Response.usage()
            val last3Raw = last3Response.text?.trim().orEmpty()

            val userMsg = InterviewMessage(
                id = nextMessageId++,
                text = action.answer,
                isInterviewer = false
            )

            val fullScorecard = MemoryScorecard(
                label = "Full memory",
                inputTokens = fullUsage.input,
                parsed = ScorecardParser.parse(fullRaw),
                rawReply = fullRaw
            )
            val last3Scorecard = MemoryScorecard(
                label = "Last 3 turns",
                inputTokens = last3Usage.input,
                parsed = ScorecardParser.parse(last3Raw),
                rawReply = last3Raw
            )

            _uiState.update { state ->
                state
                    .withAddedUsage(fullUsage)
                    .withAddedUsage(last3Usage)
                    .copy(
                        destination = InterviewDestination.Scorecard,
                        messages = state.messages + userMsg,
                        answerInput = "",
                        isWaitingForReply = false,
                        scorecard = ScorecardData(
                            fullMemory = fullScorecard,
                            lastThreeTurns = last3Scorecard
                        )
                    )
            }
        }
    }

    private fun MockInterviewerUiState.withAddedUsage(usage: Usage): MockInterviewerUiState {
        val nextBarIndex = tokenBars.size + 1
        return copy(
            totalTokens = totalTokens + usage.input + usage.output,
            estimatedCostUsd = estimatedCostUsd + usage.usd,
            tokenBars = tokenBars + RequestTokenBar(
                requestIndex = nextBarIndex,
                tokens = usage.input
            )
        )
    }

    private companion object {
        const val TAG = "InterviewViewModel"
        const val START_MESSAGE = "I'm ready. Ask question 1."
    }
}
