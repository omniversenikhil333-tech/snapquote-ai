package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkIndustrialColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color(0xFF001F2A),
    primaryContainer = Color(0xFF004D5A),
    onPrimaryContainer = Color(0xFF9CF4FF),

    secondary = IndustrialAmber,
    onSecondary = Color(0xFF261900),
    secondaryContainer = Color(0xFF4A3400),
    onSecondaryContainer = Color(0xFFFFDF9E),

    tertiary = IndustrialGreen,
    onTertiary = Color(0xFF003918),

    background = DeepIndustrialDark,
    onBackground = TextPrimary,
    surface = IndustrialSurface,
    onSurface = TextPrimary,
    surfaceVariant = IndustrialSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = IndustrialCardBorder,
    outlineVariant = Color(0xFF202A3C),

    error = IndustrialRed,
    onError = Color.White
)

private val LightIndustrialColorScheme = lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F5FF),
    onPrimaryContainer = Color(0xFF001F29),

    secondary = IndustrialOrange,
    onSecondary = Color.White,

    tertiary = IndustrialGreen,
    onTertiary = Color.White,

    background = Color(0xFFF3F6FA),
    onBackground = Color(0xFF0C1017),
    surface = Color.White,
    onSurface = Color(0xFF0C1017),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    outline = Color(0xFFCBD5E1),

    error = IndustrialRed,
    onError = Color.White
)

@Composable
fun SnapQuoteTheme(
    // Default to dark mode as requested ("High contrast, dark mode default with electric blue primary actions")
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkIndustrialColorScheme else LightIndustrialColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
