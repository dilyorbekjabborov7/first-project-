package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRoom
import com.example.data.RoyalemateRepository
import com.example.data.UserProfile
import com.example.data.unwrapFirestoreMessage
import com.example.game.ActionOutcome
import com.example.game.AntiCheatGuard
import com.example.game.BoardState
import com.example.game.EndReason
import com.example.game.GameMode
import com.example.game.GameState
import com.example.game.MatchWinner
import com.example.game.MoveAction
import com.example.game.Piece
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.PurchasePlacement
import com.example.game.RoyalemateAiEngine
import com.example.game.RoyalemateConfig
import com.example.game.RoyalemateRulesEngine
import com.example.game.SecurityEvent
import com.example.game.SecurityViolationLevel
import com.example.game.Square
import com.example.game.TurnAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PromotionPrompt(
    val from: Square,
    val to: Square,
    val availableTypes: List<PieceType>
)

data class GameplayUiState(
    val mode: GameMode = GameMode.AI_BEGINNER,
    val gameState: GameState = RoyalemateRulesEngine.createInitialState(),
    val localPlayerColor: PieceColor = PieceColor.WHITE,
    val boardPerspective: PieceColor = PieceColor.WHITE,
    val opponentName: String = "Royal Bot",
    val opponentId: String? = null,
    val opponentRating: Int = 1200,
    val onlineRoom: MatchRoom? = null,
    val armedPurchaseType: PieceType? = null,
    val pendingPurchase: PurchasePlacement? = null,
    val selectedSquare: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val placementTargets: Set<Square> = emptySet(),
    val promotionPrompt: PromotionPrompt? = null,
    val statusBanner: String? = null,
    val errorToast: String? = null,
    val aiThinking: Boolean = false,
    val liquidityGainPulse: Boolean = false,
    val securityLevel: SecurityViolationLevel = SecurityViolationLevel.CLEAN,
    val securityEvents: List<SecurityEvent> = emptyList(),
    val rejectedAttempts: Int = 0,
    val ratingDeltaResult: Int? = null,
    val matchRecorded: Boolean = false
)

/**
 * Manages an active Royalemate match across AI (4 levels), Local Duel,
 * Online PvP, Private Rooms, Ranked Arena, and Tournament games.
 */
class GameViewModel(
    private val appViewModel: RoyalemateAppViewModel,
    private val repository: RoyalemateRepository
) : ViewModel() {

    private val antiCheat = AntiCheatGuard()
    private val _uiState = MutableStateFlow(GameplayUiState())
    val uiState: StateFlow<GameplayUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var aiJob: Job? = null
    private var roomSyncJob: Job? = null

    fun startOfflineMatch(mode: GameMode, autoFlipLocal: Boolean) {
        stopAllJobs()
        antiCheat.reset()
        val initial = RoyalemateRulesEngine.createInitialState()
        val opponentLabel = when (mode) {
            GameMode.AI_BEGINNER -> "Squire Bot (Beginner)"
            GameMode.AI_INTERMEDIATE -> "Knight Bot (Intermediate)"
            GameMode.AI_ADVANCED -> "Bishop Bot (Advanced)"
            GameMode.AI_EXPERT -> "Monarch Bot (Expert)"
            GameMode.LOCAL -> "Player 2 (Black)"
            else -> "Opponent"
        }
        val opponentElo = when (mode) {
            GameMode.AI_BEGINNER -> 900
            GameMode.AI_INTERMEDIATE -> 1200
            GameMode.AI_ADVANCED -> 1550
            GameMode.AI_EXPERT -> 1950
            else -> 1200
        }
        _uiState.value = GameplayUiState(
            mode = mode,
            gameState = initial,
            localPlayerColor = PieceColor.WHITE,
            boardPerspective = PieceColor.WHITE,
            opponentName = opponentLabel,
            opponentRating = opponentElo,
            statusBanner = if (mode == GameMode.LOCAL && autoFlipLocal) {
                "White to move · 5 Liquidity ready"
            } else {
                "Your turn · Buy a piece or move"
            }
        )
        startSharedMatchTimer()
    }

    fun startOnlineMatch(room: MatchRoom) {
        stopAllJobs()
        antiCheat.reset()
        val myUid = appViewModel.currentUserId
        val myColor = if (room.whiteUserId == myUid) PieceColor.WHITE else PieceColor.BLACK
        val opponentName = if (myColor == PieceColor.WHITE) {
            room.blackDisplayName.ifBlank { "Waiting..." }
        } else {
            room.whiteDisplayName
        }
        val opponentId = if (myColor == PieceColor.WHITE) room.blackUserId.ifBlank { null } else room.whiteUserId
        val opponentRating = if (myColor == PieceColor.WHITE) room.blackRating.toInt() else room.whiteRating.toInt()
        val mode = when (room.mode) {
            "RANKED" -> GameMode.RANKED
            "PRIVATE" -> GameMode.PVP_PRIVATE
            "TOURNAMENT" -> GameMode.TOURNAMENT
            else -> GameMode.PVP_QUICK
        }
        val initial = roomToGameState(room)
        _uiState.value = GameplayUiState(
            mode = mode,
            gameState = initial,
            localPlayerColor = myColor,
            boardPerspective = myColor,
            opponentName = opponentName,
            opponentId = opponentId,
            opponentRating = opponentRating,
            onlineRoom = room,
            statusBanner = if (room.status == "WAITING") "Waiting for opponent..."
            else if (initial.turn == myColor) "Your turn"
            else "Opponent's turn"
        )
        startSharedMatchTimer()

        roomSyncJob = viewModelScope.launch {
            repository.observeRoom(room.id).collect { updated ->
                if (updated == null) return@collect
                val current = _uiState.value
                val localSeq = current.gameState.sequenceNumber
                val remoteSeq = updated.sequenceNumber.toInt()

                val newOppName = if (myColor == PieceColor.WHITE) {
                    updated.blackDisplayName.ifBlank { "Waiting..." }
                } else {
                    updated.whiteDisplayName
                }
                val newOppRating = if (myColor == PieceColor.WHITE) updated.blackRating.toInt() else updated.whiteRating.toInt()

                // Apply remote update if newer sequence or room transitioned status
                if (remoteSeq > localSeq || updated.status != current.onlineRoom?.status) {
                    val syncedState = roomToGameState(updated, current.gameState.moveHistory)
                    _uiState.update {
                        it.copy(
                            onlineRoom = updated,
                            opponentName = newOppName,
                            opponentRating = newOppRating,
                            gameState = syncedState,
                            selectedSquare = null,
                            legalTargets = emptySet(),
                            armedPurchaseType = null,
                            pendingPurchase = null,
                            placementTargets = emptySet(),
                            statusBanner = when {
                                syncedState.isFinished -> syncedState.endReason.label
                                syncedState.inCheckColor == myColor -> "CHECK! Protect your King!"
                                syncedState.turn == myColor -> "Your turn"
                                else -> "$newOppName is thinking..."
                            }
                        )
                    }
                    if (syncedState.isFinished) {
                        recordIfNeeded(syncedState)
                    }
                } else {
                    _uiState.update {
                        it.copy(onlineRoom = updated, opponentName = newOppName, opponentRating = newOppRating)
                    }
                }
            }
        }
    }

    private fun roomToGameState(
        room: MatchRoom,
        existingHistory: List<com.example.game.MoveRecord> = emptyList()
    ): GameState {
        val board = try {
            BoardState.fromCompactString(room.boardCompact)
        } catch (_: Exception) {
            RoyalemateRulesEngine.createInitialBoard()
        }
        val turn = enumValues<PieceColor>().firstOrNull { it.name == room.turn } ?: PieceColor.WHITE
        val winner = enumValues<MatchWinner>().firstOrNull { it.name == room.winnerColor } ?: MatchWinner.NONE
        val endReason = enumValues<EndReason>().firstOrNull { it.name == room.endReason } ?: EndReason.NONE
        val checkColor = when {
            RoyalemateRulesEngine.isKingInCheck(board, PieceColor.WHITE) -> PieceColor.WHITE
            RoyalemateRulesEngine.isKingInCheck(board, PieceColor.BLACK) -> PieceColor.BLACK
            else -> null
        }
        return GameState(
            board = board,
            turn = turn,
            whiteLiquidity = room.whiteLiquidity.toInt().coerceIn(0, RoyalemateConfig.MAX_LIQUIDITY),
            blackLiquidity = room.blackLiquidity.toInt().coerceIn(0, RoyalemateConfig.MAX_LIQUIDITY),
            remainingSeconds = room.remainingSeconds.toInt().coerceIn(0, RoyalemateConfig.MATCH_DURATION_SECONDS),
            sequenceNumber = room.sequenceNumber.toInt(),
            winner = winner,
            endReason = endReason,
            inCheckColor = checkColor,
            lastNotation = room.lastMoveNotation,
            moveHistory = existingHistory
        )
    }

    private fun startSharedMatchTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val ui = _uiState.value
                val room = ui.onlineRoom
                if (ui.mode.isOnline && room != null && room.status != "ACTIVE") continue
                if (ui.gameState.isFinished) break

                val nextSeconds = (ui.gameState.remainingSeconds - 1).coerceAtLeast(0)
                if (nextSeconds == 0) {
                    val finished = RoyalemateRulesEngine.resolveTimerExpiration(ui.gameState)
                    _uiState.update {
                        it.copy(
                            gameState = finished,
                            armedPurchaseType = null,
                            pendingPurchase = null,
                            placementTargets = emptySet(),
                            selectedSquare = null,
                            legalTargets = emptySet(),
                            statusBanner = "Time expired! Endgame piece value calculated."
                        )
                    }
                    if (ui.mode.isOnline && room != null && ui.localPlayerColor == PieceColor.WHITE) {
                        repository.commitOnlineMove(room, finished, "FINISH")
                    }
                    recordIfNeeded(finished)
                    break
                } else {
                    _uiState.update { it.copy(gameState = it.gameState.copy(remainingSeconds = nextSeconds)) }
                }
            }
        }
    }

    fun isLocalPlayersTurn(): Boolean {
        val ui = _uiState.value
        if (ui.gameState.isFinished || ui.aiThinking) return false
        if (ui.mode == GameMode.LOCAL) return true
        if (ui.mode.isOnline) {
            return ui.onlineRoom?.status == "ACTIVE" && ui.gameState.turn == ui.localPlayerColor
        }
        return ui.gameState.turn == PieceColor.WHITE
    }

    /**
     * Step 1 of optional purchasing: arm a piece type to highlight empty squares on rank 1.
     */
    fun onSelectPurchaseType(type: PieceType) {
        val ui = _uiState.value
        if (!isLocalPlayersTurn()) return
        if (ui.pendingPurchase != null) {
            showError("Only 1 piece can be purchased per turn. Move or undo first.")
            antiCheat.recordRejected(ui.gameState.sequenceNumber, "MULTI_PURCHASE_BLOCKED", "Max 1 purchase per turn")
            syncSecuritySnapshot()
            return
        }
        if (ui.armedPurchaseType == type) {
            _uiState.update { it.copy(armedPurchaseType = null, placementTargets = emptySet()) }
            return
        }
        val activeColor = ui.gameState.turn
        val err = RoyalemateRulesEngine.validatePurchase(ui.gameState, activeColor, type, null)
        if (err != null) {
            showError(err)
            antiCheat.recordRejected(ui.gameState.sequenceNumber, "PURCHASE_REJECTED", err)
            syncSecuritySnapshot()
            return
        }
        val validSquares = RoyalemateRulesEngine.getValidPlacementSquares(ui.gameState.board, activeColor).toSet()
        _uiState.update {
            it.copy(
                armedPurchaseType = type,
                placementTargets = validSquares,
                selectedSquare = null,
                legalTargets = emptySet(),
                statusBanner = "Tap a glowing rank-1 square to place your ${type.displayName}"
            )
        }
    }

    fun cancelPendingPurchase() {
        _uiState.update {
            it.copy(
                armedPurchaseType = null,
                pendingPurchase = null,
                placementTargets = emptySet(),
                selectedSquare = null,
                legalTargets = emptySet(),
                statusBanner = "Purchase cancelled · Choose a piece or move"
            )
        }
    }

    fun flipBoardPerspective() {
        _uiState.update { it.copy(boardPerspective = it.boardPerspective.opposite()) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorToast = null) }
    }

    fun onSquareTapped(square: Square, autoFlipLocal: Boolean) {
        val ui = _uiState.value
        if (!isLocalPlayersTurn()) return

        val state = ui.gameState
        val activeColor = state.turn
        val armed = ui.armedPurchaseType

        // Case A: Placing an armed purchase onto an empty rank-1 square
        if (armed != null) {
            if (square in ui.placementTargets) {
                val err = RoyalemateRulesEngine.validatePurchase(state, activeColor, armed, square)
                if (err != null) {
                    showError(err)
                    antiCheat.recordRejected(state.sequenceNumber, "PLACEMENT_REJECTED", err)
                    syncSecuritySnapshot()
                    return
                }
                val previewBoard = state.board.withPiece(square, Piece(armed, activeColor))
                val targets = RoyalemateRulesEngine.getLegalTargetsFrom(previewBoard, square).toSet()
                _uiState.update {
                    it.copy(
                        armedPurchaseType = null,
                        placementTargets = emptySet(),
                        pendingPurchase = PurchasePlacement(armed, square),
                        selectedSquare = if (targets.isNotEmpty()) square else null,
                        legalTargets = targets,
                        statusBanner = "${armed.displayName} placed on ${square.toAlgebraic()} · Now move any piece"
                    )
                }
                return
            } else {
                // Tapped elsewhere — disarm purchase and allow normal selection
                _uiState.update { it.copy(armedPurchaseType = null, placementTargets = emptySet()) }
            }
        }

        // Compute working board (includes pending un-committed purchase if placed this turn)
        val pending = ui.pendingPurchase
        val workingBoard = if (pending != null) {
            state.board.withPiece(pending.square, Piece(pending.type, activeColor))
        } else {
            state.board
        }

        // Case B: Already selected a piece -> try moving it
        val selected = ui.selectedSquare
        if (selected != null && square in ui.legalTargets) {
            val movingPiece = workingBoard[selected]
            if (movingPiece != null && RoyalemateRulesEngine.isPromotionSquare(activeColor, movingPiece.type, square)) {
                val available = RoyalemateRulesEngine.getAvailablePromotionTypes(workingBoard, activeColor)
                _uiState.update {
                    it.copy(promotionPrompt = PromotionPrompt(selected, square, available))
                }
                return
            }
            commitTurn(
                action = TurnAction(pending, MoveAction(selected, square)),
                autoFlipLocal = autoFlipLocal
            )
            return
        }

        // Case C: Select a piece belonging to the active player
        val tappedPiece = workingBoard[square]
        if (tappedPiece != null && tappedPiece.color == activeColor) {
            val legal = RoyalemateRulesEngine.getLegalTargetsFrom(workingBoard, square).toSet()
            _uiState.update {
                it.copy(
                    selectedSquare = square,
                    legalTargets = legal,
                    statusBanner = if (legal.isEmpty()) {
                        if (state.inCheckColor == activeColor) "King in CHECK — pick a piece that defends or escapes!"
                        else "No legal moves for ${tappedPiece.type.displayName}."
                    } else {
                        "${tappedPiece.type.displayName} on ${square.toAlgebraic()} selected"
                    }
                )
            }
        } else {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    fun confirmPromotion(chosenType: PieceType, autoFlipLocal: Boolean) {
        val ui = _uiState.value
        val prompt = ui.promotionPrompt ?: return
        _uiState.update { it.copy(promotionPrompt = null) }
        commitTurn(
            action = TurnAction(ui.pendingPurchase, MoveAction(prompt.from, prompt.to, chosenType)),
            autoFlipLocal = autoFlipLocal
        )
    }

    fun dismissPromotion() {
        _uiState.update { it.copy(promotionPrompt = null) }
    }

    private fun commitTurn(action: TurnAction, autoFlipLocal: Boolean) {
        val ui = _uiState.value
        val activeColor = ui.gameState.turn
        val outcome = RoyalemateRulesEngine.validateAndApplyAction(
            state = ui.gameState,
            action = action,
            actorColor = activeColor,
            expectedSequenceNumber = ui.gameState.sequenceNumber
        )

        when (outcome) {
            is ActionOutcome.Rejected -> {
                antiCheat.recordRejected(ui.gameState.sequenceNumber, outcome.violationCode, outcome.reason)
                showError(outcome.reason)
                syncSecuritySnapshot()
            }

            is ActionOutcome.Accepted -> {
                val next = outcome.newState
                antiCheat.recordValid(next.sequenceNumber, outcome.record.notation)
                val nextPerspective = if (ui.mode == GameMode.LOCAL && autoFlipLocal && !next.isFinished) {
                    next.turn
                } else {
                    ui.boardPerspective
                }
                _uiState.update {
                    it.copy(
                        gameState = next,
                        boardPerspective = nextPerspective,
                        selectedSquare = null,
                        legalTargets = emptySet(),
                        armedPurchaseType = null,
                        pendingPurchase = null,
                        placementTargets = emptySet(),
                        promotionPrompt = null,
                        liquidityGainPulse = true,
                        securityLevel = antiCheat.statusLevel,
                        securityEvents = antiCheat.auditLog,
                        rejectedAttempts = antiCheat.rejectedAttempts,
                        statusBanner = when {
                            next.endReason == EndReason.CHECKMATE -> "CHECKMATE! ${activeColor.name} wins!"
                            next.endReason == EndReason.STALEMATE -> "Stalemate Draw"
                            next.inCheckColor != null -> "CHECK on ${next.inCheckColor.name}'s King!"
                            else -> "+1 Liquidity to both players"
                        }
                    )
                }

                // Clear Liquidity pulse animation flag quickly
                viewModelScope.launch {
                    delay(850L)
                    _uiState.update { it.copy(liquidityGainPulse = false) }
                }

                val room = ui.onlineRoom
                if (ui.mode.isOnline && room != null) {
                    val eventType = if (action.purchase != null) "PURCHASE_MOVE" else "MOVE"
                    viewModelScope.launch {
                        repository.commitOnlineMove(room, next, eventType).onFailure {
                            showError(it.unwrapFirestoreMessage("Move sync failed."))
                        }
                    }
                }

                if (next.isFinished) {
                    recordIfNeeded(next)
                } else if (ui.mode.isAi && next.turn == PieceColor.BLACK) {
                    triggerAiTurn()
                }
            }
        }
    }

    private fun triggerAiTurn() {
        val difficulty = _uiState.value.mode.aiDifficulty() ?: return
        aiJob?.cancel()
        _uiState.update { it.copy(aiThinking = true, statusBanner = "${it.opponentName} is thinking...") }

        aiJob = viewModelScope.launch {
            val snapshot = _uiState.value.gameState
            val chosen = withContext(Dispatchers.Default) {
                delay(420L)
                RoyalemateAiEngine.chooseBestAction(snapshot, PieceColor.BLACK, difficulty)
            }
            _uiState.update { it.copy(aiThinking = false) }
            if (chosen != null) {
                commitTurn(chosen, autoFlipLocal = false)
            } else {
                // Fallback safety if AI finds no legal action
                val ended = if (RoyalemateRulesEngine.isKingInCheck(snapshot.board, PieceColor.BLACK)) {
                    snapshot.copy(winner = MatchWinner.WHITE, endReason = EndReason.CHECKMATE)
                } else {
                    snapshot.copy(winner = MatchWinner.DRAW, endReason = EndReason.STALEMATE)
                }
                _uiState.update { it.copy(gameState = ended) }
                recordIfNeeded(ended)
            }
        }
    }

    fun resignMatch() {
        val ui = _uiState.value
        if (ui.gameState.isFinished) return
        val resigningColor = if (ui.mode == GameMode.LOCAL) ui.gameState.turn else ui.localPlayerColor
        val ended = RoyalemateRulesEngine.resign(ui.gameState, resigningColor)
        _uiState.update {
            it.copy(
                gameState = ended,
                armedPurchaseType = null,
                pendingPurchase = null,
                placementTargets = emptySet(),
                selectedSquare = null,
                legalTargets = emptySet(),
                statusBanner = "${resigningColor.name} resigned"
            )
        }
        val room = ui.onlineRoom
        if (ui.mode.isOnline && room != null) {
            viewModelScope.launch {
                repository.commitOnlineMove(room, ended, "RESIGN")
            }
        }
        recordIfNeeded(ended)
    }

    private fun recordIfNeeded(finished: GameState) {
        val ui = _uiState.value
        if (ui.matchRecorded || !finished.isFinished) return
        _uiState.update { it.copy(matchRecorded = true) }

        val myColor = ui.localPlayerColor
        val resultString = when (finished.winner) {
            MatchWinner.DRAW -> "DRAW"
            MatchWinner.WHITE -> if (myColor == PieceColor.WHITE) "WIN" else "LOSS"
            MatchWinner.BLACK -> if (myColor == PieceColor.BLACK) "WIN" else "LOSS"
            MatchWinner.NONE -> return
        }
        val playerScore = RoyalemateRulesEngine.getMaterialScore(finished.board, myColor)
        val oppScore = RoyalemateRulesEngine.getMaterialScore(finished.board, myColor.opposite())
        val elapsed = (RoyalemateConfig.MATCH_DURATION_SECONDS - finished.remainingSeconds).coerceIn(0, 900)

        appViewModel.recordMatchResult(
            opponentName = ui.opponentName,
            opponentId = ui.opponentId,
            opponentRating = ui.opponentRating,
            mode = ui.mode,
            result = resultString,
            endReason = finished.endReason,
            playerScore = playerScore,
            opponentScore = oppScore,
            turns = finished.sequenceNumber,
            durationSeconds = elapsed
        ) { delta ->
            _uiState.update { it.copy(ratingDeltaResult = delta) }
        }
    }

    /**
     * Convenience helper for rendering the board with a pending un-committed rank-1 purchase
     * visible immediately so players see their piece on the board before moving.
     */
    fun getDisplayGameState(): GameState {
        val ui = _uiState.value
        val pending = ui.pendingPurchase ?: return ui.gameState
        val activeColor = ui.gameState.turn
        val cost = pending.type.cost ?: 0
        val previewBoard = ui.gameState.board.withPiece(pending.square, Piece(pending.type, activeColor))
        val previewLiq = (ui.gameState.liquidityOf(activeColor) - cost).coerceAtLeast(0)
        return ui.gameState.copy(
            board = previewBoard,
            lastPurchasedSquare = pending.square
        ).withLiquidity(activeColor, previewLiq)
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(errorToast = message) }
    }

    private fun syncSecuritySnapshot() {
        _uiState.update {
            it.copy(
                securityLevel = antiCheat.statusLevel,
                securityEvents = antiCheat.auditLog,
                rejectedAttempts = antiCheat.rejectedAttempts
            )
        }
    }

    private fun stopAllJobs() {
        timerJob?.cancel()
        aiJob?.cancel()
        roomSyncJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopAllJobs()
    }
}
