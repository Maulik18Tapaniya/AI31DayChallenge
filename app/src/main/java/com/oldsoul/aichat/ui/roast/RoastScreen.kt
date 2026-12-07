package com.oldsoul.aichat.ui.roast

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oldsoul.aichat.data.Style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private val DarkCardBg = Color(0xFF12131A)
private val DarkCodeBg = Color(0xFF1C1E26)
private val DarkCardText = Color(0xFFF3F4F6)
private val DarkCardMuted = Color(0xFF9CA3AF)
private val ScoreRed = Color(0xFFEF4444)
private val ScoreAmber = Color(0xFFF59E0B)
private val ScoreGreen = Color(0xFF22C55E)

@Composable
fun RoastScreen(
    modifier: Modifier = Modifier,
    viewModel: RoastViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val cardGraphicsLayer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }

    RoastScreenContent(
        uiState = uiState,
        shareError = shareError,
        cardGraphicsLayer = cardGraphicsLayer,
        onCodeChanged = viewModel::onCodeChanged,
        onStyleSelected = viewModel::onStyleSelected,
        onRoastClick = {
            shareError = null
            viewModel.roastCode()
        },
        onRetryClick = viewModel::retry,
        onShareClick = {
            coroutineScope.launch {
                try {
                    shareError = null
                    shareRoastCard(context, cardGraphicsLayer)
                } catch (e: Exception) {
                    shareError = e.localizedMessage ?: "Failed to share roast card."
                }
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoastScreenContent(
    uiState: RoastUiState,
    shareError: String?,
    cardGraphicsLayer: GraphicsLayer,
    onCodeChanged: (String) -> Unit,
    onStyleSelected: (Style) -> Unit,
    onRoastClick: () -> Unit,
    onRetryClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = uiState.codeInput,
            onValueChange = onCodeChanged,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            label = { Text("Paste Kotlin code") },
            placeholder = { Text("val name = user!!.profile!!.name!!") },
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StyleChip(
                label = "Plain",
                selected = uiState.selectedStyle == Style.PLAIN,
                onClick = { onStyleSelected(Style.PLAIN) }
            )
            StyleChip(
                label = "Persona",
                selected = uiState.selectedStyle == Style.PERSONA,
                onClick = { onStyleSelected(Style.PERSONA) }
            )
            StyleChip(
                label = "Persona + examples",
                selected = uiState.selectedStyle == Style.EXAMPLES,
                onClick = { onStyleSelected(Style.EXAMPLES) }
            )
        }

        Button(
            onClick = onRoastClick,
            enabled = !uiState.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Roasting...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = "Roast me",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (uiState.error != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = uiState.error.message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onRetryClick,
                        enabled = !uiState.isLoading
                    ) {
                        Text(text = "Retry")
                    }
                }
            }
        }

        if (shareError != null) {
            Text(
                text = shareError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (uiState.rawReply.isNotEmpty() || uiState.submittedCode.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        cardGraphicsLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(cardGraphicsLayer)
                    }
            ) {
                RoastCard(
                    code = uiState.submittedCode,
                    rawReply = uiState.rawReply,
                    parsedRoast = uiState.parsedRoast
                )
            }

            if (uiState.rawReply.isNotEmpty() && !uiState.isLoading) {
                OutlinedButton(
                    onClick = onShareClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Share")
                }
            }
        }
    }
}

@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) }
    )
}

@Composable
private fun RoastCard(
    code: String,
    rawReply: String,
    parsedRoast: ParsedRoast?
) {
    Surface(
        color = DarkCardBg,
        contentColor = DarkCardText,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (code.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkCodeBg, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = code,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = DarkCardText.copy(alpha = 0.9f),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (parsedRoast != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = parsedRoast.roast,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkCardText,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                    AnimatedScoreBadge(targetScore = parsedRoast.score)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkCodeBg, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Fix",
                        style = MaterialTheme.typography.labelMedium,
                        color = DarkCardMuted
                    )
                    Text(
                        text = parsedRoast.fix,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = DarkCardText
                    )
                }
            } else if (rawReply.isNotBlank()) {
                Text(
                    text = rawReply,
                    style = MaterialTheme.typography.bodyLarge,
                    color = DarkCardText
                )
            }

            Text(
                text = "Roasted by my own AI app · #31DaysOfAndroidAI",
                style = MaterialTheme.typography.labelSmall,
                color = DarkCardMuted
            )
        }
    }
}

@Composable
private fun AnimatedScoreBadge(targetScore: Int) {
    val animatedScore = remember(targetScore) { Animatable(0f) }

    LaunchedEffect(targetScore) {
        animatedScore.animateTo(
            targetValue = targetScore.toFloat(),
            animationSpec = tween(durationMillis = 700)
        )
    }

    val displayScore = animatedScore.value.roundToInt().coerceIn(0, 10)
    val scoreColor = when (targetScore) {
        in 0..4 -> ScoreRed
        in 5..7 -> ScoreAmber
        else -> ScoreGreen
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$displayScore",
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold,
            color = scoreColor,
            lineHeight = 50.sp
        )
        Text(
            text = "/10",
            style = MaterialTheme.typography.labelMedium,
            color = DarkCardMuted
        )
    }
}

private suspend fun shareRoastCard(
    context: Context,
    graphicsLayer: GraphicsLayer
) {
    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
    val imageFile = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "roast_shares").apply { mkdirs() }
        val file = File(dir, "roast_card_${System.currentTimeMillis()}.png")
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
    context.startActivity(Intent.createChooser(shareIntent, "Share Roast Card"))
}
