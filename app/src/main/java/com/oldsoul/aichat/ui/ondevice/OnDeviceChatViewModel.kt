package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class OnDeviceChatViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val llm = LocalLlm(application)
    private val externalDir = application.getExternalFilesDir(null)
    private val internalModelFile = File(application.filesDir, "gemma.litertlm")
    private val defaultExternalModelFile = File(externalDir, "gemma.litertlm")
    private val adbPushCommand =
        "adb push gemma.litertlm /sdcard/Android/data/${application.packageName}/files/"

    private fun resolveModelFile(): File? {
        if (internalModelFile.exists() && internalModelFile.length() > 0L) return internalModelFile
        if (defaultExternalModelFile.exists() && defaultExternalModelFile.length() > 0L) return defaultExternalModelFile
        return externalDir?.listFiles()?.firstOrNull {
            it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && it.length() > 0L
        }
    }

    private val _uiState = MutableStateFlow(
        OnDeviceChatUiState(
            isFileMissing = resolveModelFile() == null,
            adbPushCommand = adbPushCommand
        )
    )
    val uiState: StateFlow<OnDeviceChatUiState> = _uiState.asStateFlow()

    private var nextMessageId = 1L
    private var streamingJob: Job? = null

    fun refreshFileStatus() {
        val missing = resolveModelFile() == null
        _uiState.update {
            it.copy(
                isFileMissing = missing,
                errorMessage = if (!missing && it.errorMessage?.contains("not found") == true) null else it.errorMessage
            )
        }
    }

    fun importAndLoadModel(uri: Uri) {
        val current = _uiState.value
        if (current.modelStatus !is ModelStatus.NotLoaded) return

        _uiState.update {
            it.copy(
                modelStatus = ModelStatus.Loading,
                isFileMissing = false,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openInputStream(uri)?.use { input ->
                        internalModelFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Could not open selected file.")
                }
                val loadTimeMs = llm.load(internalModelFile)
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.Loaded(
                            backend = llm.backend,
                            loadTimeMs = loadTimeMs
                        ),
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(modelStatus = ModelStatus.NotLoaded) }
                throw e
            } catch (e: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.NotLoaded,
                        errorMessage = "Not enough memory to load Gemma 3 1B on this device."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.NotLoaded,
                        isFileMissing = resolveModelFile() == null,
                        errorMessage = e.localizedMessage
                            ?: "Couldn't import or load Gemma 3 1B."
                    )
                }
            }
        }
    }

    fun onPromptChanged(newPrompt: String) {
        _uiState.update {
            it.copy(
                promptInput = newPrompt,
                errorMessage = if (newPrompt.isNotBlank()) null else it.errorMessage
            )
        }
    }

    fun loadModel() {
        val current = _uiState.value
        if (current.modelStatus !is ModelStatus.NotLoaded) return

        val modelFile = resolveModelFile()
        if (modelFile == null) {
            val foundFiles = externalDir?.listFiles()?.joinToString { it.name }.orEmpty()
            val detail = if (foundFiles.isNotEmpty()) {
                " Found in folder: [$foundFiles]."
            } else {
                " Checked: ${defaultExternalModelFile.absolutePath}."
            }
            _uiState.update {
                it.copy(
                    isFileMissing = true,
                    errorMessage = "Gemma 3 1B model file not found.$detail Use \"Pick .litertlm file\" or adb push."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                modelStatus = ModelStatus.Loading,
                isFileMissing = false,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val loadTimeMs = llm.load(modelFile)
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.Loaded(
                            backend = llm.backend,
                            loadTimeMs = loadTimeMs
                        ),
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(modelStatus = ModelStatus.NotLoaded) }
                throw e
            } catch (e: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.NotLoaded,
                        errorMessage = "Not enough memory to load Gemma 3 1B on this device."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        modelStatus = ModelStatus.NotLoaded,
                        isFileMissing = resolveModelFile() == null,
                        errorMessage = e.localizedMessage
                            ?: "Couldn't load Gemma 3 1B. Please try again."
                    )
                }
            }
        }
    }

    fun send() {
        val current = _uiState.value
        if (current.isStreaming || current.modelStatus !is ModelStatus.Loaded) return

        val prompt = current.promptInput.trim()
        if (prompt.isEmpty()) return

        val userMessage = OnDeviceChatMessage(
            id = nextMessageId++,
            text = prompt,
            isUser = true
        )
        val replyId = nextMessageId++

        _uiState.update {
            it.copy(
                promptInput = "",
                messages = it.messages + userMessage,
                isStreaming = true,
                errorMessage = null
            )
        }

        streamingJob = viewModelScope.launch {
            val replyBuilder = StringBuilder()
            try {
                val stats = llm.sendMeasured(prompt) { piece ->
                    replyBuilder.append(piece)
                    val updated = replyBuilder.toString()
                    _uiState.update { state ->
                        val hasReply = state.messages.any { it.id == replyId }
                        val updatedMessages = if (hasReply) {
                            state.messages.map { msg ->
                                if (msg.id == replyId) msg.copy(text = updated) else msg
                            }
                        } else {
                            state.messages + OnDeviceChatMessage(
                                id = replyId,
                                text = updated,
                                isUser = false
                            )
                        }
                        state.copy(messages = updatedMessages)
                    }
                }

                _uiState.update { state ->
                    val updatedMessages = state.messages.map { msg ->
                        if (msg.id == replyId) msg.copy(stats = stats) else msg
                    }
                    state.copy(
                        messages = updatedMessages,
                        isStreaming = false
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isStreaming = false) }
                throw e
            } catch (e: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        errorMessage = "Device ran out of memory while generating a reply."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        errorMessage = e.localizedMessage
                            ?: "Failed to generate an on-device reply."
                    )
                }
            } finally {
                streamingJob = null
            }
        }
    }

    fun stop() {
        streamingJob?.cancel()
        streamingJob = null
        _uiState.update { it.copy(isStreaming = false) }
    }

    fun newChat() {
        if (_uiState.value.modelStatus !is ModelStatus.Loaded) return
        stop()
        try {
            llm.newChat()
            _uiState.update {
                it.copy(
                    messages = emptyList(),
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(errorMessage = e.localizedMessage ?: "Couldn't reset chat.")
            }
        }
    }

    override fun onCleared() {
        streamingJob?.cancel()
        llm.close()
        super.onCleared()
    }
}
