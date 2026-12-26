package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.components.ChessPieceImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UserProfile
import com.example.game.BoardThemeOption
import com.example.game.GameMode
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.RoyalemateConfig
import com.example.game.RoyalemateRulesEngine
import com.example.game.SecurityViolationLevel
import com.example.ui.components.ChessBoardView
import com.example.ui.components.LiquidityBar
import com.example.ui.components.RoyalBackground
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonCheck
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RoyalIndigoBorder
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver
import com.example.viewmodel.GameViewModel

@Composable
fun GameplayScreen(
    gameViewModel: GameViewModel,
    profile: UserProfile,
    onExitToMenu: () -> Unit,
    onPlayAgain: (GameMode) -> Unit
) {
    val ui by gameViewModel.uiState.collectAsStateWithLifecycle()
    val displayState = gameViewModel.getDisplayGameState()
    val boardTheme = enumValues<BoardThemeOption>().firstOrNull { it.name == profile.boardTheme }
        ?: BoardThemeOption.ROYAL_MIDNIGHT

    var showMoveLog by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }

    BackHandler {
        if (!ui.gameState.isFinished) showResignConfirm = true else onExitToMenu()
    }

    val topColor = ui.boardPerspective.opposite()
    val bottomColor = ui.boardPerspective
    val topScore = RoyalemateRulesEngine.getMaterialScore(displayState.board, topColor)
    val bottomScore = RoyalemateRulesEngine.getMaterialScore(displayState.board, bottomColor)
    val topCount = RoyalemateRulesEngine.getTotalActiveCount(displayState.board, topColor)
    val bottomCount = RoyalemateRulesEngine.getTotalActiveCount(displayState.board, bottomColor)
    val topName = if (ui.mode == GameMode.LOCAL) {
        if (topColor == PieceColor.BLACK) "Player 2 (Black)" else "Player 1 (White)"
    } else if (topColor == ui.localPlayerColor) {
        profile.displayName
    } else {
        ui.opponentName
    }
    val bottomName = if (ui.mode == GameMode.LOCAL) {
        if (bottomColor == PieceColor.WHITE) "Player 1 (White)" else "Player 2 (Black)"
    } else if (bottomColor == ui.localPlayerColor) {
        profile.displayName
    } else {
        ui.opponentName
    }

    val minutes = displayState.remainingSeconds / 60
    val seconds = displayState.remainingSeconds % 60
    val timerText = "%02d:%02d".format(minutes, seconds)
    val timerUrgent = displayState.remainingSeconds <= 120

    val activeColor = ui.gameState.turn
    val activeLiquidity = displayState.liquidityOf(activeColor)
    val activeTotal = RoyalemateRulesEngine.getTotalActiveCount(displayState.board, activeColor)

    RoyalBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top Control Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (!ui.gameState.isFinished) showResignConfirm = true else onExitToMenu()
                            },
                            modifier = Modifier.testTag("game_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ChampagneGold)
                        }
                        // Shared 15:00 Match Timer
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (timerUrgent) CrimsonCheck.copy(alpha = 0.24f) else SapphireCard,
                            border = BorderStroke(
                                1.2.dp,
                                if (timerUrgent) CrimsonCheck else BurnishedGold.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = "Shared Match Timer",
                                    tint = if (timerUrgent) CrimsonCheck else ChampagneGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = timerText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (timerUrgent) CrimsonCheck else TextIvory
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { gameViewModel.flipBoardPerspective() }) {
                            Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = "Flip board", tint = TextSilver)
                        }
                        IconButton(
                            onClick = { showMoveLog = true },
                            modifier = Modifier.testTag("game_log_button")
                        ) {
                            Icon(
                                imageVector = if (ui.securityLevel == SecurityViolationLevel.CLEAN) Icons.Rounded.History
                                else Icons.Rounded.Security,
                                contentDescription = "Move log & security",
                                tint = if (ui.securityLevel == SecurityViolationLevel.CLEAN) ChampagneGold else AmberWarning
                            )
                        }
                        IconButton(
                            onClick = { showResignConfirm = true },
                            enabled = !ui.gameState.isFinished,
                            modifier = Modifier.testTag("game_resign_button")
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Resign", tint = CrimsonCheck.copy(alpha = 0.9f))
                        }
                    }
                }

                // Opponent HUD Row
                PlayerHudStrip(
                    name = topName,
                    color = topColor,
                    isActiveTurn = displayState.turn == topColor && !displayState.isFinished,
                    liquidity = displayState.liquidityOf(topColor),
                    materialScore = topScore,
                    activeCount = topCount,
                    inCheck = displayState.inCheckColor == topColor,
                    showGainPulse = ui.liquidityGainPulse
                )

                // Status / Check Alert Banner
                val bannerColor = when {
                    displayState.inCheckColor != null -> CrimsonCheck
                    ui.errorToast != null -> AmberWarning
                    ui.liquidityGainPulse -> LiquidityCyan
                    else -> BurnishedGold
                }
                val bannerText = ui.errorToast
                    ?: if (displayState.inCheckColor != null && !displayState.isFinished) {
                        "⚠ CHECK on ${displayState.inCheckColor.name} King! You must protect your King."
                    } else {
                        ui.statusBanner ?: "${displayState.turn.name}'s Turn"
                    }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bannerColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ui.onlineRoom != null) {
                            Text(
                                text = "#${ui.onlineRoom?.roomCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        } else if (ui.liquidityGainPulse) {
                            Text(
                                text = "+1",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = LiquidityCyan
                            )
                        }
                    }
                }

                // Interactive 8x8 Royalemate Chessboard
                ChessBoardView(
                    state = displayState,
                    perspective = ui.boardPerspective,
                    selectedSquare = ui.selectedSquare,
                    legalTargets = ui.legalTargets,
                    placementTargets = ui.placementTargets,
                    pendingPurchaseType = ui.armedPurchaseType,
                    boardTheme = boardTheme,
                    showHints = profile.showHints,
                    showCoordinates = profile.showCoordinates,
                    enabled = gameViewModel.isLocalPlayersTurn(),
                    onSquareTapped = { sq ->
                        gameViewModel.clearError()
                        gameViewModel.onSquareTapped(sq, profile.autoFlipLocal)
                    }
                )

                // Local / Bottom Player HUD Row
                PlayerHudStrip(
                    name = bottomName,
                    color = bottomColor,
                    isActiveTurn = displayState.turn == bottomColor && !displayState.isFinished,
                    liquidity = displayState.liquidityOf(bottomColor),
                    materialScore = bottomScore,
                    activeCount = bottomCount,
                    inCheck = displayState.inCheckColor == bottomColor,
                    showGainPulse = ui.liquidityGainPulse
                )

                // Piece Purchase Arsenal Bar (Royalemate Core Mechanic!)
                PurchaseArsenalBar(
                    state = displayState,
                    activeColor = activeColor,
                    activeLiquidity = activeLiquidity,
                    activeTotalPieces = activeTotal,
                    armedType = ui.armedPurchaseType,
                    hasPendingPurchase = ui.pendingPurchase != null,
                    interactionEnabled = gameViewModel.isLocalPlayersTurn(),
                    onSelectType = { gameViewModel.onSelectPurchaseType(it) },
                    onUndoPurchase = { gameViewModel.cancelPendingPurchase() }
                )

                // Pending purchase hint strip
                AnimatedVisibility(
                    visible = ui.pendingPurchase != null || ui.armedPurchaseType != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LiquidityCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, LiquidityCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (ui.pendingPurchase != null) {
                                    "Placed ${ui.pendingPurchase?.type?.displayName} on ${ui.pendingPurchase?.square?.toAlgebraic()} · Move any piece to finish turn."
                                } else {
                                    "Tap any glowing empty square on your 1st rank to place ${ui.armedPurchaseType?.displayName}."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextIvory,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = ChampagneGold,
                                modifier = Modifier
                                    .clickable { gameViewModel.cancelPendingPurchase() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Bottom footer: security badge + active rules summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ui.mode.displayName} · Seq #${ui.gameState.sequenceNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = "🛡 ${ui.securityLevel.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ui.securityLevel == SecurityViolationLevel.CLEAN) EmeraldWin else AmberWarning
                    )
                }
            }
        }
    }

    // Promotion Dialog (respecting max 4 Queens & piece limits!)
    ui.promotionPrompt?.let { prompt ->
        val workingBoard = ui.pendingPurchase?.let {
            ui.gameState.board.withPiece(it.square, com.example.game.Piece(it.type, ui.gameState.turn))
        } ?: ui.gameState.board
        PromotionDialog(
            board = workingBoard,
            color = ui.gameState.turn,
            onSelect = { type -> gameViewModel.confirmPromotion(type, profile.autoFlipLocal) },
            onDismiss = { gameViewModel.dismissPromotion() }
        )
    }

    // Match Result Dialog (Checkmate / Timer Score / Stalemate / Resign)
    if (ui.gameState.isFinished) {
        MatchResultDialog(
            ui = ui,
            onExit = onExitToMenu,
            onPlayAgain = { onPlayAgain(ui.mode) }
        )
    }

    // Resign Confirmation Dialog
    if (showResignConfirm) {
        ResignConfirmDialog(
            onConfirm = {
                showResignConfirm = false
                gameViewModel.resignMatch()
            },
            onCancel = { showResignConfirm = false }
        )
    }

    // Move Log & Anti-Cheat Audit Drawer Dialog
    if (showMoveLog) {
        MoveAndSecurityDialog(
            moves = ui.gameState.moveHistory,
            events = ui.securityEvents,
            securityLevel = ui.securityLevel,
            rejectedCount = ui.rejectedAttempts,
            onDismiss = { showMoveLog = false }
        )
    }
}

@Composable
private fun PlayerHudStrip(
    name: String,
    color: PieceColor,
    isActiveTurn: Boolean,
    liquidity: Int,
    materialScore: Int,
    activeCount: Int,
    inCheck: Boolean,
    showGainPulse: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActiveTurn) SapphireElevated else SapphireCard.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (inCheck || isActiveTurn) 1.5.dp else 1.dp,
            color = when {
                inCheck -> CrimsonCheck
                isActiveTurn -> BurnishedGold
                else -> RoyalIndigoBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (color == PieceColor.WHITE) BurnishedGold.copy(alpha = 0.16f)
                            else Color(0xFF0E1528)
                        )
                        .border(
                            1.dp,
                            if (color == PieceColor.WHITE) BurnishedGold.copy(alpha = 0.42f)
                            else Color(0xFF94A3B8).copy(alpha = 0.35f),
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ChessPieceImage(
                        type = PieceType.KING,
                        color = color,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (inCheck) {
                            Text(
                                text = "CHECK",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonCheck
                            )
                        }
                    }
                    Text(
                        text = "Score $materialScore · $activeCount/16 pcs",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSilver
                    )
                }
            }

            LiquidityBar(
                amount = liquidity,
                compact = true,
                modifier = Modifier
            )
        }
    }
}

@Composable
private fun PurchaseArsenalBar(
    state: com.example.game.GameState,
    activeColor: PieceColor,
    activeLiquidity: Int,
    activeTotalPieces: Int,
    armedType: PieceType?,
    hasPendingPurchase: Boolean,
    interactionEnabled: Boolean,
    onSelectType: (PieceType) -> Unit,
    onUndoPurchase: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SapphireCard.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = LiquidityCyan, modifier = Modifier.size(14.dp))
                    Text(
                        text = "BUY PIECE ($activeLiquidity/${RoyalemateConfig.MAX_LIQUIDITY})",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                        color = ChampagneGold
                    )
                }
                if (hasPendingPurchase) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onUndoPurchase)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo purchase", tint = AmberWarning, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Undo Buy", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                    }
                } else {
                    Text(
                        text = "Optional · Max 1/turn",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PieceType.PURCHASABLE_ORDER.forEach { type ->
                    val cost = type.cost ?: 0
                    val owned = RoyalemateRulesEngine.getActiveCount(state.board, activeColor, type)
                    val atLimit = owned >= type.maxLimit || activeTotalPieces >= RoyalemateConfig.MAX_ACTIVE_PIECES_PER_PLAYER
                    val affordable = activeLiquidity >= cost && !atLimit && !hasPendingPurchase
                    val selected = armedType == type

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = interactionEnabled) { onSelectType(type) }
                            .testTag("buy_${type.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            selected -> LiquidityCyan.copy(alpha = 0.25f)
                            affordable -> SapphireElevated
                            else -> ObsidianNight.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.8.dp else 1.dp,
                            color = when {
                                selected -> LiquidityCyan
                                affordable -> BurnishedGold.copy(alpha = 0.45f)
                                else -> RoyalIndigoBorder.copy(alpha = 0.4f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            ChessPieceImage(
                                type = type,
                                color = activeColor,
                                contentDescription = type.displayName,
                                alpha = if (affordable || selected) 1f else 0.36f,
                                grayscale = !affordable && !selected,
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = "${cost}L",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (affordable || selected) LiquidityCyan else TextMuted,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "$owned/${type.maxLimit}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (atLimit) CrimsonCheck else TextSilver.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        }
    }
}
