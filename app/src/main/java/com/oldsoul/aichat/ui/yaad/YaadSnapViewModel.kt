package com.oldsoul.aichat.ui.yaad

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oldsoul.aichat.AIChatApplication
import com.oldsoul.aichat.ui.productionsafe.OFFLINE_ERROR_MESSAGE
import com.oldsoul.aichat.ui.productionsafe.isDeviceOnline
import com.oldsoul.aichat.ui.productionsafe.toAiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface SnapUiState {
    data object Idle : SnapUiState
    data object Reading : SnapUiState
    data class Review(
        val note: Note,
        val unsure: List<String>,
        val amountText: String,
        val similarNotes: List<Pair<Note, Float>> = emptyList(),
        val isComputingSimilar: Boolean = false
    ) : SnapUiState
    data object Unreadable : SnapUiState
    data class Error(val reason: String) : SnapUiState
}

class YaadSnapViewModel(application: Application) : AndroidViewModel(application) {

    private val dao: NoteDao = (application as AIChatApplication).notesDb.notes()

    val notes: StateFlow<List<Note>> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow<SnapUiState>(SnapUiState.Idle)
    val uiState: StateFlow<SnapUiState> = _uiState.asStateFlow()

    private var embedder: Embedder? = null

    private fun getOrInitEmbedder(): Embedder {
        return embedder ?: run {
            val context = getApplication<Application>()
            val externalFilesDir = context.getExternalFilesDir(null)
            val modelFile = externalFilesDir?.listFiles { f -> f.extension == "litertlm" }
                ?.firstOrNull() ?: File(context.filesDir, "embeddinggemma-2-text-270m.litertlm")
            Embedder(modelFile, context.cacheDir).also { embedder = it }
        }
    }

    fun onNoteClicked(note: Note) {
        _uiState.value = SnapUiState.Review(
            note = note,
            unsure = emptyList(),
            amountText = note.amount?.toString().orEmpty(),
            isComputingSimilar = true
        )
        computeSimilarNotes(note)
    }

    fun onPhotoSelected(uri: Uri) {
        val context = getApplication<Application>()
        if (!isDeviceOnline(context)) {
            _uiState.value = SnapUiState.Error(OFFLINE_ERROR_MESSAGE)
            return
        }

        _uiState.value = SnapUiState.Reading
        viewModelScope.launch {
            try {
                when (val result = readPhoto(context, uri)) {
                    is PhotoResult.Read -> {
                        _uiState.value = SnapUiState.Review(
                            note = result.note,
                            unsure = result.unsure,
                            amountText = result.note.amount?.toString().orEmpty(),
                            isComputingSimilar = true
                        )
                        computeSimilarNotes(result.note)
                    }

                    PhotoResult.Unreadable -> {
                        _uiState.value = SnapUiState.Unreadable
                    }
                }
            } catch (e: CancellationException) {
                _uiState.value = SnapUiState.Idle
                throw e
            } catch (e: Exception) {
                _uiState.value = SnapUiState.Error(e.toAiError().message)
            }
        }
    }

    private fun computeSimilarNotes(note: Note) {
        viewModelScope.launch(Dispatchers.Default) {
            val emb = getOrInitEmbedder()
            val allNotes = notes.value
            val matches = similarNotes(note, allNotes, emb)
            _uiState.update { state ->
                if (state is SnapUiState.Review && state.note.id == note.id) {
                    state.copy(
                        similarNotes = matches,
                        isComputingSimilar = false
                    )
                } else state
            }
        }
    }

    fun updateTitle(title: String) {
        val current = _uiState.value as? SnapUiState.Review ?: return
        _uiState.value = current.copy(note = current.note.copy(title = title))
    }

    fun updateDate(date: String?) {
        val current = _uiState.value as? SnapUiState.Review ?: return
        _uiState.value = current.copy(note = current.note.copy(date = date))
    }

    fun updateAmountText(amountText: String) {
        val current = _uiState.value as? SnapUiState.Review ?: return
        _uiState.value = current.copy(amountText = amountText)
    }

    fun updateTodos(todos: String) {
        val current = _uiState.value as? SnapUiState.Review ?: return
        _uiState.value = current.copy(note = current.note.copy(todos = todos))
    }

    fun updateText(text: String) {
        val current = _uiState.value as? SnapUiState.Review ?: return
        _uiState.value = current.copy(note = current.note.copy(text = text))
    }

    fun saveNote() {
        val current = _uiState.value as? SnapUiState.Review ?: return
        val parsedAmount = current.amountText.trim().toDoubleOrNull()?.takeIf { it > 0 }
        val finalNote = current.note.copy(
            title = current.note.title.trim().ifBlank { "Untitled" },
            amount = parsedAmount
        )

        viewModelScope.launch(Dispatchers.IO) {
            dao.insert(finalNote)
            indexSoon(getApplication())
            _uiState.value = SnapUiState.Idle
        }
    }

    fun discard() {
        val current = _uiState.value
        if (current is SnapUiState.Review && current.note.id == 0L) {
            current.note.photoPath?.let { path ->
                runCatching { File(path).delete() }
            }
        }
        _uiState.value = SnapUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { embedder?.close() }
        }
    }
}
