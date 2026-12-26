package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BoardThemeOption
import com.example.game.GameState
import com.example.game.Piece
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.Square
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CrimsonCheck
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.palette

/**
 * Interactive 8x8 Royalemate chessboard with opposite board orientation,
 * coordinate labels, glowing check highlight, rank-1 placement slots,
 * legal move hints, and last-move highlights.
 */
@Composable
fun ChessBoardView(
    state: GameState,
    perspective: PieceColor,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    placementTargets: Set<Square>,
    pendingPurchaseType: PieceType?,
    boardTheme: BoardThemeOption,
    showHints: Boolean,
    showCoordinates: Boolean,
    enabled: Boolean,
    onSquareTapped: (Square) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = boardTheme.palette()
    val pulseTransition = rememberInfiniteTransition(label = "board_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val rowIndices = if (perspective == PieceColor.WHITE) (0..7).toList() else (7 downTo 0).toList()
    val colIndices = if (perspective == PieceColor.WHITE) (0..7).toList() else (7 downTo 0).toList()

    val kingInCheckSq = state.inCheckColor?.let { state.board.findKing(it) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(18.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = BurnishedGold)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.frameOuter)
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(
                    listOf(palette.frameInner, palette.frameInner.copy(alpha = 0.55f), palette.frameInner)
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(5.dp)
            .testTag("royalemate_chessboard")
    ) {
        val squareSize = (maxWidth - 10.dp) / 8f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
        ) {
            for ((displayRowIdx, boardRow) in rowIndices.withIndex()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for ((displayColIdx, boardCol) in colIndices.withIndex()) {
                        val sq = Square(boardRow, boardCol)
                        val isLight = (boardRow + boardCol) % 2 == 0
                        val piece = state.board[sq]
                        val isSelected = selectedSquare == sq
                        val isLegal = showHints && sq in legalTargets
                        val isPlacement = sq in placementTargets
                        val isLastMove = sq == state.lastMoveFrom || sq == state.lastMoveTo
                        val isPurchased = sq == state.lastPurchasedSquare
                        val isCheckKing = sq == kingInCheckSq

                        val baseColor = if (isLight) palette.lightSquare else palette.darkSquare
                        val cellBg by animateColorAsState(
                            targetValue = when {
                                isSelected -> BurnishedGold.copy(alpha = 0.72f)
                                isPlacement -> LiquidityCyan.copy(alpha = if (isLight) 0.52f else 0.44f)
                                isLastMove -> BurnishedGold.copy(alpha = if (isLight) 0.42f else 0.32f)
                                else -> baseColor
                            },
                            animationSpec = tween(160),
                            label = "cell_bg"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(cellBg)
                                .then(
                                    if (isPlacement) {
                                        Modifier.border(
                                            2.dp,
                                            LiquidityCyan.copy(alpha = pulseAlpha)
                                        )
                                    } else if (isCheckKing) {
                                        Modifier.border(
                                            2.5.dp,
                                            CrimsonCheck.copy(alpha = pulseAlpha)
                                        )
                                    } else Modifier
                                )
                                .clickable(enabled = enabled) { onSquareTapped(sq) }
                                .testTag("sq_${sq.toAlgebraic()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCheckKing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    CrimsonCheck.copy(alpha = 0.75f * pulseAlpha),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }

                            if (isPlacement && piece == null && pendingPurchaseType != null) {
                                Text(
                                    text = pendingPurchaseType.glyph(state.turn),
                                    fontSize = (squareSize.value * 0.52f).sp,
                                    color = LiquidityCyan.copy(alpha = 0.55f + 0.3f * pulseAlpha),
                                    textAlign = TextAlign.Center
                                )
                            } else if (isLegal) {
                                if (piece == null) {
                                    Box(
                                        modifier = Modifier
                                            .size(squareSize * 0.30f)
                                            .clip(CircleShape)
                                            .background(EmeraldWin.copy(alpha = 0.78f))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                            .border(3.dp, CrimsonCheck.copy(alpha = 0.85f), CircleShape)
                                    )
                                }
                            }

                            if (piece != null) {
                                ChessPieceToken(
                                    piece = piece,
                                    isPurchasedGlow = isPurchased,
                                    fontSizeSp = squareSize.value * 0.62f
                                )
                            }

                            // Algebraic coordinate overlays on bottom rank & left file
                            if (showCoordinates) {
                                val coordColor = if (isLight) palette.darkSquare.copy(alpha = 0.8f)
                                else palette.lightSquare.copy(alpha = 0.8f)

                                if (displayColIdx == 0) {
                                    Text(
                                        text = "${8 - boardRow}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = coordColor,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 2.dp, top = 1.dp)
                                    )
                                }
                                if (displayRowIdx == 7) {
                                    Text(
                                        text = "${'a' + boardCol}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = coordColor,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 2.dp, bottom = 0.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChessPieceToken(
    piece: Piece,
    isPurchasedGlow: Boolean,
    fontSizeSp: Float
) {
    val isWhite = piece.color == PieceColor.WHITE
    val diskBrush = if (isWhite) {
        Brush.radialGradient(listOf(Color(0xFFFFFCF3), Color(0xFFE7D9B8)))
    } else {
        Brush.radialGradient(listOf(Color(0xFF283454), Color(0xFF0A0F1F)))
    }
    val borderColor = when {
        isPurchasedGlow -> LiquidityCyan
        isWhite -> BurnishedGold.copy(alpha = 0.9f)
        else -> Color(0xFF94A3B8).copy(alpha = 0.85f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize(0.84f)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(diskBrush)
            .border(if (isPurchasedGlow) 2.2.dp else 1.4.dp, borderColor, CircleShape)
    ) {
        Text(
            text = piece.type.blackGlyph,
            fontSize = fontSizeSp.sp,
            color = if (isWhite) ObsidianNight else Color(0xFFF6E7BF),
            textAlign = TextAlign.Center,
            lineHeight = fontSizeSp.sp
        )
    }
}
