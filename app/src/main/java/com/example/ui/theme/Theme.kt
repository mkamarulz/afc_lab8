package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = TransitGoldBright,
    onPrimary = SlateObsidian,
    primaryContainer = TransitGoldSoftDark,
    onPrimaryContainer = TransitGoldBright,
    secondary = SignalOpenBright,
    onSecondary = SlateObsidian,
    secondaryContainer = SignalOpenBgDark,
    onSecondaryContainer = SignalOpenBright,
    error = SignalClosedBright,
    onError = SlateObsidian,
    errorContainer = SignalClosedBgDark,
    onErrorContainer = SignalClosedBright,
    background = SlateObsidian,
    onBackground = WarmOffWhite,
    surface = SlateCharcoal,
    onSurface = WarmOffWhite,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = InkMutedDark,
    outline = SlateOutlineDark,
    outlineVariant = SlateElevated,
)

private val LightColorScheme = lightColorScheme(
    primary = TransitGoldPrimary,
    onPrimary = SlateObsidian,
    primaryContainer = TransitGoldSoftLight,
    onPrimaryContainer = TransitGoldDarkText,
    secondary = SignalOpen,
    onSecondary = CrispWhite,
    secondaryContainer = SignalOpenBgLight,
    onSecondaryContainer = SignalOpen,
    error = SignalClosed,
    onError = CrispWhite,
    errorContainer = SignalClosedBgLight,
    onErrorContainer = SignalClosed,
    background = WarmOffWhite,
    onBackground = InkDark,
    surface = CrispWhite,
    onSurface = InkDark,
    surfaceVariant = StoneSurfaceLight,
    onSurfaceVariant = InkMutedLight,
    outline = StoneOutlineLight,
    outlineVariant = StoneSurfaceLight,
)

private val PyTapShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PyTapPhoneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PyTapTypography,
        shapes = PyTapShapes,
        content = content,
    )
}
