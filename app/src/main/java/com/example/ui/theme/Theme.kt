package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalAppearancePreferences = staticCompositionLocalOf { AppearancePreferences() }
val LocalStudioPalette = staticCompositionLocalOf { resolveStudioPalette(AppearancePreferences()) }

@Composable
fun ProEditorTheme(
    appearance: AppearancePreferences = AppearancePreferences(),
    content: @Composable () -> Unit
) {
    val palette = remember(appearance) { resolveStudioPalette(appearance) }
    val colorScheme = remember(palette) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primaryContainer,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.secondary,
            onSecondary = palette.secondaryBackground,
            secondaryContainer = palette.cardSurfaceSolid,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.gold,
            onTertiary = palette.secondaryBackground,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.secondaryBackground,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurfaceSolid,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.secondaryBackground,
            surfaceContainerLow = palette.background,
            surfaceContainer = palette.cardSurfaceSolid,
            surfaceContainerHigh = palette.cardHigh,
            surfaceContainerHighest = palette.border,
            outline = palette.border,
            outlineVariant = palette.borderSubtle,
            error = ErrorRose,
            onError = palette.secondaryBackground,
            errorContainer = ErrorContainerDark,
            onErrorContainer = ErrorRose
        )
    }
    val corner = palette.cardCornerRadiusDp
    val shapes = remember(corner) {
        Shapes(
            extraSmall = RoundedCornerShape((corner * 0.35f).coerceAtLeast(4f).dp),
            small = RoundedCornerShape((corner * 0.6f).coerceAtLeast(6f).dp),
            medium = RoundedCornerShape(corner.dp),
            large = RoundedCornerShape((corner + 4f).dp),
            extraLarge = RoundedCornerShape((corner + 8f).dp)
        )
    }

    CompositionLocalProvider(
        LocalAppearancePreferences provides appearance,
        LocalStudioPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ProEditorTypography,
            shapes = shapes,
            content = content
        )
    }
}
