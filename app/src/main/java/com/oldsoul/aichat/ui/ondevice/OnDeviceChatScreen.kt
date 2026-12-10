package com.oldsoul.aichat.ui.ondevice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private val StatsGrey = Color(0xFF6B7280)

@Composable
fun OnDeviceChatScreen(
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: OnDeviceChatViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAndLoadModel(uri)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshFileStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OnDeviceChatContent(
        uiState = uiState,
        onOpenDrawer = onOpenDrawer,
        onLoadClick = viewModel::loadModel,
        onPickFileClick = { filePicker.launch(arrayOf("*/*")) },
        onNewChatClick = viewModel::newChat,
        onPromptChanged = viewModel::onPromptChanged,
        onSendClick = viewModel::send,
        onStopClick = viewModel::stop,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnDeviceChatContent(
    uiState: OnDeviceChatUiState,
    onOpenDrawer: (() -> Unit)?,
    onLoadClick: () -> Unit,
    onPickFileClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onPromptChanged: (String) -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val lastTextLen = uiState.messages.lastOrNull()?.text?.length ?: 0

    LaunchedEffect(uiState.messages.size, lastTextLen) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("On-device chat") },
                navigationIcon = {
                    if (onOpenDrawer != null) {
                        val iconTint = MaterialTheme.colorScheme.onSurface
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Canvas(modifier = Modifier.size(24.dp)) {
                                val strokeWidth = 2.2.dp.toPx()
                                val left = 3.dp.toPx()
                                val right = size.width - 3.dp.toPx()
                                listOf(
                                    6.dp.toPx(),
                                    size.height / 2f,
                                    size.height - 6.dp.toPx()
                                ).forEach { y ->
                                    drawLine(
                                        color = iconTint,
                                        start = Offset(left, y),
                                        end = Offset(right, y),
                                        strokeWidth = strokeWidth,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    TextButton(
                        onClick = onNewChatClick,
                        enabled = uiState.modelStatus is ModelStatus.Loaded
                    ) {
                        Text("New chat")
                    }
                }
            )
        },
        bottomBar = {
            OnDeviceInputBar(
                prompt = uiState.promptInput,
                isLoaded = uiState.modelStatus is ModelStatus.Loaded,
                isStreaming = uiState.isStreaming,
                onPromptChanged = onPromptChanged,
                onSendClick = onSendClick,
                onStopClick = onStopClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ModelStatusCard(
                uiState = uiState,
                onLoadClick = onLoadClick,
                onPickFileClick = onPickFileClick,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (uiState.errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (uiState.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.modelStatus is ModelStatus.Loaded) {
                            "Gemma 3 1B is ready offline. Ask anything!"
                        } else {
                            "Load Gemma 3 1B above to start chatting completely offline."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.messages,
                        key = { it.id }
                    ) { message ->
                        OnDeviceChatBubble(message = message)
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelStatusCard(
    uiState: OnDeviceChatUiState,
    onLoadClick: () -> Unit,
    onPickFileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (val status = uiState.modelStatus) {
                ModelStatus.NotLoaded -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Model not loaded",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Button(
                            onClick = onLoadClick,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Load")
                        }
                    }

                    if (uiState.isFileMissing && uiState.adbPushCommand.isNotBlank()) {
                        Text(
                            text = "Gemma 3 1B model file missing. Copy it via USB:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = uiState.adbPushCommand,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = onPickFileClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Pick .litertlm file from phone")
                        }
                    }
                }

                ModelStatus.Loading -> {
                    Text(
                        text = "Loading… (this can take 10 seconds)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is ModelStatus.Loaded -> {
                    val formattedMs = NumberFormat.getIntegerInstance(Locale.US)
                        .format(status.loadTimeMs)
                    Text(
                        text = "Gemma 3 1B · ${status.backend} · loaded in $formattedMs ms",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun OnDeviceChatBubble(message: OnDeviceChatMessage) {
    val alignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor = if (message.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (message.isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = alignment
    ) {
        Column(
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
        ) {
            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            if (!message.isUser && message.stats != null) {
                Spacer(modifier = Modifier.height(4.dp))
                val tokPerSec = message.stats.tokensPerSecond.roundToInt()
                Text(
                    text = "First token ${message.stats.firstTokenMs} ms · ≈ $tokPerSec tokens/s",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatsGrey,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun OnDeviceInputBar(
    prompt: String,
    isLoaded: Boolean,
    isStreaming: Boolean,
    onPromptChanged: (String) -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit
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
                value = prompt,
                onValueChange = onPromptChanged,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Gemma 3 1B offline...") },
                enabled = isLoaded && !isStreaming,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSendClick() })
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onSendClick,
                enabled = isLoaded && !isStreaming && prompt.isNotBlank()
            ) {
                Text("Send")
            }
            if (isStreaming) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = onStopClick) {
                    Text("Stop")
                }
            }
        }
    }
}

@Preview(name = "On-Device Chat - Not Loaded", showBackground = true)
@Composable
private fun OnDeviceChatNotLoadedPreview() {
    AIChatDay1Theme {
        OnDeviceChatContent(
            uiState = OnDeviceChatUiState(
                modelStatus = ModelStatus.NotLoaded,
                isFileMissing = true,
                adbPushCommand = "adb push gemma.litertlm /sdcard/Android/data/com.oldsoul.aichat/files/"
            ),
            onOpenDrawer = {},
            onLoadClick = {},
            onPickFileClick = {},
            onNewChatClick = {},
            onPromptChanged = {},
            onSendClick = {},
            onStopClick = {}
        )
    }
}

@Preview(name = "On-Device Chat - Loaded", showBackground = true)
@Composable
private fun OnDeviceChatLoadedPreview() {
    AIChatDay1Theme(darkTheme = true) {
        OnDeviceChatContent(
            uiState = OnDeviceChatUiState(
                modelStatus = ModelStatus.Loaded(backend = "GPU", loadTimeMs = 3420L),
                messages = listOf(
                    OnDeviceChatMessage(id = 1L, text = "What is StateFlow?", isUser = true),
                    OnDeviceChatMessage(
                        id = 2L,
                        text = "StateFlow is a state-holder observable flow that emits the current and new state updates to its collectors.",
                        isUser = false,
                        stats = ReplyStats(firstTokenMs = 640L, tokensPerSecond = 24.3)
                    )
                )
            ),
            onOpenDrawer = {},
            onLoadClick = {},
            onPickFileClick = {},
            onNewChatClick = {},
            onPromptChanged = {},
            onSendClick = {},
            onStopClick = {}
        )
    }
}
