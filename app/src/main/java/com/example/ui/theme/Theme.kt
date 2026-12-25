package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HorrorColorScheme = darkColorScheme(
    primary = SodiumAmber,
    onPrimary = VoidBlack,
    primaryContainer = CoachSteel,
    onPrimaryContainer = SodiumAmberSoft,
    secondary = SignalCrimson,
    onSecondary = ParchmentWhite,
    secondaryContainer = ColorTokens.CrimsonDark,
    onSecondaryContainer = ParchmentWhite,
    tertiary = TubeCyan,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = ParchmentWhite,
    surface = StationSlate,
    onSurface = ParchmentWhite,
    surfaceVariant = CoachSteel,
    onSurfaceVariant = MutedFog,
    outline = SteelBorder,
)

private object ColorTokens {
    val CrimsonDark = androidx.compose.ui.graphics.Color(0xFF3E1013)
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = HorrorColorScheme,
        typography = AppTypography,
        content = content,
    )
}
