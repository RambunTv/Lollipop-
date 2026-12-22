package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LinguaVidDarkColorScheme = darkColorScheme(
    primary = CyanTosca,
    onPrimary = NavyDeep,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanBright,
    secondary = ElectricBlue,
    onSecondary = NavyDeep,
    secondaryContainer = ElectricBlueContainerDark,
    onSecondaryContainer = TextIcePrimary,
    tertiary = AmberPro,
    onTertiary = NavyDeep,
    background = NavyDeep,
    onBackground = TextIcePrimary,
    surface = NavySurface,
    onSurface = TextIcePrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextMistSecondary,
    surfaceContainerLowest = NavyDeep,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyElevated,
    surfaceContainerHighest = Color(0xFF233F66),
    outline = NavyOutline,
    outlineVariant = NavyOutlineSubtle,
    error = CoralLive,
    onError = Color(0xFF2C060B)
)

private val LinguaVidLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = SurfaceWhite,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF003B33),
    secondary = Color(0xFF0077A8),
    onSecondary = SurfaceWhite,
    secondaryContainer = Color(0xFFD7F0FB),
    onSecondaryContainer = Color(0xFF00344D),
    tertiary = Color(0xFFB37D00),
    onTertiary = SurfaceWhite,
    background = SlateCanvasLight,
    onBackground = TextNavyPrimary,
    surface = SurfaceWhite,
    onSurface = TextNavyPrimary,
    surfaceVariant = SurfaceTintLight,
    onSurfaceVariant = TextSlateSecondary,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceTintLight,
    surfaceContainerHighest = Color(0xFFDDE6F1),
    outline = OutlineLight,
    outlineVariant = Color(0xFFE0E8F2),
    error = Color(0xFFC93243),
    onError = SurfaceWhite
)

private val LinguaVidShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun LinguaVidTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LinguaVidDarkColorScheme else LinguaVidLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LinguaVidTypography,
        shapes = LinguaVidShapes,
        content = content
    )
}
