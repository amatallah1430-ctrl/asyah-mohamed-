package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val RedlineDarkColorScheme = darkColorScheme(
    primary = SignalCrimson,
    onPrimary = Color.White,
    primaryContainer = SignalCrimsonDim,
    onPrimaryContainer = ColdFluorescent,
    secondary = PhosphorGreen,
    onSecondary = VhsBlack,
    tertiary = UvViolet,
    onTertiary = VhsBlack,
    background = VhsBlack,
    onBackground = ColdFluorescent,
    surface = TunnelSlate,
    onSurface = ColdFluorescent,
    surfaceVariant = SteelPanel,
    onSurfaceVariant = MutedSteelText,
    outline = GrateBorder,
    error = SignalCrimson,
    onError = Color.White
)

private val RedlineShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp)
)

@Composable
fun RedlineShiftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RedlineDarkColorScheme,
        typography = RedlineTypography,
        shapes = RedlineShapes,
        content = content
    )
}
