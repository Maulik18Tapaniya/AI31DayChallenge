package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.ui.ondevice.CloudSummarizer.summarizeInCloud
import com.oldsoul.aichat.ui.productionsafe.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OfflineSummariserViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val nano = NanoSummarizer(application)

    private val _uiState = MutableStateFlow(OfflineSummariserUiState())
    val uiState: StateFlow<OfflineSummariserUiState> = _uiState.asStateFlow()

    private var summarizeJob: Job? = null

    init {
        viewModelScope.launch {
            val ready = try {
                withContext(Dispatchers.IO) {
                    nano.ensureReady { progress ->
                        _uiState.update {
                            it.copy(nanoState = NanoReadyState.Downloading(progress.coerceIn(0f, 1f)))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }

            _uiState.update {
                it.copy(
                    nanoState = if (ready) NanoReadyState.Ready else NanoReadyState.Unavailable
                )
            }
        }
    }

    fun onArticleChanged(text: String) {
        _uiState.update {
            it.copy(
                articleText = text,
                blockedReason = null,
                errorMessage = null
            )
        }
    }

    fun onCloudAllowedChanged(allowed: Boolean) {
        _uiState.update {
            it.copy(
                cloudAllowed = allowed,
                blockedReason = null
            )
        }
    }

    fun summarize() {
        val state = _uiState.value
        if (state.isRunning) return

        val text = state.articleText.trim()
        val nanoReady = state.nanoState is NanoReadyState.Ready

        when (val route = chooseRoute(text, nanoReady = nanoReady, cloudAllowed = state.cloudAllowed)) {
            is Route.Blocked -> {
                _uiState.update {
                    it.copy(
                        blockedReason = route.why,
                        errorMessage = null
                    )
                }
            }

            is Route.OnDevice -> {
                runStream(
                    initialSourceLabel = "On this phone · Gemini Nano",
                    isOnDevice = true
                ) { startMs ->
                    summarizeWithFallback(text, nano, state.cloudAllowed)
                        .flowOn(Dispatchers.IO)
                        .collect { event ->
                            when (event) {
                                is Event.Source -> {
                                    _uiState.update {
                                        it.copy(
                                            sourceLabel = event.label,
                                            isOnDeviceSource = event.label.startsWith("On this phone")
                                        )
                                    }
                                }

                                is Event.Reset -> {
                                    _uiState.update {
                                        it.copy(
                                            summaryText = "",
                                            firstWordsMs = null
                                        )
                                    }
                                }

                                is Event.Piece -> {
                                    if (event.text.isNotEmpty()) {
                                        _uiState.update { current ->
                                            val firstMs = current.firstWordsMs
                                                ?: (SystemClock.elapsedRealtime() - startMs)
                                            current.copy(
                                                summaryText = current.summaryText + event.text,
                                                firstWordsMs = firstMs
                                            )
                                        }
                                    }
                                }
                            }
                        }
                }
            }

            is Route.Cloud -> {
                runStream(
                    initialSourceLabel = "Cloud · ${route.why}",
                    isOnDevice = false
                ) { startMs ->
                    summarizeInCloud(text)
                        .flowOn(Dispatchers.IO)
                        .collect { piece ->
                            if (piece.isNotEmpty()) {
                                _uiState.update { current ->
                                    val firstMs = current.firstWordsMs
                                        ?: (SystemClock.elapsedRealtime() - startMs)
                                    current.copy(
                                        summaryText = current.summaryText + piece,
                                        firstWordsMs = firstMs
                                    )
                                }
                            }
                        }
                }
            }
        }
    }

    private fun runStream(
        initialSourceLabel: String,
        isOnDevice: Boolean,
        streamBlock: suspend (startMs: Long) -> Unit
    ) {
        summarizeJob?.cancel()
        val startMs = SystemClock.elapsedRealtime()

        _uiState.update {
            it.copy(
                isRunning = true,
                sourceLabel = initialSourceLabel,
                isOnDeviceSource = isOnDevice,
                summaryText = "",
                firstWordsMs = null,
                doneMs = null,
                blockedReason = null,
                errorMessage = null
            )
        }

        summarizeJob = viewModelScope.launch {
            try {
                streamBlock(startMs)
                val doneMs = SystemClock.elapsedRealtime() - startMs
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        doneMs = doneMs
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isRunning = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.toAiError().message
                    )
                }
            } finally {
                summarizeJob = null
            }
        }
    }

    fun cancel() {
        summarizeJob?.cancel()
        summarizeJob = null
        _uiState.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        nano.close()
        super.onCleared()
    }
}
