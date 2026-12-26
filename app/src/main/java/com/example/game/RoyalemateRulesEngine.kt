package com.example.game

import kotlin.math.abs

/**
 * Authoritative Royalemate v2.0 rules engine.
 * Strictly enforces custom starting formation, Liquidity economy (start 5, max 10, +1 both players),
 * piece purchasing rules (max 1/turn, rank-1 empty placement, limits), standard chess movement,
 * promotion limits (max 4 Queens), king safety, check/checkmate, and 15-minute material-value endgame.
 */
object RoyalemateRulesEngine {

    fun createInitialBoard(): BoardState {
        val squares = MutableList<Piece?>(64) { null }
        // Black: King e8 (0,4), Pawns d7,e7,f7 (1,3..5)
        squares[Square(0, 4).toIndex()] = Piece(PieceType.KING, PieceColor.BLACK)
        squares[Square(1, 3).toIndex()] = Piece(PieceType.PAWN, PieceColor.BLACK)
        squares[Square(1, 4).toIndex()] = Piece(PieceType.PAWN, PieceColor.BLACK)
        squares[Square(1, 5).toIndex()] = Piece(PieceType.PAWN, PieceColor.BLACK)

        // White: King e1 (7,4), Pawns d2,e2,f2 (6,3..5)
        squares[Square(7, 4).toIndex()] = Piece(PieceType.KING, PieceColor.WHITE)
        squares[Square(6, 3).toIndex()] = Piece(PieceType.PAWN, PieceColor.WHITE)
        squares[Square(6, 4).toIndex()] = Piece(PieceType.PAWN, PieceColor.WHITE)
        squares[Square(6, 5).toIndex()] = Piece(PieceType.PAWN, PieceColor.WHITE)
        return BoardState(squares)
    }

    fun createInitialState(): GameState {
        val board = createInitialBoard()
        return GameState(
            board = board,
            turn = PieceColor.WHITE,
            whiteLiquidity = RoyalemateConfig.STARTING_LIQUIDITY,
            blackLiquidity = RoyalemateConfig.STARTING_LIQUIDITY,
            remainingSeconds = RoyalemateConfig.MATCH_DURATION_SECONDS,
            sequenceNumber = 0,
            winner = MatchWinner.NONE,
            endReason = EndReason.NONE,
            inCheckColor = null
        )
    }

    fun getActiveCount(board: BoardState, color: PieceColor, type: PieceType): Int =
        board.squares.count { it != null && it.color == color && it.type == type }

    fun getTotalActiveCount(board: BoardState, color: PieceColor): Int =
        board.squares.count { it != null && it.color == color }

    /**
     * Endgame piece value score based strictly on surviving active pieces on the board.
     * Remaining or previously spent Liquidity is NOT counted.
     */
    fun getMaterialScore(board: BoardState, color: PieceColor): Int {
        var total = 0
        for (piece in board.squares) {
            if (piece != null && piece.color == color) {
                total += piece.type.endgameValue
            }
        }
        return total
    }

    fun getValidPlacementSquares(board: BoardState, color: PieceColor): List<Square> {
        val rankRow = color.homeRankRow()
        return (0 until 8)
            .map { col -> Square(rankRow, col) }
            .filter { board[it] == null }
    }

    fun canPurchasePiece(state: GameState, color: PieceColor, type: PieceType): Boolean =
        validatePurchase(state, color, type, null) == null

    fun validatePurchase(
        state: GameState,
        color: PieceColor,
        type: PieceType,
        targetSquare: Square?
    ): String? {
        if (state.isFinished) return "Match is already finished."
        if (!type.purchasable || type.cost == null) return "${type.displayName} cannot be purchased."
        val cost = type.cost
        val balance = state.liquidityOf(color)
        if (balance < cost) return "Need $cost Liquidity (you have $balance)."
        val totalActive = getTotalActiveCount(state.board, color)
        if (totalActive >= RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER) {
            return "Maximum ${RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER} active pieces reached."
        }
        val typeActive = getActiveCount(state.board, color, type)
        if (typeActive >= type.maxLimit) {
            return "Maximum ${type.maxLimit} ${type.displayName}s already active."
        }
        val validSquares = getValidPlacementSquares(state.board, color)
        if (validSquares.isEmpty()) return "No empty squares available on your first rank."
        if (targetSquare != null) {
            if (!targetSquare.isInside()) return "Placement square is outside the board."
            if (targetSquare.row != color.homeRankRow()) {
                return "Purchased pieces must be placed on your own first rank."
            }
            if (state.board[targetSquare] != null) {
                return "Placement square ${targetSquare.toAlgebraic()} is already occupied."
            }
        }
        return null
    }

    fun getAvailablePromotionTypes(board: BoardState, color: PieceColor): List<PieceType> =
        PieceType.PROMOTION_ORDER.filter { candidate ->
            getActiveCount(board, color, candidate) < candidate.maxLimit
        }

    fun isPromotionSquare(color: PieceColor, type: PieceType, to: Square): Boolean =
        type == PieceType.PAWN && to.row == color.promotionRow()

    fun isSquareAttacked(board: BoardState, target: Square, byColor: PieceColor): Boolean {
        // Pawn attacks
        val attackerPawnRow = target.row - byColor.pawnForwardDelta()
        if (attackerPawnRow in 0..7) {
            for (dc in listOf(-1, 1)) {
                val p = board[attackerPawnRow, target.col + dc]
                if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
            }
        }

        // Knight attacks
        for ((dr, dc) in KNIGHT_OFFSETS) {
            val p = board[target.row + dr, target.col + dc]
            if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
        }

        // King attacks
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val p = board[target.row + dr, target.col + dc]
                if (p != null && p.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // Orthogonal rays (Rook / Queen)
        for ((dr, dc) in ORTHOGONAL_DIRS) {
            var r = target.row + dr
            var c = target.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = board[r, c]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += dr
                c += dc
            }
        }

        // Diagonal rays (Bishop / Queen)
        for ((dr, dc) in DIAGONAL_DIRS) {
            var r = target.row + dr
            var c = target.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = board[r, c]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += dr
                c += dc
            }
        }
        return false
    }

    fun isKingInCheck(board: BoardState, color: PieceColor): Boolean {
        val kingSquare = board.findKing(color) ?: return true
        return isSquareAttacked(board, kingSquare, color.opposite())
    }

    fun getPseudoLegalTargets(board: BoardState, from: Square): List<Square> {
        val piece = board[from] ?: return emptyList()
        val result = mutableListOf<Square>()
        val color = piece.color

        when (piece.type) {
            PieceType.PAWN -> {
                val dir = color.pawnForwardDelta()
                val oneStep = Square(from.row + dir, from.col)
                if (oneStep.isInside() && board[oneStep] == null) {
                    result.add(oneStep)
                    // Double step only from traditional second rank when unblocked
                    val twoStep = Square(from.row + 2 * dir, from.col)
                    if (from.row == color.pawnStartRow() && twoStep.isInside() && board[twoStep] == null) {
                        result.add(twoStep)
                    }
                }
                for (dc in listOf(-1, 1)) {
                    val diag = Square(from.row + dir, from.col + dc)
                    val target = board[diag]
                    if (diag.isInside() && target != null && target.color != color) {
                        result.add(diag)
                    }
                }
            }

            PieceType.KNIGHT -> {
                for ((dr, dc) in KNIGHT_OFFSETS) {
                    val sq = Square(from.row + dr, from.col + dc)
                    if (sq.isInside()) {
                        val occupant = board[sq]
                        if (occupant == null || occupant.color != color) result.add(sq)
                    }
                }
            }

            PieceType.BISHOP -> addRayTargets(board, from, color, DIAGONAL_DIRS, result)
            PieceType.ROOK -> addRayTargets(board, from, color, ORTHOGONAL_DIRS, result)
            PieceType.QUEEN -> {
                addRayTargets(board, from, color, ORTHOGONAL_DIRS, result)
                addRayTargets(board, from, color, DIAGONAL_DIRS, result)
            }

            PieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val sq = Square(from.row + dr, from.col + dc)
                        if (sq.isInside()) {
                            val occupant = board[sq]
                            if (occupant == null || occupant.color != color) result.add(sq)
                        }
                    }
                }
            }
        }
        return result
    }

    private fun addRayTargets(
        board: BoardState,
        from: Square,
        color: PieceColor,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<Square>
    ) {
        for ((dr, dc) in dirs) {
            var r = from.row + dr
            var c = from.col + dc
            while (r in 0..7 && c in 0..7) {
                val sq = Square(r, c)
                val occupant = board[sq]
                if (occupant == null) {
                    out.add(sq)
                } else {
                    if (occupant.color != color) out.add(sq)
                    break
                }
                r += dr
                c += dc
            }
        }
    }

    fun getLegalTargetsFrom(board: BoardState, from: Square): List<Square> {
        val piece = board[from] ?: return emptyList()
        return getPseudoLegalTargets(board, from).filter { to ->
            val nextBoard = board.movePiece(from, to)
            !isKingInCheck(nextBoard, piece.color)
        }
    }

    fun getAllLegalMoves(board: BoardState, color: PieceColor): List<MoveAction> {
        val moves = mutableListOf<MoveAction>()
        for (idx in 0 until 64) {
            val piece = board.squares[idx] ?: continue
            if (piece.color != color) continue
            val from = Square.fromIndex(idx)
            for (to in getLegalTargetsFrom(board, from)) {
                if (isPromotionSquare(color, piece.type, to)) {
                    val promos = getAvailablePromotionTypes(board, color)
                    if (promos.isEmpty()) {
                        // Edge case: all promotion piece limits reached; stay as pawn? Reject impossible promotion
                        continue
                    }
                    for (promo in promos) {
                        moves.add(MoveAction(from, to, promo))
                    }
                } else {
                    moves.add(MoveAction(from, to))
                }
            }
        }
        return moves
    }

    /**
     * Checks whether the player has at least one legal turn action (direct move, OR
     * purchasing a piece onto rank 1 and then making a legal move that resolves check).
     */
    fun hasAnyLegalTurnAction(state: GameState, color: PieceColor): Boolean {
        if (getAllLegalMoves(state.board, color).isNotEmpty()) return true

        val placementSquares = getValidPlacementSquares(state.board, color)
        if (placementSquares.isEmpty()) return false

        val purchasable = PieceType.PURCHASABLE_ORDER.filter { canPurchasePiece(state, color, it) }
        for (type in purchasable) {
            for (sq in placementSquares) {
                val placedBoard = state.board.withPiece(sq, Piece(type, color))
                if (getAllLegalMoves(placedBoard, color).isNotEmpty()) return true
            }
        }
        return false
    }

    /**
     * Authoritatively validates and applies one complete Royalemate turn:
     * optional single purchase + placement followed by a single legal move.
     * Enforces replay protection via expectedSequenceNumber, king safety, piece limits,
     * promotion limits, Liquidity cap (10), +1 Liquidity to BOTH players after move,
     * and check/checkmate/stalemate transitions.
     */
    fun validateAndApplyAction(
        state: GameState,
        action: TurnAction,
        actorColor: PieceColor,
        expectedSequenceNumber: Int = state.sequenceNumber
    ): ActionOutcome {
        if (state.isFinished) {
            return ActionOutcome.Rejected("Match has already ended.", "MATCH_FINISHED")
        }
        if (state.remainingSeconds <= 0) {
            return ActionOutcome.Rejected("Match timer has expired.", "TIMER_EXPIRED")
        }
        if (expectedSequenceNumber != state.sequenceNumber) {
            return ActionOutcome.Rejected("Out-of-sync or duplicate turn sequence.", "SEQUENCE_MISMATCH")
        }
        if (actorColor != state.turn) {
            return ActionOutcome.Rejected("It is not $actorColor's turn.", "WRONG_TURN")
        }

        var workingBoard = state.board
        var activeLiquidity = state.liquidityOf(actorColor)
        val purchase = action.purchase
        if (purchase != null) {
            val purchaseError = validatePurchase(state, actorColor, purchase.type, purchase.square)
            if (purchaseError != null) {
                return ActionOutcome.Rejected(purchaseError, "INVALID_PURCHASE")
            }
            activeLiquidity -= requireNotNull(purchase.type.cost)
            workingBoard = workingBoard.withPiece(purchase.square, Piece(purchase.type, actorColor))
        }

        val move = action.move
        if (!move.from.isInside() || !move.to.isInside()) {
            return ActionOutcome.Rejected("Move coordinates are out of bounds.", "INVALID_MOVE")
        }
        if (move.from == move.to) {
            return ActionOutcome.Rejected("Move destination must differ from origin.", "INVALID_MOVE")
        }
        val movingPiece = workingBoard[move.from]
            ?: return ActionOutcome.Rejected("No piece on ${move.from.toAlgebraic()}.", "INVALID_MOVE")
        if (movingPiece.color != actorColor) {
            return ActionOutcome.Rejected("Cannot move opponent's piece.", "WRONG_PIECE_OWNER")
        }
        val capturedPiece = workingBoard[move.to]
        if (capturedPiece != null && capturedPiece.color == actorColor) {
            return ActionOutcome.Rejected("Cannot capture your own piece.", "SELF_CAPTURE")
        }
        if (capturedPiece?.type == PieceType.KING) {
            return ActionOutcome.Rejected("Illegal king capture state.", "INVALID_MOVE")
        }

        val pseudoTargets = getPseudoLegalTargets(workingBoard, move.from)
        if (move.to !in pseudoTargets) {
            return ActionOutcome.Rejected(
                "${movingPiece.type.displayName} cannot move from ${move.from.toAlgebraic()} to ${move.to.toAlgebraic()}.",
                "ILLEGAL_MOVE"
            )
        }

        // Promotion validation (respecting max piece limits, especially max 4 Queens)
        val isPromo = isPromotionSquare(actorColor, movingPiece.type, move.to)
        var resolvedPromotion: PieceType? = null
        if (isPromo) {
            val promoTarget = move.promotion ?: PieceType.QUEEN
            if (promoTarget == PieceType.KING || promoTarget == PieceType.PAWN) {
                return ActionOutcome.Rejected("Invalid promotion piece.", "INVALID_PROMOTION")
            }
            val activeOfPromo = getActiveCount(workingBoard, actorColor, promoTarget)
            if (activeOfPromo >= promoTarget.maxLimit) {
                return ActionOutcome.Rejected(
                    "Cannot promote to ${promoTarget.displayName}: maximum ${promoTarget.maxLimit}/${promoTarget.maxLimit} already active.",
                    "PROMOTION_LIMIT_EXCEEDED"
                )
            }
            resolvedPromotion = promoTarget
        } else if (move.promotion != null) {
            return ActionOutcome.Rejected("Promotion is only allowed on the final rank.", "INVALID_PROMOTION")
        }

        val afterMoveBoard = workingBoard.movePiece(move.from, move.to, resolvedPromotion)

        // Strict King Safety check (purchasing cannot bypass King safety)
        if (isKingInCheck(afterMoveBoard, actorColor)) {
            return ActionOutcome.Rejected(
                "Illegal move: your King remains in check.",
                "KING_IN_CHECK"
            )
        }

        // After every completed move, BOTH players receive +1 Liquidity (capped at 10)
        val opponentColor = actorColor.opposite()
        val newActiveLiquidity = (activeLiquidity + RoyalemateConfig.LIQUIDITY_GAIN_PER_TURN)
            .coerceAtMost(RoyalemateConfig.MAX_LIQUIDITY)
        val newOpponentLiquidity = (state.liquidityOf(opponentColor) + RoyalemateConfig.LIQUIDITY_GAIN_PER_TURN)
            .coerceAtMost(RoyalemateConfig.MAX_LIQUIDITY)

        val newWhiteLiq = if (actorColor == PieceColor.WHITE) newActiveLiquidity else newOpponentLiquidity
        val newBlackLiq = if (actorColor == PieceColor.BLACK) newActiveLiquidity else newOpponentLiquidity

        val nextSequence = state.sequenceNumber + 1
        val opponentInCheck = isKingInCheck(afterMoveBoard, opponentColor)

        val interimState = state.copy(
            board = afterMoveBoard,
            turn = opponentColor,
            whiteLiquidity = newWhiteLiq,
            blackLiquidity = newBlackLiq,
            sequenceNumber = nextSequence,
            inCheckColor = if (opponentInCheck) opponentColor else null,
            lastMoveFrom = move.from,
            lastMoveTo = move.to,
            lastPurchasedSquare = purchase?.square
        )

        val opponentHasAction = hasAnyLegalTurnAction(interimState, opponentColor)
        val isCheckmate = opponentInCheck && !opponentHasAction
        val isStalemate = !opponentInCheck && !opponentHasAction

        val winner = when {
            isCheckmate -> if (actorColor == PieceColor.WHITE) MatchWinner.WHITE else MatchWinner.BLACK
            isStalemate -> MatchWinner.DRAW
            else -> MatchWinner.NONE
        }
        val endReason = when {
            isCheckmate -> EndReason.CHECKMATE
            isStalemate -> EndReason.STALEMATE
            else -> EndReason.NONE
        }

        val notation = buildNotation(
            purchase = purchase,
            movingPiece = movingPiece,
            from = move.from,
            to = move.to,
            isCapture = capturedPiece != null,
            promotion = resolvedPromotion,
            isCheck = opponentInCheck,
            isCheckmate = isCheckmate
        )

        val record = MoveRecord(
            sequenceNumber = nextSequence,
            color = actorColor,
            notation = notation,
            purchasedType = purchase?.type,
            capturedType = capturedPiece?.type,
            resultingCheck = opponentInCheck,
            resultingCheckmate = isCheckmate
        )

        val finalState = interimState.copy(
            winner = winner,
            endReason = endReason,
            lastNotation = notation,
            moveHistory = state.moveHistory + record
        )
        return ActionOutcome.Accepted(finalState, record)
    }

    /**
     * Resolves a match when the shared 15-minute timer expires.
     * Checkmate takes priority if the match is already finished.
     */
    fun resolveTimerExpiration(state: GameState): GameState {
        if (state.isFinished) return state
        val whiteScore = getMaterialScore(state.board, PieceColor.WHITE)
        val blackScore = getMaterialScore(state.board, PieceColor.BLACK)
        val winner = when {
            whiteScore > blackScore -> MatchWinner.WHITE
            blackScore > whiteScore -> MatchWinner.BLACK
            else -> MatchWinner.DRAW
        }
        return state.copy(
            remainingSeconds = 0,
            winner = winner,
            endReason = EndReason.TIMER_SCORE
        )
    }

    fun resign(state: GameState, resigningColor: PieceColor): GameState {
        if (state.isFinished) return state
        val winner = if (resigningColor == PieceColor.WHITE) MatchWinner.BLACK else MatchWinner.WHITE
        return state.copy(
            winner = winner,
            endReason = EndReason.RESIGN,
            sequenceNumber = state.sequenceNumber + 1,
            lastNotation = "${resigningColor.name.lowercase().replaceFirstChar { it.uppercase() }} resigned"
        )
    }

    private fun buildNotation(
        purchase: PurchasePlacement?,
        movingPiece: Piece,
        from: Square,
        to: Square,
        isCapture: Boolean,
        promotion: PieceType?,
        isCheck: Boolean,
        isCheckmate: Boolean
    ): String = buildString {
        if (purchase != null) {
            append("+")
            if (purchase.type != PieceType.PAWN) append(purchase.type.shortCode)
            append(purchase.square.toAlgebraic())
            append(" · ")
        }
        if (movingPiece.type != PieceType.PAWN) {
            append(movingPiece.type.shortCode)
        } else if (isCapture) {
            append('a' + from.col)
        }
        if (isCapture) append('x')
        append(to.toAlgebraic())
        if (promotion != null) append("=${promotion.shortCode}")
        if (isCheckmate) append('#') else if (isCheck) append('+')
    }

    private val KNIGHT_OFFSETS = listOf(
        -2 to -1, -2 to 1, -1 to -2, -1 to 2,
        1 to -2, 1 to 2, 2 to -1, 2 to 1
    )

    private val ORTHOGONAL_DIRS = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    private val DIAGONAL_DIRS = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
}
