package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.example.ui.components.ChessPieceImage
import com.example.ui.components.rankTierPieceType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.BracketMatchDoc
import com.example.data.TournamentDoc
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.RankTier
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RoyalCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.RoyalIndigoBorder
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver
import com.example.viewmodel.RoyalemateAppViewModel

@Composable
fun LeaderboardScreen(
    appViewModel: RoyalemateAppViewModel,
    profile: UserProfile
) {
    val state by appViewModel.leaderboardState.collectAsStateWithLifecycle()
    var selectedTier by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "Rankings & Leaderboards",
                subtitle = "Season 1 · Real-time Elo standings across Royalemate."
            )

            // Pinned Player Card
            val myTier = RankTier.forRating(profile.rating.toInt())
            RoyalCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = BurnishedGold.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(BurnishedGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ChessPieceImage(
                                type = rankTierPieceType(myTier),
                                color = com.example.game.PieceColor.WHITE,
                                contentDescription = myTier.displayName,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Your Standing · ${profile.displayName}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                            Text("${myTier.displayName} · ${profile.wins}W ${profile.losses}L ${profile.draws}D", style = MaterialTheme.typography.bodyMedium, color = TextSilver)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${profile.rating}", style = MaterialTheme.typography.headlineMedium, color = TextIvory)
                        Text("${profile.seasonPoints} SP", style = MaterialTheme.typography.labelSmall, color = LiquidityCyan)
                    }
                }
            }

            // Tier filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(null to "All", "KNIGHT" to "Knight", "BISHOP" to "Bishop", "QUEEN" to "Queen").forEach { (key, label) ->
                    val active = selectedTier == key
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedTier = key },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) BurnishedGold.copy(alpha = 0.2f) else SapphireCard,
                        border = BorderStroke(1.dp, if (active) BurnishedGold else RoyalIndigoBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) ChampagneGold else TextSilver)
                        }
                    }
                }
            }

            when (val lb = state) {
                is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BurnishedGold)
                }
                is UiState.Error -> RoyalCard(Modifier.fillMaxWidth()) {
                    Text(lb.message, color = TextSilver, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    val entries = if (selectedTier == null) lb.data else lb.data.filter { it.tier == selectedTier }
                    if (entries.isEmpty()) {
                        RoyalCard(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = BurnishedGold, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No ranked players in this tier yet.", color = TextIvory, style = MaterialTheme.typography.titleMedium)
                                Text("Play Ranked Arena matches to climb the ladder!", color = TextSilver, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        entries.forEachIndexed { index, entry ->
                            val rank = index + 1
                            val isMe = entry.userId == appViewModel.currentUserId
                            val medalColor = when (rank) {
                                1 -> Color(0xFFFFD700)
                                2 -> Color(0xFFC0C0C0)
                                3 -> Color(0xFFCD7F32)
                                else -> TextMuted
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isMe) SapphireElevated else SapphireCard,
                                border = BorderStroke(1.dp, if (isMe) BurnishedGold else RoyalIndigoBorder.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#$rank",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = medalColor,
                                        modifier = Modifier.width(36.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextIvory
                                        )
                                        Text(
                                            text = "${entry.tier.replace('_', ' ')} · ${entry.wins}W ${entry.losses}L ${entry.draws}D",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSilver
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${entry.rating}", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                                        Text("${entry.seasonPoints} SP", style = MaterialTheme.typography.labelSmall, color = LiquidityCyan)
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
fun TournamentScreen(
    appViewModel: RoyalemateAppViewModel,
    profile: UserProfile
) {
    val tournamentsState by appViewModel.tournamentsState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedTournament by remember { mutableStateOf<TournamentDoc?>(null) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Tournaments",
                    subtitle = "Create cups, register, and follow live brackets.",
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BurnishedGold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showCreateDialog = true }
                        .testTag("create_tournament_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Host cup", tint = ObsidianNight, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Host", style = MaterialTheme.typography.labelLarge, color = ObsidianNight)
                    }
                }
            }

            when (val tState = tournamentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BurnishedGold)
                }
                is UiState.Error -> RoyalCard(Modifier.fillMaxWidth()) {
                    Text(tState.message, color = TextSilver, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (tState.data.isEmpty()) {
                        RoyalCard(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BurnishedGold, modifier = Modifier.size(40.dp))
                                Text("No Active Tournaments", style = MaterialTheme.typography.titleMedium, color = TextIvory)
                                Text("Host a 4- or 8-player Royalemate Cup to kick off competition.", style = MaterialTheme.typography.bodyMedium, color = TextSilver)
                            }
                        }
                    } else {
                        tState.data.forEach { t ->
                            val isJoined = appViewModel.currentUserId in t.participantUids
                            val isCreator = appViewModel.currentUserId == t.creatorUid
                            RoyalCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (t.status == "IN_PROGRESS") LiquidityCyan.copy(alpha = 0.55f) else BurnishedGold.copy(alpha = 0.35f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(t.name, style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = when (t.status) {
                                                "IN_PROGRESS" -> LiquidityCyan.copy(alpha = 0.18f)
                                                "COMPLETED" -> EmeraldWin.copy(alpha = 0.18f)
                                                else -> BurnishedGold.copy(alpha = 0.18f)
                                            }
                                        ) {
                                            Text(
                                                text = t.status.replace('_', ' '),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when (t.status) {
                                                    "IN_PROGRESS" -> LiquidityCyan
                                                    "COMPLETED" -> EmeraldWin
                                                    else -> ChampagneGold
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Players: ${t.participantUids.size}/${t.maxPlayers} · Min Elo: ${t.entryMinRating}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSilver
                                    )
                                    if (!t.winnerName.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            ChessPieceImage(
                                                type = com.example.game.PieceType.QUEEN,
                                                color = com.example.game.PieceColor.WHITE,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text("Champion: ${t.winnerName}", style = MaterialTheme.typography.labelLarge, color = EmeraldWin)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (t.status == "REGISTRATION" && !isJoined) {
                                            GoldPrimaryButton(
                                                text = "Register",
                                                onClick = { appViewModel.joinTournament(t) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (t.status == "REGISTRATION" && isCreator && t.participantUids.size >= 2) {
                                            GoldPrimaryButton(
                                                text = "Start Bracket",
                                                onClick = { appViewModel.startTournament(t) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (t.status != "REGISTRATION") {
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { selectedTournament = t },
                                                shape = RoundedCornerShape(12.dp),
                                                color = SapphireElevated,
                                                border = BorderStroke(1.dp, LiquidityCyan.copy(alpha = 0.5f))
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("View Bracket", style = MaterialTheme.typography.labelLarge, color = LiquidityCyan)
                                                }
                                            }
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

    if (showCreateDialog) {
        CreateTournamentDialog(
            onCreate = { name, maxPlayers, minRating ->
                showCreateDialog = false
                appViewModel.createTournament(name, maxPlayers, minRating)
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    selectedTournament?.let { t ->
        BracketViewerDialog(
            appViewModel = appViewModel,
            tournament = t,
            onDismiss = { selectedTournament = null }
        )
    }
}

@Composable
private fun CreateTournamentDialog(
    onCreate: (String, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var minRating by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SapphireCard,
        title = { Text("Host Tournament", style = MaterialTheme.typography.headlineMedium, color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Tournament Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BurnishedGold,
                        unfocusedBorderColor = RoyalIndigoBorder,
                        focusedTextColor = TextIvory,
                        unfocusedTextColor = TextIvory
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 8).forEach { count ->
                        val active = maxPlayers == count
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { maxPlayers = count },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) BurnishedGold.copy(alpha = 0.22f) else SapphireElevated,
                            border = BorderStroke(1.dp, if (active) BurnishedGold else RoyalIndigoBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("$count Players", color = if (active) ChampagneGold else TextSilver)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = minRating,
                    onValueChange = { minRating = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Min Elo Rating") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BurnishedGold,
                        unfocusedBorderColor = RoyalIndigoBorder,
                        focusedTextColor = TextIvory,
                        unfocusedTextColor = TextIvory
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val safeMin = minRating.toIntOrNull() ?: 0
                    onCreate(name.ifBlank { "Royal Cup" }, maxPlayers, safeMin)
                },
                enabled = name.trim().length >= 3
            ) {
                Text("Create", color = ChampagneGold, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSilver) }
        }
    )
}

@Composable
private fun BracketViewerDialog(
    appViewModel: RoyalemateAppViewModel,
    tournament: TournamentDoc,
    onDismiss: () -> Unit
) {
    val matches by appViewModel.repository.observeBracketMatches(tournament.id)
        .collectAsStateWithLifecycle(initialValue = emptyList<BracketMatchDoc>())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SapphireCard,
        title = { Text("${tournament.name} · Bracket", style = MaterialTheme.typography.headlineMedium, color = ChampagneGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (matches.isEmpty()) {
                    Text("Generating bracket pairings…", color = TextSilver)
                } else {
                    matches.forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SapphireElevated,
                            border = BorderStroke(1.dp, RoyalIndigoBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Round ${m.round} · Match ${m.slot + 1} (${m.status})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BurnishedGold
                                )
                                Text(
                                    text = "${m.playerAName.ifBlank { "TBD" }}  vs  ${m.playerBName.ifBlank { "TBD" }}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextIvory
                                )
                                if (m.winnerName.isNotBlank()) {
                                    Text("Winner: ${m.winnerName}", style = MaterialTheme.typography.labelMedium, color = EmeraldWin)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = ChampagneGold) }
        }
    )
}
