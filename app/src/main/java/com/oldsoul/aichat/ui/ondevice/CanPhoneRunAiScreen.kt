package com.oldsoul.aichat.ui.ondevice

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.ui.theme.AIChatDay1Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private val StatusGreen = Color(0xFF2E9E62)
private val StatusAmber = Color(0xFFF59E0B)
private val StatusRed = Color(0xFFD9534F)
private val StatusGrey = Color(0xFF6B7280)

@Composable
fun CanPhoneRunAiScreen(
    modifier: Modifier = Modifier,
    viewModel: CanPhoneRunAiViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reportCardLayer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }

    CanPhoneRunAiContent(
        uiState = uiState,
        reportCardLayer = reportCardLayer,
        shareError = shareError,
        onShareClick = {
            scope.launch {
                try {
                    shareError = null
                    shareReportCard(context, reportCardLayer)
                } catch (e: Exception) {
                    shareError = e.localizedMessage ?: "Failed to share report card."
                }
            }
        },
        modifier = modifier
    )
}

@Composable
fun CanPhoneRunAiContent(
    uiState: CanPhoneRunAiUiState,
    reportCardLayer: GraphicsLayer,
    shareError: String?,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val device = uiState.device

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (device == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // Header card with phone name, chip and Android version
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Chip: ${device.chip}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Android API ${device.android}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Three stat tiles: total RAM, free RAM, free storage in GB with one decimal
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatTile(
                label = "Total RAM",
                value = String.format(Locale.US, "%.1f GB", device.totalRamGb),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "Free RAM",
                value = String.format(Locale.US, "%.1f GB", device.freeRamGb),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "Free Storage",
                value = String.format(Locale.US, "%.1f GB", device.freeStorageGb),
                modifier = Modifier.weight(1f)
            )
        }

        // Big Gemini Nano badge
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Gemini Nano",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (uiState.isCheckingNano) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Text(
                        text = "Checking AICore availability…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val status = uiState.nanoStatus ?: NanoStatus.UNAVAILABLE
                    NanoBadge(status = status)
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Catalogue list
        Text(
            text = "On-device model catalogue",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                uiState.modelFits.forEachIndexed { index, item ->
                    ModelFitRow(item = item)
                    if (index < uiState.modelFits.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }

        // Shareable Report Card (captured with rememberGraphicsLayer)
        Text(
            text = "Shareable report card",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    reportCardLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(reportCardLayer)
                }
        ) {
            ReportCard(
                phoneName = device.name,
                nanoStatus = uiState.nanoStatus,
                isCheckingNano = uiState.isCheckingNano,
                biggestFittingModel = uiState.biggestFittingModel
            )
        }

        if (shareError != null) {
            Text(
                text = shareError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            onClick = onShareClick,
            enabled = !uiState.isCheckingNano,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = "Share")
        }

        Text(
            text = "Rule of thumb: model + KV cache ≈ 1.3 × file size; one app should use at most about a third of RAM.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NanoBadge(
    status: NanoStatus,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (status) {
        NanoStatus.AVAILABLE -> StatusGreen
        NanoStatus.DOWNLOADABLE, NanoStatus.DOWNLOADING -> StatusAmber
        NanoStatus.UNAVAILABLE -> StatusGrey
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = badgeColor
    ) {
        Text(
            text = status.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ModelFitRow(item: ModelFitItem) {
    val (chipLabel, chipColor) = when (item.fit) {
        Fit.FITS -> "Fits" to StatusGreen
        Fit.TIGHT -> "Tight" to StatusAmber
        Fit.NO_ROOM -> "No room" to StatusRed
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.model.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = String.format(Locale.US, "%.2f GB", item.model.fileGb),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = item.model.measured,
                style = MaterialTheme.typography.labelSmall,
                color = StatusGrey
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = chipColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, chipColor)
        ) {
            Text(
                text = chipLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = chipColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ReportCard(
    phoneName: String,
    nanoStatus: NanoStatus?,
    isCheckingNano: Boolean,
    biggestFittingModel: LocalModel?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = phoneName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            if (isCheckingNano) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                NanoBadge(status = nanoStatus ?: NanoStatus.UNAVAILABLE)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Biggest model that fits",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = biggestFittingModel?.let {
                        "${it.name} (${String.format(Locale.US, "%.2f GB", it.fileGb)})"
                    } ?: "None on this device",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Text(
                text = "Checked by my own AI app · #31DaysOfAndroidAI",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private suspend fun shareReportCard(
    context: Context,
    graphicsLayer: GraphicsLayer
) {
    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
    val imageFile = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "device_shares").apply { mkdirs() }
        val file = File(dir, "device_report_${System.currentTimeMillis()}.png")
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
    context.startActivity(Intent.createChooser(shareIntent, "Share Device AI Report"))
}

@Preview(name = "Can Phone Run AI - Light", showBackground = true)
@Composable
private fun CanPhoneRunAiLightPreview() {
    val sampleDevice = DeviceFacts(
        name = "Google Pixel 9 Pro",
        chip = "Google Tensor G4",
        android = 35,
        totalRamGb = 16.0,
        freeRamGb = 7.4,
        freeStorageGb = 84.2,
        lowRam = false
    )
    val fits = catalogue.map { ModelFitItem(it, fitOf(it, sampleDevice)) }
    AIChatDay1Theme(darkTheme = false) {
        CanPhoneRunAiContent(
            uiState = CanPhoneRunAiUiState(
                device = sampleDevice,
                nanoStatus = NanoStatus.AVAILABLE,
                isCheckingNano = false,
                modelFits = fits,
                biggestFittingModel = fits.filter { it.fit == Fit.FITS }.maxByOrNull { it.model.fileGb }?.model
            ),
            reportCardLayer = rememberGraphicsLayer(),
            shareError = null,
            onShareClick = {}
        )
    }
}

@Preview(name = "Can Phone Run AI - Dark", showBackground = true)
@Composable
private fun CanPhoneRunAiDarkPreview() {
    val sampleDevice = DeviceFacts(
        name = "Samsung Galaxy A54",
        chip = "Samsung Exynos 1380",
        android = 34,
        totalRamGb = 8.0,
        freeRamGb = 3.1,
        freeStorageGb = 24.5,
        lowRam = false
    )
    val fits = catalogue.map { ModelFitItem(it, fitOf(it, sampleDevice)) }
    AIChatDay1Theme(darkTheme = true) {
        CanPhoneRunAiContent(
            uiState = CanPhoneRunAiUiState(
                device = sampleDevice,
                nanoStatus = NanoStatus.DOWNLOADABLE,
                isCheckingNano = false,
                modelFits = fits,
                biggestFittingModel = fits.filter { it.fit == Fit.FITS }.maxByOrNull { it.model.fileGb }?.model
            ),
            reportCardLayer = rememberGraphicsLayer(),
            shareError = null,
            onShareClick = {}
        )
    }
}
