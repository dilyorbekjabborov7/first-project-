package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.RankTier

@DrawableRes
fun pieceDrawableRes(type: PieceType, color: PieceColor): Int = when (color) {
    PieceColor.WHITE -> when (type) {
        PieceType.PAWN -> R.drawable.piece_w_pawn
        PieceType.ROOK -> R.drawable.piece_w_rook
        PieceType.KNIGHT -> R.drawable.piece_w_knight
        PieceType.BISHOP -> R.drawable.piece_w_bishop
        PieceType.QUEEN -> R.drawable.piece_w_queen
        PieceType.KING -> R.drawable.piece_w_king
    }
    PieceColor.BLACK -> when (type) {
        PieceType.PAWN -> R.drawable.piece_b_pawn
        PieceType.ROOK -> R.drawable.piece_b_rook
        PieceType.KNIGHT -> R.drawable.piece_b_knight
        PieceType.BISHOP -> R.drawable.piece_b_bishop
        PieceType.QUEEN -> R.drawable.piece_b_queen
        PieceType.KING -> R.drawable.piece_b_king
    }
}

fun rankTierPieceType(tier: RankTier): PieceType = when (tier) {
    RankTier.PAWN -> PieceType.PAWN
    RankTier.KNIGHT -> PieceType.KNIGHT
    RankTier.BISHOP -> PieceType.BISHOP
    RankTier.ROOK -> PieceType.ROOK
    RankTier.QUEEN -> PieceType.QUEEN
    RankTier.GRAND_MONARCH -> PieceType.KING
}

@Composable
fun ChessPieceImage(
    type: PieceType,
    color: PieceColor,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    alpha: Float = 1f,
    grayscale: Boolean = false
) {
    val colorFilter = remember(grayscale) {
        if (grayscale) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })
        } else {
            null
        }
    }
    Image(
        painter = painterResource(id = pieceDrawableRes(type, color)),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        alpha = alpha,
        colorFilter = colorFilter,
        modifier = modifier
    )
}
