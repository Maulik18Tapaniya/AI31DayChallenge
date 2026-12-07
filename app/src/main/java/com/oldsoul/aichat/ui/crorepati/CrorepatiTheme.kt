package com.oldsoul.aichat.ui.crorepati

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class CrorepatiPalette(
    val background: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val gold: Color,
    val onGold: Color,
    val correct: Color,
    val onCorrect: Color,
    val wrong: Color,
    val onWrong: Color,
    val text: Color,
    val mutedText: Color,
    val border: Color,
    val chipUnselected: Color,
    val disabledSurface: Color,
    val disabledText: Color
)

private val DarkCrorepatiPalette = CrorepatiPalette(
    background = Color(0xFF0B1D3A),
    cardSurface = Color(0xFF13294B),
    cardElevated = Color(0xFF1A355E),
    gold = Color(0xFFF2C14E),
    onGold = Color(0xFF0B1D3A),
    correct = Color(0xFF2E9E62),
    onCorrect = Color(0xFFFFFFFF),
    wrong = Color(0xFFD9534F),
    onWrong = Color(0xFFFFFFFF),
    text = Color(0xFFFFFFFF),
    mutedText = Color(0xFFB8C7E0),
    border = Color(0xFF284775),
    chipUnselected = Color(0xFF13294B),
    disabledSurface = Color(0xFF1A2A44),
    disabledText = Color(0xFF6B7F9E)
)

private val LightCrorepatiPalette = CrorepatiPalette(
    background = Color(0xFFF4F7FC),
    cardSurface = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFEAF0FA),
    gold = Color(0xFFF2C14E),
    onGold = Color(0xFF0B1D3A),
    correct = Color(0xFF2E9E62),
    onCorrect = Color(0xFFFFFFFF),
    wrong = Color(0xFFD9534F),
    onWrong = Color(0xFFFFFFFF),
    text = Color(0xFF0B1D3A),
    mutedText = Color(0xFF4A607A),
    border = Color(0xFFD0DCEB),
    chipUnselected = Color(0xFFFFFFFF),
    disabledSurface = Color(0xFFE2E8F0),
    disabledText = Color(0xFF8A99AD)
)

val LocalCrorepatiPalette = staticCompositionLocalOf { DarkCrorepatiPalette }

private val CrorepatiTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.ExtraBold
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
)

@Composable
fun CrorepatiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkCrorepatiPalette else LightCrorepatiPalette

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.gold,
            onPrimary = palette.onGold,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.cardSurface,
            onSurface = palette.text,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.mutedText,
            error = palette.wrong,
            onError = palette.onWrong,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.gold,
            onPrimary = palette.onGold,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.cardSurface,
            onSurface = palette.text,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.mutedText,
            error = palette.wrong,
            onError = palette.onWrong,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalCrorepatiPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CrorepatiTypography,
            content = content
        )
    }
}
