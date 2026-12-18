package com.oldsoul.aichat.ui.yaad

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme

private val EXAMPLE_QUESTIONS = listOf(
    "How much was the bill?",
    "When is it due?",
    "What are my to-dos?"
)

private val QuoteHighlightBg = Color(0xFFFEF08A)
private val QuoteHighlightText = Color(0xFF1F2937)

@Composable
fun YaadAskScreen(
    onSearchInstead: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: YaadAskViewModel = viewModel()
) {
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()

    val openedCitation = screenState.openedCitation
    if (openedCitation != null) {
        CitedNoteDetailDialog(
            citation = openedCitation,
            onDismiss = viewModel::closeCitation
        )
    }

    YaadAskContent(
        screenState = screenState,
        onQuestionChanged = viewModel::onQuestionChanged,
        onSelectExample = viewModel::selectExample,
        onSendClick = viewModel::send,
        onCitationClick = viewModel::openCitation,
        onSearchInstead = onSearchInstead,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YaadAskContent(
    screenState: YaadAskScreenState,
    onQuestionChanged: (String) -> Unit,
    onSelectExample: (String) -> Unit,
    onSendClick: () -> Unit,
    onCitationClick: (Citation) -> Unit,
    onSearchInstead: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val isWorking = screenState.uiState is AskUiState.Working

    LaunchedEffect(screenState.history.size, isWorking) {
        val total = screenState.history.size + if (isWorking) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            AskInputBar(
                question = screenState.questionInput,
                isWorking = isWorking,
                onQuestionChanged = onQuestionChanged,
                onSendClick = onSendClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (screenState.uiState is AskUiState.Error) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = screenState.uiState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onSendClick) {
                            Text("Try again")
                        }
                    }
                }
            }

            if (screenState.history.isEmpty() && !isWorking) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Ask anything about your saved notes.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EXAMPLE_QUESTIONS.forEach { q ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSelectExample(q) },
                                    label = { Text(q) }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(screenState.history, key = { it.id }) { turn ->
                        AskTurnView(
                            turn = turn,
                            onCitationClick = onCitationClick,
                            onSearchInstead = { onSearchInstead(turn.question) }
                        )
                    }

                    if (screenState.uiState is AskUiState.Working) {
                        item(key = "working_stage") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = screenState.uiState.stage,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AskTurnView(
    turn: AskTurn,
    onCitationClick: (Citation) -> Unit,
    onSearchInstead: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // User question bubble on the right
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = turn.question,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Answer
        when (val answer = turn.answer) {
            is NotesAnswer.Grounded -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = answer.text,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                if (answer.citations.isNotEmpty()) {
                    Text(
                        text = "From your notes:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    answer.citations.forEach { citation ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCitationClick(citation) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = citation.source.note.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!citation.source.note.date.isNullOrBlank()) {
                                        Text(
                                            text = citation.source.note.date,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "\"${citation.quote}\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            is NotesAnswer.NotInNotes -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "I couldn't find that in your notes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = answer.why,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onSearchInstead,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Search instead")
                        }
                    }
                }
            }
        }

        if (turn.sourcesSent > 0) {
            Text(
                text = "${turn.sourcesSent} pieces of your notes were sent to Gemini.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun CitedNoteDetailDialog(
    citation: Citation,
    onDismiss: () -> Unit
) {
    val note = citation.source.note
    val highlightedText = remember(note.text, citation.quote) {
        buildHighlightedText(note.text, citation.quote)
    }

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
                HorizontalDivider()
                Text(
                    text = highlightedText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    )
}

private fun buildHighlightedText(fullText: String, quote: String) = buildAnnotatedString {
    val idx = fullText.indexOf(quote, ignoreCase = true)
    if (idx < 0 || quote.isBlank()) {
        append(fullText)
    } else {
        append(fullText.substring(0, idx))
        withStyle(
            SpanStyle(
                background = QuoteHighlightBg,
                color = QuoteHighlightText,
                fontWeight = FontWeight.Bold
            )
        ) {
            append(fullText.substring(idx, idx + quote.length))
        }
        append(fullText.substring(idx + quote.length))
    }
}

@Composable
private fun AskInputBar(
    question: String,
    isWorking: Boolean,
    onQuestionChanged: (String) -> Unit,
    onSendClick: () -> Unit
) {
    Surface(
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = question,
                onValueChange = onQuestionChanged,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask your notes…") },
                enabled = !isWorking,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSendClick() })
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSendClick,
                enabled = !isWorking && question.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Send")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun YaadAskGroundedPreview() {
    val sampleNote = Note(
        id = 1L,
        kind = "bill",
        title = "Restaurant Bill",
        text = "Table 4 · Total paid Rs. 1,840 on 2026-12-15.",
        date = "2026-12-15",
        amount = 1840.0,
        todos = "",
        photoPath = null
    )
    val src = Source(1, sampleNote, sampleNote.text)
    AIChatDay1Theme {
        YaadAskContent(
            screenState = YaadAskScreenState(
                history = listOf(
                    AskTurn(
                        id = 1L,
                        question = "How much was the restaurant bill?",
                        answer = NotesAnswer.Grounded(
                            text = "The restaurant bill totaled Rs. 1,840.",
                            citations = listOf(Citation(src, "Total paid Rs. 1,840"))
                        ),
                        sourcesSent = 1
                    )
                )
            ),
            onQuestionChanged = {},
            onSelectExample = {},
            onSendClick = {},
            onCitationClick = {},
            onSearchInstead = {}
        )
    }
}
