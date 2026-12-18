package com.oldsoul.aichat.ui.yaad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import java.util.Locale

@Composable
fun YaadSearchScreen(
    modifier: Modifier = Modifier,
    searchViewModel: YaadSearchViewModel = viewModel(),
    testViewModel: SearchTestViewModel = viewModel()
) {
    var showTestScreen by rememberSaveable { mutableStateOf(false) }

    if (showTestScreen) {
        val testState by testViewModel.uiState.collectAsStateWithLifecycle()
        val notes by testViewModel.notes.collectAsStateWithLifecycle()

        TestMySearchContent(
            uiState = testState,
            notes = notes,
            onQuestionChanged = testViewModel::onQuestionChanged,
            onNoteSelected = testViewModel::onNoteSelected,
            onAddProbe = testViewModel::addProbe,
            onRemoveProbe = testViewModel::removeProbe,
            onRun = testViewModel::runEvaluation,
            onBack = { showTestScreen = false },
            modifier = modifier
        )
    } else {
        val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()

        if (uiState.selectedNote != null) {
            NoteDetailDialog(
                note = uiState.selectedNote!!,
                onDismiss = searchViewModel::closeNote
            )
        }

        YaadSearchContent(
            uiState = uiState,
            onQueryChanged = searchViewModel::onQueryChanged,
            onModeSelected = searchViewModel::onModeSelected,
            onNoteClick = searchViewModel::openNote,
            onOpenTestScreen = { showTestScreen = true },
            modifier = modifier
        )
    }
}

@Composable
fun YaadSearchContent(
    uiState: YaadSearchUiState,
    onQueryChanged: (String) -> Unit,
    onModeSelected: (SearchMode) -> Unit,
    onNoteClick: (Note) -> Unit,
    onOpenTestScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search your notes") },
            placeholder = { Text("Try \"electricity bill\" or \"Friday meeting\"") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchMode.entries.forEach { mode ->
                FilterChip(
                    selected = uiState.mode == mode,
                    onClick = { onModeSelected(mode) },
                    label = { Text(mode.label) }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenTestScreen) {
                Text("Test my search")
            }
        }

        if (uiState.isIndexing) {
            Text(
                text = "Indexing your notes…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (uiState.isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (uiState.errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        when {
            uiState.hasSearched && uiState.results.isEmpty() && !uiState.isSearching -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nothing close to that. Try other words.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            !uiState.hasSearched && uiState.query.isBlank() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Type a question or keywords to search your saved notes.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.results, key = { it.note.id }) { item ->
                        SearchHitCard(
                            item = item,
                            onClick = { onNoteClick(item.note) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHitCard(
    item: SearchResultItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!item.note.date.isNullOrBlank()) {
                    Text(
                        text = item.note.date,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = item.matchingText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = String.format(
                    Locale.US,
                    "meaning %.2f · %d words",
                    item.cosine,
                    item.words
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NoteDetailDialog(
    note: Note,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        title = { Text(note.title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Kind: ${note.kind}" + (note.date?.let { " · Date: $it" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (note.amount != null) {
                    Text(
                        text = "Amount: ${note.amount}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (note.todos.isNotBlank()) {
                    Text(
                        text = "To-dos:\n${note.todos}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = note.text,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    )
}

@Composable
fun TestMySearchContent(
    uiState: SearchTestUiState,
    notes: List<Note>,
    onQuestionChanged: (String) -> Unit,
    onNoteSelected: (Long) -> Unit,
    onAddProbe: () -> Unit,
    onRemoveProbe: (Int) -> Unit,
    onRun: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var noteMenuExpanded by remember { mutableStateOf(false) }
    val selectedNoteTitle = notes.firstOrNull { it.id == uiState.selectedNoteId }?.title
        ?: "Pick a note"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Test my search",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) {
                Text("Back to search")
            }
        }

        // Add probe card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.questionInput,
                    onValueChange = onQuestionChanged,
                    label = { Text("Test question") },
                    placeholder = { Text("How much was the power bill?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box {
                    OutlinedButton(
                        onClick = { noteMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedNoteTitle)
                    }
                    DropdownMenu(
                        expanded = noteMenuExpanded,
                        onDismissRequest = { noteMenuExpanded = false }
                    ) {
                        notes.forEach { note ->
                            DropdownMenuItem(
                                text = { Text("${note.title} (#${note.id})") },
                                onClick = {
                                    noteMenuExpanded = false
                                    onNoteSelected(note.id)
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = onAddProbe,
                    enabled = uiState.questionInput.isNotBlank() && uiState.selectedNoteId != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save test question")
                }
            }
        }

        // Saved probes list
        if (uiState.probes.isNotEmpty()) {
            val noteMap = remember(notes) { notes.associateBy { it.id } }
            Text(
                text = "Saved questions (${uiState.probes.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            uiState.probes.forEachIndexed { index, probe ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = probe.question,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Expected: ${noteMap[probe.noteId]?.title ?: "Note #${probe.noteId}"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onRemoveProbe(index) }) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        Button(
            onClick = onRun,
            enabled = !uiState.isRunning && uiState.probes.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (uiState.isRunning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("Run")
            }
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.rows.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(8.dp)
                    ) {
                        Text("Mode", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text("Recall@5", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text("Time / search", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    uiState.rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp)
                        ) {
                            Text(row.mode.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                String.format(Locale.US, "%.0f%%", row.recallAt5 * 100),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${row.avgMsPerSearch} ms", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }

        if (uiState.failedProbes.isNotEmpty()) {
            Text(
                text = "Failed questions",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
            uiState.failedProbes.forEach { fail ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "[${fail.mode.label}] ${fail.question}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Expected: ${fail.expectedNoteTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun YaadSearchPreview() {
    AIChatDay1Theme {
        YaadSearchContent(
            uiState = YaadSearchUiState(
                query = "electricity bill",
                hasSearched = true,
                results = listOf(
                    SearchResultItem(
                        note = Note(
                            id = 1L,
                            kind = "bill",
                            title = "MSEB Electricity Bill",
                            text = "Total due ₹1,450 by 2026-12-20",
                            date = "2026-12-20",
                            amount = 1450.0,
                            todos = "Pay online",
                            photoPath = null
                        ),
                        matchingText = "Total due ₹1,450 by 2026-12-20. Pay before due date.",
                        cosine = 0.62f,
                        words = 2
                    )
                )
            ),
            onQueryChanged = {},
            onModeSelected = {},
            onNoteClick = {},
            onOpenTestScreen = {}
        )
    }
}
