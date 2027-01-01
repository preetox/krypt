package dev.krypt.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

val LocalKryptReducedMotion = compositionLocalOf { false }

val LocalKryptPalette = compositionLocalOf { KryptColors.DarkAmoled }

@Composable
fun KryptTheme(
    amoled: Boolean = true,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (amoled) KryptColors.DarkAmoled else KryptColors.DarkCharcoal
    val colorScheme = remember(palette) {
        darkColorScheme(
            primary = palette.primaryText,
            onPrimary = palette.background,
            primaryContainer = palette.elevatedSurface,
            onPrimaryContainer = palette.primaryText,
            secondary = palette.secondaryText,
            onSecondary = palette.background,
            secondaryContainer = palette.secondarySurface,
            onSecondaryContainer = palette.primaryText,
            tertiary = palette.privateAccent,
            onTertiary = palette.background,
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.primarySurface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.secondarySurface,
            onSurfaceVariant = palette.secondaryText,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.primarySurface,
            surfaceContainer = palette.secondarySurface,
            surfaceContainerHigh = palette.elevatedSurface,
            surfaceContainerHighest = palette.domeCenter,
            outline = palette.subtleBorder,
            outlineVariant = palette.bezelOuter,
            error = palette.danger,
            onError = palette.background,
        )
    }

    CompositionLocalProvider(
        LocalKryptPalette provides palette,
        LocalKryptReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KryptTypography,
            shapes = KryptShapes.MaterialShapes,
            content = content,
        )
    }
}

object KryptTheme {
    val colors: KryptPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalKryptPalette.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalKryptReducedMotion.current

    val spacing: KryptSpacing
        get() = KryptSpacing

    val shapes: KryptShapes
        get() = KryptShapes

    val typography: Typography
        get() = KryptTypography
}
