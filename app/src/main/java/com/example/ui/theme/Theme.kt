package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoyalemateDarkColors = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = ObsidianNight,
    primaryContainer = DeepBronze,
    onPrimaryContainer = ChampagneGold,
    secondary = LiquidityCyan,
    onSecondary = ObsidianNight,
    secondaryContainer = Color(0xFF0C2D48),
    onSecondaryContainer = LiquidityGlow,
    tertiary = EmeraldWin,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = TextIvory,
    surface = RoyalVelvet,
    onSurface = TextIvory,
    surfaceVariant = SapphireCard,
    onSurfaceVariant = TextSilver,
    surfaceContainer = SapphireCard,
    surfaceContainerHigh = SapphireElevated,
    outline = RoyalIndigoBorder,
    outlineVariant = Color(0xFF1F2D4F),
    error = CrimsonCheck,
    onError = TextIvory,
    errorContainer = CrimsonDark,
    onErrorContainer = TextIvory
)

private val RoyalemateShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RoyalemateTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RoyalemateDarkColors,
        typography = RoyalemateTypography,
        shapes = RoyalemateShapes,
        content = content
    )
}
