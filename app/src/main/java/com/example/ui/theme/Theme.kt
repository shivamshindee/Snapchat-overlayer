package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val GhostSnapDarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = GhostViolet,
    onSecondary = OnGhostViolet,
    secondaryContainer = VioletContainer,
    onSecondaryContainer = OnVioletContainer,
    tertiary = EmeraldActive,
    onTertiary = OnElectricCyan,
    background = ObsidianBackground,
    onBackground = SlateTextPrimary,
    surface = DeepSlateSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = ElevatedSlateCard,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = DeepSlateSurface,
    surfaceContainer = ElevatedSlateCard,
    surfaceContainerHigh = HighestSlateContainer,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = RoseError,
    onError = OnRoseError,
    errorContainer = RoseContainer,
    onErrorContainer = SlateTextPrimary,
  )

val GhostSnapShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun GhostSnapTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = GhostSnapDarkColorScheme,
    typography = GhostSnapTypography,
    shapes = GhostSnapShapes,
    content = content,
  )
}
