package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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

private val StillnightOledScheme = darkColorScheme(
    primary = Color(0xFF7B90EE),
    onPrimary = Color(0xFF060A18),
    primaryContainer = Color(0xFF141C33),
    onPrimaryContainer = Color(0xFFD6DDF2),
    secondary = Color(0xFF56D4A3),
    onSecondary = Color(0xFF042119),
    secondaryContainer = Color(0xFF0B251F),
    onSecondaryContainer = Color(0xFF56D4A3),
    tertiary = Color(0xFFE3A65B),
    onTertiary = Color(0xFF261503),
    tertiaryContainer = Color(0xFF261A0A),
    onTertiaryContainer = Color(0xFFE3A65B),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE3E8F5),
    surface = Color(0xFF090C14),
    onSurface = Color(0xFFE3E8F5),
    surfaceVariant = Color(0xFF131826),
    onSurfaceVariant = Color(0xFF8390AE),
    outline = Color(0xFF202840),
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
    oledMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        darkTheme && oledMode -> StillnightOledScheme
        darkTheme -> StillnightDarkScheme
        else -> StillnightLightScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StillnightShapes,
        content = content,
    )
}
