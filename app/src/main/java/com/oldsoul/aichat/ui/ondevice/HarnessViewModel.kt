package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import java.io.File

class HarnessViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(HarnessUiState())
    val uiState: StateFlow<HarnessUiState> = _uiState.asStateFlow()

    private var harnessJob: Job? = null

    init {
        refreshDeviceModels()
    }

    fun refreshDeviceModels() {
        val context = getApplication<Application>()
        val previousSelection = _uiState.value.deviceModels.associate { it.file.path to it.isChecked }
        val files = context.noBackupFilesDir
            ?.listFiles { f -> f.isFile && f.extension.equals("litertlm", ignoreCase = true) }
            ?.sortedBy { it.length() }
            ?: emptyList()

        val options = files.map { file ->
            DeviceModelOption(
                file = file,
                sizeMb = (file.length() / 1_000_000).coerceAtLeast(1),
                isChecked = previousSelection[file.path] ?: true
            )
        }
        _uiState.update { it.copy(deviceModels = options) }
    }

    fun toggleDeviceModel(file: File) {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            state.copy(
                deviceModels = state.deviceModels.map { option ->
                    if (option.file.path == file.path) option.copy(isChecked = !option.isChecked) else option
                }
            )
        }
    }

    fun toggleCloud() {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(isCloudChecked = !it.isCloudChecked) }
    }

    fun decrementRuns() {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            state.copy(runsPerTask = (state.runsPerTask - 1).coerceAtLeast(MIN_RUNS))
        }
    }

    fun incrementRuns() {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            state.copy(runsPerTask = (state.runsPerTask + 1).coerceAtMost(MAX_RUNS))
        }
    }

    fun startHarness() {
        val state = _uiState.value
        if (state.isRunning || state.selectedEngineCount == 0) return

        val context = getApplication<Application>()
        val engines = buildList<InferenceEngine> {
            state.deviceModels
                .filter { it.isChecked }
                .forEach { option -> add(DeviceEngine(context, option.file)) }
            if (state.isCloudChecked) {
                add(CloudEngine())
            }
        }

        _uiState.update {
            it.copy(
                isRunning = true,
                currentStepText = "Starting harness…",
                reports = emptyList(),
                errorMessage = null
            )
        }

        harnessJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                val reports = runHarness(
                    context = context,
                    engines = engines,
                    runs = state.runsPerTask,
                    onProgress = { step ->
                        _uiState.update { it.copy(currentStepText = step) }
                    }
                )
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        currentStepText = null,
                        reports = reports
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        currentStepText = null
                    )
                }
                throw e
            } catch (e: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        currentStepText = null,
                        errorMessage = "Device ran out of memory while loading or running a model."
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        currentStepText = null,
                        errorMessage = e.localizedMessage ?: "Harness failed unexpectedly."
                    )
                }
            } finally {
                harnessJob = null
            }
        }
    }

    fun stopHarness() {
        harnessJob?.cancel()
        harnessJob = null
    }

    fun copyCsv() {
        val reports = _uiState.value.reports
        if (reports.isEmpty()) return

        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Harness CSV", reports.toCsv()))
        _uiState.update { it.copy(copiedMessage = "CSV copied to clipboard!") }
    }

    fun clearCopiedMessage() {
        _uiState.update { it.copy(copiedMessage = null) }
    }

    override fun onCleared() {
        harnessJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val MIN_RUNS = 3
        const val MAX_RUNS = 10
    }
}
