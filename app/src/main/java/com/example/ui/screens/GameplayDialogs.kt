package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.game.BoardState
import com.example.game.EndReason
import com.example.game.MatchWinner
import com.example.game.MoveRecord
import com.example.game.PieceColor
import com.example.game.PieceType
import com.example.game.RoyalemateRulesEngine
import com.example.game.SecurityEvent
import com.example.game.SecurityViolationLevel
import com.example.ui.components.ChessPieceImage
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonCheck
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver
import com.example.viewmodel.GameplayUiState

@Composable
fun PromotionDialog(
    board: BoardState,
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SapphireCard,
            border = BorderStroke(1.5.dp, BurnishedGold)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pawn Promotion",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampagneGold
                )
                Text(
                    text = "Piece limits are enforced strictly (max 4 active Queens).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSilver,
                    textAlign = TextAlign.Center
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PieceType.PROMOTION_ORDER.forEach { type ->
                        val active = RoyalemateRulesEngine.getActiveCount(board, color, type)
                        val allowed = active < type.maxLimit
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = allowed) { onSelect(type) }
                                .testTag("promote_${type.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (allowed) SapphireElevated else ObsidianNight.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (allowed) BurnishedGold.copy(alpha = 0.5f) else CrimsonCheck.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ChessPieceImage(
                                        type = type,
                                        color = color,
                                        contentDescription = null,
                                        alpha = if (allowed) 1f else 0.35f,
                                        grayscale = !allowed,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = type.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (allowed) TextIvory else TextMuted
                                        )
                                        Text(
                                            text = "Active: $active/${type.maxLimit} · Value ${type.endgameValue}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (allowed) TextSilver else CrimsonCheck
                                        )
                                    }
                                }
                                Text(
                                    text = if (allowed) "Select" else "MAX",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (allowed) EmeraldWin else CrimsonCheck
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSilver)
                }
            }
        }
    }
}

@Composable
fun MatchResultDialog(
    ui: GameplayUiState,
    onExit: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val state = ui.gameState
    val whiteScore = RoyalemateRulesEngine.getMaterialScore(state.board, PieceColor.WHITE)
    val blackScore = RoyalemateRulesEngine.getMaterialScore(state.board, PieceColor.BLACK)

    val title = when (state.winner) {
        MatchWinner.DRAW -> "ROYAL DRAW"
        MatchWinner.WHITE -> if (ui.localPlayerColor == PieceColor.WHITE) "VICTORY!" else "DEFEAT"
        MatchWinner.BLACK -> if (ui.localPlayerColor == PieceColor.BLACK) "VICTORY!" else "DEFEAT"
        MatchWinner.NONE -> "MATCH ENDED"
    }
    val accent = when (state.winner) {
        MatchWinner.DRAW -> LiquidityCyan
        MatchWinner.WHITE -> if (ui.localPlayerColor == PieceColor.WHITE) ChampagneGold else CrimsonCheck
        MatchWinner.BLACK -> if (ui.localPlayerColor == PieceColor.BLACK) ChampagneGold else CrimsonCheck
        MatchWinner.NONE -> ChampagneGold
    }

    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SapphireCard,
            border = BorderStroke(2.dp, accent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.winner == MatchWinner.DRAW) {
                    Icon(
                        imageVector = Icons.Rounded.Balance,
                        contentDescription = "Draw",
                        tint = accent,
                        modifier = Modifier.size(48.dp)
                    )
                } else {
                    ChessPieceImage(
                        type = PieceType.QUEEN,
                        color = if (state.winner == MatchWinner.BLACK) PieceColor.BLACK else PieceColor.WHITE,
                        contentDescription = null,
                        modifier = Modifier.size(58.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = accent
                )
                Text(
                    text = state.endReason.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextIvory
                )

                // Remaining Piece Value Breakdown (Endgame Scoring Rule)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SapphireElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (state.endReason == EndReason.TIMER_SCORE) {
                                "Endgame Piece Value (Liquidity Excluded)"
                            } else {
                                "Final Material Balance"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSilver,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ScoreColumn("WHITE", whiteScore)
                            Text("vs", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                            ScoreColumn("BLACK", blackScore)
                        }
                    }
                }

                val delta = ui.ratingDeltaResult
                if (delta != null && ui.mode.isRanked) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (delta >= 0) EmeraldWin.copy(alpha = 0.16f) else CrimsonCheck.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Ranked Elo: ${if (delta >= 0) "+$delta" else "$delta"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (delta >= 0) EmeraldWin else CrimsonCheck,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = "Turns played: ${state.sequenceNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSilver
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_menu_button")
                    ) {
                        Text("Menu", color = TextIvory)
                    }
                    if (!ui.mode.isOnline) {
                        GoldPrimaryButton(
                            text = "Rematch",
                            onClick = onPlayAgain,
                            modifier = Modifier.weight(1f),
                            testTag = "result_rematch_button"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreColumn(label: String, score: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSilver)
        Text(
            text = "$score pts",
            style = MaterialTheme.typography.headlineMedium,
            color = ChampagneGold
        )
    }
}

@Composable
fun ResignConfirmDialog(
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = SapphireCard,
        title = { Text("Resign Match?", color = ChampagneGold, style = MaterialTheme.typography.headlineMedium) },
        text = { Text("Resigning immediately ends this match and awards the win to your opponent.", color = TextSilver) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_resign_button")) {
                Text("Resign", color = CrimsonCheck, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Keep Playing", color = ChampagneGold)
            }
        }
    )
}

@Composable
fun MoveAndSecurityDialog(
    moves: List<MoveRecord>,
    events: List<SecurityEvent>,
    securityLevel: SecurityViolationLevel,
    rejectedCount: Int,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SapphireCard,
            border = BorderStroke(1.2.dp, BurnishedGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text("Match Log & Security", style = MaterialTheme.typography.headlineMedium, color = ChampagneGold)
                Spacer(Modifier.height(8.dp))
                TabRow(
                    selectedTabIndex = tab,
                    containerColor = SapphireElevated,
                    contentColor = ChampagneGold
                ) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Moves (${moves.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Integrity") })
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (tab == 0) {
                        if (moves.isEmpty()) {
                            Text("No moves played yet.", color = TextSilver, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            moves.forEach { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SapphireElevated, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("#${m.sequenceNumber} ${m.color.name}", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                    Text(m.notation, color = TextIvory, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Status: ${securityLevel.label} · Blocked attempts: $rejectedCount",
                            color = if (securityLevel == SecurityViolationLevel.CLEAN) EmeraldWin else AmberWarning,
                            style = MaterialTheme.typography.labelLarge
                        )
                        events.reversed().forEach { ev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (ev.valid) SapphireElevated else CrimsonCheck.copy(alpha = 0.14f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ev.actionSummary, color = TextIvory, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (ev.valid) "OK" else "REJECT",
                                    color = if (ev.valid) EmeraldWin else CrimsonCheck,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                GoldPrimaryButton(text = "Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
