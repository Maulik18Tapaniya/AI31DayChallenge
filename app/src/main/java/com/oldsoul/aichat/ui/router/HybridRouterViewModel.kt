package com.oldsoul.aichat.ui.router

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.ui.ondevice.CloudEngine
import com.oldsoul.aichat.ui.ondevice.DeviceEngine
import com.oldsoul.aichat.ui.ondevice.ModelState
import com.oldsoul.aichat.ui.ondevice.modelFile
import com.oldsoul.aichat.ui.ondevice.modelState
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

class HybridRouterViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(HybridRouterUiState())
    val uiState: StateFlow<HybridRouterUiState> = _uiState.asStateFlow()

    private val rules = RoutingRules()
    private val cloudEngine = CloudEngine()
    private var deviceEngine: DeviceEngine? = null
    private var prepareJob: Job? = null
    private var sendJob: Job? = null
    private var isForeground: Boolean = true

    init {
        viewModelScope.launch {
            cloudPolicyFlow(application).collect { policy ->
                _uiState.update { it.copy(cloudPolicy = policy) }
            }
        }

        viewModelScope.launch {
            modelState(application).collect { state ->
                _uiState.update { it.copy(modelState = state) }
                if (state is ModelState.Ready && isForeground) {
                    prepareDeviceEngineIfNeeded()
                } else if (state !is ModelState.Ready) {
                    closeDeviceEngine()
                }
            }
        }
    }

    fun onForeground() {
        isForeground = true
        if (_uiState.value.modelState is ModelState.Ready) {
            prepareDeviceEngineIfNeeded()
        }
    }

    fun onBackground() {
        isForeground = false
        closeDeviceEngine()
    }

    private fun prepareDeviceEngineIfNeeded() {
        if (deviceEngine != null || prepareJob?.isActive == true) return
        val context = getApplication<Application>()
        val file = modelFile(context)
        if (!file.exists()) return

        _uiState.update { it.copy(isPreparingDevice = true) }
        prepareJob = viewModelScope.launch(Dispatchers.IO) {
            val candidate = DeviceEngine(context, file)
            try {
                candidate.prepare()
                if (!isForeground) {
                    candidate.close()
                    return@launch
                }
                deviceEngine = candidate
                _uiState.update {
                    it.copy(
                        devicePrepared = true,
                        isPreparingDevice = false
                    )
                }
            } catch (e: CancellationException) {
                runCatching { candidate.close() }
                throw e
            } catch (_: Throwable) {
                runCatching { candidate.close() }
                _uiState.update {
                    it.copy(
                        devicePrepared = false,
                        isPreparingDevice = false
                    )
                }
            }
        }
    }

    private fun closeDeviceEngine() {
        prepareJob?.cancel()
        prepareJob = null
        runCatching { deviceEngine?.close() }
        deviceEngine = null
        _uiState.update {
            it.copy(
                devicePrepared = false,
                isPreparingDevice = false
            )
        }
    }

    fun setCloudPolicy(policy: CloudPolicy) {
        viewModelScope.launch {
            saveCloudPolicy(getApplication(), policy)
        }
    }

    fun selectKind(kind: Kind) {
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(selectedKind = kind) }
    }

    fun onPromptChanged(text: String) {
        _uiState.update {
            it.copy(
                promptInput = text,
                blockedReason = null,
                errorMessage = null
            )
        }
    }

    fun onPrivateChanged(isPrivate: Boolean) {
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(isPrivate = isPrivate) }
    }

    fun send() {
        val state = _uiState.value
        if (state.isSending) return

        val prompt = state.promptInput.trim()
        if (prompt.isEmpty()) return

        val context = getApplication<Application>()
        val conditions = readConditions(
            context = context,
            deviceReady = state.devicePrepared && deviceEngine != null,
            policy = state.cloudPolicy
        )
        val request = AiRequest(
            kind = state.selectedKind,
            prompt = prompt,
            private = state.isPrivate
        )

        val activeDevice = deviceEngine ?: DeviceEngine(context, modelFile(context))

        _uiState.update {
            it.copy(
                isSending = true,
                sourceLabel = null,
                replyText = "",
                blockedReason = null,
                errorMessage = null
            )
        }

        sendJob = viewModelScope.launch {
            try {
                answer(
                    req = request,
                    c = conditions,
                    rules = rules,
                    device = activeDevice,
                    cloud = cloudEngine,
                    onDecision = { decision ->
                        _uiState.update { current ->
                            current.copy(
                                decisions = (listOf(decision) + current.decisions).take(MAX_DECISIONS)
                            )
                        }
                    }
                )
                    .flowOn(Dispatchers.IO)
                    .collect { event ->
                        when (event) {
                            is Event.Source -> _uiState.update { it.copy(sourceLabel = event.label) }
                            is Event.Piece -> _uiState.update { it.copy(replyText = it.replyText + event.text) }
                            is Event.Reset -> _uiState.update { it.copy(replyText = "") }
                            is Event.Blocked -> _uiState.update { it.copy(blockedReason = event.why) }
                        }
                    }

                _uiState.update { it.copy(isSending = false) }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isSending = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        errorMessage = e.toAiError().message
                    )
                }
            } finally {
                sendJob = null
            }
        }
    }

    override fun onCleared() {
        sendJob?.cancel()
        closeDeviceEngine()
        super.onCleared()
    }

    private companion object {
        const val MAX_DECISIONS = 50
    }
}
