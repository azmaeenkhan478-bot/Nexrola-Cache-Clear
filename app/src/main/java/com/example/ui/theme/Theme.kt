package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TelemetryColors(
    val healthy: Color = EmeraldMint,
    val warning: Color = AmberWarn,
    val critical: Color = CoralAlert,
    val aiAccent: Color = VioletAi,
    val cyanAccent: Color = ElectricCyan,
    val cardBorder: Color = SlateBorder
)

val LocalTelemetryColors = staticCompositionLocalOf { TelemetryColors() }

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightNavy,
    primaryContainer = SoftCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = AzurePulse,
    onSecondary = MidnightNavy,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = Color(0xFFD6F6FF),
    tertiary = VioletAi,
    onTertiary = Color.White,
    background = MidnightNavy,
    onBackground = Color(0xFFF1F5F9),
    surface = DeepSlate,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = Color(0xFF9FB3D1),
    outline = SlateBorder,
    error = CoralAlert,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F4F7),
    onPrimaryContainer = Color(0xFF00363C),
    secondary = MintSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SoftIceSurface,
    onSecondaryContainer = DeepInk,
    tertiary = VioletAi,
    onTertiary = Color.White,
    background = PorcelainBg,
    onBackground = DeepInk,
    surface = CrispWhite,
    onSurface = DeepInk,
    surfaceVariant = SoftIceSurface,
    onSurfaceVariant = MutedSlateText,
    outline = Color(0xFFCBD8E8),
    error = CoralAlert,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartCleanerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val telemetryColors = if (darkTheme) {
        TelemetryColors(
            healthy = EmeraldMint,
            warning = AmberWarn,
            critical = CoralAlert,
            aiAccent = Color(0xFF9D7BFF),
            cyanAccent = ElectricCyan,
            cardBorder = SlateBorder
        )
    } else {
        TelemetryColors(
            healthy = Color(0xFF059669),
            warning = Color(0xFFD97706),
            critical = Color(0xFFDC2626),
            aiAccent = VioletAi,
            cyanAccent = TealPrimaryLight,
            cardBorder = Color(0xFFD5E1EF)
        )
    }

    CompositionLocalProvider(LocalTelemetryColors provides telemetryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
