package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PromptVaultLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoSoftContainer,
    onPrimaryContainer = OnIndigoSoft,
    secondary = InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = SubtleSurfaceTint,
    onSecondaryContainer = InkPrimary,
    tertiary = CatSystemFg,
    onTertiary = Color.White,
    tertiaryContainer = CatSystemBg,
    onTertiaryContainer = CatSystemFg,
    background = CloudSurface,
    onBackground = InkPrimary,
    surface = SolidCardWhite,
    onSurface = InkPrimary,
    surfaceVariant = SubtleSurfaceTint,
    onSurfaceVariant = InkSecondary,
    outline = CardHairline,
    outlineVariant = Color(0xFFE7ECF5),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerSoft,
    onErrorContainer = ErrorRed,
)

@Composable
fun PromptVaultTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PromptVaultLightColorScheme,
        typography = PromptVaultTypography,
        shapes = PromptVaultShapes,
        content = content,
    )
}
