package dev.pbaetz.hotspotautomation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Both schemes set every role except the error colours and the scrim, because any role left out
// falls back to Material's default purple tones.

private val DarkColorScheme = darkColorScheme(
    primary = Green,
    onPrimary = Navy,
    primaryContainer = Green30,
    onPrimaryContainer = Green90,
    inversePrimary = Green40,
    secondary = Blue,
    onSecondary = Navy,
    secondaryContainer = Blue25,
    onSecondaryContainer = Blue90,
    tertiary = NavyBlue80,
    onTertiary = Navy,
    tertiaryContainer = NavyBlue30,
    onTertiaryContainer = NavyBlue90,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Gray12,
    onSurfaceVariant = Gray80,
    surfaceTint = Green,
    inverseSurface = Gray90,
    inverseOnSurface = Color.Black,
    outline = Gray60,
    outlineVariant = Gray30,
    surfaceBright = Gray20,
    surfaceContainer = Gray8,
    surfaceContainerHigh = Gray10,
    surfaceContainerHighest = Gray12,
    surfaceContainerLow = Gray6,
    surfaceContainerLowest = Color.Black,
    surfaceDim = Color.Black,
    primaryFixed = Green90,
    primaryFixedDim = Green,
    onPrimaryFixed = Navy,
    onPrimaryFixedVariant = Green30,
    secondaryFixed = Blue90,
    secondaryFixedDim = Blue,
    onSecondaryFixed = Navy,
    onSecondaryFixedVariant = Blue25,
    tertiaryFixed = NavyBlue90,
    tertiaryFixedDim = NavyBlue80,
    onTertiaryFixed = Navy,
    onTertiaryFixedVariant = NavyBlue30
)

private val LightColorScheme = lightColorScheme(
    primary = Green40,
    onPrimary = Color.White,
    primaryContainer = Green90,
    onPrimaryContainer = Green30,
    inversePrimary = Green,
    secondary = Blue40,
    onSecondary = Color.White,
    secondaryContainer = Blue90,
    onSecondaryContainer = Blue25,
    tertiary = NavyBlue40,
    onTertiary = Color.White,
    tertiaryContainer = NavyBlue90,
    onTertiaryContainer = NavyBlue30,
    background = Color.White,
    onBackground = Navy,
    surface = Color.White,
    onSurface = Navy,
    surfaceVariant = Navy90,
    onSurfaceVariant = Navy45,
    surfaceTint = Green40,
    inverseSurface = Navy25,
    inverseOnSurface = Navy95,
    outline = Navy50,
    outlineVariant = Navy80,
    surfaceBright = Color.White,
    surfaceContainer = Navy95,
    surfaceContainerHigh = Navy93,
    surfaceContainerHighest = Navy90,
    surfaceContainerLow = Navy98,
    surfaceContainerLowest = Color.White,
    surfaceDim = Navy85,
    primaryFixed = Green90,
    primaryFixedDim = Green,
    onPrimaryFixed = Navy,
    onPrimaryFixedVariant = Green30,
    secondaryFixed = Blue90,
    secondaryFixedDim = Blue,
    onSecondaryFixed = Navy,
    onSecondaryFixedVariant = Blue25,
    tertiaryFixed = NavyBlue90,
    tertiaryFixedDim = NavyBlue80,
    onTertiaryFixed = Navy,
    onTertiaryFixedVariant = NavyBlue30
)

@Composable
fun HotspotAutomationTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
