package com.example.game

/**
 * Centralized, configurable rule constants for Royalemate v2.0.
 * Keeping every critical parameter here guarantees single-source consistency
 * across gameplay, AI evaluation, UI displays, and validation.
 */
object RoyalemateConfig {
    const val BOARD_SIZE = 8
    const val STARTING_LIQUIDITY = 5
    const val MAX_LIQUIDITY = 10
    const val LIQUIDITY_GAIN_PER_TURN = 1
    const val MAX_PURCHASES_PER_TURN = 1
    const val MAX_ACTIVE_PIECES_PER_PLAYER = 16
    const val MATCH_DURATION_SECONDS = 900 // 15 minutes shared timer
    const val INITIAL_RATING = 1200
}

enum class PieceColor {
    WHITE, BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
    fun homeRankRow(): Int = if (this == WHITE) 7 else 0
    fun pawnStartRow(): Int = if (this == WHITE) 6 else 1
    fun promotionRow(): Int = if (this == WHITE) 0 else 7
    fun pawnForwardDelta(): Int = if (this == WHITE) -1 else 1
}

/**
 * Royalemate custom piece costs, endgame material values, and active board limits.
 * Note: Knight costs 5 and is worth 5 in endgame scoring (above Rook=4 and Bishop=3)
 * per the Royalemate v2.0 specification.
 */
enum class PieceType(
    val cost: Int?, // null = cannot be purchased (King)
    val endgameValue: Int,
    val maxLimit: Int,
    val shortCode: Char,
    val displayName: String,
    val whiteGlyph: String,
    val blackGlyph: String
) {
    PAWN(cost = 1, endgameValue = 1, maxLimit = 8, shortCode = 'P', displayName = "Pawn", whiteGlyph = "♙", blackGlyph = "♟"),
    BISHOP(cost = 3, endgameValue = 3, maxLimit = 4, shortCode = 'B', displayName = "Bishop", whiteGlyph = "♗", blackGlyph = "♝"),
    ROOK(cost = 4, endgameValue = 4, maxLimit = 4, shortCode = 'R', displayName = "Rook", whiteGlyph = "♖", blackGlyph = "♜"),
    KNIGHT(cost = 5, endgameValue = 5, maxLimit = 4, shortCode = 'N', displayName = "Knight", whiteGlyph = "♘", blackGlyph = "♞"),
    QUEEN(cost = 7, endgameValue = 7, maxLimit = 4, shortCode = 'Q', displayName = "Queen", whiteGlyph = "♕", blackGlyph = "♛"),
    KING(cost = null, endgameValue = 0, maxLimit = 1, shortCode = 'K', displayName = "King", whiteGlyph = "♔", blackGlyph = "♚");

    val purchasable: Boolean get() = cost != null

    fun compactChar(color: PieceColor): Char =
        if (color == PieceColor.WHITE) shortCode.uppercaseChar() else shortCode.lowercaseChar()

    fun glyph(color: PieceColor): String =
        if (color == PieceColor.WHITE) whiteGlyph else blackGlyph

    companion object {
        val PURCHASABLE_ORDER = listOf(PAWN, BISHOP, ROOK, KNIGHT, QUEEN)
        val PROMOTION_ORDER = listOf(QUEEN, KNIGHT, ROOK, BISHOP)

        fun fromCompactChar(c: Char): Piece? = when (c) {
            'P' -> Piece(PieceType.PAWN, PieceColor.WHITE)
            'B' -> Piece(PieceType.BISHOP, PieceColor.WHITE)
            'R' -> Piece(PieceType.ROOK, PieceColor.WHITE)
            'N' -> Piece(PieceType.KNIGHT, PieceColor.WHITE)
            'Q' -> Piece(PieceType.QUEEN, PieceColor.WHITE)
            'K' -> Piece(PieceType.KING, PieceColor.WHITE)
            'p' -> Piece(PieceType.PAWN, PieceColor.BLACK)
            'b' -> Piece(PieceType.BISHOP, PieceColor.BLACK)
            'r' -> Piece(PieceType.ROOK, PieceColor.BLACK)
            'n' -> Piece(PieceType.KNIGHT, PieceColor.BLACK)
            'q' -> Piece(PieceType.QUEEN, PieceColor.BLACK)
            'k' -> Piece(PieceType.KING, PieceColor.BLACK)
            else -> null
        }
    }
}

data class Piece(
    val type: PieceType,
    val color: PieceColor
)

/**
 * 0-indexed coordinates from White's top-left perspective:
 * row 0 = rank 8 (Black's first rank), row 7 = rank 1 (White's first rank).
 * col 0 = file 'a', col 7 = file 'h'.
 */
data class Square(val row: Int, val col: Int) {
    fun isInside(): Boolean = row in 0..7 && col in 0..7
    fun toIndex(): Int = row * 8 + col
    fun toAlgebraic(): String = "${('a' + col)}${8 - row}"

    companion object {
        fun fromIndex(index: Int): Square = Square(index / 8, index % 8)
    }
}

data class BoardState(
    val squares: List<Piece?>
) {
    init {
        require(squares.size == 64) { "Board must contain exactly 64 squares" }
    }

    operator fun get(square: Square): Piece? =
        if (square.isInside()) squares[square.toIndex()] else null

    operator fun get(row: Int, col: Int): Piece? =
        if (row in 0..7 && col in 0..7) squares[row * 8 + col] else null

    fun withPiece(square: Square, piece: Piece?): BoardState {
        val mutable = squares.toMutableList()
        mutable[square.toIndex()] = piece
        return BoardState(mutable)
    }

    fun movePiece(from: Square, to: Square, promotedTo: PieceType? = null): BoardState {
        val moving = this[from] ?: return this
        val mutable = squares.toMutableList()
        mutable[from.toIndex()] = null
        mutable[to.toIndex()] = if (promotedTo != null) moving.copy(type = promotedTo) else moving
        return BoardState(mutable)
    }

    fun findKing(color: PieceColor): Square? {
        for (i in 0 until 64) {
            val p = squares[i]
            if (p != null && p.type == PieceType.KING && p.color == color) {
                return Square.fromIndex(i)
            }
        }
        return null
    }

    fun toCompactString(): String = buildString(64) {
        for (piece in squares) {
            append(piece?.type?.compactChar(piece.color) ?: '.')
        }
    }

    companion object {
        fun fromCompactString(compact: String): BoardState {
            require(compact.length == 64) { "Compact board string must have length 64" }
            return BoardState(compact.map { PieceType.fromCompactChar(it) })
        }
    }
}

data class PurchasePlacement(
    val type: PieceType,
    val square: Square
)

data class MoveAction(
    val from: Square,
    val to: Square,
    val promotion: PieceType? = null
)

/**
 * One complete Royalemate turn: an optional single purchase + placement on own rank 1,
 * followed by a mandatory single legal move (which may move the newly purchased piece).
 */
data class TurnAction(
    val purchase: PurchasePlacement? = null,
    val move: MoveAction
)

enum class EndReason(val label: String) {
    NONE("In Progress"),
    CHECKMATE("Checkmate"),
    TIMER_SCORE("Time Expired — Piece Value"),
    STALEMATE("Stalemate Draw"),
    RESIGN("Resignation")
}

enum class MatchWinner {
    NONE, WHITE, BLACK, DRAW
}

enum class GameMode(
    val displayName: String,
    val shortLabel: String,
    val isOnline: Boolean,
    val isRanked: Boolean
) {
    AI_BEGINNER("AI · Beginner", "Beginner", false, false),
    AI_INTERMEDIATE("AI · Intermediate", "Intermediate", false, false),
    AI_ADVANCED("AI · Advanced", "Advanced", false, false),
    AI_EXPERT("AI · Expert", "Expert", false, false),
    LOCAL("Local Duel", "Pass & Play", false, false),
    PVP_QUICK("Quick Match", "Online PvP", true, false),
    PVP_PRIVATE("Private Room", "Invite Friend", true, false),
    RANKED("Ranked Arena", "Ranked Elo", true, true),
    TOURNAMENT("Tournament", "Cup Match", true, true);

    val isAi: Boolean get() = name.startsWith("AI_")
    fun aiDifficulty(): AiDifficulty? = when (this) {
        AI_BEGINNER -> AiDifficulty.BEGINNER
        AI_INTERMEDIATE -> AiDifficulty.INTERMEDIATE
        AI_ADVANCED -> AiDifficulty.ADVANCED
        AI_EXPERT -> AiDifficulty.EXPERT
        else -> null
    }
}

enum class AiDifficulty(val label: String, val subtitle: String) {
    BEGINNER("Beginner", "Learns liquidity & basic trades"),
    INTERMEDIATE("Intermediate", "Balances economy & tactics"),
    ADVANCED("Advanced", "Deep search & tempo buys"),
    EXPERT("Expert", "Grandmaster precision & traps")
}

data class GameState(
    val board: BoardState,
    val turn: PieceColor = PieceColor.WHITE,
    val whiteLiquidity: Int = RoyalemateConfig.STARTING_LIQUIDITY,
    val blackLiquidity: Int = RoyalemateConfig.STARTING_LIQUIDITY,
    val remainingSeconds: Int = RoyalemateConfig.MATCH_DURATION_SECONDS,
    val sequenceNumber: Int = 0,
    val winner: MatchWinner = MatchWinner.NONE,
    val endReason: EndReason = EndReason.NONE,
    val inCheckColor: PieceColor? = null,
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val lastPurchasedSquare: Square? = null,
    val lastNotation: String = "",
    val moveHistory: List<MoveRecord> = emptyList()
) {
    val isFinished: Boolean get() = winner != MatchWinner.NONE

    fun liquidityOf(color: PieceColor): Int =
        if (color == PieceColor.WHITE) whiteLiquidity else blackLiquidity

    fun withLiquidity(color: PieceColor, value: Int): GameState {
        val clamped = value.coerceIn(0, RoyalemateConfig.MAX_LIQUIDITY)
        return if (color == PieceColor.WHITE) copy(whiteLiquidity = clamped)
        else copy(blackLiquidity = clamped)
    }
}

data class MoveRecord(
    val sequenceNumber: Int,
    val color: PieceColor,
    val notation: String,
    val purchasedType: PieceType? = null,
    val capturedType: PieceType? = null,
    val resultingCheck: Boolean = false,
    val resultingCheckmate: Boolean = false
)

sealed interface ActionOutcome {
    data class Accepted(
        val newState: GameState,
        val record: MoveRecord
    ) : ActionOutcome

    data class Rejected(
        val reason: String,
        val violationCode: String
    ) : ActionOutcome
}

enum class SecurityViolationLevel(val label: String) {
    CLEAN("Verified"),
    WARNING("Caution"),
    RESTRICTED("Cooldown Active"),
    UNDER_REVIEW("Flagged for Review")
}

data class SecurityEvent(
    val sequenceNumber: Int,
    val actionSummary: String,
    val valid: Boolean,
    val detail: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class RankTier(val displayName: String, val minRating: Int, val symbol: String) {
    PAWN("Pawn", 0, "♙"),
    KNIGHT("Knight", 1050, "♘"),
    BISHOP("Bishop", 1250, "♗"),
    ROOK("Rook", 1450, "♖"),
    QUEEN("Queen", 1700, "♕"),
    GRAND_MONARCH("Grand Monarch", 2000, "♔");

    companion object {
        fun forRating(rating: Int): RankTier =
            entries.lastOrNull { rating >= it.minRating } ?: PAWN
    }
}

enum class BoardThemeOption(val displayName: String) {
    ROYAL_MIDNIGHT("Royal Midnight"),
    CLASSIC_WALNUT("Classic Walnut"),
    EMERALD_COURT("Emerald Court")
}
