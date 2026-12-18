package com.oldsoul.aichat.ui.router

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme

private val DeviceGreen = Color(0xFF2E9E62)
private val CloudBlue = Color(0xFF2563EB)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HybridChatScreen(
    viewModel: HybridRouterViewModel,
    onOpenSettings: () -> Unit,
    onOpenModelDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HybridChatContent(
        uiState = uiState,
        onSelectKind = viewModel::selectKind,
        onPromptChanged = viewModel::onPromptChanged,
        onPrivateChanged = viewModel::onPrivateChanged,
        onSendClick = viewModel::send,
        onOpenSettings = onOpenSettings,
        onOpenModelDownload = onOpenModelDownload,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HybridChatContent(
    uiState: HybridRouterUiState,
    onSelectKind: (Kind) -> Unit,
    onPromptChanged: (String) -> Unit,
    onPrivateChanged: (Boolean) -> Unit,
    onSendClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenModelDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (uiState.isPreparingDevice) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                    text = "Preparing on-device model…",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Task picker
        Text(
            text = "Task",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Kind.entries.forEach { kind ->
                FilterChip(
                    selected = uiState.selectedKind == kind,
                    onClick = { onSelectKind(kind) },
                    enabled = !uiState.isSending,
                    label = { Text(kind.label) }
                )
            }
        }

        // Prompt text field
        OutlinedTextField(
            value = uiState.promptInput,
            onValueChange = onPromptChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Enter your prompt") },
            minLines = 3,
            maxLines = 6,
            enabled = !uiState.isSending,
            shape = RoundedCornerShape(16.dp)
        )

        // Keep this private switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Keep this private",
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(
                checked = uiState.isPrivate,
                onCheckedChange = onPrivateChanged,
                enabled = !uiState.isSending
            )
        }

        // Send button
        Button(
            onClick = onSendClick,
            enabled = !uiState.isSending && uiState.promptInput.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (uiState.isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Routing…")
            } else {
                Text("Send")
            }
        }

        // Blocked card with links to Settings or Model Download
        if (uiState.blockedReason != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = uiState.blockedReason,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Settings")
                        }
                        Button(
                            onClick = onOpenModelDownload,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Download model")
                        }
                    }
                }
            }
        }

        // Error card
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

        // Source chip + reply card
        if (uiState.sourceLabel != null || uiState.replyText.isNotEmpty()) {
            if (uiState.sourceLabel != null) {
                SourceChip(label = uiState.sourceLabel)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = uiState.replyText.ifEmpty { "Waiting for first token…" },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SourceChip(label: String) {
    val isOnDevice = label.startsWith("On this phone")
    val accent = if (isOnDevice) DeviceGreen else CloudBlue

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isOnDevice) {
                PhoneVectorIcon(tint = accent)
            } else {
                CloudVectorIcon(tint = accent)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }
    }
}

@Composable
private fun PhoneVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(16.dp)) {
        val w = size.width * 0.56f
        val h = size.height * 0.86f
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = tint,
            radius = 1.dp.toPx(),
            center = Offset(size.width / 2f, top + h - 2.5.dp.toPx())
        )
    }
}

@Composable
private fun CloudVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx())
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.24f,
            center = Offset(size.width * 0.42f, size.height * 0.48f),
            style = stroke
        )
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.2f,
            center = Offset(size.width * 0.65f, size.height * 0.54f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.25f, size.height * 0.72f),
            end = Offset(size.width * 0.78f, size.height * 0.72f),
            strokeWidth = 1.6.dp.toPx()
        )
    }
}

@Composable
fun RouterSettingsScreen(
    viewModel: HybridRouterViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    RouterSettingsContent(
        selectedPolicy = uiState.cloudPolicy,
        onSelectPolicy = viewModel::setCloudPolicy,
        modifier = modifier
    )
}

@Composable
fun RouterSettingsContent(
    selectedPolicy: CloudPolicy,
    onSelectPolicy: (CloudPolicy) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Use the cloud",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Choose when the router is allowed to send non-private requests to Gemini in the cloud.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CloudPolicy.entries.forEach { policy ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPolicy(policy) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPolicy == policy,
                            onClick = { onSelectPolicy(policy) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = policy.label,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RouteLogScreen(
    viewModel: HybridRouterViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    RouteLogContent(
        decisions = uiState.decisions,
        modifier = modifier
    )
}

@Composable
fun RouteLogContent(
    decisions: List<Decision>,
    modifier: Modifier = Modifier
) {
    if (decisions.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No routing decisions yet. Send a message in Hybrid chat to see the log.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(decisions) { decision ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${decision.kind.label} · ${decision.route}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${decision.totalMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Reason: ${decision.why}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (decision.fellBack) {
                            Text(
                                text = "Fell back to backup engine",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HybridChatPreview() {
    AIChatDay1Theme {
        HybridChatContent(
            uiState = HybridRouterUiState(
                sourceLabel = "On this phone · faster here for this task",
                replyText = "A ViewModel holds and manages UI-related data across configuration changes."
            ),
            onSelectKind = {},
            onPromptChanged = {},
            onPrivateChanged = {},
            onSendClick = {},
            onOpenSettings = {},
            onOpenModelDownload = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RouterSettingsPreview() {
    AIChatDay1Theme {
        RouterSettingsContent(
            selectedPolicy = CloudPolicy.WIFI_ONLY,
            onSelectPolicy = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RouteLogPreview() {
    AIChatDay1Theme {
        RouteLogContent(
            decisions = listOf(
                Decision(Kind.SHORT, "DEVICE", "faster here for this task", fellBack = false, totalMs = 820L),
                Decision(Kind.SUMMARY, "CLOUD", "better in the cloud for this task", fellBack = true, totalMs = 2140L)
            )
        )
    }
}
