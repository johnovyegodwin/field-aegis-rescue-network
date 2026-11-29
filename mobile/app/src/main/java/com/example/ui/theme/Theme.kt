package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AegisDarkColorScheme = darkColorScheme(
    primary = AegisColors.NeonMint,
    onPrimary = AegisColors.Background,
    primaryContainer = AegisColors.NeonMintSoft,
    onPrimaryContainer = AegisColors.NeonMint,
    secondary = AegisColors.CloudBlue,
    onSecondary = AegisColors.Background,
    secondaryContainer = AegisColors.CloudBlueSoft,
    onSecondaryContainer = AegisColors.CloudBlue,
    tertiary = AegisColors.TriageDelayed,
    onTertiary = AegisColors.Background,
    background = AegisColors.Background,
    onBackground = AegisColors.Foreground,
    surface = AegisColors.Surface,
    onSurface = AegisColors.Foreground,
    surfaceVariant = AegisColors.Card,
    onSurfaceVariant = AegisColors.Muted,
    surfaceContainer = AegisColors.Card,
    surfaceContainerHigh = AegisColors.CardElevated,
    outline = AegisColors.Border,
    outlineVariant = AegisColors.BorderStrong,
    error = AegisColors.AlertCritical,
    onError = AegisColors.Background,
    errorContainer = AegisColors.AlertCriticalBg,
    onErrorContainer = AegisColors.AlertCritical,
)

private val AegisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun AegisTriageTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AegisDarkColorScheme,
        typography = AegisTypography,
        shapes = AegisShapes,
        content = content,
    )
}
