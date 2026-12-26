package com.example.data

import com.example.game.BoardState
import com.example.game.BoardThemeOption
import com.example.game.EloCalculator
import com.example.game.EndReason
import com.example.game.GameMode
import com.example.game.GameState
import com.example.game.MatchWinner
import com.example.game.PieceColor
import com.example.game.RankTier
import com.example.game.RoyalemateConfig
import com.example.game.RoyalemateRulesEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/**
 * Authoritative Firestore repository for Royalemate profiles, leaderboards,
 * real-time multiplayer rooms, anti-cheat event logs, match history, and tournaments.
 * Always receives a FirebaseFirestore instance configured with R.string.firestore_database_id.
 */
class RoyalemateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- 1. Profile & Settings ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    suspend fun ensureUserProfileExists(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    syncLeaderboard(existing)
                    return Result.success(existing)
                }
            }
            val safeName = sanitizeDisplayName(displayName)
            val rating = RoyalemateConfig.INITIAL_RATING.toLong()
            val tier = RankTier.forRating(rating.toInt()).name
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("displayName", safeName)
                if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(500))
                if (!email.isNullOrBlank()) put("email", email.take(200))
                put("rating", rating)
                put("tier", tier)
                put("wins", 0L)
                put("losses", 0L)
                put("draws", 0L)
                put("seasonPoints", 0L)
                put("soundEnabled", true)
                put("hapticsEnabled", true)
                put("boardTheme", BoardThemeOption.ROYAL_MIDNIGHT.name)
                put("showHints", true)
                put("showCoordinates", true)
                put("autoFlipLocal", true)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            val created = UserProfile(
                id = uid,
                userId = uid,
                displayName = safeName,
                photoUrl = photoUrl?.take(500),
                email = email?.take(200),
                rating = rating,
                tier = tier
            )
            syncLeaderboard(created)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, newName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeName = sanitizeDisplayName(newName)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("leaderboard").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        boardTheme: BoardThemeOption,
        showHints: Boolean,
        showCoordinates: Boolean,
        autoFlipLocal: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "soundEnabled" to soundEnabled,
                    "hapticsEnabled" to hapticsEnabled,
                    "boardTheme" to boardTheme.name,
                    "showHints" to showHints,
                    "showCoordinates" to showCoordinates,
                    "autoFlipLocal" to autoFlipLocal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboard(profile: UserProfile) {
        val uid = profile.userId
        if (uid.isBlank()) return
        val lbPayload = buildMap<String, Any> {
            put("userId", uid)
            put("displayName", sanitizeDisplayName(profile.displayName))
            if (!profile.photoUrl.isNullOrBlank()) put("photoUrl", profile.photoUrl.take(500))
            put("rating", profile.rating.coerceIn(0L, 4000L))
            put("tier", profile.tier)
            put("wins", profile.wins.coerceAtLeast(0L))
            put("losses", profile.losses.coerceAtLeast(0L))
            put("draws", profile.draws.coerceAtLeast(0L))
            put("seasonPoints", profile.seasonPoints.coerceAtLeast(0L))
            put("updatedAt", FieldValue.serverTimestamp())
        }
        try {
            db.collection("leaderboard").document(uid).set(lbPayload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "leaderboard/$uid")
        }
    }

    // --- 2. Match History & Stat Recording ---

    fun observeMatchHistory(userId: String): Flow<List<MatchHistoryEntry>> = flow {
        val path = "users/$userId/match_history"
        emitAll(
            db.collection("users").document(userId)
                .collection("match_history")
                .orderBy("playedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun recordMatchResult(
        profile: UserProfile,
        opponentName: String,
        opponentId: String?,
        opponentRating: Int,
        mode: GameMode,
        result: String, // WIN, LOSS, DRAW
        endReason: EndReason,
        playerScore: Int,
        opponentScore: Int,
        turns: Int,
        durationSeconds: Int
    ): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val histPath = "users/$uid/match_history"
        return try {
            val score = when (result) {
                "WIN" -> 1.0
                "DRAW" -> 0.5
                else -> 0.0
            }
            val ratingDelta = if (mode.isRanked) {
                EloCalculator.calculateDelta(profile.rating.toInt(), opponentRating, score)
            } else {
                0
            }
            val seasonGain = when (result) {
                "WIN" -> if (mode.isRanked) 30L else if (mode.isOnline) 18L else 8L
                "DRAW" -> 5L
                else -> 2L
            }

            val histRef = db.collection("users").document(uid).collection("match_history").document()
            val histPayload = buildMap<String, Any> {
                put("userId", uid)
                put("opponentName", opponentName.take(40).ifBlank { "Opponent" })
                if (!opponentId.isNullOrBlank()) put("opponentId", opponentId.take(128))
                put("mode", mode.name)
                put("result", result)
                put("endReason", if (endReason == EndReason.NONE) EndReason.RESIGN.name else endReason.name)
                put("playerScore", playerScore.coerceIn(0, 200).toLong())
                put("opponentScore", opponentScore.coerceIn(0, 200).toLong())
                put("turns", turns.coerceIn(0, 2000).toLong())
                put("durationSeconds", durationSeconds.coerceIn(0, 900).toLong())
                put("ratingDelta", ratingDelta.coerceIn(-100, 100).toLong())
                put("playedAt", FieldValue.serverTimestamp())
            }
            histRef.set(histPayload).await()

            val newRating = (profile.rating + ratingDelta).coerceIn(0L, 4000L)
            val newTier = RankTier.forRating(newRating.toInt()).name
            val newWins = profile.wins + if (result == "WIN") 1L else 0L
            val newLosses = profile.losses + if (result == "LOSS") 1L else 0L
            val newDraws = profile.draws + if (result == "DRAW") 1L else 0L
            val newSeason = profile.seasonPoints + seasonGain

            val profileUpdates = mapOf(
                "rating" to newRating,
                "tier" to newTier,
                "wins" to newWins,
                "losses" to newLosses,
                "draws" to newDraws,
                "seasonPoints" to newSeason,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(profileUpdates).await()
            syncLeaderboard(
                profile.copy(
                    rating = newRating,
                    tier = newTier,
                    wins = newWins,
                    losses = newLosses,
                    draws = newDraws,
                    seasonPoints = newSeason
                )
            )
            Result.success(ratingDelta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, histPath)
            Result.failure(e)
        }
    }

    // --- 3. Leaderboard ---

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard")
            .orderBy("rating", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "leaderboard", auth.currentUser?.uid ?: "")
                throw error
            }

    // --- 4. Online Multiplayer Rooms ---

    fun observeWaitingRooms(): Flow<List<MatchRoom>> =
        db.collection("match_rooms")
            .whereEqualTo("status", "WAITING")
            .limit(25)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "match_rooms", auth.currentUser?.uid ?: "")
                throw error
            }

    fun observeRoom(roomId: String): Flow<MatchRoom?> =
        db.collection("match_rooms").document(roomId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, "match_rooms/$roomId", auth.currentUser?.uid ?: "")
                throw error
            }

    suspend fun createMatchRoom(
        profile: UserProfile,
        mode: String, // QUICK, PRIVATE, RANKED, TOURNAMENT
        tournamentId: String? = null
    ): Result<MatchRoom> {
        val path = "match_rooms"
        return try {
            val uid = requireUserId()
            val ref = db.collection("match_rooms").document()
            val code = generateRoomCode()
            val initialBoard = RoyalemateRulesEngine.createInitialBoard().toCompactString()
            val payload = buildMap<String, Any> {
                put("roomCode", code)
                put("mode", mode)
                put("status", "WAITING")
                put("whiteUserId", uid)
                put("whiteDisplayName", sanitizeDisplayName(profile.displayName))
                put("whiteRating", profile.rating.coerceIn(0L, 4000L))
                put("blackUserId", "")
                put("blackDisplayName", "")
                put("blackRating", 0L)
                put("memberUids", listOf(uid))
                put("boardCompact", initialBoard)
                put("turn", PieceColor.WHITE.name)
                put("whiteLiquidity", RoyalemateConfig.STARTING_LIQUIDITY.toLong())
                put("blackLiquidity", RoyalemateConfig.STARTING_LIQUIDITY.toLong())
                put("remainingSeconds", RoyalemateConfig.MATCH_DURATION_SECONDS.toLong())
                put("sequenceNumber", 0L)
                put("lastMoveNotation", "")
                put("lastActionBy", uid)
                put("winnerColor", MatchWinner.NONE.name)
                put("endReason", EndReason.NONE.name)
                put("whiteScore", 3L)
                put("blackScore", 3L)
                if (!tournamentId.isNullOrBlank()) put("tournamentId", tournamentId.take(128))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            val created = MatchRoom(
                id = ref.id,
                roomCode = code,
                mode = mode,
                status = "WAITING",
                whiteUserId = uid,
                whiteDisplayName = sanitizeDisplayName(profile.displayName),
                whiteRating = profile.rating,
                memberUids = listOf(uid),
                boardCompact = initialBoard,
                tournamentId = tournamentId
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(roomCode: String, profile: UserProfile): Result<MatchRoom> {
        val cleanCode = roomCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (cleanCode.length != 6) return Result.failure(IllegalArgumentException("Enter a 6-character room code."))
        return try {
            val uid = requireUserId()
            val querySnap = db.collection("match_rooms")
                .whereEqualTo("status", "WAITING")
                .whereEqualTo("roomCode", cleanCode)
                .limit(1)
                .get()
                .await()
            val doc = querySnap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No waiting room found for code $cleanCode."))
            val room = doc.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid room data."))
            if (room.whiteUserId == uid) {
                return Result.success(room)
            }
            joinRoom(room, profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "match_rooms")
            Result.failure(e)
        }
    }

    suspend fun joinRoom(room: MatchRoom, profile: UserProfile): Result<MatchRoom> {
        val path = "match_rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val members = listOf(room.whiteUserId, uid)
            db.collection("match_rooms").document(room.id).update(
                mapOf(
                    "blackUserId" to uid,
                    "blackDisplayName" to sanitizeDisplayName(profile.displayName),
                    "blackRating" to profile.rating.coerceIn(0L, 4000L),
                    "memberUids" to members,
                    "status" to "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logRoomEvent(
                roomId = room.id,
                memberUids = members,
                sequenceNumber = 0L,
                eventType = "JOIN",
                notation = "${profile.displayName} joined",
                valid = true,
                detail = "Opponent connected"
            )
            Result.success(
                room.copy(
                    blackUserId = uid,
                    blackDisplayName = sanitizeDisplayName(profile.displayName),
                    blackRating = profile.rating,
                    memberUids = members,
                    status = "ACTIVE"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(roomId: String): Result<Unit> {
        val path = "match_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("match_rooms").document(roomId).update(
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun commitOnlineMove(
        room: MatchRoom,
        newState: GameState,
        eventType: String
    ): Result<Unit> {
        val path = "match_rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val whiteScore = RoyalemateRulesEngine.getMaterialScore(newState.board, PieceColor.WHITE).toLong()
            val blackScore = RoyalemateRulesEngine.getMaterialScore(newState.board, PieceColor.BLACK).toLong()
            val updates = mapOf(
                "boardCompact" to newState.board.toCompactString(),
                "turn" to newState.turn.name,
                "whiteLiquidity" to newState.whiteLiquidity.coerceIn(0, 10).toLong(),
                "blackLiquidity" to newState.blackLiquidity.coerceIn(0, 10).toLong(),
                "remainingSeconds" to newState.remainingSeconds.coerceIn(0, 900).toLong(),
                "sequenceNumber" to newState.sequenceNumber.toLong(),
                "lastMoveNotation" to newState.lastNotation.take(40),
                "lastActionBy" to uid,
                "status" to if (newState.isFinished) "FINISHED" else "ACTIVE",
                "winnerColor" to newState.winner.name,
                "endReason" to newState.endReason.name,
                "whiteScore" to whiteScore,
                "blackScore" to blackScore,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("match_rooms").document(room.id).update(updates).await()
            logRoomEvent(
                roomId = room.id,
                memberUids = room.memberUids,
                sequenceNumber = newState.sequenceNumber.toLong(),
                eventType = eventType,
                notation = newState.lastNotation.take(60),
                valid = true,
                detail = "Committed seq #${newState.sequenceNumber}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logRoomEvent(
        roomId: String,
        memberUids: List<String>,
        sequenceNumber: Long,
        eventType: String,
        notation: String,
        valid: Boolean,
        detail: String
    ) {
        val path = "match_rooms/$roomId/events"
        try {
            val uid = requireUserId()
            db.collection("match_rooms").document(roomId).collection("events").add(
                mapOf(
                    "roomId" to roomId,
                    "actorUid" to uid,
                    "memberUids" to memberUids.take(2),
                    "sequenceNumber" to sequenceNumber.coerceAtLeast(0L),
                    "eventType" to eventType,
                    "notation" to notation.take(60),
                    "valid" to valid,
                    "detail" to detail.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- 5. Tournaments ---

    fun observeTournaments(): Flow<List<TournamentDoc>> =
        db.collection("tournaments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TournamentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "tournaments", auth.currentUser?.uid ?: "")
                throw error
            }

    fun observeBracketMatches(tournamentId: String): Flow<List<BracketMatchDoc>> =
        db.collection("tournaments").document(tournamentId)
            .collection("bracket_matches")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BracketMatchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.round }, { it.slot }))
            }
            .catch { error ->
                logFlowError(
                    error,
                    OperationType.LIST,
                    "tournaments/$tournamentId/bracket_matches",
                    auth.currentUser?.uid ?: ""
                )
                throw error
            }

    suspend fun createTournament(
        profile: UserProfile,
        name: String,
        maxPlayers: Int,
        minRating: Int
    ): Result<String> {
        val path = "tournaments"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 3) { "Tournament name must be at least 3 characters." }
            val safeMax = if (maxPlayers == 8) 8L else 4L
            val ref = db.collection("tournaments").document()
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "creatorUid" to uid,
                    "status" to "REGISTRATION",
                    "maxPlayers" to safeMax,
                    "participantUids" to listOf(uid),
                    "participantNames" to listOf(sanitizeDisplayName(profile.displayName)),
                    "entryMinRating" to minRating.coerceIn(0, 4000).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinTournament(tournament: TournamentDoc, profile: UserProfile): Result<Unit> {
        val path = "tournaments/${tournament.id}"
        return try {
            val uid = requireUserId()
            if (uid in tournament.participantUids) return Result.success(Unit)
            if (tournament.status != "REGISTRATION") {
                return Result.failure(IllegalStateException("Registration is closed."))
            }
            if (tournament.participantUids.size >= tournament.maxPlayers) {
                return Result.failure(IllegalStateException("Tournament bracket is full."))
            }
            if (profile.rating < tournament.entryMinRating) {
                return Result.failure(IllegalStateException("Minimum rating ${tournament.entryMinRating} required."))
            }
            val newUids = tournament.participantUids + uid
            val newNames = tournament.participantNames + sanitizeDisplayName(profile.displayName)
            val newStatus = if (newUids.size >= tournament.maxPlayers) "IN_PROGRESS" else "REGISTRATION"
            db.collection("tournaments").document(tournament.id).update(
                mapOf(
                    "participantUids" to newUids,
                    "participantNames" to newNames,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == "IN_PROGRESS") {
                generateBracket(tournament.id, newUids, newNames)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startTournamentBracket(tournament: TournamentDoc): Result<Unit> {
        val path = "tournaments/${tournament.id}"
        return try {
            requireUserId()
            if (tournament.participantUids.size < 2) {
                return Result.failure(IllegalStateException("At least 2 players needed to start."))
            }
            db.collection("tournaments").document(tournament.id).update(
                mapOf(
                    "status" to "IN_PROGRESS",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            generateBracket(tournament.id, tournament.participantUids, tournament.participantNames)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun generateBracket(
        tournamentId: String,
        uids: List<String>,
        names: List<String>
    ) {
        val matchCol = db.collection("tournaments").document(tournamentId).collection("bracket_matches")
        val pairs = (0 until uids.size step 2)
        var slot = 0
        for (i in pairs) {
            val aUid = uids[i]
            val aName = names.getOrElse(i) { "Player" }
            val bUid = uids.getOrElse(i + 1) { "" }
            val bName = if (bUid.isNotEmpty()) names.getOrElse(i + 1) { "Player" } else "BYE"
            val autoWin = bUid.isEmpty()
            matchCol.document("r1_s$slot").set(
                mapOf(
                    "tournamentId" to tournamentId,
                    "round" to 1L,
                    "slot" to slot.toLong(),
                    "playerAUid" to aUid,
                    "playerAName" to aName.take(30),
                    "playerBUid" to bUid,
                    "playerBName" to bName.take(30),
                    "winnerUid" to if (autoWin) aUid else "",
                    "winnerName" to if (autoWin) aName.take(30) else "",
                    "status" to if (autoWin) "COMPLETED" else "READY",
                    "roomId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            slot++
        }
        if (slot > 1) {
            matchCol.document("r2_s0").set(
                mapOf(
                    "tournamentId" to tournamentId,
                    "round" to 2L,
                    "slot" to 0L,
                    "playerAUid" to "",
                    "playerAName" to "TBD",
                    "playerBUid" to "",
                    "playerBName" to "TBD",
                    "winnerUid" to "",
                    "winnerName" to "",
                    "status" to "PENDING",
                    "roomId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun recordBracketWinner(
        tournament: TournamentDoc,
        match: BracketMatchDoc,
        winnerUid: String,
        winnerName: String
    ): Result<Unit> {
        val path = "tournaments/${tournament.id}/bracket_matches/${match.id}"
        return try {
            requireUserId()
            db.collection("tournaments").document(tournament.id)
                .collection("bracket_matches").document(match.id)
                .update(
                    mapOf(
                        "winnerUid" to winnerUid,
                        "winnerName" to winnerName.take(30),
                        "status" to "COMPLETED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            val nextRound = match.round + 1
            val nextDoc = db.collection("tournaments").document(tournament.id)
                .collection("bracket_matches").document("r${nextRound}_s0")
            val nextSnap = nextDoc.get().await()
            if (nextSnap.exists()) {
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (match.slot % 2L == 0L) {
                    updates["playerAUid"] = winnerUid
                    updates["playerAName"] = winnerName.take(30)
                } else {
                    updates["playerBUid"] = winnerUid
                    updates["playerBName"] = winnerName.take(30)
                }
                val otherA = if (match.slot % 2L == 0L) winnerUid else nextSnap.getString("playerAUid").orEmpty()
                val otherB = if (match.slot % 2L == 1L) winnerUid else nextSnap.getString("playerBUid").orEmpty()
                if (otherA.isNotBlank() && otherB.isNotBlank()) updates["status"] = "READY"
                nextDoc.update(updates).await()
            } else {
                db.collection("tournaments").document(tournament.id).update(
                    mapOf(
                        "status" to "COMPLETED",
                        "winnerUid" to winnerUid,
                        "winnerName" to winnerName.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (uid.isBlank() || auth.currentUser?.uid == uid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        fun sanitizeDisplayName(raw: String): String {
            val cleaned = raw.trim().replace(Regex("\\s+"), " ").take(30)
            return if (cleaned.length >= 2) cleaned else "Royal Player"
        }

        fun generateRoomCode(): String {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        }
    }
}
