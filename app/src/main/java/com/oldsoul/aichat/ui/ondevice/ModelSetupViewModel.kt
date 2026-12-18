package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ModelSetupViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ModelSetupUiState())
    val uiState: StateFlow<ModelSetupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            modelState(application).collect { state ->
                _uiState.update { it.copy(modelState = state) }
            }
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        val currentState = _uiState.value
        _uiState.update { it.copy(wifiOnly = enabled) }

        val activeState = currentState.modelState
        if (activeState is ModelState.Waiting || activeState is ModelState.Downloading) {
            startModelDownload(getApplication(), wifiOnly = enabled, replace = true)
        }
    }

    fun startDownload() {
        startModelDownload(getApplication(), wifiOnly = _uiState.value.wifiOnly, replace = true)
    }

    fun cancelDownload() {
        WorkManager.getInstance(getApplication()).cancelUniqueWork(WORK)
    }

    fun loadAndStartChat(onReadyToChat: () -> Unit) {
        if (_uiState.value.isEngineLoading) return
        _uiState.update { it.copy(isEngineLoading = true, engineLoadError = null) }

        viewModelScope.launch(Dispatchers.Default) {
            val context = getApplication<Application>()
            val targetFile = modelFile(context)
            try {
                val llm = LocalLlm(context)
                llm.load(targetFile)
                _uiState.update { it.copy(isEngineLoading = false) }
                onReadyToChat()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isEngineLoading = false,
                        engineLoadError = e.message ?: "Failed to load model"
                    )
                }
            }
        }
    }
}
