package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmeraldPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = OnEmeraldPrimaryContainer,
    secondary = BrassGold,
    onSecondary = OnBrassGold,
    secondaryContainer = BrassGoldContainer,
    onSecondaryContainer = OnBrassGoldContainer,
    error = TerracottaAlert,
    onError = OnTerracotta,
    errorContainer = TerracottaContainer,
    onErrorContainer = OnTerracottaContainer,
    background = IvoryBackground,
    onBackground = InkOnSurface,
    surface = IvoryBackground,
    onSurface = InkOnSurface,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = HairlineOutline,
    outlineVariant = HairlineOutline.copy(alpha = 0.55f)
)

private val DarkColorScheme = darkColorScheme(
    primary = SageEmeraldDark,
    onPrimary = OnSageEmeraldDark,
    primaryContainer = SageEmeraldContainerDark,
    onPrimaryContainer = OnSageEmeraldContainerDark,
    secondary = WarmGoldDark,
    onSecondary = OnWarmGoldDark,
    secondaryContainer = WarmGoldContainerDark,
    onSecondaryContainer = OnWarmGoldContainerDark,
    error = CoralAlertDark,
    onError = OnCoralDark,
    errorContainer = CoralContainerDark,
    onErrorContainer = OnCoralContainerDark,
    background = ObsidianBackground,
    onBackground = MistOnSurface,
    surface = ObsidianBackground,
    onSurface = MistOnSurface,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = MistMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceLow,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.6f)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Save365Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
