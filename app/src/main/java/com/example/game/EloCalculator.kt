package com.example.game

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Standard Elo rating adjustment calculator for Ranked Arena and Tournament matches.
 */
object EloCalculator {
    fun calculateDelta(
        playerRating: Int,
        opponentRating: Int,
        resultScore: Double, // 1.0 = win, 0.5 = draw, 0.0 = loss
        kFactor: Int = 32
    ): Int {
        val expected = 1.0 / (1.0 + 10.0.pow((opponentRating - playerRating) / 400.0))
        return (kFactor * (resultScore - expected)).roundToInt().coerceIn(-50, 50)
    }
}
