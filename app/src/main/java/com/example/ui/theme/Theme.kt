package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MananDarkColorScheme = darkColorScheme(
    primary = HoloCyan,
    onPrimary = Color(0xFF031521),
    primaryContainer = Color(0xFF0D2D45),
    onPrimaryContainer = HoloIce,
    secondary = HoloViolet,
    onSecondary = Color(0xFF1F0A33),
    secondaryContainer = Color(0xFF281A45),
    onSecondaryContainer = Color(0xFFEDDDFF),
    tertiary = HoloSapphire,
    onTertiary = Color(0xFF04142E),
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianDeep,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkSecondary,
    outline = GlassStrokeSubtle,
    outlineVariant = Color(0x18FFFFFF),
    error = ErrorCrimson,
    onError = Color(0xFF29000A),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

val MananShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun MananSainiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MananDarkColorScheme,
        typography = MananTypography,
        shapes = MananShapes,
        content = content
    )
}
