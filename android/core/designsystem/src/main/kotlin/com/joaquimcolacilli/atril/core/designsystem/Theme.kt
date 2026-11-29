package com.joaquimcolacilli.atril.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LocalAtrilColors = staticCompositionLocalOf { AtrilColors.Default }

object AtrilTheme {
    val colors: AtrilColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAtrilColors.current
}

@Composable
fun AtrilTheme(
    colors: AtrilColors = AtrilColors.Default,
    content: @Composable () -> Unit,
) {
    val scheme =
        darkColorScheme(
            primary = colors.brand,
            onPrimary = colors.background,
            primaryContainer = colors.brand,
            onPrimaryContainer = colors.background,
            secondary = colors.textSecondary,
            onSecondary = colors.background,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.background,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.textSecondary,
            surfaceContainerLowest = colors.background,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceRaised,
            inverseSurface = colors.textPrimary,
            inverseOnSurface = colors.background,
            outline = colors.outline,
            outlineVariant = colors.outline,
            error = colors.danger,
            onError = colors.background,
        )
    CompositionLocalProvider(LocalAtrilColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = AtrilTypography, shapes = AtrilShapes, content = content)
    }
}

private val AtrilShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

private fun text(
    sp: Int,
    lineSp: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(fontFamily = AtkinsonHyperlegibleNext, fontWeight = weight, fontSize = sp.sp, lineHeight = lineSp.sp)

private val AtrilTypography =
    Typography(
        displayLarge = text(57, 64),
        displayMedium = text(45, 52),
        displaySmall = text(36, 44),
        headlineLarge = text(32, 40, FontWeight.SemiBold),
        headlineMedium = text(28, 36, FontWeight.SemiBold),
        headlineSmall = text(24, 32, FontWeight.SemiBold),
        titleLarge = text(22, 28, FontWeight.SemiBold),
        titleMedium = text(20, 26, FontWeight.SemiBold),
        titleSmall = text(16, 22, FontWeight.SemiBold),
        bodyLarge = text(20, 28),
        bodyMedium = text(18, 26),
        bodySmall = text(16, 22),
        labelLarge = text(18, 24, FontWeight.SemiBold),
        labelMedium = text(16, 22, FontWeight.SemiBold),
        labelSmall = text(14, 20, FontWeight.Bold),
    )
