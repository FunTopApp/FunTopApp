package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NewYearColorScheme = darkColorScheme(
    primary = HolidayCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7F1D1D),
    onPrimaryContainer = Color(0xFFFEE2E2),
    secondary = FestiveGold,
    onSecondary = Color(0xFF2D1B00),
    secondaryContainer = Color(0xFF5A3B08),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = FrostCyan,
    onTertiary = Color(0xFF042236),
    background = WinterMidnightBg,
    onBackground = SnowWhite,
    surface = WinterPineSurface,
    onSurface = SnowWhite,
    surfaceVariant = WinterSurfaceHigh,
    onSurfaceVariant = IceMutedText,
    surfaceContainerLowest = WinterMidnightBg,
    surfaceContainerLow = WinterPineSurface,
    surfaceContainer = WinterSurfaceContainer,
    surfaceContainerHigh = WinterSurfaceHigh,
    surfaceContainerHighest = WinterSurfaceHighest,
    outline = FrostOutline,
    outlineVariant = FrostOutlineVariant,
    error = HolidayCrimson,
    onError = Color.White
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FunTopNewYearTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NewYearColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
