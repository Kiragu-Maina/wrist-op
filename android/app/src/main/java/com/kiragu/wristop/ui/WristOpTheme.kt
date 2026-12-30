package com.kiragu.wristop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Quiet watch-instrument palette: warm obsidian + stone surfaces, warm off-white ink,
 * Braun-inspired terracotta & sage accents (no neon, no preset purple, no harsh box borders).
 */
object WristColors {
    val Canvas = Color(0xFF111110)
    val Surface = Color(0xFF1A1A18)
    val SurfaceElevated = Color(0xFF232320)
    val Hairline = Color(0xFF2A2A26)

    val InkPrimary = Color(0xFFF5F3EE)
    val InkSecondary = Color(0xFF9C988F)
    val InkMuted = Color(0xFF6B6860)

    val Sage = Color(0xFF7AA874)         // Normal / active / sent
    val Terracotta = Color(0xFFD97736)   // Focus / critical-only mode
    val Vermilion = Color(0xFFD64545)    // Critical alert / budget full
    val Slate = Color(0xFF6E737B)        // Sleep / silenced
}

private val WristDarkScheme = darkColorScheme(
    primary = WristColors.InkPrimary,
    onPrimary = WristColors.Canvas,
    secondary = WristColors.Terracotta,
    onSecondary = WristColors.Canvas,
    background = WristColors.Canvas,
    onBackground = WristColors.InkPrimary,
    surface = WristColors.Surface,
    onSurface = WristColors.InkPrimary,
    surfaceVariant = WristColors.SurfaceElevated,
    onSurfaceVariant = WristColors.InkSecondary,
    outline = WristColors.Hairline,
    error = WristColors.Vermilion,
    onError = WristColors.InkPrimary
)

private val WristTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun WristOpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WristDarkScheme,
        typography = WristTypography,
        content = content
    )
}
