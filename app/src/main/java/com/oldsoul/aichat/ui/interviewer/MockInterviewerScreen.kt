package com.oldsoul.aichat.ui.interviewer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Stateful host for the Mock Interviewer flow backed by [InterviewViewModel].
 */
@Composable
fun MockInterviewerRoute(
    modifier: Modifier = Modifier,
    viewModel: InterviewViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val scorecardGraphicsLayer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }

    MockInterviewerTheme {
        Surface(
            color = LocalNotebookPalette.current.background,
            modifier = modifier.fillMaxSize()
        ) {
            when (uiState.destination) {
                InterviewDestination.Setup -> SetupScreen(
                    uiState = uiState,
                    onToggleTopic = viewModel::toggleTopic,
                    onSelectLevel = viewModel::selectLevel,
                    onStartInterview = {
                        shareError = null
                        val topic = uiState.selectedTopics.joinToString(", ")
                        viewModel.start(topic, uiState.selectedLevel)
                    }
                )

                InterviewDestination.Interview -> InterviewScreen(
                    uiState = uiState,
                    onAnswerChanged = viewModel::onAnswerChanged,
                    onSendAnswer = { viewModel.submit(uiState.answerInput) },
                    onRetryClick = viewModel::retry
                )

                InterviewDestination.Scorecard -> ScorecardScreen(
                    uiState = uiState,
                    shareError = shareError,
                    scorecardGraphicsLayer = scorecardGraphicsLayer,
                    onShareClick = {
                        coroutineScope.launch {
                            try {
                                shareError = null
                                shareScorecardImage(context, scorecardGraphicsLayer)
                            } catch (e: Exception) {
                                shareError = e.localizedMessage ?: "Failed to share scorecard."
                            }
                        }
                    },
                    onNewInterviewClick = {
                        shareError = null
                        viewModel.newInterview()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    uiState: MockInterviewerUiState,
    onToggleTopic: (String) -> Unit,
    onSelectLevel: (String) -> Unit,
    onStartInterview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNotebookPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Ready for your interview?",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.text
            )

            Text(
                text = "Choose the Android topics and difficulty level for your 5-question session.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.mutedText
            )

            NotebookCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Topics",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.availableTopics.forEach { topic ->
                            val selected = topic in uiState.selectedTopics
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleTopic(topic) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = {
                                    Text(
                                        text = topic,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primary,
                                    selectedLabelColor = palette.onPrimary,
                                    labelColor = palette.text
                                )
                            )
                        }
                    }
                }
            }

            NotebookCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Level",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        uiState.availableLevels.forEach { level ->
                            val selected = uiState.selectedLevel == level
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLevel(level) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                label = {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = level,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = Color.White,
                                    labelColor = palette.text
                                )
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onStartInterview,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            )
        ) {
            Text(
                text = "Start interview",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
fun InterviewScreen(
    uiState: MockInterviewerUiState,
    onAnswerChanged: (String) -> Unit,
    onSendAnswer: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNotebookPalette.current
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isWaitingForReply) {
        val total = uiState.messages.size + if (uiState.isWaitingForReply) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Question ${uiState.currentQuestion} of ${uiState.totalQuestions}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text
                )
                Text(
                    text = uiState.selectedLevel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent
                )
            }

            FiveStepProgressBar(
                currentStep = uiState.currentQuestion,
                totalSteps = uiState.totalQuestions
            )

            SlimTokenMeter(
                totalTokens = uiState.totalTokens,
                estimatedCostUsd = uiState.estimatedCostUsd,
                bars = uiState.tokenBars
            )

            if (uiState.errorMessage != null) {
                ErrorRetryCard(
                    message = uiState.errorMessage,
                    canRetry = uiState.canRetry && !uiState.isWaitingForReply,
                    onRetryClick = onRetryClick
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = uiState.messages,
                key = { it.id }
            ) { message ->
                InterviewMessageBubble(message = message)
            }

            if (uiState.isWaitingForReply) {
                item(key = "typing_dots") {
                    TypingDotsBubble()
                }
            }
        }

        Surface(
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uiState.answerInput,
                    onValueChange = onAnswerChanged,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "Write your answer...",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
                    minLines = 1,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp)
                )

                Button(
                    onClick = onSendAnswer,
                    enabled = !uiState.isWaitingForReply && uiState.answerInput.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    )
                ) {
                    Text(
                        text = "Send",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorRetryCard(
    message: String,
    canRetry: Boolean,
    onRetryClick: () -> Unit
) {
    val palette = LocalNotebookPalette.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
        border = BorderStroke(1.dp, palette.warning),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.warning,
                modifier = Modifier.weight(1f)
            )
            if (canRetry) {
                OutlinedButton(
                    onClick = onRetryClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.warning)
                ) {
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.warning
                    )
                }
            }
        }
    }
}

@Composable
private fun FiveStepProgressBar(
    currentStep: Int,
    totalSteps: Int
) {
    val palette = LocalNotebookPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (step in 1..totalSteps) {
            val active = step <= currentStep
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (active) palette.primary else palette.track)
            )
        }
    }
}

@Composable
private fun SlimTokenMeter(
    totalTokens: Int,
    estimatedCostUsd: Double,
    bars: List<RequestTokenBar>
) {
    val palette = LocalNotebookPalette.current
    val formattedTokens = remember(totalTokens) {
        NumberFormat.getIntegerInstance(Locale.US).format(totalTokens)
    }
    val formattedCost = remember(estimatedCostUsd) {
        String.format(Locale.US, "$%.4f", estimatedCostUsd)
    }
    val maxTokens = (bars.maxOfOrNull { it.tokens } ?: 1).coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$formattedTokens tokens · $formattedCost",
            style = MaterialTheme.typography.labelMedium,
            color = palette.mutedText
        )

        if (bars.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                bars.forEach { bar ->
                    val targetFraction = (bar.tokens.toFloat() / maxTokens.toFloat()).coerceIn(0.15f, 1f)
                    val fillAnim = remember(bar.requestIndex) { Animatable(0f) }

                    LaunchedEffect(targetFraction) {
                        fillAnim.animateTo(
                            targetValue = targetFraction,
                            animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.track)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillAnim.value)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.accent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InterviewMessageBubble(message: InterviewMessage) {
    val palette = LocalNotebookPalette.current
    val alignment = if (message.isInterviewer) Alignment.CenterStart else Alignment.CenterEnd

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = alignment
    ) {
        if (message.isInterviewer) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                border = BorderStroke(1.dp, palette.border),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.text,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.primary),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun TypingDotsBubble() {
    val palette = LocalNotebookPalette.current
    val transition = rememberInfiniteTransition(label = "typing_dots")

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
            border = BorderStroke(1.dp, palette.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val alpha by transition.animateFloat(
                        initialValue = 0.25f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 550, delayMillis = index * 160),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot_$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(palette.primary.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

@Composable
fun ScorecardScreen(
    uiState: MockInterviewerUiState,
    shareError: String?,
    scorecardGraphicsLayer: GraphicsLayer,
    onShareClick: () -> Unit,
    onNewInterviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNotebookPalette.current
    val fullMemory = uiState.scorecard.fullMemory
    val lastThreeTurns = uiState.scorecard.lastThreeTurns
    val targetScore = fullMemory?.parsed?.score ?: lastThreeTurns?.parsed?.score ?: 0
    val animatedScore = remember(targetScore) { Animatable(0f) }

    LaunchedEffect(targetScore) {
        animatedScore.animateTo(
            targetValue = targetScore.toFloat(),
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }

    val displayedScore = animatedScore.value.roundToInt().coerceIn(0, 10)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    scorecardGraphicsLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(scorecardGraphicsLayer)
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background)
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (fullMemory?.parsed != null) {
                    NotebookCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Interview complete",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.mutedText
                            )
                            Text(
                                text = "$displayedScore/10",
                                fontSize = 54.sp,
                                lineHeight = 60.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.primary
                            )
                        }
                    }

                    FeedbackCard(
                        title = "Strongest answer",
                        body = fullMemory.parsed.strongestAnswer,
                        titleColor = palette.primary
                    )

                    FeedbackCard(
                        title = "Weakest answer",
                        body = fullMemory.parsed.weakestAnswer,
                        titleColor = palette.warning
                    )

                    FeedbackCard(
                        title = "Study next",
                        body = fullMemory.parsed.studyNext,
                        titleColor = palette.accent
                    )
                } else if (fullMemory != null) {
                    FeedbackCard(
                        title = "Full memory feedback",
                        body = fullMemory.rawReply.ifBlank { "No response received." },
                        titleColor = palette.primary
                    )
                }

                NotebookCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Memory comparison",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            fullMemory?.let {
                                ComparisonColumn(
                                    item = it,
                                    accentColor = palette.primary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            lastThreeTurns?.let {
                                ComparisonColumn(
                                    item = it,
                                    accentColor = palette.accent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Interviewed by my own AI app · #31DaysOfAndroidAI",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedText
                )
            }
        }

        if (shareError != null) {
            Text(
                text = shareError,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.warning
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onShareClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Text(
                    text = "Share",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text
                )
            }

            Button(
                onClick = onNewInterviewClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                )
            ) {
                Text(
                    text = "New interview",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun NotebookCard(
    content: @Composable () -> Unit
) {
    val palette = LocalNotebookPalette.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
        border = BorderStroke(1.dp, palette.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        content()
    }
}

@Composable
private fun FeedbackCard(
    title: String,
    body: String,
    titleColor: Color
) {
    val palette = LocalNotebookPalette.current
    NotebookCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text
            )
        }
    }
}

@Composable
private fun ComparisonColumn(
    item: MemoryScorecard,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNotebookPalette.current
    val formattedTokens = remember(item.inputTokens) {
        NumberFormat.getIntegerInstance(Locale.US).format(item.inputTokens)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.mutedText
            )
            Text(
                text = item.parsed?.let { "${it.score}/10" } ?: "Plain reply",
                style = MaterialTheme.typography.titleLarge,
                color = accentColor
            )
            Text(
                text = "$formattedTokens input tokens",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text
            )
            if (item.parsed != null) {
                Text(
                    text = item.parsed.studyNext,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedText
                )
            } else if (item.rawReply.isNotBlank()) {
                Text(
                    text = item.rawReply,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mutedText
                )
            }
        }
    }
}

private suspend fun shareScorecardImage(
    context: Context,
    graphicsLayer: GraphicsLayer
) {
    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
    val imageFile = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "interview_shares").apply { mkdirs() }
        val file = File(dir, "scorecard_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        file
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        imageFile
    )

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Scorecard"))
}

private fun previewInterviewState(): MockInterviewerUiState = MockInterviewerUiState(
    destination = InterviewDestination.Interview,
    currentQuestion = 3,
    totalQuestions = 5,
    totalTokens = 1240,
    estimatedCostUsd = 0.0009,
    tokenBars = listOf(
        RequestTokenBar(1, 310),
        RequestTokenBar(2, 420),
        RequestTokenBar(3, 510)
    ),
    messages = listOf(
        InterviewMessage(1L, "How does remember differ from rememberSaveable?", isInterviewer = true),
        InterviewMessage(2L, "rememberSaveable survives configuration changes via Bundle.", isInterviewer = false),
        InterviewMessage(3L, "How would you fix jank in a LazyColumn?", isInterviewer = true)
    ),
    isWaitingForReply = true
)

private fun previewScorecardState(): MockInterviewerUiState = MockInterviewerUiState(
    destination = InterviewDestination.Scorecard,
    scorecard = ScorecardData(
        fullMemory = MemoryScorecard(
            label = "Full memory",
            inputTokens = 2180,
            parsed = ParsedScorecard(
                score = 7,
                strongestAnswer = "Answer 2 clearly explained rememberSaveable.",
                weakestAnswer = "Answer 4 missed strong skipping mode.",
                studyNext = "Compose stability and Baseline Profiles."
            ),
            rawReply = ""
        ),
        lastThreeTurns = MemoryScorecard(
            label = "Last 3 turns",
            inputTokens = 1240,
            parsed = ParsedScorecard(
                score = 6,
                strongestAnswer = "Answer 4 covered LazyColumn keys well.",
                weakestAnswer = "Early answers were outside memory.",
                studyNext = "Compose stability."
            ),
            rawReply = ""
        )
    )
)

@Preview(name = "Setup Light", showBackground = true)
@Composable
private fun SetupScreenLightPreview() {
    MockInterviewerTheme(darkTheme = false) {
        SetupScreen(
            uiState = MockInterviewerUiState(),
            onToggleTopic = {},
            onSelectLevel = {},
            onStartInterview = {}
        )
    }
}

@Preview(name = "Setup Dark", showBackground = true)
@Composable
private fun SetupScreenDarkPreview() {
    MockInterviewerTheme(darkTheme = true) {
        SetupScreen(
            uiState = MockInterviewerUiState(),
            onToggleTopic = {},
            onSelectLevel = {},
            onStartInterview = {}
        )
    }
}

@Preview(name = "Interview Light", showBackground = true)
@Composable
private fun InterviewScreenLightPreview() {
    MockInterviewerTheme(darkTheme = false) {
        InterviewScreen(
            uiState = previewInterviewState(),
            onAnswerChanged = {},
            onSendAnswer = {},
            onRetryClick = {}
        )
    }
}

@Preview(name = "Interview Dark", showBackground = true)
@Composable
private fun InterviewScreenDarkPreview() {
    MockInterviewerTheme(darkTheme = true) {
        InterviewScreen(
            uiState = previewInterviewState(),
            onAnswerChanged = {},
            onSendAnswer = {},
            onRetryClick = {}
        )
    }
}

@Preview(name = "Scorecard Light", showBackground = true)
@Composable
private fun ScorecardScreenLightPreview() {
    MockInterviewerTheme(darkTheme = false) {
        ScorecardScreen(
            uiState = previewScorecardState(),
            shareError = null,
            scorecardGraphicsLayer = rememberGraphicsLayer(),
            onShareClick = {},
            onNewInterviewClick = {}
        )
    }
}

@Preview(name = "Scorecard Dark", showBackground = true)
@Composable
private fun ScorecardScreenDarkPreview() {
    MockInterviewerTheme(darkTheme = true) {
        ScorecardScreen(
            uiState = previewScorecardState(),
            shareError = null,
            scorecardGraphicsLayer = rememberGraphicsLayer(),
            onShareClick = {},
            onNewInterviewClick = {}
        )
    }
}
