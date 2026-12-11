package com.oldsoul.aichat.ui.ondevice

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

@Composable
fun ModelBenchScreen(
    onOpenDrawer: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ModelBenchViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.copiedMessage) {
        uiState.copiedMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearCopiedMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Description Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Model Bench",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Benchmark LiteRT on-device LLM models for load speed, memory (RAM), accuracy on probes, and tokens/sec.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Model Files List / Checkboxes Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Found .litertlm Models (${uiState.modelFiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(
                            onClick = { viewModel.refreshModelFiles() },
                            enabled = !uiState.isRunning
                        ) {
                            Text("🔄", fontSize = 16.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (uiState.modelFiles.isEmpty()) {
                        Text(
                            text = "No .litertlm files found in application external files directory.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        uiState.modelFiles.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = { viewModel.toggleModelCheck(item.file) },
                                    enabled = !uiState.isRunning
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.file.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${item.sizeMb} MB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // ADB Push Instructions if fewer than 2 models
                    if (uiState.modelFiles.size < 2) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "💡 Push models via ADB to compare:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "adb push model-a.litertlm /sdcard/Android/data/${uiState.packageName}/files/\n" +
                                            "adb push model-b.litertlm /sdcard/Android/data/${uiState.packageName}/files/",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.copyAdbCommands() },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Copy adb command", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Run Bench Button & Progress
            Button(
                onClick = { viewModel.runBench() },
                enabled = !uiState.isRunning && uiState.checkedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (uiState.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Running Benchmark…", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = "Run bench (${uiState.checkedCount} checked)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Running Progress Indicator Text
            AnimatedVisibility(visible = uiState.isRunning) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    uiState.currentProgressText?.let { progress ->
                        Text(
                            text = progress,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Results Table Section
            if (uiState.results.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Benchmark Results Table",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        ResultsTableView(results = uiState.results)

                        // Summary Line
                        uiState.comparisonSummary?.let { summary ->
                            Spacer(modifier = Modifier.height(16.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Copy Results Button
                        OutlinedButton(
                            onClick = { viewModel.copyResults() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("📋 Copy results", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }

                        val failedModels = uiState.results.filter { it.isFailed }
                        if (failedModels.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "⚠️ Why a model failed to load:",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "1. Filename format: Remove spaces or ' (1)' from the filename.\n" +
                                                "2. Out of Memory (OOM): The 2,110 MB (2.1 GB) int8 model requires ~4 GB RAM/VRAM. Use an int4 quantized model (~500-800 MB).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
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
private fun ResultsTableView(
    results: List<Bench>,
    modifier: Modifier = Modifier
) {
    val validResults = results.filter { !it.isFailed }

    // Identify best values for highlighting
    val minFileMb = validResults.minOfOrNull { it.fileMb }
    val minLoadMs = validResults.minOfOrNull { it.loadMs }
    val minRamMb = validResults.minOfOrNull { it.ramMb }
    val maxPassed = validResults.maxOfOrNull { it.passed }
    val maxSpeed = validResults.maxOfOrNull { it.tokensPerSecond }

    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(8.dp)
            )
    ) {
        // Metric Names Column
        Column(
            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            TableCell("Metric", isHeader = true, widthDp = 88)
            TableCell("File Size", widthDp = 88)
            TableCell("Backend", widthDp = 88)
            TableCell("Load Time", widthDp = 88)
            TableCell("Memory", widthDp = 88)
            TableCell("Probes", widthDp = 88)
            TableCell("Speed", widthDp = 88)
        }

        // Columns for each Model Result
        results.forEach { b ->
            Column {
                TableCell(b.name, isHeader = true, widthDp = 105)

                if (b.isFailed) {
                    TableCell("Failed", isError = true, widthDp = 105)
                    TableCell(b.errorMessage ?: "Error", isError = true, widthDp = 105)
                    TableCell("N/A", widthDp = 105)
                    TableCell("N/A", widthDp = 105)
                    TableCell("0/${b.total}", widthDp = 105)
                    TableCell("N/A", widthDp = 105)
                } else {
                    TableCell(
                        text = "${b.fileMb} MB",
                        isBest = minFileMb != null && b.fileMb == minFileMb,
                        widthDp = 105
                    )
                    TableCell(text = b.backend, widthDp = 105)
                    TableCell(
                        text = "${b.loadMs} ms",
                        isBest = minLoadMs != null && b.loadMs == minLoadMs,
                        widthDp = 105
                    )
                    TableCell(
                        text = "${b.ramMb} MB",
                        isBest = minRamMb != null && b.ramMb == minRamMb,
                        widthDp = 105
                    )
                    TableCell(
                        text = "${b.passed}/${b.total}",
                        isBest = maxPassed != null && b.passed == maxPassed && b.passed > 0,
                        widthDp = 105
                    )
                    TableCell(
                        text = String.format(Locale.US, "%.1f t/s", b.tokensPerSecond),
                        isBest = maxSpeed != null && b.tokensPerSecond == maxSpeed && b.tokensPerSecond > 0.0,
                        widthDp = 105
                    )
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    isHeader: Boolean = false,
    isBest: Boolean = false,
    isError: Boolean = false,
    widthDp: Int = 105,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isBest -> Color(0xFF2E9E62).copy(alpha = 0.2f)
        isHeader -> MaterialTheme.colorScheme.surfaceContainerHigh
        isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
        else -> Color.Transparent
    }

    val txtColor = when {
        isBest -> Color(0xFF1E6F43)
        isError -> MaterialTheme.colorScheme.error
        isHeader -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .width(widthDp.dp)
            .height(40.dp)
            .background(bg)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = if (isHeader || isBest) FontWeight.Bold else FontWeight.Normal,
            color = txtColor,
            maxLines = 2,
            lineHeight = 14.sp
        )
    }
}
