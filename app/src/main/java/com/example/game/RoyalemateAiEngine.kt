package com.example.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Strategic Royalemate AI engine with four distinct difficulty levels.
 * Understands:
 * - Liquidity management & avoiding overflow above MAX_LIQUIDITY (10)
 * - Optional piece purchasing & rank-1 placement (including immediate move of purchased piece)
 * - Active piece limits (never exceeds per-type or 16-piece cap)
 * - Standard chess tactics (check, checkmate, captures, center control, king safety)
 * - Shared 15-minute clock & endgame material-value scoring (Pawn=1, B=3, R=4, N=5, Q=7)
 */
object RoyalemateAiEngine {

    fun chooseBestAction(
        state: GameState,
        color: PieceColor,
        difficulty: AiDifficulty,
        random: Random = Random.Default
    ): TurnAction? {
        if (state.isFinished || state.turn != color) return null

        val candidates = generateCandidateTurnActions(state, color, difficulty)
        if (candidates.isEmpty()) return null

        val scored = candidates.mapNotNull { action ->
            val outcome = RoyalemateRulesEngine.validateAndApplyAction(state, action, color)
            if (outcome !is ActionOutcome.Accepted) return@mapNotNull null
            val next = outcome.newState
            val baseScore = when {
                next.endReason == EndReason.CHECKMATE && next.winner == winnerFor(color) -> 100_000.0
                next.endReason == EndReason.STALEMATE -> -50.0
                difficulty == AiDifficulty.BEGINNER -> evaluatePosition(next, color, difficulty) +
                    random.nextDouble(-240.0, 240.0)
                difficulty == AiDifficulty.INTERMEDIATE -> {
                    val replyPenalty = worstOpponentReplyScore(next, color, depth = 1, difficulty = difficulty)
                    replyPenalty + random.nextDouble(-65.0, 65.0)
                }
                difficulty == AiDifficulty.ADVANCED -> {
                    val replyPenalty = worstOpponentReplyScore(next, color, depth = 1, difficulty = difficulty)
                    replyPenalty + random.nextDouble(-18.0, 18.0)
                }
                else -> { // EXPERT
                    worstOpponentReplyScore(next, color, depth = 1, difficulty = difficulty) +
                        evaluateTacticalBonus(state, next, action, color)
                }
            }
            action to baseScore
        }

        if (scored.isEmpty()) return null
        val sorted = scored.sortedByDescending { it.second }

        return when (difficulty) {
            AiDifficulty.BEGINNER -> {
                val topPool = sorted.take(minOf(6, sorted.size))
                topPool[random.nextInt(topPool.size)].first
            }
            AiDifficulty.INTERMEDIATE -> {
                val topPool = sorted.take(minOf(3, sorted.size))
                topPool[random.nextInt(topPool.size)].first
            }
            AiDifficulty.ADVANCED -> {
                if (sorted.size > 1 && sorted[0].second < 50_000.0 && random.nextFloat() < 0.12f) {
                    sorted[1].first
                } else {
                    sorted[0].first
                }
            }
            AiDifficulty.EXPERT -> sorted[0].first
        }
    }

    private fun winnerFor(color: PieceColor): MatchWinner =
        if (color == PieceColor.WHITE) MatchWinner.WHITE else MatchWinner.BLACK

    private fun generateCandidateTurnActions(
        state: GameState,
        color: PieceColor,
        difficulty: AiDifficulty
    ): List<TurnAction> {
        val actions = mutableListOf<TurnAction>()

        // 1. Direct moves without purchasing (also useful when saving Liquidity for Queen/Knight!)
        val directMoves = RoyalemateRulesEngine.getAllLegalMoves(state.board, color)
        val prioritizedDirect = directMoves
            .sortedByDescending { moveScoreHint(state.board, it, color) }
            .take(if (difficulty == AiDifficulty.EXPERT) 24 else 18)
        prioritizedDirect.forEach { actions.add(TurnAction(purchase = null, move = it)) }

        // 2. Strategic purchase + move candidates
        val balance = state.liquidityOf(color)
        val emptyRank1 = RoyalemateRulesEngine.getValidPlacementSquares(state.board, color)
        if (emptyRank1.isNotEmpty() && balance >= 1) {
            val buyable = PieceType.PURCHASABLE_ORDER
                .filter { RoyalemateRulesEngine.canPurchasePiece(state, color, it) }
                .filter { type -> shouldConsiderPurchase(state, color, type, difficulty) }

            val rankedSquares = emptyRank1.sortedByDescending { sq ->
                placementSquareHeuristic(state.board, sq, color)
            }.take(if (difficulty == AiDifficulty.EXPERT) 4 else 2)

            for (type in buyable) {
                for (sq in rankedSquares) {
                    val tempBoard = state.board.withPiece(sq, Piece(type, color))
                    val movesAfterBuy = RoyalemateRulesEngine.getAllLegalMoves(tempBoard, color)
                        .sortedByDescending { m ->
                            val movingNewBonus = if (m.from == sq) 40.0 else 0.0
                            moveScoreHint(tempBoard, m, color) + movingNewBonus
                        }
                        .take(if (difficulty == AiDifficulty.EXPERT) 6 else 3)

                    for (m in movesAfterBuy) {
                        actions.add(TurnAction(purchase = PurchasePlacement(type, sq), move = m))
                    }
                }
            }
        }

        return actions.distinct().take(if (difficulty == AiDifficulty.EXPERT) 64 else 40)
    }

    private fun shouldConsiderPurchase(
        state: GameState,
        color: PieceColor,
        type: PieceType,
        difficulty: AiDifficulty
    ): Boolean {
        val balance = state.liquidityOf(color)
        val timeUrgent = state.remainingSeconds <= 180
        // Always consider buying when in check or near Liquidity overflow (9-10)
        if (state.inCheckColor == color || balance >= 9 || timeUrgent) return true

        return when (difficulty) {
            AiDifficulty.BEGINNER -> true
            AiDifficulty.INTERMEDIATE -> type != PieceType.PAWN || balance <= 3
            AiDifficulty.ADVANCED, AiDifficulty.EXPERT -> {
                // Save for high-value tempo pieces when sitting comfortably at 5-6 liquidity
                when (type) {
                    PieceType.QUEEN -> true
                    PieceType.KNIGHT -> true
                    PieceType.ROOK -> balance >= 4
                    PieceType.BISHOP -> balance >= 3
                    PieceType.PAWN -> balance >= 8 ||
                        RoyalemateRulesEngine.getActiveCount(state.board, color, PieceType.PAWN) < 2
                    PieceType.KING -> false
                }
            }
        }
    }

    private fun placementSquareHeuristic(board: BoardState, sq: Square, color: PieceColor): Double {
        // Center files (c, d, e, f) are stronger than edges
        val centerBonus = 3.5 - abs(sq.col - 3.5)
        val kingSq = board.findKing(color)
        val nearKingBonus = if (kingSq != null && abs(sq.col - kingSq.col) <= 2) 1.5 else 0.0
        return centerBonus + nearKingBonus
    }

    private fun moveScoreHint(board: BoardState, move: MoveAction, color: PieceColor): Double {
        var score = 0.0
        val captured = board[move.to]
        if (captured != null) {
            score += captured.type.endgameValue * 100.0
        }
        if (move.promotion != null) {
            score += move.promotion.endgameValue * 90.0
        }
        val next = board.movePiece(move.from, move.to, move.promotion)
        if (RoyalemateRulesEngine.isKingInCheck(next, color.opposite())) {
            score += 120.0
        }
        // Center advancement bonus
        score += (3.5 - abs(move.to.col - 3.5)) * 4.0
        score += (3.5 - abs(move.to.row - 3.5)) * 2.5
        return score
    }

    private fun worstOpponentReplyScore(
        stateAfterMyMove: GameState,
        myColor: PieceColor,
        depth: Int,
        difficulty: AiDifficulty
    ): Double {
        if (stateAfterMyMove.isFinished) {
            return when (stateAfterMyMove.winner) {
                winnerFor(myColor) -> 95_000.0
                MatchWinner.DRAW -> 0.0
                else -> -95_000.0
            }
        }
        if (depth <= 0) return evaluatePosition(stateAfterMyMove, myColor, difficulty)

        val opp = myColor.opposite()
        val oppMoves = RoyalemateRulesEngine.getAllLegalMoves(stateAfterMyMove.board, opp)
            .sortedByDescending { moveScoreHint(stateAfterMyMove.board, it, opp) }
            .take(if (difficulty == AiDifficulty.EXPERT) 10 else 6)

        // Also check opponent's strongest single affordable purchase threat (e.g. instant Queen/Knight)
        val oppActions = mutableListOf<TurnAction>()
        oppMoves.forEach { oppActions.add(TurnAction(null, it)) }

        if (difficulty == AiDifficulty.EXPERT || difficulty == AiDifficulty.ADVANCED) {
            val oppLiq = stateAfterMyMove.liquidityOf(opp)
            val oppEmpty = RoyalemateRulesEngine.getValidPlacementSquares(stateAfterMyMove.board, opp)
            val threatType = when {
                oppLiq >= 7 && RoyalemateRulesEngine.canPurchasePiece(stateAfterMyMove, opp, PieceType.QUEEN) -> PieceType.QUEEN
                oppLiq >= 5 && RoyalemateRulesEngine.canPurchasePiece(stateAfterMyMove, opp, PieceType.KNIGHT) -> PieceType.KNIGHT
                else -> null
            }
            if (threatType != null && oppEmpty.isNotEmpty()) {
                val bestSq = oppEmpty.maxByOrNull { placementSquareHeuristic(stateAfterMyMove.board, it, opp) }
                if (bestSq != null) {
                    val temp = stateAfterMyMove.board.withPiece(bestSq, Piece(threatType, opp))
                    val reply = RoyalemateRulesEngine.getAllLegalMoves(temp, opp)
                        .maxByOrNull { moveScoreHint(temp, it, opp) }
                    if (reply != null) {
                        oppActions.add(TurnAction(PurchasePlacement(threatType, bestSq), reply))
                    }
                }
            }
        }

        if (oppActions.isEmpty()) return evaluatePosition(stateAfterMyMove, myColor, difficulty)

        var worstForMe = Double.POSITIVE_INFINITY
        for (oppAction in oppActions) {
            val out = RoyalemateRulesEngine.validateAndApplyAction(stateAfterMyMove, oppAction, opp)
            if (out is ActionOutcome.Accepted) {
                val eval = evaluatePosition(out.newState, myColor, difficulty)
                if (eval < worstForMe) worstForMe = eval
            }
        }
        return if (worstForMe.isInfinite()) evaluatePosition(stateAfterMyMove, myColor, difficulty) else worstForMe
    }

    private fun evaluatePosition(state: GameState, perspective: PieceColor, difficulty: AiDifficulty): Double {
        val opp = perspective.opposite()
        if (state.isFinished) {
            return when (state.winner) {
                winnerFor(perspective) -> 95_000.0
                MatchWinner.DRAW -> 0.0
                else -> -95_000.0
            }
        }

        // Material value (matches Royalemate endgame scoring values closely)
        val timeUrgent = state.remainingSeconds <= 180
        val materialWeight = if (timeUrgent) 180.0 else 120.0
        val myMat = RoyalemateRulesEngine.getMaterialScore(state.board, perspective)
        val oppMat = RoyalemateRulesEngine.getMaterialScore(state.board, opp)
        var score = (myMat - oppMat) * materialWeight

        // Liquidity value (worth less when timer is almost expired because unspent Liquidity doesn't count!)
        val liquidityWeight = if (timeUrgent) 15.0 else 58.0
        val myLiq = state.liquidityOf(perspective)
        val oppLiq = state.liquidityOf(opp)
        score += (myLiq - oppLiq) * liquidityWeight
        // Discourage capping wastefully at 10
        if (myLiq >= 9 && !timeUrgent) score -= 22.0

        // Positional heuristics
        for (idx in 0 until 64) {
            val p = state.board.squares[idx] ?: continue
            val sq = Square.fromIndex(idx)
            val sign = if (p.color == perspective) 1.0 else -1.0

            val center = (3.5 - abs(sq.col - 3.5)) + (3.5 - abs(sq.row - 3.5))
            val advance = if (p.color == PieceColor.WHITE) (7 - sq.row) else sq.row

            score += sign * when (p.type) {
                PieceType.PAWN -> advance * 14.0 + center * 3.0
                PieceType.KNIGHT -> center * 14.0
                PieceType.BISHOP -> center * 9.0
                PieceType.ROOK -> advance * 5.0 + center * 4.0
                PieceType.QUEEN -> center * 6.0
                PieceType.KING -> {
                    // Keep king safe behind pawns on home rank during active play
                    val homeDist = abs(sq.row - p.color.homeRankRow())
                    -homeDist * 18.0
                }
            }
        }

        // Check pressure
        if (state.inCheckColor == opp) score += 85.0
        if (state.inCheckColor == perspective) score -= 110.0

        // Mobility bonus for stronger levels
        if (difficulty == AiDifficulty.ADVANCED || difficulty == AiDifficulty.EXPERT) {
            val myMob = RoyalemateRulesEngine.getAllLegalMoves(state.board, perspective).size
            val oppMob = RoyalemateRulesEngine.getAllLegalMoves(state.board, opp).size
            score += (myMob - oppMob) * 3.2
        }

        return score
    }

    private fun evaluateTacticalBonus(
        before: GameState,
        after: GameState,
        action: TurnAction,
        color: PieceColor
    ): Double {
        var bonus = 0.0
        if (action.purchase != null && action.move.from == action.purchase.square) {
            bonus += 12.0 // tempo reward for deploying immediately
        }
        // Avoid leaving the moving piece undefended if it's high value
        val movedPiece = after.board[action.move.to]
        if (movedPiece != null && movedPiece.type != PieceType.PAWN) {
            val attacked = RoyalemateRulesEngine.isSquareAttacked(after.board, action.move.to, color.opposite())
            val defended = RoyalemateRulesEngine.isSquareAttacked(after.board, action.move.to, color)
            if (attacked && !defended) {
                bonus -= movedPiece.type.endgameValue * 45.0
            }
        }
        // Bonus if opponent was at 10 liquidity and wasted no overflow? No, bonus if WE spent before hitting 10
        if (before.liquidityOf(color) == RoyalemateConfig.MAX_LIQUIDITY && action.purchase != null) {
            bonus += 25.0
        }
        return bonus
    }
}
