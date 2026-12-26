package com.tellabs.networktabula.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TabulaColorScheme = lightColorScheme(
    primary = MintDeep,
    onPrimary = MintBackground,
    primaryContainer = MintSurface,
    onPrimaryContainer = MintDeep,
    secondary = YellowDeep,
    onSecondary = YellowSurface,
    secondaryContainer = YellowSurface,
    onSecondaryContainer = YellowDeep,
    background = MintBackground,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceVariant = MintSurface,
    onSurfaceVariant = InkMuted,
    outline = BorderInk,
    error = CoralDeep,
    errorContainer = SoftCoral,
    onErrorContainer = CoralDeep
)

private val TabulaShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp)
)

@Composable
fun NetworkTabulaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TabulaColorScheme,
        shapes = TabulaShapes,
        content = content
    )
}
