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
    primary = EmeraldLight,
    onPrimary = JetBlack,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = EmeraldTint,
    secondary = PureWhite,
    onSecondary = JetBlack,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = PureWhite,
    tertiary = EmeraldBright,
    onTertiary = JetBlack,
    background = JetBlack,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = LightMuted,
    outline = HairlineDark,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedDarkContainer,
    onErrorContainer = AlertRedTint
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldTint,
    onPrimaryContainer = JetBlack,
    secondary = JetBlack,
    onSecondary = PureWhite,
    secondaryContainer = MintMist,
    onSecondaryContainer = JetBlack,
    tertiary = EmeraldBright,
    onTertiary = PureWhite,
    background = AlabasterBg,
    onBackground = JetBlack,
    surface = PureWhite,
    onSurface = JetBlack,
    surfaceVariant = MintMist,
    onSurfaceVariant = SlateMuted,
    outline = HairlineLight,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedTint,
    onErrorContainer = AlertRed
)

val JhapakShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JhapakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = JhapakTypography,
        shapes = JhapakShapes,
        content = content
    )
}
