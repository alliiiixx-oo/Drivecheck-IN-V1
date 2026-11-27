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

@Immutable
data class InspectionSemanticColors(
    val ok: Color,
    val okContainer: Color,
    val minor: Color,
    val minorContainer: Color,
    val defect: Color,
    val defectContainer: Color,
    val subtleBorder: Color
)

val LocalInspectionColors = staticCompositionLocalOf {
    InspectionSemanticColors(
        ok = StatusOkLight,
        okContainer = StatusOkContainerLight,
        minor = StatusMinorLight,
        minorContainer = StatusMinorContainerLight,
        defect = StatusDefectLight,
        defectContainer = StatusDefectContainerLight,
        subtleBorder = ClassicLightBorder
    )
}

private val DrivecheckLightColorScheme = lightColorScheme(
    primary = ClassicPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = ClassicPrimaryContainerLight,
    onPrimaryContainer = ClassicOnPrimaryContainerLight,
    secondary = StatusOkLight,
    onSecondary = Color.White,
    secondaryContainer = StatusOkContainerLight,
    onSecondaryContainer = Color(0xFF1B5E20),
    tertiary = StatusMinorLight,
    onTertiary = Color.White,
    tertiaryContainer = StatusMinorContainerLight,
    onTertiaryContainer = Color(0xFFE65100),
    error = StatusDefectLight,
    onError = Color.White,
    errorContainer = StatusDefectContainerLight,
    onErrorContainer = Color(0xFFB71C1C),
    background = ClassicLightBackground,
    onBackground = ClassicLightTextPrimary,
    surface = ClassicLightSurface,
    onSurface = ClassicLightTextPrimary,
    surfaceVariant = ClassicLightSurfaceVariant,
    onSurfaceVariant = ClassicLightTextSecondary,
    outline = ClassicLightBorder,
    outlineVariant = ClassicLightDivider
)

private val DrivecheckDarkColorScheme = darkColorScheme(
    primary = ClassicPrimaryDark,
    onPrimary = Color(0xFF0A1929),
    primaryContainer = ClassicPrimaryContainerDark,
    onPrimaryContainer = ClassicOnPrimaryContainerDark,
    secondary = StatusOkDark,
    onSecondary = Color(0xFF0A1F0C),
    secondaryContainer = StatusOkContainerDark,
    onSecondaryContainer = Color(0xFFC8E6C9),
    tertiary = StatusMinorDark,
    onTertiary = Color(0xFF261400),
    tertiaryContainer = StatusMinorContainerDark,
    onTertiaryContainer = Color(0xFFFFE0B2),
    error = StatusDefectDark,
    onError = Color(0xFF2B0A0A),
    errorContainer = StatusDefectContainerDark,
    onErrorContainer = Color(0xFFFFCDD2),
    background = ClassicDarkBackground,
    onBackground = ClassicDarkTextPrimary,
    surface = ClassicDarkSurface,
    onSurface = ClassicDarkTextPrimary,
    surfaceVariant = ClassicDarkSurfaceVariant,
    onSurfaceVariant = ClassicDarkTextSecondary,
    outline = ClassicDarkBorder,
    outlineVariant = ClassicDarkDivider
)

// Classic subtle Android corner radii
private val DrivecheckShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun DrivecheckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DrivecheckDarkColorScheme else DrivecheckLightColorScheme
    val semanticColors = if (darkTheme) {
        InspectionSemanticColors(
            ok = StatusOkDark,
            okContainer = StatusOkContainerDark,
            minor = StatusMinorDark,
            minorContainer = StatusMinorContainerDark,
            defect = StatusDefectDark,
            defectContainer = StatusDefectContainerDark,
            subtleBorder = ClassicDarkBorder
        )
    } else {
        InspectionSemanticColors(
            ok = StatusOkLight,
            okContainer = StatusOkContainerLight,
            minor = StatusMinorLight,
            minorContainer = StatusMinorContainerLight,
            defect = StatusDefectLight,
            defectContainer = StatusDefectContainerLight,
            subtleBorder = ClassicLightBorder
        )
    }

    CompositionLocalProvider(LocalInspectionColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DrivecheckTypography,
            shapes = DrivecheckShapes,
            content = content
        )
    }
}
