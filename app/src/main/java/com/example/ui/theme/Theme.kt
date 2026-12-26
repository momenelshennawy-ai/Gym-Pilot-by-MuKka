package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalOutlineWidth = staticCompositionLocalOf<Dp> { 1.dp }
val LocalCardBorderColor = staticCompositionLocalOf<Color> { HairlineBorder }

private val StealthLuxuryDarkScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = CharcoalBg,
    primaryContainer = ElectricLimeDim,
    onPrimaryContainer = ElectricLime,
    secondary = ChampagneGold,
    onSecondary = CharcoalBg,
    secondaryContainer = ChampagneGoldDim,
    onSecondaryContainer = ChampagneGold,
    tertiary = PureWhite,
    onTertiary = CharcoalBg,
    background = CharcoalBg,
    onBackground = PureWhite,
    surface = SlateSurface,
    onSurface = PureWhite,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = CoolLightGray,
    outline = HairlineBorder,
    outlineVariant = MutedSlate,
    error = AlertCrimson,
    onError = PureWhite,
    errorContainer = AlertCrimsonDim,
    onErrorContainer = AlertCrimson
)

val StealthShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GymPilotTheme(
    highContrastOutlines: Boolean = false,
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val outlineWidth = if (highContrastOutlines) 1.5.dp else 1.dp
    val borderColor = if (highContrastOutlines) HighContrastBorder else HairlineBorder
    val typography = remember(isArabic) { buildStealthTypography(isArabic) }

    CompositionLocalProvider(
        LocalOutlineWidth provides outlineWidth,
        LocalCardBorderColor provides borderColor
    ) {
        MaterialTheme(
            colorScheme = StealthLuxuryDarkScheme,
            typography = typography,
            shapes = StealthShapes,
            content = content
        )
    }
}
