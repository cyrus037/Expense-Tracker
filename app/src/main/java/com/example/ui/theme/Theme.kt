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

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = SaffronSecondary,
    onSecondary = SaffronOnSecondary,
    secondaryContainer = SaffronSecondaryContainer,
    onSecondaryContainer = SaffronOnSecondaryContainer,
    tertiary = TealTertiary,
    onTertiary = TealOnTertiary,
    tertiaryContainer = TealTertiaryContainer,
    onTertiaryContainer = TealOnTertiaryContainer,
    background = WarmBackground,
    onBackground = InkOnSurface,
    surface = WarmSurface,
    onSurface = InkOnSurface,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkOnSurfaceVariant,
    surfaceContainerLowest = WarmSurface,
    surfaceContainerLow = WarmBackground,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceContainerHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = MintOnPrimaryDark,
    primaryContainer = MintPrimaryContainerDark,
    onPrimaryContainer = MintOnPrimaryContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = AmberOnSecondaryDark,
    secondaryContainer = AmberSecondaryContainerDark,
    onSecondaryContainer = AmberOnSecondaryContainerDark,
    tertiary = CyanTertiaryDark,
    onTertiary = CyanOnTertiaryDark,
    tertiaryContainer = CyanTertiaryContainerDark,
    onTertiaryContainer = CyanOnTertiaryContainerDark,
    background = PineBackgroundDark,
    onBackground = MistOnSurfaceDark,
    surface = PineSurfaceDark,
    onSurface = MistOnSurfaceDark,
    surfaceVariant = PineSurfaceVariantDark,
    onSurfaceVariant = MistOnSurfaceVariantDark,
    surfaceContainerLowest = PineBackgroundDark,
    surfaceContainerLow = PineSurfaceDark,
    surfaceContainer = PineSurfaceContainerDark,
    surfaceContainerHigh = PineSurfaceContainerHighDark,
    outline = PineOutlineDark,
    outlineVariant = PineOutlineVariantDark,
    error = CoralErrorDark,
    onError = CoralOnErrorDark,
    errorContainer = CoralErrorContainerDark,
    onErrorContainer = CoralOnErrorContainerDark
)

@Immutable
data class ExtendedColors(
    val budgetSafe: Color,
    val budgetWarning: Color,
    val budgetDanger: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color
)

private val LightExtendedColors = ExtendedColors(
    budgetSafe = BudgetSafeLight,
    budgetWarning = BudgetWarningLight,
    budgetDanger = BudgetDangerLight,
    heroGradientStart = HeroGradientStartLight,
    heroGradientEnd = HeroGradientEndLight
)

private val DarkExtendedColors = ExtendedColors(
    budgetSafe = BudgetSafeDark,
    budgetWarning = BudgetWarningDark,
    budgetDanger = BudgetDangerDark,
    heroGradientStart = HeroGradientStartDark,
    heroGradientEnd = HeroGradientEndDark
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val PaisaFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PaisaFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaisaFlowTypography,
            shapes = PaisaFlowShapes,
            content = content
        )
    }
}
