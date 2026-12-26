package com.example

import com.example.game.ActionOutcome
import com.example.game.AiDifficulty
import com.example.game.AntiCheatGuard
import com.example.game.BoardState
import com.example.game.EndReason
import com.example.game.GameMode
import com.example.game.MatchWinner
import com.example.game.MoveAction
import com.example.game.Piece
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.PurchasePlacement
import com.example.game.RoyalemateAiEngine
import com.example.game.RoyalemateConfig
import com.example.game.RoyalemateRulesEngine
import com.example.game.SecurityViolationLevel
import com.example.game.Square
import com.example.game.TurnAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoyalemateRulesEngineTest {

    @Test
    fun initialFormationAndEconomyMatchSpec() {
        val state = RoyalemateRulesEngine.createInitialState()
        assertEquals(5, state.whiteLiquidity)
        assertEquals(5, state.blackLiquidity)
        assertEquals(900, state.remainingSeconds)
        assertEquals(PieceColor.WHITE, state.turn)

        assertEquals(Piece(PieceType.KING, PieceColor.WHITE), state.board[Square(7, 4)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.WHITE), state.board[Square(6, 3)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.WHITE), state.board[Square(6, 4)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.WHITE), state.board[Square(6, 5)])

        assertEquals(Piece(PieceType.KING, PieceColor.BLACK), state.board[Square(0, 4)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.BLACK), state.board[Square(1, 3)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.BLACK), state.board[Square(1, 4)])
        assertEquals(Piece(PieceType.PAWN, PieceColor.BLACK), state.board[Square(1, 5)])

        assertEquals(4, RoyalemateRulesEngine.getTotalActiveCount(state.board, PieceColor.WHITE))
        assertEquals(4, RoyalemateRulesEngine.getTotalActiveCount(state.board, PieceColor.BLACK))

        val compact = state.board.toCompactString()
        assertEquals(64, compact.length)
        assertEquals(state.board, BoardState.fromCompactString(compact))
    }

    @Test
    fun liquidityQueenPurchaseExampleMatchesSpec() {
        // Prompt example: 10 Liquidity, buy Queen (7) -> 3, after move BOTH gain +1 -> White=4, Black capped at 10
        val base = RoyalemateRulesEngine.createInitialState().copy(
            whiteLiquidity = 10,
            blackLiquidity = 10
        )
        val action = TurnAction(
            purchase = PurchasePlacement(PieceType.QUEEN, Square(7, 3)), // d1
            move = MoveAction(Square(7, 3), Square(7, 2)) // Move purchased Queen immediately d1 -> c1
        )
        val outcome = RoyalemateRulesEngine.validateAndApplyAction(base, action, PieceColor.WHITE)
        assertTrue("Expected accepted Queen purchase & immediate move", outcome is ActionOutcome.Accepted)
        val next = (outcome as ActionOutcome.Accepted).newState
        assertEquals(4, next.whiteLiquidity)
        assertEquals(10, next.blackLiquidity) // Capped at max 10
        assertEquals(Piece(PieceType.QUEEN, PieceColor.WHITE), next.board[Square(7, 2)])
        assertEquals(PieceColor.BLACK, next.turn)
    }

    @Test
    fun purchaseRulesEnforceRank1AndLimitsAndNoKing() {
        val state = RoyalemateRulesEngine.createInitialState().copy(whiteLiquidity = 10)

        // Cannot buy King
        assertNotNull(RoyalemateRulesEngine.validatePurchase(state, PieceColor.WHITE, PieceType.KING, Square(7, 0)))

        // Cannot place outside rank 1 (row 7 for White)
        assertNotNull(RoyalemateRulesEngine.validatePurchase(state, PieceColor.WHITE, PieceType.PAWN, Square(5, 0)))

        // Cannot place on occupied square (e1 has White King)
        assertNotNull(RoyalemateRulesEngine.validatePurchase(state, PieceColor.WHITE, PieceType.BISHOP, Square(7, 4)))

        // Cannot buy Queen with only 6 Liquidity
        val poor = state.copy(whiteLiquidity = 6)
        assertNotNull(RoyalemateRulesEngine.validatePurchase(poor, PieceColor.WHITE, PieceType.QUEEN, Square(7, 0)))
    }

    @Test
    fun pawnPromotionRejectsQueenWhenFourQueensAlreadyActive() {
        val squares = MutableList<Piece?>(64) { null }
        squares[Square(7, 4).toIndex()] = Piece(PieceType.KING, PieceColor.WHITE)
        squares[Square(0, 7).toIndex()] = Piece(PieceType.KING, PieceColor.BLACK)
        // 4 White Queens already active
        squares[Square(5, 0).toIndex()] = Piece(PieceType.QUEEN, PieceColor.WHITE)
        squares[Square(5, 1).toIndex()] = Piece(PieceType.QUEEN, PieceColor.WHITE)
        squares[Square(5, 2).toIndex()] = Piece(PieceType.QUEEN, PieceColor.WHITE)
        squares[Square(5, 3).toIndex()] = Piece(PieceType.QUEEN, PieceColor.WHITE)
        // White pawn ready to promote on a7 -> a8
        squares[Square(1, 0).toIndex()] = Piece(PieceType.PAWN, PieceColor.WHITE)

        val state = RoyalemateRulesEngine.createInitialState().copy(board = BoardState(squares))

        // Queen promotion MUST be rejected
        val rejected = RoyalemateRulesEngine.validateAndApplyAction(
            state,
            TurnAction(null, MoveAction(Square(1, 0), Square(0, 0), PieceType.QUEEN)),
            PieceColor.WHITE
        )
        assertTrue(rejected is ActionOutcome.Rejected)
        assertEquals("PROMOTION_LIMIT_EXCEEDED", (rejected as ActionOutcome.Rejected).violationCode)

        // Alternative promotion to Knight succeeds
        val accepted = RoyalemateRulesEngine.validateAndApplyAction(
            state,
            TurnAction(null, MoveAction(Square(1, 0), Square(0, 0), PieceType.KNIGHT)),
            PieceColor.WHITE
        )
        assertTrue(accepted is ActionOutcome.Accepted)
        assertEquals(Piece(PieceType.KNIGHT, PieceColor.WHITE), (accepted as ActionOutcome.Accepted).newState.board[Square(0, 0)])
    }

    @Test
    fun timerExpirationScoresSurvivingMaterialOnlyNotLiquidity() {
        val squares = MutableList<Piece?>(64) { null }
        squares[Square(7, 4).toIndex()] = Piece(PieceType.KING, PieceColor.WHITE)
        squares[Square(7, 0).toIndex()] = Piece(PieceType.KNIGHT, PieceColor.WHITE) // 5
        squares[Square(0, 4).toIndex()] = Piece(PieceType.KING, PieceColor.BLACK)
        squares[Square(0, 0).toIndex()] = Piece(PieceType.ROOK, PieceColor.BLACK) // 4

        val state = RoyalemateRulesEngine.createInitialState().copy(
            board = BoardState(squares),
            whiteLiquidity = 0, // White has zero Liquidity
            blackLiquidity = 10, // Black has max Liquidity (must NOT count!)
            remainingSeconds = 0
        )

        val resolved = RoyalemateRulesEngine.resolveTimerExpiration(state)
        assertEquals(EndReason.TIMER_SCORE, resolved.endReason)
        assertEquals(MatchWinner.WHITE, resolved.winner) // Knight(5) > Rook(4)!
    }

    @Test
    fun checkmateRespectsRoyalematePurchaseDefenseAndAntiCheatPreventsReplay() {
        // 1. Classic chess mate (Kh8 vs Kg6 + Qh7) is NOT checkmate in Royalemate
        // because Black receives +1 Liquidity after White's move and can buy a Pawn on g8 -> gxh7!
        val defenseSquares = MutableList<Piece?>(64) { null }
        defenseSquares[Square(0, 7).toIndex()] = Piece(PieceType.KING, PieceColor.BLACK) // h8
        defenseSquares[Square(2, 6).toIndex()] = Piece(PieceType.KING, PieceColor.WHITE) // g6
        defenseSquares[Square(2, 7).toIndex()] = Piece(PieceType.QUEEN, PieceColor.WHITE) // h6 -> h7
        val defenseState = RoyalemateRulesEngine.createInitialState().copy(
            board = BoardState(defenseSquares),
            blackLiquidity = 0 // Becomes 1 after White moves!
        )
        val nonMateOutcome = RoyalemateRulesEngine.validateAndApplyAction(
            defenseState,
            TurnAction(null, MoveAction(Square(2, 7), Square(1, 7))),
            PieceColor.WHITE
        )
        assertTrue(nonMateOutcome is ActionOutcome.Accepted)
        val afterQh7 = (nonMateOutcome as ActionOutcome.Accepted).newState
        assertEquals(PieceColor.BLACK, afterQh7.inCheckColor)
        assertEquals(EndReason.NONE, afterQh7.endReason) // NOT mate!

        // Verify Black's +g8 gxh7 rescue works legally
        val rescue = RoyalemateRulesEngine.validateAndApplyAction(
            afterQh7,
            TurnAction(PurchasePlacement(PieceType.PAWN, Square(0, 6)), MoveAction(Square(0, 6), Square(1, 7))),
            PieceColor.BLACK
        )
        assertTrue("Black must be able to rescue with +g8 · gxh7", rescue is ActionOutcome.Accepted)

        // 2. When g8 is already occupied by Black's own Knight, Qh7# IS TRUE CHECKMATE
        val mateSquares = defenseSquares.toMutableList()
        mateSquares[Square(0, 6).toIndex()] = Piece(PieceType.KNIGHT, PieceColor.BLACK) // g8 blocked
        val state = RoyalemateRulesEngine.createInitialState().copy(
            board = BoardState(mateSquares),
            blackLiquidity = 0
        )

        val outcome = RoyalemateRulesEngine.validateAndApplyAction(
            state,
            TurnAction(null, MoveAction(Square(2, 7), Square(1, 7))),
            PieceColor.WHITE
        )
        assertTrue(outcome is ActionOutcome.Accepted)
        val finished = (outcome as ActionOutcome.Accepted).newState
        assertEquals(EndReason.CHECKMATE, finished.endReason)
        assertEquals(MatchWinner.WHITE, finished.winner)

        // Replay / wrong sequence rejected
        val replay = RoyalemateRulesEngine.validateAndApplyAction(
            state,
            TurnAction(null, MoveAction(Square(2, 7), Square(1, 7))),
            PieceColor.WHITE,
            expectedSequenceNumber = 99
        )
        assertTrue(replay is ActionOutcome.Rejected)
        assertEquals("SEQUENCE_MISMATCH", (replay as ActionOutcome.Rejected).violationCode)

        // Proportionate escalation: 1 reject stays CLEAN, 2 = WARNING
        val guard = AntiCheatGuard()
        guard.recordRejected(0, "ERR1", "Minor mistake")
        assertEquals(SecurityViolationLevel.CLEAN, guard.statusLevel)
        guard.recordRejected(0, "ERR2", "Repeated error")
        assertEquals(SecurityViolationLevel.WARNING, guard.statusLevel)
    }

    @Test
    fun allAiDifficultiesReturnValidRoyalemateActions() {
        val state = RoyalemateRulesEngine.createInitialState()
        for (difficulty in AiDifficulty.entries) {
            val action = RoyalemateAiEngine.chooseBestAction(state, PieceColor.WHITE, difficulty)
            assertNotNull("AI $difficulty should return an action", action)
            val outcome = RoyalemateRulesEngine.validateAndApplyAction(state, action!!, PieceColor.WHITE)
            assertTrue("AI $difficulty action must be legal: $outcome", outcome is ActionOutcome.Accepted)
        }
    }
}
