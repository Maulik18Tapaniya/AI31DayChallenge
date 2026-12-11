package com.oldsoul.aichat.ui.ondevice

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class ModelBenchViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        ModelBenchUiState(packageName = application.packageName)
    )
    val uiState: StateFlow<ModelBenchUiState> = _uiState.asStateFlow()

    init {
        refreshModelFiles()
    }

    fun refreshModelFiles() {
        val context = getApplication<Application>()
        val files = context.getExternalFilesDir(null)
            ?.listFiles { f -> f.extension == "litertlm" }
            ?.sortedBy { it.length() }
            ?: emptyList()

        val items = files.map { file ->
            ModelFileItem(
                file = file,
                sizeMb = (file.length() / 1_000_000).coerceAtLeast(1),
                isChecked = true
            )
        }

        _uiState.update {
            it.copy(
                modelFiles = items,
                packageName = context.packageName
            )
        }
    }

    fun toggleModelCheck(file: File) {
        if (_uiState.value.isRunning) return
        _uiState.update { state ->
            val updated = state.modelFiles.map { item ->
                if (item.file.path == file.path) item.copy(isChecked = !item.isChecked) else item
            }
            state.copy(modelFiles = updated)
        }
    }

    fun runBench() {
        val state = _uiState.value
        if (state.isRunning) return

        val checkedItems = state.modelFiles.filter { it.isChecked }
        if (checkedItems.isEmpty()) return

        _uiState.update {
            it.copy(
                isRunning = true,
                currentProgressText = "Preparing benchmark…",
                results = emptyList(),
                comparisonSummary = null
            )
        }

        viewModelScope.launch(Dispatchers.Default) {
            val context = getApplication<Application>()
            val benchResults = mutableListOf<Bench>()

            for (item in checkedItems) {
                val modelName = item.file.name
                val result = bench(context, item.file) { probeIdx, totalProbes ->
                    _uiState.update {
                        it.copy(currentProgressText = "Benching $modelName… probe $probeIdx of $totalProbes")
                    }
                }
                benchResults.add(result)
                _uiState.update { it.copy(results = benchResults.toList()) }
            }

            // Calculate comparison summary if 2+ valid benchmarks
            val validResults = benchResults.filter { !it.isFailed }
            val summary = if (validResults.size >= 2) {
                val smaller = validResults.minByOrNull { it.fileMb }
                val larger = validResults.maxByOrNull { it.fileMb }
                if (smaller != null && larger != null && larger.fileMb > 0) {
                    val sizePercent = ((smaller.fileMb.toDouble() / larger.fileMb) * 100).toInt()
                    "Smaller model passes ${smaller.passed} of ${smaller.total} probes at ${sizePercent}% of the size."
                } else null
            } else null

            _uiState.update {
                it.copy(
                    isRunning = false,
                    currentProgressText = null,
                    comparisonSummary = summary
                )
            }
        }
    }

    fun copyResults() {
        val state = _uiState.value
        if (state.results.isEmpty()) return

        val sb = StringBuilder()
        sb.appendLine("=== Model Bench Results ===")
        sb.appendLine("File | Backend | Load (ms) | Memory (MB) | Probes | Speed (tok/s)")
        sb.appendLine("---------------------------------------------------------------")

        for (b in state.results) {
            if (b.isFailed) {
                sb.appendLine("${b.name} | Failed | N/A | N/A | 0/${b.total} | N/A (${b.errorMessage})")
            } else {
                val speedFormatted = String.format(Locale.US, "%.1f", b.tokensPerSecond)
                sb.appendLine("${b.name} | ${b.backend} | ${b.loadMs} ms | ${b.ramMb} MB | ${b.passed}/${b.total} | $speedFormatted tok/s")
            }
        }

        state.comparisonSummary?.let {
            sb.appendLine("---------------------------------------------------------------")
            sb.appendLine(it)
        }

        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Model Bench Results", sb.toString())
        clipboard.setPrimaryClip(clip)

        _uiState.update { it.copy(copiedMessage = "Results copied to clipboard!") }
    }

    fun copyAdbCommands() {
        val pkgName = _uiState.value.packageName
        val cmd = """
            adb push model-a.litertlm /sdcard/Android/data/$pkgName/files/
            adb push model-b.litertlm /sdcard/Android/data/$pkgName/files/
        """.trimIndent()

        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("ADB Push Commands", cmd)
        clipboard.setPrimaryClip(clip)

        _uiState.update { it.copy(copiedMessage = "ADB commands copied!") }
    }

    fun clearCopiedMessage() {
        _uiState.update { it.copy(copiedMessage = null) }
    }
}
