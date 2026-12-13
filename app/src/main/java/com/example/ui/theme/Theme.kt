package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.LiteBotTheme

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

private fun colorSchemeForTheme(theme: LiteBotTheme): ColorScheme {
    if (theme == LiteBotTheme.NEW_YEAR) return NewYearColorScheme
    if (theme.isLight) {
        return lightColorScheme(
            primary = theme.composePrimary,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = theme.composeSecondary,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
            onSecondaryContainer = Color(0xFF0C4A6E),
            background = theme.composeBg,
            onBackground = Color(0xFF0F172A),
            surface = theme.composeSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0),
            onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = Color(0xFFF1F5F9),
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFCBD5E1),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFE2E8F0),
            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }
    return darkColorScheme(
        primary = theme.composePrimary,
        onPrimary = Color.White,
        primaryContainer = theme.composePrimary.copy(alpha = 0.25f),
        onPrimaryContainer = Color.White,
        secondary = theme.composeSecondary,
        onSecondary = Color(0xFF081018),
        secondaryContainer = theme.composeSecondary.copy(alpha = 0.22f),
        onSecondaryContainer = Color.White,
        tertiary = theme.composeSecondary,
        onTertiary = Color(0xFF081018),
        background = theme.composeBg,
        onBackground = SnowWhite,
        surface = theme.composeSurface,
        onSurface = SnowWhite,
        surfaceVariant = theme.composeSurface,
        onSurfaceVariant = IceMutedText,
        surfaceContainerLowest = theme.composeBg,
        surfaceContainerLow = theme.composeSurface,
        surfaceContainer = Color(
            red = (theme.composeSurface.red + 0.03f).coerceAtMost(1f),
            green = (theme.composeSurface.green + 0.03f).coerceAtMost(1f),
            blue = (theme.composeSurface.blue + 0.04f).coerceAtMost(1f)
        ),
        surfaceContainerHigh = Color(
            red = (theme.composeSurface.red + 0.06f).coerceAtMost(1f),
            green = (theme.composeSurface.green + 0.06f).coerceAtMost(1f),
            blue = (theme.composeSurface.blue + 0.07f).coerceAtMost(1f)
        ),
        surfaceContainerHighest = Color(
            red = (theme.composeSurface.red + 0.10f).coerceAtMost(1f),
            green = (theme.composeSurface.green + 0.10f).coerceAtMost(1f),
            blue = (theme.composeSurface.blue + 0.11f).coerceAtMost(1f)
        ),
        outline = theme.composeSecondary.copy(alpha = 0.35f),
        outlineVariant = theme.composeSecondary.copy(alpha = 0.18f),
        error = HolidayCrimson,
        onError = Color.White
    )
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FunTopNewYearTheme(
    liteTheme: LiteBotTheme = LiteBotTheme.NEW_YEAR,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(liteTheme) { colorSchemeForTheme(liteTheme) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
