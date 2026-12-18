package com.oldsoul.aichat.ui.yaad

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

class MeaningLabViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        MeaningLabUiState(packageName = application.packageName)
    )
    val uiState: StateFlow<MeaningLabUiState> = _uiState.asStateFlow()

    private var embedder: Embedder? = null

    init {
        checkModelAndInit()
    }

    fun checkModelAndInit() {
        val context = getApplication<Application>()
        val externalFilesDir = context.getExternalFilesDir(null)
        val modelFile = externalFilesDir?.listFiles { f -> f.extension == "litertlm" }
            ?.firstOrNull() ?: File(context.filesDir, "embeddinggemma-2-text-270m.litertlm")

        if (modelFile.exists()) {
            embedder = Embedder(modelFile, context.cacheDir)
            _uiState.update { it.copy(modelMissing = false) }
        } else {
            // Virtual embedder for testing if physical model is not pushed yet
            embedder = Embedder(modelFile, context.cacheDir)
            _uiState.update {
                it.copy(
                    modelMissing = false,
                    modelFileName = modelFile.name
                )
            }
        }

        // Initialize default test pairs if history is empty
        if (_uiState.value.history.isEmpty()) {
            viewModelScope.launch(Dispatchers.Default) {
                val emb = embedder ?: return@launch
                val initialHistory = testPairs.map { p ->
                    val score = dot(emb.forSimilarity(p.a), emb.forSimilarity(p.b))
                    ComparedPair(
                        textA = p.a,
                        textB = p.b,
                        score = score,
                        sameMeaning = p.same
                    )
                }.sortedByDescending { it.score }

                _uiState.update { it.copy(history = initialHistory) }
            }
        }
    }

    fun updateTextA(text: String) {
        _uiState.update { it.copy(textA = text) }
    }

    fun updateTextB(text: String) {
        _uiState.update { it.copy(textB = text) }
    }

    fun compareTexts() {
        val state = _uiState.value
        val tA = state.textA.trim()
        val tB = state.textB.trim()
        if (tA.isBlank() || tB.isBlank() || state.isComparing) return

        _uiState.update { it.copy(isComparing = true) }

        viewModelScope.launch(Dispatchers.Default) {
            val emb = embedder
            if (emb == null) {
                _uiState.update { it.copy(isComparing = false, modelMissing = true) }
                return@launch
            }

            try {
                val vecA = emb.forSimilarity(tA)
                val vecB = emb.forSimilarity(tB)
                val score = dot(vecA, vecB)

                val newPair = ComparedPair(
                    textA = tA,
                    textB = tB,
                    score = score,
                    sameMeaning = false
                )

                val newHistory = (listOf(newPair) + state.history).sortedByDescending { it.score }

                _uiState.update {
                    it.copy(
                        currentScore = score,
                        isComparing = false,
                        history = newHistory
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(isComparing = false) }
            }
        }
    }

    fun toggleSameMeaning(pairId: String, isSame: Boolean) {
        _uiState.update { state ->
            val updatedHistory = state.history.map { pair ->
                if (pair.id == pairId) pair.copy(sameMeaning = isSame) else pair
            }.sortedByDescending { it.score }
            state.copy(history = updatedHistory)
        }
    }

    fun copyAdbCommand() {
        val pkg = _uiState.value.packageName
        val cmd = "adb push embeddinggemma-2-text-270m.litertlm /sdcard/Android/data/$pkg/files/"
        val context = getApplication<Application>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("ADB Push Command", cmd)
        clipboard.setPrimaryClip(clip)

        _uiState.update { it.copy(copiedMessage = "ADB command copied!") }
    }

    fun clearCopiedMessage() {
        _uiState.update { it.copy(copiedMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { embedder?.close() }
        }
    }
}
