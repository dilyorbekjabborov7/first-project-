package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.example.ui.components.ChessPieceImage
import com.example.ui.components.rankTierPieceType
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.BoardThemeOption
import com.example.game.RankTier
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RoyalCard
import com.example.ui.components.SectionHeader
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
import com.example.ui.theme.palette
import com.example.viewmodel.RoyalemateAppViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileScreen(
    appViewModel: RoyalemateAppViewModel,
    profile: UserProfile,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    val tier = RankTier.forRating(profile.rating.toInt())
    val nextTier = RankTier.entries.firstOrNull { it.minRating > profile.rating }
    val totalGames = (profile.wins + profile.losses + profile.draws).coerceAtLeast(0L)
    val winRate = if (totalGames > 0) (profile.wins * 100 / totalGames).toInt() else 0
    val seasonProgress = (profile.seasonPoints % 200L).toFloat() / 200f

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(title = "Player Profile", subtitle = "Think Strategically. Rule Royally.")

            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(BurnishedGold.copy(alpha = 0.2f))
                            .border(2.dp, BurnishedGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ChessPieceImage(
                            type = rankTierPieceType(tier),
                            color = com.example.game.PieceColor.WHITE,
                            contentDescription = tier.displayName,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profile.displayName, style = MaterialTheme.typography.headlineMedium, color = TextIvory)
                        IconButton(
                            onClick = { editingName = true },
                            modifier = Modifier.testTag("profile_edit_name_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit display name", tint = BurnishedGold, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = "${tier.displayName} Tier · ${profile.rating} Elo",
                        style = MaterialTheme.typography.titleMedium,
                        color = BurnishedGold
                    )
                    if (nextTier != null) {
                        Text(
                            text = "${(nextTier.minRating - profile.rating).coerceAtLeast(0)} Elo to ${nextTier.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSilver
                        )
                    }
                }
            }

            // Stats Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard("Wins", "${profile.wins}", EmeraldWin, Modifier.weight(1f))
                StatCard("Losses", "${profile.losses}", CrimsonCheck, Modifier.weight(1f))
                StatCard("Draws", "${profile.draws}", LiquidityCyan, Modifier.weight(1f))
                StatCard("Win %", "$winRate%", ChampagneGold, Modifier.weight(1f))
            }

            // Seasonal Progress Card
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Season 1 Progression", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                        Text("${profile.seasonPoints} SP", style = MaterialTheme.typography.labelLarge, color = LiquidityCyan)
                    }
                    LinearProgressIndicator(
                        progress = { seasonProgress },
                        color = BurnishedGold,
                        trackColor = SapphireElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Text(
                        text = "${200 - (profile.seasonPoints % 200)} SP to next royal milestone",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSilver
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoldPrimaryButton(
                    text = "Match History",
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f),
                    testTag = "profile_history_button"
                )
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("profile_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f))
                ) {
                    Text("Settings", color = ChampagneGold)
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CrimsonCheck.copy(alpha = 0.5f))
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = CrimsonCheck, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", color = CrimsonCheck)
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (editingName) {
        var newName by remember { mutableStateOf(profile.displayName) }
        AlertDialog(
            onDismissRequest = { editingName = false },
            containerColor = SapphireCard,
            title = { Text("Edit Display Name", color = ChampagneGold, style = MaterialTheme.typography.headlineMedium) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 30) newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BurnishedGold,
                        unfocusedBorderColor = RoyalIndigoBorder,
                        focusedTextColor = TextIvory,
                        unfocusedTextColor = TextIvory
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingName = false
                        appViewModel.updateDisplayName(newName)
                    },
                    enabled = newName.trim().length >= 2
                ) { Text("Save", color = ChampagneGold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingName = false }) { Text("Cancel", color = TextSilver) }
            }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SapphireCard,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSilver)
        }
    }
}

@Composable
fun MatchHistoryScreen(
    appViewModel: RoyalemateAppViewModel
) {
    val historyState by appViewModel.matchHistoryState.collectAsStateWithLifecycle()
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(
                title = "Match History",
                subtitle = "Completed games, end conditions & material scores."
            )

            when (val h = historyState) {
                is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BurnishedGold)
                }
                is UiState.Error -> RoyalCard(Modifier.fillMaxWidth()) {
                    Text(h.message, color = TextSilver, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (h.data.isEmpty()) {
                        RoyalCard(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = BurnishedGold, modifier = Modifier.size(38.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No matches recorded yet.", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                                Text("Play against AI or challenge a rival online!", style = MaterialTheme.typography.bodyMedium, color = TextSilver)
                            }
                        }
                    } else {
                        h.data.forEach { entry ->
                            val resultColor = when (entry.result) {
                                "WIN" -> EmeraldWin
                                "LOSS" -> CrimsonCheck
                                else -> LiquidityCyan
                            }
                            val playedDate = entry.playedAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SapphireCard,
                                border = BorderStroke(1.dp, resultColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "vs ${entry.opponentName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextIvory
                                        )
                                        Text(
                                            text = "${entry.mode.replace('_', ' ')} · ${entry.endReason.replace('_', ' ')}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSilver
                                        )
                                        Text(
                                            text = "Score ${entry.playerScore}–${entry.opponentScore} · ${entry.turns} turns · $playedDate",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = entry.result,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = resultColor
                                        )
                                        if (entry.ratingDelta != 0L) {
                                            Text(
                                                text = if (entry.ratingDelta > 0) "+${entry.ratingDelta} Elo" else "${entry.ratingDelta} Elo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = resultColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun SettingsScreen(
    appViewModel: RoyalemateAppViewModel,
    profile: UserProfile,
    onSignOut: () -> Unit
) {
    val currentTheme = enumValues<BoardThemeOption>().firstOrNull { it.name == profile.boardTheme }
        ?: BoardThemeOption.ROYAL_MIDNIGHT

    fun save(
        sound: Boolean = profile.soundEnabled,
        haptics: Boolean = profile.hapticsEnabled,
        theme: BoardThemeOption = currentTheme,
        hints: Boolean = profile.showHints,
        coords: Boolean = profile.showCoordinates,
        autoFlip: Boolean = profile.autoFlipLocal
    ) {
        appViewModel.updateSettings(sound, haptics, theme, hints, coords, autoFlip)
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(title = "Settings", subtitle = "Customize your board, assists & fair-play preferences.")

            // Board Theme Selector
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Chessboard Theme", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BoardThemeOption.entries.forEach { option ->
                            val selected = currentTheme == option
                            val pal = option.palette()
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { save(theme = option) }
                                    .testTag("theme_${option.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SapphireElevated else ObsidianNight.copy(alpha = 0.6f),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) BurnishedGold else RoyalIndigoBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row {
                                        Box(Modifier.size(18.dp).background(pal.lightSquare))
                                        Box(Modifier.size(18.dp).background(pal.darkSquare))
                                    }
                                    Text(
                                        text = option.displayName.substringBefore(' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) ChampagneGold else TextSilver
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Gameplay Toggles
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    SettingToggle("Show Legal Move Hints", profile.showHints) { save(hints = it) }
                    SettingToggle("Show Board Coordinates (a-h, 1-8)", profile.showCoordinates) { save(coords = it) }
                    SettingToggle("Auto-Flip Board in Local Duel", profile.autoFlipLocal) { save(autoFlip = it) }
                    SettingToggle("Sound Effects", profile.soundEnabled) { save(sound = it) }
                    SettingToggle("Haptic Feedback", profile.hapticsEnabled) { save(haptics = it) }
                }
            }

            // Rules & Security Summary Card
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldWin, modifier = Modifier.size(20.dp))
                        Text("Royalemate v2.0 Rules & Anti-Cheat", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    }
                    Text(
                        text = "• Liquidity: Start 5 · Max 10 · +1 both players after every move\n" +
                            "• Costs / Values: Pawn 1 · Bishop 3 · Rook 4 · Knight 5 · Queen 7\n" +
                            "• Limits: Max 8 Pawns, 4 B/R/N/Q, 1 King (16 total active)\n" +
                            "• Promotion: Strictly respects the max 4 active Queens cap\n" +
                            "• Clock: Shared 15:00 timer · Endgame scores surviving pieces only\n" +
                            "• Integrity: Monotonic turn sequence & rule-verified mutations",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSilver
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CrimsonCheck.copy(alpha = 0.5f))
            ) {
                Text("Sign Out", color = CrimsonCheck)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextIvory, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianNight,
                checkedTrackColor = BurnishedGold,
                uncheckedThumbColor = TextSilver,
                uncheckedTrackColor = SapphireElevated
            )
        )
    }
}
