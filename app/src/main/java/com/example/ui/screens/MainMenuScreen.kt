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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserProfile
import com.example.game.RankTier
import com.example.ui.components.ChessPieceImage
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RoyalCard
import com.example.ui.components.RoyalEmblem
import com.example.ui.components.rankTierPieceType
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SapphireCard
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver

@Composable
fun MainMenuScreen(
    profile: UserProfile,
    onQuickPlayAi: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenOnlineQuick: () -> Unit,
    onOpenPrivateRoom: () -> Unit,
    onOpenRanked: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenTournaments: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tier = RankTier.forRating(profile.rating.toInt())

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with player rank pill & settings icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BurnishedGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ChessPieceImage(
                            type = rankTierPieceType(tier),
                            color = com.example.game.PieceColor.WHITE,
                            contentDescription = tier.displayName,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Column {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextIvory
                        )
                        Text(
                            text = "${tier.displayName} · ${profile.rating} Elo",
                            style = MaterialTheme.typography.labelMedium,
                            color = BurnishedGold
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("menu_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = ChampagneGold
                    )
                }
            }

            // Hero Royal Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, BurnishedGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1A2A56), Color(0xFF0E1730), Color(0xFF1E172E))
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        RoyalEmblem(size = 92.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ROYALEMATE",
                                style = MaterialTheme.typography.headlineLarge,
                                color = ChampagneGold
                            )
                            Text(
                                text = "Think Strategically. Rule Royally.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSilver
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MiniStatChip("W", profile.wins.toString(), EmeraldWin)
                                MiniStatChip("L", profile.losses.toString(), Color(0xFFFB7185))
                                MiniStatChip("D", profile.draws.toString(), LiquidityCyan)
                            }
                        }
                    }
                }
            }

            // Primary Action CTA
            GoldPrimaryButton(
                text = "PLAY NOW — CHOOSE MODE",
                onClick = onOpenModes,
                modifier = Modifier.fillMaxWidth(),
                testTag = "menu_play_now_button"
            )

            // Quick rules strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RulePill(Icons.Rounded.WaterDrop, "5→10 Liq", LiquidityCyan, Modifier.weight(1f))
                RulePill(Icons.Rounded.Timer, "15:00 Clock", ChampagneGold, Modifier.weight(1f))
                RulePill(Icons.Rounded.Shield, "16 Max", EmeraldWin, Modifier.weight(1f))
            }

            // Core Play Modes Grid (2x2)
            Text(
                text = "BATTLE ARENAS",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                color = BurnishedGold,
                modifier = Modifier.padding(top = 4.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuTileCard(
                    title = "vs Royal AI",
                    subtitle = "4 difficulty tiers",
                    icon = Icons.Rounded.SmartToy,
                    accent = LiquidityCyan,
                    onClick = onQuickPlayAi,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_ai_tile")
                )
                MenuTileCard(
                    title = "Online PvP",
                    subtitle = "Live quick match",
                    icon = Icons.Rounded.Groups,
                    accent = EmeraldWin,
                    onClick = onOpenOnlineQuick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_pvp_tile")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuTileCard(
                    title = "Ranked Arena",
                    subtitle = "Climb Elo ladder",
                    icon = Icons.Rounded.Bolt,
                    accent = BurnishedGold,
                    onClick = onOpenRanked,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_ranked_tile")
                )
                MenuTileCard(
                    title = "Private Room",
                    subtitle = "6-char room code",
                    icon = Icons.Rounded.MeetingRoom,
                    accent = ChampagneGold,
                    onClick = onOpenPrivateRoom,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_private_tile")
                )
            }

            // Competitive Row
            Text(
                text = "COMPETITIVE HUB",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                color = BurnishedGold,
                modifier = Modifier.padding(top = 4.dp)
            )

            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(6.dp)) {
                    HubActionRow(
                        icon = Icons.Rounded.Leaderboard,
                        tint = BurnishedGold,
                        title = "Rankings & Leaderboards",
                        subtitle = "Global Elo standings & seasonal race",
                        onClick = onOpenLeaderboard,
                        testTag = "menu_leaderboard_row"
                    )
                    HubActionRow(
                        icon = Icons.Rounded.EmojiEvents,
                        tint = LiquidityCyan,
                        title = "Tournaments",
                        subtitle = "Join brackets & compete for the crown",
                        onClick = onOpenTournaments,
                        testTag = "menu_tournaments_row"
                    )
                    HubActionRow(
                        icon = Icons.Rounded.History,
                        tint = EmeraldWin,
                        title = "Match History",
                        subtitle = "Review results, piece scores & rating deltas",
                        onClick = onOpenHistory,
                        testTag = "menu_history_row"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MiniStatChip(label: String, value: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = "$label ",
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = TextIvory
        )
    }
}

@Composable
private fun RulePill(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = SapphireCard.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextIvory)
        }
    }
}

@Composable
private fun MenuTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = SapphireCard.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextIvory)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
    }
}

@Composable
private fun HubActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(SapphireElevated, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextIvory)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSilver)
        }
        Text(
            text = "›",
            fontSize = 22.sp,
            color = BurnishedGold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
