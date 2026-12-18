package com.oldsoul.aichat.ui.yaad

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.ui.productionsafe.OFFLINE_ERROR_MESSAGE
import com.oldsoul.aichat.ui.productionsafe.isDeviceOnline
import com.oldsoul.aichat.ui.productionsafe.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AskUiState {
    data object Idle : AskUiState
    data class Working(val stage: String, val sourcesSent: Int) : AskUiState
    data class Result(val answer: NotesAnswer, val sourcesSent: Int) : AskUiState
    data class Error(val reason: String) : AskUiState
}

data class AskTurn(
    val id: Long,
    val question: String,
    val answer: NotesAnswer,
    val sourcesSent: Int
)

data class YaadAskScreenState(
    val questionInput: String = "",
    val uiState: AskUiState = AskUiState.Idle,
    val history: List<AskTurn> = emptyList(),
    val openedCitation: Citation? = null
)

class YaadAskViewModel(application: Application) : AndroidViewModel(application) {

    private val _screenState = MutableStateFlow(YaadAskScreenState())
    val screenState: StateFlow<YaadAskScreenState> = _screenState.asStateFlow()

    private var askJob: Job? = null
    private var nextTurnId = 1L

    init {
        Yaad.init(application)
    }

    fun onQuestionChanged(text: String) {
        _screenState.update { state ->
            val nextUiState = if (state.uiState is AskUiState.Error) AskUiState.Idle else state.uiState
            state.copy(questionInput = text, uiState = nextUiState)
        }
    }

    fun selectExample(example: String) {
        _screenState.update { it.copy(questionInput = example) }
        send()
    }

    fun openCitation(citation: Citation) {
        _screenState.update { it.copy(openedCitation = citation) }
    }

    fun closeCitation() {
        _screenState.update { it.copy(openedCitation = null) }
    }

    fun send() {
        val current = _screenState.value
        if (current.uiState is AskUiState.Working) return

        val question = current.questionInput.trim()
        if (question.isEmpty()) return

        val context = getApplication<Application>()
        if (!isDeviceOnline(context)) {
            _screenState.update {
                it.copy(uiState = AskUiState.Error(OFFLINE_ERROR_MESSAGE))
            }
            return
        }

        askJob?.cancel()
        _screenState.update {
            it.copy(uiState = AskUiState.Working("Searching your notes…", 0))
        }

        askJob = viewModelScope.launch(Dispatchers.Default) {
            var lastSourcesCount = 0
            try {
                val answer = askNotes(question) { stage, sourcesCount ->
                    lastSourcesCount = sourcesCount
                    _screenState.update {
                        it.copy(uiState = AskUiState.Working(stage, sourcesCount))
                    }
                }

                val turn = AskTurn(
                    id = nextTurnId++,
                    question = question,
                    answer = answer,
                    sourcesSent = lastSourcesCount
                )

                _screenState.update {
                    it.copy(
                        questionInput = "",
                        history = it.history + turn,
                        uiState = AskUiState.Result(answer, lastSourcesCount)
                    )
                }
            } catch (e: CancellationException) {
                _screenState.update { it.copy(uiState = AskUiState.Idle) }
                throw e
            } catch (e: Exception) {
                _screenState.update {
                    it.copy(uiState = AskUiState.Error(e.toAiError().message))
                }
            } finally {
                askJob = null
            }
        }
    }
}
