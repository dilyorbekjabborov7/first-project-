package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.AiDifficulty
import com.example.game.GameMode
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RoyalCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextSilver

@Composable
fun GameModeScreen(
    onStartOfflineMatch: (GameMode) -> Unit,
    onStartOnlineMatchmaking: (String) -> Unit
) {
    var selectedAi by remember { mutableStateOf(AiDifficulty.INTERMEDIATE) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "Game Modes",
                subtitle = "Master the 8×8 Liquidity battlefield across AI & online arenas."
            )

            // Player vs AI Card
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SmartToy,
                            contentDescription = "Player vs AI",
                            tint = LiquidityCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Player vs Royal AI", style = MaterialTheme.typography.titleLarge, color = TextIvory)
                            Text(
                                "Strategic purchasing, check safety & endgame clock awareness",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSilver
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyPill(
                            label = "Beginner",
                            selected = selectedAi == AiDifficulty.BEGINNER,
                            onClick = { selectedAi = AiDifficulty.BEGINNER },
                            modifier = Modifier.weight(1f).testTag("ai_beginner_pill")
                        )
                        DifficultyPill(
                            label = "Intermed.",
                            selected = selectedAi == AiDifficulty.INTERMEDIATE,
                            onClick = { selectedAi = AiDifficulty.INTERMEDIATE },
                            modifier = Modifier.weight(1f).testTag("ai_intermediate_pill")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyPill(
                            label = "Advanced",
                            selected = selectedAi == AiDifficulty.ADVANCED,
                            onClick = { selectedAi = AiDifficulty.ADVANCED },
                            modifier = Modifier.weight(1f).testTag("ai_advanced_pill")
                        )
                        DifficultyPill(
                            label = "Expert",
                            selected = selectedAi == AiDifficulty.EXPERT,
                            onClick = { selectedAi = AiDifficulty.EXPERT },
                            modifier = Modifier.weight(1f).testTag("ai_expert_pill")
                        )
                    }

                    Text(
                        text = selectedAi.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChampagneGold
                    )

                    GoldPrimaryButton(
                        text = "PLAY VS ${selectedAi.label.uppercase()} AI",
                        onClick = {
                            val mode = when (selectedAi) {
                                AiDifficulty.BEGINNER -> GameMode.AI_BEGINNER
                                AiDifficulty.INTERMEDIATE -> GameMode.AI_INTERMEDIATE
                                AiDifficulty.ADVANCED -> GameMode.AI_ADVANCED
                                AiDifficulty.EXPERT -> GameMode.AI_EXPERT
                            }
                            onStartOfflineMatch(mode)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_ai_match_button"
                    )
                }
            }

            // Local Pass & Play
            ModeActionCard(
                icon = Icons.Rounded.People,
                accent = ChampagneGold,
                title = "Local Duel (Pass & Play)",
                subtitle = "Two players on one device with automatic board flip.",
                cta = "Start",
                onClick = { onStartOfflineMatch(GameMode.LOCAL) },
                testTag = "mode_local_duel_card"
            )

            // Online Modes
            ModeActionCard(
                icon = Icons.Rounded.Groups,
                accent = EmeraldWin,
                title = "Online Quick Match",
                subtitle = "Real-time Firestore matchmaking against live players.",
                cta = "Find",
                onClick = { onStartOnlineMatchmaking("QUICK") },
                testTag = "mode_online_quick_card"
            )

            ModeActionCard(
                icon = Icons.Rounded.Bolt,
                accent = BurnishedGold,
                title = "Ranked Arena",
                subtitle = "Official Elo stakes & seasonal tier progression.",
                cta = "Queue",
                onClick = { onStartOnlineMatchmaking("RANKED") },
                testTag = "mode_ranked_card"
            )

            ModeActionCard(
                icon = Icons.Rounded.MeetingRoom,
                accent = LiquidityCyan,
                title = "Private Room",
                subtitle = "Create a 6-character code or join a friend's table.",
                cta = "Open",
                onClick = { onStartOnlineMatchmaking("PRIVATE") },
                testTag = "mode_private_card"
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DifficultyPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BurnishedGold.copy(alpha = 0.22f) else SapphireElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BurnishedGold else Color.Transparent
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) ChampagneGold else TextSilver
            )
        }
    }
}

@Composable
private fun ModeActionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    cta: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = SapphireCard.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextIvory)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSilver)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Text(
                    text = cta,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
