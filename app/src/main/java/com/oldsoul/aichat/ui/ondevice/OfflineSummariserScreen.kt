package com.oldsoul.aichat.ui.ondevice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme

private val NanoGreen = Color(0xFF2E9E62)
private val CloudBlue = Color(0xFF2563EB)
private val DownloadingAmber = Color(0xFFF59E0B)
private val UnavailableGrey = Color(0xFF6B7280)

@Composable
fun OfflineSummariserScreen(
    modifier: Modifier = Modifier,
    viewModel: OfflineSummariserViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    OfflineSummariserContent(
        uiState = uiState,
        onArticleChanged = viewModel::onArticleChanged,
        onCloudAllowedChanged = viewModel::onCloudAllowedChanged,
        onSummarizeClick = viewModel::summarize,
        onCancelClick = viewModel::cancel,
        modifier = modifier
    )
}

@Composable
fun OfflineSummariserContent(
    uiState: OfflineSummariserUiState,
    onArticleChanged: (String) -> Unit,
    onCloudAllowedChanged: (Boolean) -> Unit,
    onSummarizeClick: () -> Unit,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Status chip at the top
        NanoStatusChip(nanoState = uiState.nanoState)

        // Allow cloud when needed Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Allow cloud when needed",
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(
                checked = uiState.cloudAllowed,
                onCheckedChange = onCloudAllowedChanged,
                enabled = !uiState.isRunning
            )
        }

        // Multi-line TextField for the article + live counter
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = uiState.articleText,
                onValueChange = onArticleChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 260.dp),
                label = { Text("Paste article text") },
                placeholder = { Text("Paste at least a few paragraphs to summarise...") },
                enabled = !uiState.isRunning,
                shape = RoundedCornerShape(16.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val counterColor = if (uiState.willUseCloudForLength) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = "${uiState.characterCount} chars · ≈ ${uiState.estimatedTokens} tokens",
                    style = MaterialTheme.typography.labelMedium,
                    color = counterColor
                )
                if (uiState.willUseCloudForLength) {
                    Text(
                        text = "Will use the cloud",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Summarise button & Cancel button while running
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSummarizeClick,
                enabled = !uiState.isRunning && uiState.articleText.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(text = if (uiState.isRunning) "Summarising…" else "Summarise")
            }

            if (uiState.isRunning) {
                OutlinedButton(
                    onClick = onCancelClick,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(text = "Cancel")
                }
            }
        }

        // Route.Blocked reason
        if (uiState.blockedReason != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Text(
                    text = uiState.blockedReason,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Friendly error card
        if (uiState.errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Answer card
        if (uiState.sourceLabel != null || uiState.summaryText.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.sourceLabel != null) {
                        val labelColor = if (uiState.isOnDeviceSource) NanoGreen else CloudBlue
                        Text(
                            text = uiState.sourceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = labelColor
                        )
                    }

                    if (uiState.summaryText.isNotEmpty()) {
                        Text(
                            text = uiState.summaryText,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else if (uiState.isRunning) {
                        Text(
                            text = "Generating bullets…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.firstWordsMs != null || uiState.doneMs != null) {
                val firstPart = uiState.firstWordsMs?.let { "First words in $it ms" } ?: "First words in …"
                val donePart = uiState.doneMs?.let { "done in $it ms" } ?: "streaming…"
                Text(
                    text = "$firstPart · $donePart",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun NanoStatusChip(nanoState: NanoReadyState) {
    val (label, accentColor, progress) = when (nanoState) {
        NanoReadyState.Checking -> Triple("Downloading Gemini Nano… 0%", DownloadingAmber, null)
        is NanoReadyState.Downloading -> {
            val pct = (nanoState.progress * 100).toInt().coerceIn(0, 100)
            Triple("Downloading Gemini Nano… $pct%", DownloadingAmber, nanoState.progress)
        }
        NanoReadyState.Ready -> Triple("Gemini Nano ready", NanoGreen, null)
        NanoReadyState.Unavailable -> Triple("No Gemini Nano on this phone", UnavailableGrey, null)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            when {
                nanoState is NanoReadyState.Checking -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = accentColor
                    )
                }
                progress != null -> {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Preview(name = "Offline Summariser - Ready", showBackground = true)
@Composable
private fun OfflineSummariserReadyPreview() {
    AIChatDay1Theme {
        OfflineSummariserContent(
            uiState = OfflineSummariserUiState(
                nanoState = NanoReadyState.Ready,
                cloudAllowed = true,
                articleText = "Sample article text...",
                sourceLabel = "On this phone · Gemini Nano",
                isOnDeviceSource = true,
                summaryText = "* Runs directly on your device.\n* Zero network latency for short articles.\n* Automatically falls back to cloud when needed.",
                firstWordsMs = 142L,
                doneMs = 980L
            ),
            onArticleChanged = {},
            onCloudAllowedChanged = {},
            onSummarizeClick = {},
            onCancelClick = {}
        )
    }
}

@Preview(name = "Offline Summariser - Downloading", showBackground = true)
@Composable
private fun OfflineSummariserDownloadingPreview() {
    AIChatDay1Theme(darkTheme = true) {
        OfflineSummariserContent(
            uiState = OfflineSummariserUiState(
                nanoState = NanoReadyState.Downloading(0.42f),
                cloudAllowed = true,
                articleText = "A".repeat(14_500)
            ),
            onArticleChanged = {},
            onCloudAllowedChanged = {},
            onSummarizeClick = {},
            onCancelClick = {}
        )
    }
}
