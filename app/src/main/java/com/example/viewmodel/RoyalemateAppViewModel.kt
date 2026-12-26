package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LeaderboardEntry
import com.example.data.MatchHistoryEntry
import com.example.data.MatchRoom
import com.example.data.RoyalemateRepository
import com.example.data.TournamentDoc
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.unwrapFirestoreMessage
import com.example.game.BoardThemeOption
import com.example.game.EndReason
import com.example.game.GameMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Account-scoped ViewModel instantiated via viewModel(key = currentUserId, factory = ...).
 * Manages profile, settings, leaderboard, match history, matchmaking, and tournaments.
 */
class RoyalemateAppViewModel(
    val repository: RoyalemateRepository,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?,
    initialPhotoUrl: String?
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error -> handleStreamError(error, "profile") { emit(UiState.Error(it)) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val matchHistoryState: StateFlow<UiState<List<MatchHistoryEntry>>> =
        repository.observeMatchHistory(currentUserId)
            .map<List<MatchHistoryEntry>, UiState<List<MatchHistoryEntry>>> { UiState.Success(it) }
            .catch { error -> handleStreamError(error, "matchHistory") { emit(UiState.Error(it)) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error -> handleStreamError(error, "leaderboard") { emit(UiState.Error(it)) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val waitingRoomsState: StateFlow<UiState<List<MatchRoom>>> =
        repository.observeWaitingRooms()
            .map<List<MatchRoom>, UiState<List<MatchRoom>>> { UiState.Success(it) }
            .catch { error -> handleStreamError(error, "waitingRooms") { emit(UiState.Error(it)) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val tournamentsState: StateFlow<UiState<List<TournamentDoc>>> =
        repository.observeTournaments()
            .map<List<TournamentDoc>, UiState<List<TournamentDoc>>> { UiState.Success(it) }
            .catch { error -> handleStreamError(error, "tournaments") { emit(UiState.Error(it)) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _activeWaitingRoom = MutableStateFlow<MatchRoom?>(null)
    val activeWaitingRoom: StateFlow<MatchRoom?> = _activeWaitingRoom.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfileExists(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            )
            result.onFailure {
                _toastMessage.value = "Could not sync profile: ${it.unwrapFirestoreMessage("Network error")}"
            }
        }
    }

    fun currentProfileOrDefault(): UserProfile =
        (profileState.value as? UiState.Success)?.data ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = "Royal Player"
        )

    fun clearToast() {
        _toastMessage.value = null
    }

    fun postMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            val res = repository.updateDisplayName(currentUserId, newName)
            _toastMessage.value = res.fold(
                onSuccess = { "Display name updated." },
                onFailure = { it.unwrapFirestoreMessage("Failed to update name.") }
            )
        }
    }

    fun updateSettings(
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        boardTheme: BoardThemeOption,
        showHints: Boolean,
        showCoordinates: Boolean,
        autoFlipLocal: Boolean
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                boardTheme = boardTheme,
                showHints = showHints,
                showCoordinates = showCoordinates,
                autoFlipLocal = autoFlipLocal
            ).onFailure {
                _toastMessage.value = it.unwrapFirestoreMessage("Could not save settings.")
            }
        }
    }

    fun recordMatchResult(
        opponentName: String,
        opponentId: String?,
        opponentRating: Int,
        mode: GameMode,
        result: String,
        endReason: EndReason,
        playerScore: Int,
        opponentScore: Int,
        turns: Int,
        durationSeconds: Int,
        onRecorded: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.recordMatchResult(
                profile = profile,
                opponentName = opponentName,
                opponentId = opponentId,
                opponentRating = opponentRating,
                mode = mode,
                result = result,
                endReason = endReason,
                playerScore = playerScore,
                opponentScore = opponentScore,
                turns = turns,
                durationSeconds = durationSeconds
            ).onSuccess { delta ->
                onRecorded(delta)
            }.onFailure {
                _toastMessage.value = it.unwrapFirestoreMessage("Could not save match record.")
            }
        }
    }

    fun createMatchRoom(
        mode: String,
        tournamentId: String? = null,
        onCreated: (MatchRoom) -> Unit
    ) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.createMatchRoom(profile, mode, tournamentId)
                .onSuccess { room ->
                    _activeWaitingRoom.value = room
                    onCreated(room)
                }
                .onFailure {
                    _toastMessage.value = it.unwrapFirestoreMessage("Failed to create match room.")
                }
        }
    }

    fun joinRoomByCode(code: String, onJoined: (MatchRoom) -> Unit) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.joinRoomByCode(code, profile)
                .onSuccess { room -> onJoined(room) }
                .onFailure {
                    _toastMessage.value = it.unwrapFirestoreMessage("Room not found or unavailable.")
                }
        }
    }

    fun joinExistingRoom(room: MatchRoom, onJoined: (MatchRoom) -> Unit) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.joinRoom(room, profile)
                .onSuccess { joined -> onJoined(joined) }
                .onFailure {
                    _toastMessage.value = it.unwrapFirestoreMessage("Unable to join room.")
                }
        }
    }

    fun cancelWaitingRoom(roomId: String) {
        viewModelScope.launch {
            repository.cancelWaitingRoom(roomId)
            _activeWaitingRoom.value = null
        }
    }

    fun createTournament(name: String, maxPlayers: Int, minRating: Int) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.createTournament(profile, name, maxPlayers, minRating)
                .onSuccess { _toastMessage.value = "Tournament created." }
                .onFailure { _toastMessage.value = it.unwrapFirestoreMessage("Failed to create tournament.") }
        }
    }

    fun joinTournament(tournament: TournamentDoc) {
        viewModelScope.launch {
            val profile = currentProfileOrDefault()
            repository.joinTournament(tournament, profile)
                .onSuccess { _toastMessage.value = "Registered for ${tournament.name}." }
                .onFailure { _toastMessage.value = it.unwrapFirestoreMessage("Unable to register.") }
        }
    }

    fun startTournament(tournament: TournamentDoc) {
        viewModelScope.launch {
            repository.startTournamentBracket(tournament)
                .onSuccess { _toastMessage.value = "Tournament bracket generated!" }
                .onFailure { _toastMessage.value = it.unwrapFirestoreMessage("Could not start tournament.") }
        }
    }

    private suspend inline fun handleStreamError(
        error: Throwable,
        streamName: String,
        emitError: (String) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error in $streamName", root)
        emitError(root.message ?: "Unable to sync $streamName.")
    }

    private companion object {
        const val TAG = "RoyalemateAppVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
