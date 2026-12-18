package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val BestGreen = Color(0xFF2E9E62)

@Composable
fun HarnessScreen(
    modifier: Modifier = Modifier,
    viewModel: HarnessViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Keep screen on while the harness is running
    DisposableEffect(uiState.isRunning) {
        view.keepScreenOn = uiState.isRunning
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Refresh .litertlm files from noBackupFilesDir when returning to this screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceModels()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.copiedMessage) {
        val msg = uiState.copiedMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearCopiedMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        HarnessContent(
            uiState = uiState,
            onToggleDeviceModel = viewModel::toggleDeviceModel,
            onToggleCloud = viewModel::toggleCloud,
            onDecrementRuns = viewModel::decrementRuns,
            onIncrementRuns = viewModel::incrementRuns,
            onRefreshModels = viewModel::refreshDeviceModels,
            onRunClick = viewModel::startHarness,
            onStopClick = viewModel::stopHarness,
            onCopyCsv = viewModel::copyCsv,
            onShareCsv = {
                scope.launch {
                    runCatching {
                        shareCsvFile(context, uiState.reports.toCsv())
                    }
                }
            },
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
fun HarnessContent(
    uiState: HarnessUiState,
    onToggleDeviceModel: (File) -> Unit,
    onToggleCloud: () -> Unit,
    onDecrementRuns: () -> Unit,
    onIncrementRuns: () -> Unit,
    onRefreshModels: () -> Unit,
    onRunClick: () -> Unit,
    onStopClick: () -> Unit,
    onCopyCsv: () -> Unit,
    onShareCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Engine selection card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Engines",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = onRefreshModels,
                        enabled = !uiState.isRunning
                    ) {
                        Text("Refresh")
                    }
                }

                if (uiState.deviceModels.isEmpty()) {
                    Text(
                        text = "No .litertlm files found in noBackupFilesDir yet (download one in Model setup).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.deviceModels.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !uiState.isRunning) {
                                    onToggleDeviceModel(option.file)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = option.isChecked,
                                onCheckedChange = { onToggleDeviceModel(option.file) },
                                enabled = !uiState.isRunning
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Device · ${option.file.nameWithoutExtension}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${option.sizeMb} MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !uiState.isRunning) { onToggleCloud() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.isCloudChecked,
                        onCheckedChange = { onToggleCloud() },
                        enabled = !uiState.isRunning
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cloud · gemini-3.5-flash-lite",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Firebase AI Logic",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Runs per task stepper & Run / Stop controls
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Runs per task",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDecrementRuns,
                            enabled = !uiState.isRunning && uiState.runsPerTask > 3,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("-")
                        }
                        Text(
                            text = "${uiState.runsPerTask}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = onIncrementRuns,
                            enabled = !uiState.isRunning && uiState.runsPerTask < 10,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("+")
                        }
                    }
                }

                if (uiState.isRunning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = uiState.currentStepText ?: "Running…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = onStopClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Stop")
                    }
                } else {
                    Button(
                        onClick = onRunClick,
                        enabled = uiState.selectedEngineCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Run harness")
                    }
                }
            }
        }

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

        // Results section
        if (uiState.reports.isNotEmpty()) {
            ColdStartCard(reports = uiState.reports)

            val allRows = uiState.reports.flatMap { it.rows() }
            val rowsByTask = allRows.groupBy { it.task }

            rowsByTask.forEach { (taskName, rows) ->
                TaskResultsTable(taskName = taskName, rows = rows)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyCsv,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Copy CSV")
                }
                Button(
                    onClick = onShareCsv,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Share CSV")
                }
            }
        }
    }
}

@Composable
private fun ColdStartCard(reports: List<EngineReport>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Cold start (prepare)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            reports.forEach { report ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = report.engine,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${report.prepareMs} ms",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskResultsTable(
    taskName: String,
    rows: List<Row>
) {
    val bestTtft = rows.mapNotNull { it.ttftMedian }.minOrNull()
    val bestTps = rows.mapNotNull { it.tpsMedian }.maxOrNull()
    val bestTotal = rows.mapNotNull { it.totalMedian }.minOrNull()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Task: $taskName",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                // Header
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell("Engine", 150.dp, isHeader = true)
                    TableCell("First token\n(med / p90)", 110.dp, isHeader = true)
                    TableCell("Speed\n(tok/s)", 80.dp, isHeader = true)
                    TableCell("Total\n(med ms)", 85.dp, isHeader = true)
                    TableCell("Errors", 60.dp, isHeader = true)
                }
                HorizontalDivider()

                rows.forEach { row ->
                    val ttftText = if (row.ttftMedian != null && row.ttftP90 != null) {
                        "${row.ttftMedian} / ${row.ttftP90}"
                    } else {
                        "—"
                    }
                    val tpsText = row.tpsMedian?.let {
                        String.format(Locale.US, "%.1f", it)
                    } ?: "—"
                    val totalText = row.totalMedian?.let { "$it ms" } ?: "—"
                    val errText = "${row.errors}/${row.runs}"

                    val isBestTtft = bestTtft != null && row.ttftMedian == bestTtft
                    val isBestTps = bestTps != null && row.tpsMedian == bestTps
                    val isBestTotal = bestTotal != null && row.totalMedian == bestTotal

                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TableCell(row.engine, 150.dp)
                        TableCell(ttftText, 110.dp, isBest = isBestTtft)
                        TableCell(tpsText, 80.dp, isBest = isBestTps)
                        TableCell(totalText, 85.dp, isBest = isBestTotal)
                        TableCell(
                            text = errText,
                            width = 60.dp,
                            isError = row.errors > 0
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    isHeader: Boolean = false,
    isBest: Boolean = false,
    isError: Boolean = false
) {
    val color = when {
        isBest -> BestGreen
        isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = text,
        style = if (isHeader) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        fontWeight = if (isHeader || isBest) FontWeight.Bold else FontWeight.Normal,
        color = color,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

private suspend fun shareCsvFile(context: Context, csvContent: String) {
    val csvFile = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "harness_shares").apply { mkdirs() }
        val file = File(dir, "harness_report_${System.currentTimeMillis()}.csv")
        file.writeText(csvContent)
        file
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        csvFile
    )

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Harness CSV"))
}

@Preview(name = "Harness - Results Light", showBackground = true)
@Composable
private fun HarnessScreenLightPreview() {
    val sampleReports = listOf(
        EngineReport(
            engine = "Device · gemma3-1b-it-int4 (GPU)",
            prepareMs = 3420L,
            runs = listOf(
                RunResult("Device · gemma3-1b-it-int4 (GPU)", "short", 320L, 950L, 28.4, 22, null, 0),
                RunResult("Device · gemma3-1b-it-int4 (GPU)", "summary", 410L, 2600L, 24.1, 60, null, 0)
            )
        ),
        EngineReport(
            engine = "Cloud · gemini-3.5-flash-lite",
            prepareMs = 0L,
            runs = listOf(
                RunResult("Cloud · gemini-3.5-flash-lite", "short", 580L, 840L, 62.0, 20, null, 0),
                RunResult("Cloud · gemini-3.5-flash-lite", "summary", 640L, 1450L, 58.5, 58, null, 0)
            )
        )
    )
    AIChatDay1Theme(darkTheme = false) {
        HarnessContent(
            uiState = HarnessUiState(
                deviceModels = listOf(
                    DeviceModelOption(File("gemma3-1b-it-int4.litertlm"), sizeMb = 584L, isChecked = true)
                ),
                reports = sampleReports
            ),
            onToggleDeviceModel = {},
            onToggleCloud = {},
            onDecrementRuns = {},
            onIncrementRuns = {},
            onRefreshModels = {},
            onRunClick = {},
            onStopClick = {},
            onCopyCsv = {},
            onShareCsv = {}
        )
    }
}

@Preview(name = "Harness - Running Dark", showBackground = true)
@Composable
private fun HarnessScreenDarkPreview() {
    AIChatDay1Theme(darkTheme = true) {
        HarnessContent(
            uiState = HarnessUiState(
                isRunning = true,
                currentStepText = "Cloud · summary · run 3 of 5"
            ),
            onToggleDeviceModel = {},
            onToggleCloud = {},
            onDecrementRuns = {},
            onIncrementRuns = {},
            onRefreshModels = {},
            onRunClick = {},
            onStopClick = {},
            onCopyCsv = {},
            onShareCsv = {}
        )
    }
}
