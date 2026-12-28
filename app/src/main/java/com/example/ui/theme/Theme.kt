package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShagomerLightColorScheme = lightColorScheme(
    primary = CoralAccent,
    onPrimary = PureWhite,
    primaryContainer = CoralContainer,
    onPrimaryContainer = CoralOnContainer,
    secondary = SageSecondary,
    onSecondary = PureWhite,
    secondaryContainer = SageContainer,
    onSecondaryContainer = SageOnContainer,
    tertiary = AmberWarning,
    onTertiary = PureWhite,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = WarmOffWhite,
    onBackground = CharcoalInk,
    surface = PureWhite,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftSurfaceLow,
    surfaceContainer = SoftSurface,
    surfaceContainerHigh = SoftSurfaceHigh,
    surfaceContainerHighest = SoftSurfaceHigh,
    outline = SubtleOutline,
    outlineVariant = HairlineOutline,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorOnContainer
)

val ShagomerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShagomerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ShagomerLightColorScheme,
        typography = AppTypography,
        shapes = ShagomerShapes,
        content = content
    )
}
