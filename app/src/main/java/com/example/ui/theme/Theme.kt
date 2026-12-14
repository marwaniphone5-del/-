package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val TaseerahColorScheme = lightColorScheme(
    primary = EmeraldPriceDark,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = EmeraldPrice,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSurface,
    onSecondaryContainer = EmeraldPriceDark,
    tertiary = AmberBest,
    onTertiary = Color.White,
    tertiaryContainer = AmberSurface,
    onTertiaryContainer = AmberBest,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondary,
    outline = TextMuted,
    outlineVariant = Color(0xFFCBD5E1),
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerSurface,
    onErrorContainer = DangerRed
)

private val TaseerahShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TaseerahTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = TaseerahColorScheme,
            typography = TaseerahTypography,
            shapes = TaseerahShapes,
            content = content
        )
    }
}
