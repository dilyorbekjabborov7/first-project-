package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val photoUrl: String? = null,
    val email: String? = null,
    val rating: Long = 1200L,
    val tier: String = "KNIGHT",
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val seasonPoints: Long = 0L,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val boardTheme: String = "ROYAL_MIDNIGHT",
    val showHints: Boolean = true,
    val showCoordinates: Boolean = true,
    val autoFlipLocal: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentName: String = "",
    val opponentId: String? = null,
    val mode: String = "AI_BEGINNER",
    val result: String = "DRAW",
    val endReason: String = "CHECKMATE",
    val playerScore: Long = 0L,
    val opponentScore: Long = 0L,
    val turns: Long = 0L,
    val durationSeconds: Long = 0L,
    val ratingDelta: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val photoUrl: String? = null,
    val rating: Long = 1200L,
    val tier: String = "KNIGHT",
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val seasonPoints: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val mode: String = "QUICK",
    val status: String = "WAITING",
    val whiteUserId: String = "",
    val whiteDisplayName: String = "",
    val whiteRating: Long = 1200L,
    val blackUserId: String = "",
    val blackDisplayName: String = "",
    val blackRating: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val boardCompact: String = "",
    val turn: String = "WHITE",
    val whiteLiquidity: Long = 5L,
    val blackLiquidity: Long = 5L,
    val remainingSeconds: Long = 900L,
    val sequenceNumber: Long = 0L,
    val lastMoveNotation: String = "",
    val lastActionBy: String = "",
    val winnerColor: String = "NONE",
    val endReason: String = "NONE",
    val whiteScore: Long = 3L,
    val blackScore: Long = 3L,
    val tournamentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchEventDoc(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val actorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val sequenceNumber: Long = 0L,
    val eventType: String = "MOVE",
    val notation: String = "",
    val valid: Boolean = true,
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val creatorUid: String = "",
    val status: String = "REGISTRATION",
    val maxPlayers: Long = 4L,
    val participantUids: List<String> = emptyList(),
    val participantNames: List<String> = emptyList(),
    val entryMinRating: Long = 0L,
    val winnerUid: String? = null,
    val winnerName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BracketMatchDoc(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val round: Long = 1L,
    val slot: Long = 0L,
    val playerAUid: String = "",
    val playerAName: String = "",
    val playerBUid: String = "",
    val playerBName: String = "",
    val winnerUid: String = "",
    val winnerName: String = "",
    val status: String = "PENDING",
    val roomId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
