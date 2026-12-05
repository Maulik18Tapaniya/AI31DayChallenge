package com.oldsoul.aichat.ui.sampling

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import java.util.Locale

@Composable
fun SamplingPlaygroundScreen(
    modifier: Modifier = Modifier,
    viewModel: SamplingPlaygroundViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SamplingPlaygroundContent(
        uiState = uiState,
        onTemperatureChanged = viewModel::onTemperatureChanged,
        onTopKChanged = viewModel::onTopKChanged,
        onTopPChanged = viewModel::onTopPChanged,
        onPickTwentyClick = viewModel::pickTwentyWords,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SamplingPlaygroundContent(
    uiState: SamplingPlaygroundUiState,
    onTemperatureChanged: (Float) -> Unit,
    onTopKChanged: (Float) -> Unit,
    onTopPChanged: (Float) -> Unit,
    onPickTwentyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Prompt",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "The best thing about Android is that it's ___",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SliderControl(
                    label = "Temperature",
                    valueText = String.format(Locale.US, "%.1f", uiState.temperature),
                    value = uiState.temperature,
                    onValueChange = onTemperatureChanged,
                    valueRange = 0.1f..2.0f
                )

                SliderControl(
                    label = "Top-K",
                    valueText = uiState.topK.toString(),
                    value = uiState.topK.toFloat(),
                    onValueChange = onTopKChanged,
                    valueRange = 1f..6f,
                    steps = 4
                )

                SliderControl(
                    label = "Top-P",
                    valueText = String.format(Locale.US, "%.2f", uiState.topP),
                    value = uiState.topP,
                    onValueChange = onTopPChanged,
                    valueRange = 0.1f..1.0f
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Next-Word Probabilities",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                uiState.words.forEach { item ->
                    WordProbabilityRow(item = item)
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPickTwentyClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Pick 20 words")
                }

                if (uiState.pickCounts.isNotEmpty()) {
                    Text(
                        text = "Selected counts (${uiState.totalPicks} picks)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.pickCounts.forEach { (word, count) ->
                            AssistChip(
                                onClick = {},
                                label = { Text(text = "$word: $count") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderControl(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}

@Composable
private fun WordProbabilityRow(item: WordProbabilityItem) {
    val textColor = if (item.isIncluded) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    val barColor = if (item.isIncluded) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.word,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            modifier = Modifier.width(104.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.probability.toFloat().coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(barColor)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = String.format(Locale.US, "%.1f%%", item.probability * 100.0),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            modifier = Modifier.width(52.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SamplingPlaygroundPreview() {
    AIChatDay1Theme {
        SamplingPlaygroundContent(
            uiState = SamplingPlaygroundUiState(
                words = listOf(
                    WordProbabilityItem("flexible", 0.45, true),
                    WordProbabilityItem("open", 0.25, true),
                    WordProbabilityItem("customizable", 0.15, true),
                    WordProbabilityItem("powerful", 0.08, false),
                    WordProbabilityItem("ubiquitous", 0.05, false),
                    WordProbabilityItem("fun", 0.02, false)
                ),
                pickCounts = mapOf("flexible" to 10, "open" to 6, "customizable" to 4),
                totalPicks = 20
            ),
            onTemperatureChanged = {},
            onTopKChanged = {},
            onTopPChanged = {},
            onPickTwentyClick = {}
        )
    }
}
