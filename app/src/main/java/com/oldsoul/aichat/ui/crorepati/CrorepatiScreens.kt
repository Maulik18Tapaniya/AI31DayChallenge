package com.oldsoul.aichat.ui.crorepati

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.data.Question

@Composable
fun CrorepatiRoute(
    onOpenDrawer: (() -> Unit)? = null,
    viewModel: QuizViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    CrorepatiTheme {
        CrorepatiHost(
            uiState = uiState,
            modifier = modifier,
            onOpenDrawer = onOpenDrawer,
            onTopicSelected = viewModel::selectTopic,
            onCustomTopicChanged = viewModel::updateCustomTopic,
            onStartGame = { viewModel.start(uiState.activeTopic) },
            onRetryStart = viewModel::retryStart,
            onOptionSelected = viewModel::answer,
            onUseFiftyFifty = viewModel::useFiftyFifty,
            onUseAskAi = viewModel::askAi,
            onReportWrongAnswer = viewModel::reportWrongAnswer,
            onNextQuestion = viewModel::nextQuestion,
            onShare = {
                val shareText = """
                    I reached ${uiState.wonAmount} on my AI Crorepati 💰
                    Topic: ${uiState.activeTopic}
                    Can you beat me?
                    #31DaysOfAndroidAI
                """.trimIndent()
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "Share your score"))
            },
            onPlayAgain = viewModel::playAgain
        )
    }
}

@Composable
fun CrorepatiHost(
    uiState: CrorepatiUiState,
    onOpenDrawer: (() -> Unit)?,
    onTopicSelected: (String) -> Unit,
    onCustomTopicChanged: (String) -> Unit,
    onStartGame: () -> Unit,
    onRetryStart: () -> Unit = onStartGame,
    onOptionSelected: (Int) -> Unit,
    onUseFiftyFifty: () -> Unit,
    onUseAskAi: () -> Unit,
    onReportWrongAnswer: () -> Unit,
    onNextQuestion: () -> Unit,
    onShare: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = palette.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onOpenDrawer != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        DrawerMenuIcon(tint = palette.text)
                    }
                    Text(
                        text = "AI Crorepati",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.gold
                    )
                }
            }

            when (uiState.screen) {
                CrorepatiScreen.Topic -> TopicScreen(
                    uiState = uiState,
                    onTopicSelected = onTopicSelected,
                    onCustomTopicChanged = onCustomTopicChanged,
                    onStartGame = onStartGame,
                    onRetryStart = onRetryStart,
                    modifier = Modifier.weight(1f)
                )

                CrorepatiScreen.Question -> QuestionScreen(
                    uiState = uiState,
                    onOptionSelected = onOptionSelected,
                    onUseFiftyFifty = onUseFiftyFifty,
                    onUseAskAi = onUseAskAi,
                    onReportWrongAnswer = onReportWrongAnswer,
                    onNextQuestion = onNextQuestion,
                    modifier = Modifier.weight(1f)
                )

                CrorepatiScreen.Result -> ResultScreen(
                    uiState = uiState,
                    onShare = onShare,
                    onPlayAgain = onPlayAgain,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DrawerMenuIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val strokeWidth = 2.4.dp.toPx()
        val left = 3.dp.toPx()
        val right = size.width - 3.dp.toPx()
        val yPositions = listOf(6.dp.toPx(), size.height / 2f, size.height - 6.dp.toPx())
        yPositions.forEach { y ->
            drawLine(
                color = tint,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicScreen(
    uiState: CrorepatiUiState,
    onTopicSelected: (String) -> Unit,
    onCustomTopicChanged: (String) -> Unit,
    onStartGame: () -> Unit,
    onRetryStart: () -> Unit = onStartGame,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "AI Crorepati",
            style = MaterialTheme.typography.displaySmall,
            color = palette.gold
        )

        Text(
            text = "Pick any topic. The AI writes the questions.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.mutedText
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Choose a topic",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.presetTopics.forEach { topic ->
                        val isSelected = uiState.selectedTopic == topic && uiState.customTopic.isBlank()
                        FilterChip(
                            selected = isSelected,
                            onClick = { onTopicSelected(topic) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(16.dp),
                            label = {
                                Text(
                                    text = topic,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.chipUnselected,
                                labelColor = palette.text,
                                selectedContainerColor = palette.gold,
                                selectedLabelColor = palette.onGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = palette.border,
                                selectedBorderColor = palette.gold
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.customTopic,
                    onValueChange = onCustomTopicChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp),
                    label = {
                        Text(
                            text = "Or type your own",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.gold,
                        unfocusedBorderColor = palette.border,
                        focusedLabelColor = palette.gold,
                        unfocusedLabelColor = palette.mutedText,
                        cursorColor = palette.gold,
                        focusedTextColor = palette.text,
                        unfocusedTextColor = palette.text
                    )
                )
            }
        }

        if (uiState.error != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                border = BorderStroke(1.dp, palette.wrong)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = uiState.error.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.wrong,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onRetryStart,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.gold),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.gold
                        )
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onStartGame,
            enabled = uiState.canStartGame,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.gold,
                contentColor = palette.onGold,
                disabledContainerColor = palette.disabledSurface,
                disabledContentColor = palette.disabledText
            )
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = palette.gold
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Writing your questions…",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.text
                )
            } else {
                Text(
                    text = "Start the game",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun QuestionScreen(
    uiState: CrorepatiUiState,
    onOptionSelected: (Int) -> Unit,
    onUseFiftyFifty: () -> Unit,
    onUseAskAi: () -> Unit,
    onReportWrongAnswer: () -> Unit,
    onNextQuestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current
    val question = uiState.currentQuestion ?: return
    val optionLabels = listOf("A", "B", "C", "D")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top prize header & slim 10-step ladder
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Question ${uiState.currentQuestionIndex + 1} for ${uiState.currentPrize}",
                style = MaterialTheme.typography.titleLarge,
                color = palette.gold
            )

            SlimPrizeLadder(
                totalSteps = uiState.prizeLadder.size,
                currentIndex = uiState.currentQuestionIndex
            )
        }

        // Question card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Text(
                text = question.question,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 20.sp,
                    lineHeight = 28.sp
                ),
                color = palette.text,
                modifier = Modifier.padding(16.dp)
            )
        }

        // Optional Ask the AI hint banner or hint error card
        if (uiState.hintError != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                border = BorderStroke(1.dp, palette.wrong)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = uiState.hintError.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.wrong,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onUseAskAi,
                        enabled = !uiState.isHintLoading,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.gold),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.gold
                        )
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        } else if (uiState.isHintLoading || uiState.aiHint != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardElevated),
                border = BorderStroke(1.dp, palette.gold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.isHintLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.gold
                        )
                        Text(
                            text = "Thinking of a hint…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.gold
                        )
                    } else if (uiState.aiHint != null) {
                        Text(
                            text = uiState.aiHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.gold
                        )
                    }
                }
            }
        }

        // Four option buttons labelled A, B, C, D (50:50 hides the two eliminated options)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            question.options.forEachIndexed { index, optionText ->
                val isEliminated = index in uiState.eliminatedOptionIndices
                if (!isEliminated) {
                    val isSelected = uiState.selectedOptionIndex == index
                    val isCorrectOption = index == question.answer

                    val containerColor: Color
                    val contentColor: Color
                    val borderColor: Color

                    when {
                        uiState.isAnswerRevealed && isCorrectOption -> {
                            containerColor = palette.correct
                            contentColor = palette.onCorrect
                            borderColor = palette.correct
                        }
                        uiState.isAnswerRevealed && isSelected && !isCorrectOption -> {
                            containerColor = palette.wrong
                            contentColor = palette.onWrong
                            borderColor = palette.wrong
                        }
                        else -> {
                            containerColor = palette.cardSurface
                            contentColor = palette.text
                            borderColor = palette.border
                        }
                    }

                    Surface(
                        onClick = { onOptionSelected(index) },
                        enabled = !uiState.isAnswerRevealed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = containerColor,
                        contentColor = contentColor,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (uiState.isAnswerRevealed && (isCorrectOption || isSelected)) {
                                            Color.White.copy(alpha = 0.2f)
                                        } else {
                                            palette.cardElevated
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = optionLabels.getOrElse(index) { "" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.gold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = optionText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor
                            )
                        }
                    }
                }
            }
        }

        // Lifelines: 50:50 and Ask the AI
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LifelineButton(
                label = "50:50",
                used = uiState.fiftyFiftyUsed,
                enabled = !uiState.fiftyFiftyUsed && !uiState.isAnswerRevealed,
                onClick = onUseFiftyFifty,
                modifier = Modifier.weight(1f)
            )
            LifelineButton(
                label = "Ask the AI",
                used = uiState.askAiUsed,
                enabled = !uiState.askAiUsed && !uiState.isAnswerRevealed,
                onClick = onUseAskAi,
                modifier = Modifier.weight(1f)
            )
        }

        if (uiState.isAnswerRevealed) {
            Button(
                onClick = onNextQuestion,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.gold,
                    contentColor = palette.onGold
                )
            ) {
                val buttonText = if (uiState.isCurrentAnswerCorrect && !uiState.isLastQuestion) {
                    "Next question"
                } else {
                    "See result"
                }
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(
                onClick = onReportWrongAnswer,
                enabled = !uiState.reportedCurrentQuestion,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = if (uiState.reportedCurrentQuestion) {
                        "Thanks for reporting! Saved for review."
                    } else {
                        "Report a wrong answer"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.reportedCurrentQuestion) palette.gold else palette.mutedText
                )
            }
        }
    }
}

@Composable
private fun SlimPrizeLadder(
    totalSteps: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(totalSteps) { index ->
            val stepColor = when {
                index < currentIndex -> palette.correct
                index == currentIndex -> palette.gold
                else -> palette.border
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(stepColor)
            )
        }
    }
}

@Composable
private fun LifelineButton(
    label: String,
    used: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (used) palette.disabledSurface else palette.gold
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (used) palette.disabledSurface else palette.cardSurface,
            contentColor = palette.gold,
            disabledContainerColor = palette.disabledSurface,
            disabledContentColor = palette.disabledText
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun ResultScreen(
    uiState: CrorepatiUiState,
    onShare: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrorepatiPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "You won ${uiState.wonAmount}",
            style = MaterialTheme.typography.displaySmall,
            color = palette.gold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Topic: ${uiState.activeTopic}",
            style = MaterialTheme.typography.titleMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )

        val missed = uiState.missedQuestion
        if (missed != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Question missed",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.wrong
                    )
                    Text(
                        text = missed.question,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.text
                    )
                    Text(
                        text = "Right answer: ${missed.options.getOrElse(missed.answer) { "" }}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.correct
                    )
                    Text(
                        text = missed.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                border = BorderStroke(1.dp, palette.gold)
            ) {
                Text(
                    text = "Congratulations! You conquered all 10 questions.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.gold),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.cardSurface,
                    contentColor = palette.gold
                )
            ) {
                Text(
                    text = "Share",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.gold,
                    contentColor = palette.onGold
                )
            ) {
                Text(
                    text = "Play again",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

// region Previews

private val previewSampleQuestions = listOf(
    Question(
        question = "Who was the captain of India's 1983 Cricket World Cup winning team?",
        options = listOf("Sunil Gavaskar", "Kapil Dev", "Mohinder Amarnath", "Ravi Shastri"),
        answer = 1,
        explanation = "Kapil Dev led India to their historic first World Cup triumph at Lord's in 1983.",
        level = "easy"
    ),
    Question(
        question = "Which spacecraft achieved the first soft landing near the Moon's south pole in 2023?",
        options = listOf("Luna 25", "Chandrayaan-3", "Artemis I", "Chang'e 4"),
        answer = 1,
        explanation = "ISRO's Chandrayaan-3 Vikram lander touched down near the lunar south pole in August 2023.",
        level = "medium"
    )
)

@Preview(name = "Topic - Dark", showBackground = true)
@Composable
private fun TopicScreenDarkPreview() {
    CrorepatiTheme(darkTheme = true) {
        CrorepatiHost(
            uiState = CrorepatiUiState(screen = CrorepatiScreen.Topic),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

@Preview(name = "Topic - Light (Error)", showBackground = true)
@Composable
private fun TopicScreenLightPreview() {
    CrorepatiTheme(darkTheme = false) {
        CrorepatiHost(
            uiState = CrorepatiUiState(
                screen = CrorepatiScreen.Topic,
                error = CrorepatiUiState.Error("Those questions didn't pass our checks. Try again.")
            ),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

@Preview(name = "Question - Dark", showBackground = true)
@Composable
private fun QuestionScreenDarkPreview() {
    CrorepatiTheme(darkTheme = true) {
        CrorepatiHost(
            uiState = CrorepatiUiState(
                screen = CrorepatiScreen.Question,
                selectedTopic = "Cricket",
                questions = List(10) { previewSampleQuestions[0] },
                currentQuestionIndex = 6,
                fiftyFiftyUsed = true,
                eliminatedOptionIndices = setOf(0, 3)
            ),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

@Preview(name = "Question - Light (Answered)", showBackground = true)
@Composable
private fun QuestionScreenLightPreview() {
    CrorepatiTheme(darkTheme = false) {
        CrorepatiHost(
            uiState = CrorepatiUiState(
                screen = CrorepatiScreen.Question,
                selectedTopic = "Space",
                questions = List(10) { previewSampleQuestions[1] },
                currentQuestionIndex = 2,
                selectedOptionIndex = 1,
                askAiUsed = true,
                aiHint = "Operated by ISRO with the Pragyan rover."
            ),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

@Preview(name = "Result Win - Dark", showBackground = true)
@Composable
private fun ResultScreenDarkPreview() {
    CrorepatiTheme(darkTheme = true) {
        CrorepatiHost(
            uiState = CrorepatiUiState(
                screen = CrorepatiScreen.Result,
                selectedTopic = "Cricket",
                wonAmount = "₹1 crore",
                missedQuestion = null
            ),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

@Preview(name = "Result Loss - Light", showBackground = true)
@Composable
private fun ResultScreenLightPreview() {
    CrorepatiTheme(darkTheme = false) {
        CrorepatiHost(
            uiState = CrorepatiUiState(
                screen = CrorepatiScreen.Result,
                selectedTopic = "Space",
                wonAmount = "₹50,000",
                missedQuestion = previewSampleQuestions[1]
            ),
            onOpenDrawer = {},
            onTopicSelected = {},
            onCustomTopicChanged = {},
            onStartGame = {},
            onOptionSelected = {},
            onUseFiftyFifty = {},
            onUseAskAi = {},
            onReportWrongAnswer = {},
            onNextQuestion = {},
            onShare = {},
            onPlayAgain = {}
        )
    }
}

// endregion
