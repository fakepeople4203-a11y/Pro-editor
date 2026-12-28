package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ProEditorDarkColorScheme = darkColorScheme(
    primary = SkyCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = SkyCyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricVioletContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = IndigoAccent,
    onTertiary = TextPrimary,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = CharcoalBase,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalBase,
    surfaceContainer = CharcoalElevated,
    surfaceContainerHigh = CharcoalHigh,
    surfaceContainerHighest = CharcoalHighest,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutlineSubtle,
    error = ErrorRose,
    onError = TextPrimary,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRose
)

private val ProEditorShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ProEditorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProEditorDarkColorScheme,
        typography = ProEditorTypography,
        shapes = ProEditorShapes,
        content = content
    )
}
