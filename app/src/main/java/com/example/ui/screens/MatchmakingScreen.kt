package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MatchRoom
import com.example.data.UiState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.RoyalCard
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldWin
import com.example.ui.theme.LiquidityCyan
import com.example.ui.theme.RoyalIndigoBorder
import com.example.ui.theme.SapphireElevated
import com.example.ui.theme.TextIvory
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSilver
import com.example.viewmodel.RoyalemateAppViewModel

@Composable
fun MatchmakingScreen(
    appViewModel: RoyalemateAppViewModel,
    initialMode: String, // QUICK, PRIVATE, RANKED
    onRoomReady: (MatchRoom) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val waitingRoomsState by appViewModel.waitingRoomsState.collectAsStateWithLifecycle()
    var joinCode by remember { mutableStateOf("") }
    var hostedRoom by remember { mutableStateOf<MatchRoom?>(null) }

    // Observe hosted room so we automatically launch when an opponent joins!
    LaunchedEffect(hostedRoom?.id) {
        val room = hostedRoom ?: return@LaunchedEffect
        appViewModel.repository.observeRoom(room.id).collect { updated ->
            if (updated != null && updated.status == "ACTIVE") {
                onRoomReady(updated)
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "radar")
    val radarScale by pulse.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "radar_scale"
    )
    val radarAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "radar_alpha"
    )

    val modeLabel = when (initialMode) {
        "RANKED" -> "Ranked Arena"
        "PRIVATE" -> "Private Room"
        else -> "Quick Match"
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        hostedRoom?.let { appViewModel.cancelWaitingRoom(it.id) }
                        onBack()
                    },
                    modifier = Modifier.testTag("matchmaking_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = ChampagneGold
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(modeLabel, style = MaterialTheme.typography.headlineMedium, color = ChampagneGold)
                    Text("Real-time Firestore matchmaking & room sync", style = MaterialTheme.typography.bodyMedium, color = TextSilver)
                }
            }

            // Active Hosting Card or Create Card
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val activeHost = hostedRoom
                    if (activeHost != null) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .scale(radarScale)
                                .alpha(radarAlpha)
                                .clip(CircleShape)
                                .background(LiquidityCyan.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Radar,
                                contentDescription = "Waiting for opponent",
                                tint = LiquidityCyan,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Text(
                            text = "Waiting for Opponent…",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextIvory
                        )
                        Text(
                            text = "Share this room code with a friend:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSilver
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SapphireElevated,
                            border = BorderStroke(1.5.dp, BurnishedGold)
                        ) {
                            Text(
                                text = activeHost.roomCode,
                                style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 5.sp),
                                color = ChampagneGold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    appViewModel.cancelWaitingRoom(activeHost.id)
                                    hostedRoom = null
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Cancel Room", color = TextSilver)
                            }
                            GoldPrimaryButton(
                                text = "Open Board",
                                onClick = { onRoomReady(activeHost) },
                                modifier = Modifier.width(150.dp)
                            )
                        }
                    } else {
                        Icon(
                            Icons.Rounded.AddCircleOutline,
                            contentDescription = "Host table",
                            tint = BurnishedGold,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "Host a New $modeLabel Table",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextIvory,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Creates an authoritative room with 5 starting Liquidity and a 15:00 shared timer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSilver,
                            textAlign = TextAlign.Center
                        )
                        GoldPrimaryButton(
                            text = "CREATE $modeLabel ROOM".uppercase(),
                            onClick = {
                                appViewModel.createMatchRoom(initialMode) { created ->
                                    hostedRoom = created
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "create_room_button"
                        )
                    }
                }
            }

            // Join by 6-char room code
            RoyalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Join Private Room by Code", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { if (it.length <= 6) joinCode = it.uppercase() },
                            placeholder = { Text("RM7K2P", color = TextMuted) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BurnishedGold,
                                unfocusedBorderColor = RoyalIndigoBorder,
                                focusedTextColor = TextIvory,
                                unfocusedTextColor = TextIvory
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_room_code_input")
                        )
                        GoldPrimaryButton(
                            text = "JOIN",
                            onClick = {
                                appViewModel.joinRoomByCode(joinCode) { joined ->
                                    onRoomReady(joined)
                                }
                            },
                            enabled = joinCode.length == 6,
                            modifier = Modifier.width(96.dp),
                            testTag = "join_room_button"
                        )
                    }
                }
            }

            // Live Open Lobby Rooms
            Text(
                text = "OPEN MATCHMAKING TABLES",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                color = BurnishedGold
            )

            when (val rooms = waitingRoomsState) {
                is UiState.Loading -> {
                    RoyalCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Scanning open tables…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSilver,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Error -> {
                    RoyalCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = rooms.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSilver,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val joinable = rooms.data.filter { it.whiteUserId != appViewModel.currentUserId }
                    if (joinable.isEmpty()) {
                        RoyalCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No open opponents waiting yet.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextIvory
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Host a room above or challenge the Royal AI while waiting!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSilver,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        joinable.forEach { room ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        appViewModel.joinExistingRoom(room) { joined ->
                                            onRoomReady(joined)
                                        }
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = SapphireElevated,
                                border = BorderStroke(1.dp, EmeraldWin.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${room.whiteDisplayName} (${room.whiteRating})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextIvory
                                        )
                                        Text(
                                            text = "${room.mode} · Code ${room.roomCode}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSilver
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldWin.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "JOIN",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldWin,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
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
