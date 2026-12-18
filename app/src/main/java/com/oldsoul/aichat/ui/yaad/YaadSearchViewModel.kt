package com.oldsoul.aichat.ui.yaad

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

enum class SearchMode(val label: String) {
    WORDS("Words"),
    MEANING("Meaning"),
    BOTH("Both")
}

data class SearchResultItem(
    val note: Note,
    val matchingText: String,
    val cosine: Float,
    val words: Int
)

data class YaadSearchUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.BOTH,
    val isSearching: Boolean = false,
    val isIndexing: Boolean = false,
    val results: List<SearchResultItem> = emptyList(),
    val hasSearched: Boolean = false,
    val selectedNote: Note? = null,
    val errorMessage: String? = null
)

class YaadSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(YaadSearchUiState())
    val uiState: StateFlow<YaadSearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        Yaad.init(application)
        indexSoon(application)

        viewModelScope.launch {
            isIndexingFlow(application).collect { indexing ->
                _uiState.update { it.copy(isIndexing = indexing) }
            }
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        scheduleSearch()
    }

    fun searchWithQuery(query: String) {
        _uiState.update { it.copy(query = query, errorMessage = null) }
        scheduleSearch(immediate = true)
    }

    fun onModeSelected(mode: SearchMode) {
        if (_uiState.value.mode == mode) return
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
        if (_uiState.value.query.isNotBlank()) {
            scheduleSearch(immediate = true)
        }
    }

    fun openNote(note: Note) {
        _uiState.update { it.copy(selectedNote = note) }
    }

    fun closeNote() {
        _uiState.update { it.copy(selectedNote = null) }
    }

    private fun scheduleSearch(immediate: Boolean = false) {
        searchJob?.cancel()
        val query = _uiState.value.query.trim()
        val mode = _uiState.value.mode

        if (query.isEmpty()) {
            _uiState.update {
                it.copy(
                    isSearching = false,
                    results = emptyList(),
                    hasSearched = false,
                    errorMessage = null
                )
            }
            return
        }

        searchJob = viewModelScope.launch(Dispatchers.Default) {
            if (!immediate) delay(300)
            _uiState.update { it.copy(isSearching = true, errorMessage = null) }
            try {
                // Ensure any new/unindexed notes are indexed if worker hasn't finished yet
                Yaad.index.catchUp()

                val rawHits = when (mode) {
                    SearchMode.WORDS -> Yaad.index.byWords(query, k = 20)
                    SearchMode.MEANING -> Yaad.index.byMeaning(query, k = 20)
                    SearchMode.BOTH -> Yaad.index.search(query, k = 20)
                }

                // Keep only the best chunk per note, preserving ranking order
                val bestPerNote = rawHits.distinctBy { it.noteId }
                val items = bestPerNote.mapNotNull { hit ->
                    val note = Yaad.notes.byId(hit.noteId) ?: return@mapNotNull null
                    SearchResultItem(
                        note = note,
                        matchingText = hit.text,
                        cosine = hit.cosine,
                        words = hit.words
                    )
                }

                _uiState.update {
                    it.copy(
                        isSearching = false,
                        results = items,
                        hasSearched = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        hasSearched = true,
                        errorMessage = e.localizedMessage ?: "Search failed."
                    )
                }
            }
        }
    }
}

data class SearchBenchmarkRow(
    val mode: SearchMode,
    val recallAt5: Float,
    val avgMsPerSearch: Long
)

data class FailedProbe(
    val mode: SearchMode,
    val question: String,
    val expectedNoteTitle: String
)

data class SearchTestUiState(
    val probes: List<Probe> = emptyList(),
    val questionInput: String = "",
    val selectedNoteId: Long? = null,
    val isRunning: Boolean = false,
    val rows: List<SearchBenchmarkRow> = emptyList(),
    val failedProbes: List<FailedProbe> = emptyList(),
    val errorMessage: String? = null
)

class SearchTestViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("yaad_search_probes", Context.MODE_PRIVATE)

    val notes: StateFlow<List<Note>> = Yaad.notes.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(SearchTestUiState(probes = loadProbes()))
    val uiState: StateFlow<SearchTestUiState> = _uiState.asStateFlow()

    private var runJob: Job? = null

    init {
        Yaad.init(application)
    }

    fun onQuestionChanged(text: String) {
        _uiState.update { it.copy(questionInput = text) }
    }

    fun onNoteSelected(noteId: Long) {
        _uiState.update { it.copy(selectedNoteId = noteId) }
    }

    fun addProbe() {
        val state = _uiState.value
        val question = state.questionInput.trim()
        val noteId = state.selectedNoteId ?: return
        if (question.isEmpty()) return

        val updated = state.probes + Probe(question = question, noteId = noteId)
        saveProbes(updated)
        _uiState.update {
            it.copy(
                probes = updated,
                questionInput = "",
                errorMessage = null
            )
        }
    }

    fun removeProbe(index: Int) {
        val updated = _uiState.value.probes.filterIndexed { i, _ -> i != index }
        saveProbes(updated)
        _uiState.update { it.copy(probes = updated) }
    }

    fun runEvaluation() {
        val state = _uiState.value
        if (state.isRunning || state.probes.isEmpty()) return

        runJob?.cancel()
        _uiState.update {
            it.copy(
                isRunning = true,
                rows = emptyList(),
                failedProbes = emptyList(),
                errorMessage = null
            )
        }

        runJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                Yaad.index.catchUp()
                val noteMap = Yaad.notes.list().associateBy { it.id }
                val probes = state.probes
                val rows = mutableListOf<SearchBenchmarkRow>()
                val failures = mutableListOf<FailedProbe>()

                for (mode in SearchMode.entries) {
                    val searchFn: suspend (String) -> List<NoteIndex.Hit> = when (mode) {
                        SearchMode.WORDS -> { q -> Yaad.index.byWords(q) }
                        SearchMode.MEANING -> { q -> Yaad.index.byMeaning(q) }
                        SearchMode.BOTH -> { q -> Yaad.index.search(q) }
                    }

                    val startMs = SystemClock.elapsedRealtime()
                    var found = 0
                    for (probe in probes) {
                        val hits = searchFn(probe.question).take(5)
                        if (hits.any { it.noteId == probe.noteId }) {
                            found++
                        } else {
                            failures += FailedProbe(
                                mode = mode,
                                question = probe.question,
                                expectedNoteTitle = noteMap[probe.noteId]?.title ?: "Note #${probe.noteId}"
                            )
                        }
                    }
                    val totalMs = SystemClock.elapsedRealtime() - startMs
                    val recall = found.toFloat() / probes.size
                    val avgMs = (totalMs / probes.size).coerceAtLeast(1L)
                    rows += SearchBenchmarkRow(mode = mode, recallAt5 = recall, avgMsPerSearch = avgMs)
                }

                _uiState.update {
                    it.copy(
                        isRunning = false,
                        rows = rows,
                        failedProbes = failures
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isRunning = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = e.localizedMessage ?: "Evaluation failed."
                    )
                }
            }
        }
    }

    private fun loadProbes(): List<Probe> {
        val raw = prefs.getString("probes_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                Probe(
                    question = obj.getString("question"),
                    noteId = obj.getLong("noteId")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveProbes(probes: List<Probe>) {
        val arr = JSONArray()
        probes.forEach { p ->
            arr.put(JSONObject().put("question", p.question).put("noteId", p.noteId))
        }
        prefs.edit().putString("probes_json", arr.toString()).apply()
    }
}
