package com.oldsoul.aichat.ui.interviewer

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
data class NotebookPalette(
    val background: Color,
    val cardSurface: Color,
    val text: Color,
    val mutedText: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val warning: Color,
    val border: Color,
    val track: Color
)

private val LightNotebookPalette = NotebookPalette(
    background = Color(0xFFFBF7EE),
    cardSurface = Color(0xFFFFFDF8),
    text = Color(0xFF073042),
    mutedText = Color(0xFF4B6470),
    primary = Color(0xFF157447),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF2747D4),
    warning = Color(0xFFB3541E),
    border = Color(0xFFDCD6C8),
    track = Color(0xFFE9E2D2)
)

private val DarkNotebookPalette = NotebookPalette(
    background = Color(0xFF10191E),
    cardSurface = Color(0xFF172228),
    text = Color(0xFFECE7DC),
    mutedText = Color(0xFF9FB0B8),
    primary = Color(0xFF34A86B),
    onPrimary = Color(0xFF071F12),
    accent = Color(0xFF6B8AFF),
    warning = Color(0xFFE07A45),
    border = Color(0xFF2A3942),
    track = Color(0xFF223038)
)

val LocalNotebookPalette = staticCompositionLocalOf { LightNotebookPalette }

private val NotebookTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun MockInterviewerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkNotebookPalette else LightNotebookPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.accent,
            tertiary = palette.warning,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.cardSurface,
            onSurface = palette.text,
            surfaceVariant = palette.track,
            onSurfaceVariant = palette.mutedText,
            outline = palette.border,
            outlineVariant = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.accent,
            tertiary = palette.warning,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.cardSurface,
            onSurface = palette.text,
            surfaceVariant = palette.track,
            onSurfaceVariant = palette.mutedText,
            outline = palette.border,
            outlineVariant = palette.border
        )
    }

    CompositionLocalProvider(LocalNotebookPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NotebookTypography,
            content = content
        )
    }
}
