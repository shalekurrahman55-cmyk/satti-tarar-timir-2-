package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = SkyBluePrimary,
    onPrimary = CrispWhite,
    primaryContainer = SkyBlueSoft,
    onPrimaryContainer = DeepTealBrand,
    secondary = EmeraldPrimary,
    onSecondary = CrispWhite,
    secondaryContainer = EmeraldSoft,
    onSecondaryContainer = InkBlack,
    tertiary = DeepTealBrand,
    onTertiary = CrispWhite,
    background = SkyBlueMist,
    onBackground = InkBlack,
    surface = CrispWhite,
    onSurface = InkBlack,
    surfaceVariant = SkyBlueSoft,
    onSurfaceVariant = SlateText,
    outline = SoftBorder,
    error = RoseDanger,
    onError = CrispWhite
)

private val DarkColors = darkColorScheme(
    primary = DarkSkyPrimary,
    onPrimary = InkBlack,
    primaryContainer = DeepTealBrand,
    onPrimaryContainer = CrispWhite,
    secondary = DarkEmeraldSecondary,
    onSecondary = InkBlack,
    secondaryContainer = EmeraldPrimary,
    onSecondaryContainer = CrispWhite,
    tertiary = SkyBlueLight,
    onTertiary = InkBlack,
    background = DarkBackground,
    onBackground = CrispWhite,
    surface = DarkSurface,
    onSurface = CrispWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SkyBlueSoft,
    outline = SlateText,
    error = RoseDanger,
    onError = CrispWhite
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SattiTararTimirTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
