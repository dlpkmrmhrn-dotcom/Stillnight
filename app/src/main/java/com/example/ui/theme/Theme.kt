package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StillnightDarkScheme = darkColorScheme(
    primary = PeriwinklePrimary,
    onPrimary = OnPeriwinkle,
    primaryContainer = PeriwinkleContainer,
    onPrimaryContainer = MoonlightText,
    secondary = TranquilMint,
    onSecondary = OnTranquilMint,
    secondaryContainer = MintContainer,
    onSecondaryContainer = TranquilMint,
    tertiary = SunriseAmber,
    onTertiary = OnSunriseAmber,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = SunriseAmber,
    background = MidnightBg,
    onBackground = MoonlightText,
    surface = TwilightSurface,
    onSurface = MoonlightText,
    surfaceVariant = TwilightElevated,
    onSurfaceVariant = MoonlightMuted,
    outline = TwilightOutline,
    error = SoftRoseError,
)

private val StillnightLightScheme = lightColorScheme(
    primary = DawnPrimary,
    onPrimary = DawnSurface,
    primaryContainer = DawnElevated,
    onPrimaryContainer = DawnText,
    secondary = DawnMint,
    onSecondary = DawnSurface,
    secondaryContainer = DawnElevated,
    onSecondaryContainer = DawnMint,
    tertiary = DawnAmber,
    onTertiary = DawnSurface,
    tertiaryContainer = DawnElevated,
    onTertiaryContainer = DawnAmber,
    background = DawnBg,
    onBackground = DawnText,
    surface = DawnSurface,
    onSurface = DawnText,
    surfaceVariant = DawnElevated,
    onSurfaceVariant = DawnMuted,
    outline = DawnOutline,
)

val StillnightShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun StillnightTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StillnightDarkScheme else StillnightLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StillnightShapes,
        content = content,
    )
}
