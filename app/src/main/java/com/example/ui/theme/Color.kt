package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.game.BoardThemeOption

// Core Royalemate Palette — Inspired by the Crowned Cat Emblem
val ObsidianNight = Color(0xFF070B16)
val RoyalVelvet = Color(0xFF0E172E)
val SapphireCard = Color(0xFF152242)
val SapphireElevated = Color(0xFF1D2E57)
val RoyalIndigoBorder = Color(0xFF2B4173)

val BurnishedGold = Color(0xFFE2B95F)
val ChampagneGold = Color(0xFFF6DE9C)
val AntiqueGold = Color(0xFFA88332)
val DeepBronze = Color(0xFF5C4314)

val LiquidityCyan = Color(0xFF38BDF8)
val LiquidityDeep = Color(0xFF0284C7)
val LiquidityGlow = Color(0xFF7DD3FC)

val EmeraldWin = Color(0xFF34D399)
val CrimsonCheck = Color(0xFFF43F5E)
val CrimsonDark = Color(0xFF881337)
val AmberWarning = Color(0xFFFBBF24)

val TextIvory = Color(0xFFF6F2E7)
val TextSilver = Color(0xFFB4BED4)
val TextMuted = Color(0xFF7C88A5)

data class BoardPalette(
    val lightSquare: Color,
    val darkSquare: Color,
    val frameOuter: Color,
    val frameInner: Color,
    val labelColor: Color
)

fun BoardThemeOption.palette(): BoardPalette = when (this) {
    BoardThemeOption.ROYAL_MIDNIGHT -> BoardPalette(
        lightSquare = Color(0xFFE8E1CF),
        darkSquare = Color(0xFF273D70),
        frameOuter = Color(0xFF0B1328),
        frameInner = BurnishedGold,
        labelColor = Color(0xFFE2B95F)
    )
    BoardThemeOption.CLASSIC_WALNUT -> BoardPalette(
        lightSquare = Color(0xFFECD6B0),
        darkSquare = Color(0xFF6B4628),
        frameOuter = Color(0xFF2C1B0E),
        frameInner = Color(0xFFD6AC58),
        labelColor = Color(0xFFE6C88A)
    )
    BoardThemeOption.EMERALD_COURT -> BoardPalette(
        lightSquare = Color(0xFFE1E8DA),
        darkSquare = Color(0xFF2B6753),
        frameOuter = Color(0xFF0D261E),
        frameInner = Color(0xFFD8B86A),
        labelColor = Color(0xFFE2D098)
    )
}
