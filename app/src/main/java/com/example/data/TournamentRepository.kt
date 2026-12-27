package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.ServerClock
import com.example.core.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class TournamentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private fun <T> observeCollection(
        path: String,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(path).snapshots()
                .map { snap -> mapper(snap.documents) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGames(): Flow<List<Game>> = observeCollection("games") { docs ->
        docs.mapNotNull { it.toObject(Game::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.sortOrder }
    }

    fun observeModes(): Flow<List<GameMode>> = observeCollection("modes") { docs ->
        docs.mapNotNull { it.toObject(GameMode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.sortOrder }
    }

    fun observeMatches(): Flow<List<TournamentMatch>> = observeCollection("matches") { docs ->
        docs.mapNotNull { it.toObject(TournamentMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.scheduledAtMillis }
    }

    fun observeResults(): Flow<List<MatchResult>> = observeCollection("results") { docs ->
        docs.mapNotNull { it.toObject(MatchResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.publishedAt?.toDate()?.time ?: 0L }
    }

    fun observeRules(): Flow<List<GameRule>> = observeCollection("rules") { docs ->
        docs.mapNotNull { it.toObject(GameRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.sortOrder }
    }

    fun observeTutorials(): Flow<List<TutorialVideo>> = observeCollection("tutorials") { docs ->
        docs.mapNotNull { it.toObject(TutorialVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.sortOrder }
    }

    fun observeBanners(): Flow<List<Banner>> = observeCollection("banners") { docs ->
        docs.mapNotNull { it.toObject(Banner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.sortOrder }
    }

    fun observeNotices(): Flow<List<Notice>> = observeCollection("notices") { docs ->
        docs.mapNotNull { it.toObject(Notice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.priority }
    }

    fun observeLeaderboards(): Flow<Map<String, Leaderboard>> = observeCollection("leaderboards") { docs ->
        docs.mapNotNull { it.toObject(Leaderboard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }.map { list -> list.associateBy { it.period } }

    fun observeParticipants(matchId: String): Flow<List<MatchParticipant>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/participants"
        emitAll(
            db.collection("matches").document(matchId).collection("participants")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.joinedAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSubmissions(matchId: String): Flow<List<EFootballSubmission>> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/submissions"
        emitAll(
            db.collection("matches").document(matchId).collection("submissions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(EFootballSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMySubmission(matchId: String): Flow<EFootballSubmission?> = flow {
        val uid = requireUserId()
        val path = "matches/$matchId/submissions/$uid"
        emitAll(
            db.collection("matches").document(matchId)
                .collection("submissions").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(EFootballSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun syncServerTime(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return ServerClock.syncWithFirestore(db, uid)
    }

    fun observeMyMatches(userId: String): Flow<List<UserMatchRef>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user query." }
        val path = "users/$userId/myMatches"
        emitAll(
            db.collection("users").document(userId).collection("myMatches")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserMatchRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.scheduledAtMillis }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchRoomCredentials(matchId: String): Result<RoomSecrets> {
        val path = "matches/$matchId/roomSecrets/credentials"
        return try {
            requireUserId()
            val snap = db.collection("matches").document(matchId)
                .collection("roomSecrets").document("credentials")
                .get().await()
            val secret = snap.toObject(RoomSecrets::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Room credentials not available yet."))
            Result.success(secret)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinMatch(
        match: TournamentMatch,
        user: UserProfile,
        inGameName: String,
        inGameUid: String,
        teamMembers: List<String>,
        teamName: String = "",
        partnerName: String = "",
        partnerUid: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val cleanIgn = inGameName.trim()
        val cleanUid = inGameUid.trim()
        val cleanPartnerName = partnerName.trim().take(60)
        val cleanPartnerUid = partnerUid.trim().take(60)
        if (cleanIgn.isEmpty() || cleanUid.isEmpty()) {
            return Result.failure(IllegalArgumentException("In-game name and UID are required."))
        }
        val path = "matches/${match.id}/participants/$uid"
        return try {
            db.runTransaction { tx ->
                val matchRef = db.collection("matches").document(match.id)
                val walletRef = db.collection("wallets").document(uid)
                val partRef = matchRef.collection("participants").document(uid)
                val myMatchRef = db.collection("users").document(uid).collection("myMatches").document(match.id)
                val userRef = db.collection("users").document(uid)

                val matchSnap = tx.get(matchRef)
                val walletSnap = tx.get(walletRef)
                val partSnap = tx.get(partRef)

                if (!matchSnap.exists()) throw IllegalStateException("Match not found.")
                if (partSnap.exists()) throw IllegalStateException("You have already joined this match.")

                val status = matchSnap.getString("status") ?: "UPCOMING"
                val scheduledAtMillis = matchSnap.getLong("scheduledAtMillis") ?: 0L
                val joinedCount = matchSnap.getLong("joinedCount") ?: 0L
                val maxPlayers = matchSnap.getLong("maxPlayers") ?: 0L
                val entryFee = (matchSnap.getDouble("entryFee") ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0

                if (status != "UPCOMING") throw IllegalStateException("Match is no longer open for joining.")
                if (scheduledAtMillis > 0L && ServerClock.nowMillis() >= scheduledAtMillis) {
                    throw IllegalStateException("Match has already started. Joining is closed.")
                }
                if (joinedCount >= maxPlayers) throw IllegalStateException("Match slots are full.")

                val depBal = (walletSnap.getDouble("depositBalance") ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val winBal = (walletSnap.getDouble("winningBalance") ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                val totalBal = depBal + winBal
                if (totalBal < entryFee) {
                    throw IllegalStateException("Insufficient balance. Please Add Money first.")
                }

                val fromDep = minOf(depBal, entryFee)
                val newDep = (depBal - fromDep).coerceAtLeast(0.0)
                val newWin = (winBal - (entryFee - fromDep)).coerceAtLeast(0.0)
                val now = FieldValue.serverTimestamp()

                if (walletSnap.exists()) {
                    tx.update(
                        walletRef,
                        mapOf(
                            "depositBalance" to newDep,
                            "winningBalance" to newWin,
                            "updatedAt" to now,
                        )
                    )
                } else {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to uid,
                            "depositBalance" to 0.0,
                            "winningBalance" to 0.0,
                            "updatedAt" to now,
                        )
                    )
                }

                tx.update(
                    matchRef,
                    mapOf(
                        "joinedCount" to (joinedCount + 1L),
                        "updatedAt" to now,
                    )
                )

                val combinedMembers = buildList {
                    if (cleanPartnerName.isNotBlank() || cleanPartnerUid.isNotBlank()) {
                        val pEntry = listOfNotNull(
                            cleanPartnerName.takeIf { it.isNotBlank() },
                            cleanPartnerUid.takeIf { it.isNotBlank() }?.let { "UID: $it" }
                        ).joinToString(" • ")
                        if (pEntry.isNotBlank()) add(pEntry)
                    }
                    teamMembers.filter { it.isNotBlank() }.forEach { add(it.trim()) }
                }.distinct().take(6)

                val participantMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "matchId" to match.id,
                    "username" to user.username.ifBlank { "Player" },
                    "playerCode" to user.playerCode,
                    "inGameName" to cleanIgn,
                    "inGameUid" to cleanUid,
                    "teamMembers" to combinedMembers,
                    "kills" to 0L,
                    "position" to 0L,
                    "winningAmount" to 0.0,
                    "paidEntryFee" to entryFee,
                    "joinedAt" to now,
                    "updatedAt" to now,
                )
                if (cleanPartnerName.isNotBlank()) {
                    participantMap["partnerName"] = cleanPartnerName
                }
                if (cleanPartnerUid.isNotBlank()) {
                    participantMap["partnerUid"] = cleanPartnerUid
                }
                if (teamName.isNotBlank()) {
                    participantMap["teamName"] = teamName.trim()
                }
                tx.set(partRef, participantMap)

                tx.set(
                    myMatchRef,
                    mapOf(
                        "userId" to uid,
                        "matchId" to match.id,
                        "matchNumber" to match.matchNumber,
                        "title" to match.title,
                        "gameName" to match.gameName,
                        "modeName" to match.modeName,
                        "scheduledAtMillis" to match.scheduledAtMillis,
                        "entryFee" to entryFee,
                        "prizePool" to match.prizePool,
                        "status" to status,
                        "inGameName" to cleanIgn,
                        "joinedAt" to now,
                    )
                )

                val userUpdates = mutableMapOf<String, Any>(
                    "matchesPlayed" to (user.matchesPlayed + 1L),
                    "updatedAt" to now,
                )
                if (user.inGameName.isBlank()) userUpdates["inGameName"] = cleanIgn
                if (user.inGameUid.isBlank()) userUpdates["inGameUid"] = cleanUid
                tx.update(userRef, userUpdates)

                if (entryFee > 0.0) {
                    val txDoc = db.collection("transactions").document()
                    tx.set(
                        txDoc,
                        mapOf(
                            "userId" to uid,
                            "type" to "ENTRY_FEE",
                            "amount" to -entryFee,
                            "balanceAfter" to (newDep + newWin),
                            "referenceId" to match.id,
                            "description" to "Joined ${match.matchNumber} (${match.modeName})",
                            "createdAt" to now,
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitEFootballResult(
        matchId: String,
        username: String,
        teamName: String,
        roomCode: String,
        claimedScore: String,
        screenshotUri: String,
        disputeReason: String,
        claimedKills: Long = 0L,
        claimedRank: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val path = "matches/$matchId/submissions/$uid"
        return try {
            val status = if (disputeReason.isNotBlank()) "DISPUTED" else "PENDING"
            val now = FieldValue.serverTimestamp()
            val cleanScore = claimedScore.trim().ifBlank {
                if (claimedRank > 0L || claimedKills > 0L) "Rank #$claimedRank • $claimedKills Kills" else "Submitted"
            }.take(80)
            val safeKills = claimedKills.coerceIn(0L, 99L)
            val safeRank = claimedRank.coerceIn(0L, 200L)
            val cleanTeam = teamName.trim().ifBlank { "Player" }.take(80)
            val cleanRoom = roomCode.trim().ifBlank { "N/A" }.take(40)
            val cleanShot = screenshotUri.trim().take(145_000)

            val commonFields = mutableMapOf<String, Any>(
                "teamName" to cleanTeam,
                "roomCode" to cleanRoom,
                "claimedScore" to cleanScore,
                "claimedKills" to safeKills,
                "claimedRank" to safeRank,
                "status" to status,
                "updatedAt" to now,
            )
            if (cleanShot.isNotBlank()) commonFields["screenshotUri"] = cleanShot
            if (disputeReason.isNotBlank()) commonFields["disputeReason"] = disputeReason.trim().take(380)

            val subRef = db.collection("matches").document(matchId)
                .collection("submissions").document(uid)
            val existing = subRef.get().await()
            if (existing.exists()) {
                subRef.update(commonFields).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "matchId" to matchId,
                    "username" to username.ifBlank { "Player" },
                    "createdAt" to now,
                )
                payload.putAll(commonFields)
                subRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun forceSyncServer(userId: String): Result<Unit> = try {
        withTimeoutOrNull(4500L) {
            supervisorScope {
                listOf(
                    async { runCatching { db.collection("games").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("modes").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("matches").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("results").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("banners").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("notices").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("rules").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("tutorials").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("leaderboards").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("paymentMethods").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("settings").document("app_config").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("users").document(userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("wallets").document(userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("users").document(userId).collection("myMatches").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("notifications").whereEqualTo("userId", userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("notifications").whereEqualTo("userId", "ALL").get(Source.SERVER).await() } },
                    async { runCatching { db.collection("deposits").whereEqualTo("userId", userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("withdrawals").whereEqualTo("userId", userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("transactions").whereEqualTo("userId", userId).get(Source.SERVER).await() } },
                    async { runCatching { db.collection("tickets").whereEqualTo("userId", userId).get(Source.SERVER).await() } }
                ).awaitAll()
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
