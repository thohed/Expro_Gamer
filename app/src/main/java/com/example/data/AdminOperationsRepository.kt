package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdminOperationsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireAdminActor(): Pair<String, String> {
        val user = auth.currentUser ?: throw IllegalStateException("Admin session required.")
        return user.uid to (user.email ?: "admin")
    }

    private fun <T> observeAdminList(
        path: String,
        mapper: (List<DocumentSnapshot>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Auth required.")
        emitAll(
            db.collection(path).snapshots()
                .map { mapper(it.documents) }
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

    fun observeAllUsers(): Flow<List<UserProfile>> = observeAdminList("users") { docs ->
        docs.mapNotNull { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAllWallets(): Flow<Map<String, Wallet>> = observeAdminList("wallets") { docs ->
        docs.mapNotNull { it.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }.map { list -> list.associateBy { it.userId } }

    fun observeAllDeposits(): Flow<List<DepositRequest>> = observeAdminList("deposits") { docs ->
        docs.mapNotNull { it.toObject(DepositRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun observeAllWithdrawals(): Flow<List<WithdrawalRequest>> = observeAdminList("withdrawals") { docs ->
        docs.mapNotNull { it.toObject(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun observeAllTickets(): Flow<List<SupportTicket>> = observeAdminList("tickets") { docs ->
        docs.mapNotNull { it.toObject(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun observeAdmins(): Flow<List<AdminAssignment>> = observeAdminList("admins") { docs ->
        docs.mapNotNull { it.toObject(AdminAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = observeAdminList("auditLogs") { docs ->
        docs.mapNotNull { it.toObject(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun observeAllPaymentMethods(): Flow<List<PaymentMethod>> = observeAdminList("paymentMethods") { docs ->
        docs.mapNotNull { it.toObject(PaymentMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedBy { it.name.lowercase() }
    }

    fun observeAllNotifications(): Flow<List<AppNotification>> = observeAdminList("notifications") { docs ->
        docs.mapNotNull { it.toObject(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    private suspend fun writeAuditLog(
        actorRole: String,
        module: String,
        action: String,
        targetId: String,
        summary: String,
        oldValue: String = "",
        newValue: String = ""
    ) {
        val (uid, email) = requireAdminActor()
        val payload = mutableMapOf<String, Any>(
            "actorId" to uid,
            "actorEmail" to email,
            "actorRole" to actorRole.ifBlank { "Admin" },
            "module" to module,
            "action" to action,
            "targetId" to targetId,
            "summary" to summary.take(380),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (oldValue.isNotBlank()) payload["oldValue"] = oldValue.take(900)
        if (newValue.isNotBlank()) payload["newValue"] = newValue.take(900)
        db.collection("auditLogs").document().set(payload).await()
    }

    suspend fun saveGame(
        actorRole: String,
        gameId: String?,
        name: String,
        nameBn: String,
        slug: String,
        bannerKey: String,
        bannerUrl: String = "",
        active: Boolean = true
    ): Result<Unit> = runSafe(OperationType.WRITE, "games") {
        val now = FieldValue.serverTimestamp()
        val id = gameId?.takeIf { it.isNotBlank() } ?: slug.lowercase().replace(Regex("[^a-z0-9_]+"), "_").ifBlank { "game_${System.currentTimeMillis()}" }
        val ref = db.collection("games").document(id)
        val exists = ref.get().await().exists()
        val cleanUrl = bannerUrl.trim().take(145000)
        if (exists) {
            ref.update(
                mapOf(
                    "name" to name.trim().uppercase(),
                    "nameBn" to nameBn.trim().ifBlank { name.trim() },
                    "slug" to id,
                    "bannerKey" to bannerKey,
                    "bannerUrl" to cleanUrl,
                    "active" to active,
                    "updatedAt" to now,
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "name" to name.trim().uppercase(),
                    "nameBn" to nameBn.trim().ifBlank { name.trim() },
                    "slug" to id,
                    "bannerKey" to bannerKey,
                    "bannerUrl" to cleanUrl,
                    "sortOrder" to 10L,
                    "active" to active,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
        writeAuditLog(actorRole, "games", if (exists) "EDIT" else "CREATE", id, "Saved game $name")
    }

    suspend fun deleteGame(actorRole: String, gameId: String, gameName: String): Result<Unit> =
        runSafe(OperationType.DELETE, "games/$gameId") {
            db.collection("games").document(gameId).delete().await()
            writeAuditLog(actorRole, "games", "DELETE", gameId, "Deleted game $gameName")
        }

    suspend fun saveMode(
        actorRole: String,
        modeId: String?,
        gameId: String,
        name: String,
        nameBn: String,
        tag: String,
        defaultType: String,
        bannerKey: String,
        bannerUrl: String = "",
        active: Boolean = true
    ): Result<Unit> = runSafe(OperationType.WRITE, "modes") {
        val now = FieldValue.serverTimestamp()
        val id = modeId?.takeIf { it.isNotBlank() }
            ?: "${gameId}_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}".take(48)
        val ref = db.collection("modes").document(id)
        val exists = ref.get().await().exists()
        val cleanUrl = bannerUrl.trim().take(145000)
        if (exists) {
            ref.update(
                mapOf(
                    "gameId" to gameId,
                    "name" to name.trim().uppercase(),
                    "nameBn" to nameBn.trim().ifBlank { name.trim() },
                    "tag" to tag.trim().uppercase().ifBlank { "CUSTOM" },
                    "defaultType" to defaultType,
                    "bannerKey" to bannerKey,
                    "bannerUrl" to cleanUrl,
                    "active" to active,
                    "updatedAt" to now,
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "gameId" to gameId,
                    "name" to name.trim().uppercase(),
                    "nameBn" to nameBn.trim().ifBlank { name.trim() },
                    "tag" to tag.trim().uppercase().ifBlank { "CUSTOM" },
                    "defaultType" to defaultType,
                    "bannerKey" to bannerKey,
                    "bannerUrl" to cleanUrl,
                    "sortOrder" to 20L,
                    "active" to active,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
        writeAuditLog(actorRole, "games", if (exists) "EDIT" else "CREATE", id, "Saved mode/category $name")
    }

    suspend fun deleteMode(actorRole: String, modeId: String, modeName: String): Result<Unit> =
        runSafe(OperationType.DELETE, "modes/$modeId") {
            db.collection("modes").document(modeId).delete().await()
            writeAuditLog(actorRole, "games", "DELETE", modeId, "Deleted mode/category $modeName")
        }

    suspend fun createOrBulkCreateMatches(
        actorRole: String,
        title: String,
        titleBn: String,
        game: Game,
        mode: GameMode,
        mapName: String,
        platform: String,
        matchType: String,
        startMillis: Long,
        entryFee: Double,
        perKillReward: Double,
        prizePool: Double,
        maxPlayers: Long,
        repeatCount: Int = 1,
        intervalMinutes: Long = 30L,
        roomId: String = "TBD",
        roomPass: String = "TBD",
        releaseMode: String = "BEFORE_5",
        durationMinutes: Long = 30L,
        prizeBreakdown: List<PrizeTier> = emptyList(),
        eventBannerMode: String = "AUTO",
        countdownStartAtMillis: Long = 0L,
        bannerUrl: String = "",
    ): Result<Int> = runSafe(OperationType.CREATE, "matches") {
        val now = FieldValue.serverTimestamp()
        val count = repeatCount.coerceIn(1, 10)
        val safeDuration = durationMinutes.coerceIn(5L, 720L)
        val cleanBannerUrl = bannerUrl.trim().take(145000)
        val batch = db.batch()
        val baseNum = (System.currentTimeMillis() / 1000L) % 900000L + 100000L
        val isEf = game.slug.contains("efootball", ignoreCase = true) || game.id.contains("efootball", ignoreCase = true)
        val immediate = releaseMode == "IMMEDIATE"
        val cleanBannerMode = if (eventBannerMode in listOf("AUTO", "COMING_SOON", "COUNTDOWN", "LIVE", "ENDED")) eventBannerMode else "AUTO"
        val resolvedStatus = when {
            cleanBannerMode == "LIVE" || immediate -> "LIVE"
            cleanBannerMode == "ENDED" -> "COMPLETED"
            else -> "UPCOMING"
        }
        val resolvedBreakdown = if (prizeBreakdown.isNotEmpty()) {
            prizeBreakdown.map { mapOf("rank" to it.rank, "label" to it.label, "amount" to it.amount) }
        } else {
            listOf(
                mapOf("rank" to 1L, "label" to "1st Place", "amount" to (prizePool * 0.5).toInt().toDouble()),
                mapOf("rank" to 2L, "label" to "2nd Place", "amount" to (prizePool * 0.3).toInt().toDouble()),
                mapOf("rank" to 3L, "label" to "3rd Place", "amount" to (prizePool * 0.2).toInt().toDouble()),
            )
        }

        for (i in 0 until count) {
            val sched = startMillis + (i * intervalMinutes * 60_000L)
            val endAt = sched + safeDuration * 60_000L
            val unlockAt = when (releaseMode) {
                "IMMEDIATE" -> System.currentTimeMillis()
                "AFTER_5" -> sched + 5 * 60_000L
                "AFTER_10" -> sched + 10 * 60_000L
                else -> (sched - 300_000L).coerceAtLeast(0L)
            }
            val rulesSummary = when (releaseMode) {
                "AFTER_5" -> "Fair play enforced. Room ID & Password release 5 minutes after match start."
                "AFTER_10" -> "Fair play enforced. Room ID & Password release 10 minutes after match start."
                "IMMEDIATE" -> "Fair play enforced. Room ID & Password are unlocked immediately."
                else -> "Fair play enforced. Room credentials unlock 5 minutes prior."
            }
            val matchDoc = db.collection("matches").document()
            val num = "#${baseNum + i}"
            batch.set(
                matchDoc,
                mapOf(
                    "matchNumber" to num,
                    "title" to title.trim(),
                    "titleBn" to titleBn.trim().ifBlank { title.trim() },
                    "gameId" to game.id,
                    "gameName" to game.name,
                    "modeId" to mode.id,
                    "modeName" to mode.name,
                    "modeTag" to mode.tag,
                    "mapName" to mapName,
                    "platform" to platform,
                    "matchType" to matchType,
                    "scheduledAtMillis" to sched,
                    "durationMinutes" to safeDuration,
                    "endAtMillis" to endAt,
                    "entryFee" to entryFee,
                    "perKillReward" to perKillReward,
                    "prizePool" to prizePool,
                    "prizeBreakdown" to resolvedBreakdown,
                    "maxPlayers" to maxPlayers,
                    "joinedCount" to 0L,
                    "rulesSummary" to rulesSummary,
                    "status" to resolvedStatus,
                    "roomReleaseMinutesBefore" to if (releaseMode == "BEFORE_5") 5L else 0L,
                    "roomUnlockAtMillis" to unlockAt,
                    "roomReleased" to immediate,
                    "eventBannerMode" to cleanBannerMode,
                    "countdownStartAtMillis" to countdownStartAtMillis.coerceAtLeast(0L),
                    "bannerUrl" to cleanBannerUrl,
                    "eFootball" to isEf,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                matchDoc.collection("roomSecrets").document("credentials"),
                mapOf(
                    "roomId" to roomId.ifBlank { "TBD" },
                    "roomPassword" to roomPass.ifBlank { "TBD" },
                    "released" to immediate,
                    "unlockAtMillis" to unlockAt,
                    "updatedAt" to now,
                )
            )
        }
        batch.commit().await()
        writeAuditLog(actorRole, "matches", "CREATE", title, "Created $count match(es) for ${mode.name} ($matchType)")
        count
    }

    suspend fun updateMatch(
        actorRole: String,
        match: TournamentMatch,
        title: String,
        titleBn: String,
        game: Game,
        mode: GameMode,
        mapName: String,
        matchType: String,
        scheduledAtMillis: Long,
        durationMinutes: Long,
        entryFee: Double,
        perKillReward: Double,
        prizePool: Double,
        maxPlayers: Long,
        status: String,
        releaseMode: String = "KEEP",
        roomId: String? = null,
        roomPass: String? = null,
        prizeBreakdown: List<PrizeTier> = emptyList(),
        eventBannerMode: String = match.eventBannerMode,
        countdownStartAtMillis: Long = match.countdownStartAtMillis,
        bannerUrl: String = match.bannerUrl,
    ): Result<Unit> = runSafe(OperationType.UPDATE, "matches/${match.id}") {
        val now = FieldValue.serverTimestamp()
        val nowMillis = System.currentTimeMillis()
        val cleanBannerUrl = bannerUrl.trim().take(145000)
        val safeTitle = title.trim().ifBlank { match.title }.let { if (it.length < 2) "CUSTOM MATCH" else it }.take(150)
        val safeTitleBn = titleBn.trim().ifBlank { safeTitle }.take(150)
        val safeMap = mapName.trim().ifBlank { match.mapName.ifBlank { "Bermuda" } }.take(60)
        val safeType = matchType.trim().ifBlank { match.matchType.ifBlank { "Solo Match" } }.take(30)
        val safeDuration = durationMinutes.coerceIn(5L, 720L)
        val safeMaxPlayers = maxPlayers.coerceAtLeast(maxOf(2L, match.joinedCount)).coerceAtMost(200L)
        val safeFee = entryFee.coerceAtLeast(0.0)
        val safeKill = perKillReward.coerceAtLeast(0.0)
        val safePrize = prizePool.coerceAtLeast(0.0)
        val cleanBannerMode = if (eventBannerMode in listOf("AUTO", "COMING_SOON", "COUNTDOWN", "LIVE", "ENDED")) eventBannerMode else "AUTO"
        val safeStatus = if (status in listOf("UPCOMING", "LIVE", "COMPLETED", "CANCELLED")) status else match.status
        val endAt = scheduledAtMillis + safeDuration * 60_000L
        val isEf = game.slug.contains("efootball", ignoreCase = true) || game.id.contains("efootball", ignoreCase = true)

        val effectiveReleased = when (releaseMode) {
            "IMMEDIATE" -> true
            "AFTER_5", "AFTER_10", "BEFORE_5" -> false
            else -> match.roomReleased
        }
        val unlockAt = when (releaseMode) {
            "IMMEDIATE" -> nowMillis
            "AFTER_5" -> scheduledAtMillis + 5 * 60_000L
            "AFTER_10" -> scheduledAtMillis + 10 * 60_000L
            "BEFORE_5" -> (scheduledAtMillis - 300_000L).coerceAtLeast(0L)
            else -> match.roomUnlockAtMillis
        }
        val releaseMinsBefore = when (releaseMode) {
            "BEFORE_5" -> 5L
            "IMMEDIATE", "AFTER_5", "AFTER_10" -> 0L
            else -> match.roomReleaseMinutesBefore
        }
        val rulesSummary = when (releaseMode) {
            "AFTER_5" -> "Fair play enforced. Room ID & Password release 5 minutes after match start."
            "AFTER_10" -> "Fair play enforced. Room ID & Password release 10 minutes after match start."
            "IMMEDIATE" -> "Fair play enforced. Room ID & Password are unlocked immediately."
            "BEFORE_5" -> "Fair play enforced. Room credentials unlock 5 minutes prior."
            else -> match.rulesSummary
        }

        val resolvedUpdateBreakdown = if (prizeBreakdown.isNotEmpty()) {
            prizeBreakdown.map { mapOf("rank" to it.rank, "label" to it.label, "amount" to it.amount) }
        } else {
            listOf(
                mapOf("rank" to 1L, "label" to "1st Place", "amount" to (safePrize * 0.5).toInt().toDouble()),
                mapOf("rank" to 2L, "label" to "2nd Place", "amount" to (safePrize * 0.3).toInt().toDouble()),
                mapOf("rank" to 3L, "label" to "3rd Place", "amount" to (safePrize * 0.2).toInt().toDouble()),
            )
        }

        val matchRef = db.collection("matches").document(match.id)
        matchRef.update(
            mapOf(
                "title" to safeTitle,
                "titleBn" to safeTitleBn,
                "gameId" to game.id,
                "gameName" to game.name,
                "modeId" to mode.id,
                "modeName" to mode.name,
                "modeTag" to mode.tag,
                "mapName" to safeMap,
                "matchType" to safeType,
                "scheduledAtMillis" to scheduledAtMillis,
                "durationMinutes" to safeDuration,
                "endAtMillis" to endAt,
                "entryFee" to safeFee,
                "perKillReward" to safeKill,
                "prizePool" to safePrize,
                "prizeBreakdown" to resolvedUpdateBreakdown,
                "maxPlayers" to safeMaxPlayers,
                "rulesSummary" to rulesSummary,
                "status" to safeStatus,
                "roomReleaseMinutesBefore" to releaseMinsBefore,
                "roomUnlockAtMillis" to unlockAt,
                "roomReleased" to effectiveReleased,
                "eventBannerMode" to cleanBannerMode,
                "countdownStartAtMillis" to countdownStartAtMillis.coerceAtLeast(0L),
                "bannerUrl" to cleanBannerUrl,
                "eFootball" to isEf,
                "updatedAt" to now,
            )
        ).await()

        val cleanRoomId = roomId?.trim().orEmpty()
        val cleanRoomPass = roomPass?.trim().orEmpty()
        if (cleanRoomId.isNotBlank() || cleanRoomPass.isNotBlank()) {
            val secretRef = matchRef.collection("roomSecrets").document("credentials")
            secretRef.set(
                mapOf(
                    "roomId" to cleanRoomId.ifBlank { "TBD" },
                    "roomPassword" to cleanRoomPass.ifBlank { "TBD" },
                    "released" to effectiveReleased,
                    "unlockAtMillis" to unlockAt,
                    "updatedAt" to now,
                )
            ).await()
        }

        if (releaseMode == "IMMEDIATE" && !match.roomReleased) {
            runCatching {
                val partsSnap = matchRef.collection("participants").get().await()
                if (!partsSnap.isEmpty) {
                    val notifBatch = db.batch()
                    partsSnap.documents.forEach { doc ->
                        val notifDoc = db.collection("notifications").document()
                        val credsBodyEn = if (cleanRoomId.isNotBlank()) {
                            "Room ID: $cleanRoomId | Pass: ${cleanRoomPass.ifBlank { "TBD" }} — Tap to copy & join now!"
                        } else {
                            "$safeTitle room credentials updated & released! Tap to view."
                        }
                        val credsBodyBn = if (cleanRoomId.isNotBlank()) {
                            "${match.matchNumber} রুম আইডি: $cleanRoomId | পাসওয়ার্ড: ${cleanRoomPass.ifBlank { "TBD" }} — কপি করে গেমে জয়েন করুন!"
                        } else {
                            "${match.matchNumber} রুম আপডেট ও রিলিজ করা হয়েছে!"
                        }
                        notifBatch.set(
                            notifDoc,
                            mapOf(
                                "userId" to doc.id,
                                "matchId" to match.id,
                                "titleEn" to "Room Updated & Released (${match.matchNumber})",
                                "titleBn" to "রুম আপডেট ও রিলিজ হয়েছে (${match.matchNumber})",
                                "bodyEn" to credsBodyEn,
                                "bodyBn" to credsBodyBn,
                                "type" to "ROOM_RELEASED",
                                "createdAt" to now,
                            )
                        )
                    }
                    notifBatch.commit().await()
                }
            }
        }

        writeAuditLog(actorRole, "matches", "EDIT", match.id, "Updated room ${match.matchNumber}: $safeTitle ($safeStatus)")
    }

    suspend fun getRoomCredentials(matchId: String): Result<RoomSecrets?> =
        runSafe(OperationType.GET, "matches/$matchId/roomSecrets/credentials") {
            val snap = db.collection("matches").document(matchId)
                .collection("roomSecrets").document("credentials")
                .get().await()
            if (!snap.exists()) null
            else snap.toObject(RoomSecrets::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    suspend fun releaseRoomCredentials(
        actorRole: String,
        matchId: String,
        roomId: String,
        roomPassword: String,
        releaseNow: Boolean,
        releaseTiming: String = if (releaseNow) "IMMEDIATE" else "BEFORE_5"
    ): Result<Unit> = runSafe(OperationType.UPDATE, "matches/$matchId/roomSecrets") {
        val now = FieldValue.serverTimestamp()
        val nowMillis = System.currentTimeMillis()
        val matchRef = db.collection("matches").document(matchId)
        val secretRef = matchRef.collection("roomSecrets").document("credentials")
        val matchSnap = matchRef.get().await()
        val sched = matchSnap.getLong("scheduledAtMillis") ?: nowMillis
        val effectiveReleaseNow = releaseNow || releaseTiming == "IMMEDIATE"
        val unlockAt = when {
            effectiveReleaseNow -> nowMillis
            releaseTiming == "AFTER_5" -> sched + 5 * 60_000L
            releaseTiming == "AFTER_10" -> sched + 10 * 60_000L
            else -> (sched - 5 * 60_000L).coerceAtLeast(0L)
        }
        val currentStatus = matchSnap.getString("status") ?: "UPCOMING"
        val nextStatus = if (effectiveReleaseNow && currentStatus == "UPCOMING") "LIVE" else currentStatus

        secretRef.set(
            mapOf(
                "roomId" to roomId.trim(),
                "roomPassword" to roomPassword.trim(),
                "released" to effectiveReleaseNow,
                "unlockAtMillis" to unlockAt,
                "updatedAt" to now,
            )
        ).await()
        matchRef.update(
            mapOf(
                "roomReleased" to effectiveReleaseNow,
                "roomUnlockAtMillis" to unlockAt,
                "roomReleaseMinutesBefore" to if (releaseTiming == "BEFORE_5") 5L else 0L,
                "status" to nextStatus,
                "updatedAt" to now,
            )
        ).await()

        runCatching {
            val matchNum = matchSnap.getString("matchNumber") ?: matchId
            val partsSnap = matchRef.collection("participants").get().await()
            if (!partsSnap.isEmpty && effectiveReleaseNow) {
                val notifBatch = db.batch()
                partsSnap.documents.forEach { doc ->
                    val notifDoc = db.collection("notifications").document()
                    notifBatch.set(
                        notifDoc,
                        mapOf(
                            "userId" to doc.id,
                            "matchId" to matchId,
                            "titleEn" to "Room ID & Password Released ($matchNum)",
                            "titleBn" to "রুম আইডি ও পাসওয়ার্ড দেওয়া হয়েছে ($matchNum)",
                            "bodyEn" to "Room ID: ${roomId.trim()} | Pass: ${roomPassword.trim()} — Tap to copy & join now!",
                            "bodyBn" to "$matchNum রুম আইডি: ${roomId.trim()} | পাসওয়ার্ড: ${roomPassword.trim()} — কপি করে গেমে জয়েন করুন!",
                            "type" to "ROOM_RELEASED",
                            "createdAt" to now,
                        )
                    )
                }
                notifBatch.commit().await()
            } else if (!partsSnap.isEmpty && (releaseTiming == "AFTER_5" || releaseTiming == "AFTER_10")) {
                val mins = if (releaseTiming == "AFTER_10") "10" else "5"
                val minsBn = if (releaseTiming == "AFTER_10") "১০" else "৫"
                val notifBatch = db.batch()
                partsSnap.documents.forEach { doc ->
                    val notifDoc = db.collection("notifications").document()
                    notifBatch.set(
                        notifDoc,
                        mapOf(
                            "userId" to doc.id,
                            "matchId" to matchId,
                            "titleEn" to "Room Vault Scheduled ($matchNum)",
                            "titleBn" to "রুম আইডি সময় নির্ধারিত হয়েছে ($matchNum)",
                            "bodyEn" to "Room ID & Password will unlock $mins minutes after match start. You will be alerted automatically!",
                            "bodyBn" to "ম্যাচ শুরুর $minsBn মিনিট পর রুম আইডি ও পাসওয়ার্ড অটো আনলক হবে।",
                            "type" to "MATCH_STARTING",
                            "createdAt" to now,
                        )
                    )
                }
                notifBatch.commit().await()
            }
        }
        writeAuditLog(actorRole, "roomRelease", "RELEASE", matchId, "Room vault updated ($releaseTiming, released=$effectiveReleaseNow)")
    }

    suspend fun deleteMatch(actorRole: String, match: TournamentMatch): Result<Int> =
        runSafe(OperationType.DELETE, "matches/${match.id}") {
            val matchRef = db.collection("matches").document(match.id)
            val partsSnap = matchRef.collection("participants").get().await()
            val shouldRefund = match.status in listOf("UPCOMING", "LIVE")
            val now = FieldValue.serverTimestamp()

            if (partsSnap.documents.isNotEmpty()) {
                if (shouldRefund) {
                    db.runTransaction { tx ->
                        val walletRefs = partsSnap.documents.map { it.id to db.collection("wallets").document(it.id) }
                        val walletSnaps = walletRefs.associate { (uid, ref) -> uid to tx.get(ref) }
                        for (pDoc in partsSnap.documents) {
                            val uid = pDoc.id
                            val paid = pDoc.getDouble("paidEntryFee") ?: 0.0
                            if (paid > 0.0) {
                                val wSnap = walletSnaps[uid]
                                val dep = wSnap?.getDouble("depositBalance") ?: 0.0
                                val win = wSnap?.getDouble("winningBalance") ?: 0.0
                                val newDep = dep + paid
                                tx.set(
                                    db.collection("wallets").document(uid),
                                    mapOf("userId" to uid, "depositBalance" to newDep, "winningBalance" to win, "updatedAt" to now)
                                )
                                tx.set(
                                    db.collection("transactions").document(),
                                    mapOf(
                                        "userId" to uid,
                                        "type" to "REFUND",
                                        "amount" to paid,
                                        "balanceAfter" to (newDep + win),
                                        "referenceId" to match.id,
                                        "description" to "Refund for deleted room ${match.matchNumber}",
                                        "createdAt" to now,
                                    )
                                )
                            }
                        }
                    }.await()
                }
                val cleanupBatch = db.batch()
                partsSnap.documents.forEach { pDoc ->
                    cleanupBatch.delete(pDoc.reference)
                    cleanupBatch.delete(db.collection("users").document(pDoc.id).collection("myMatches").document(match.id))
                }
                cleanupBatch.commit().await()
            }

            runCatching {
                val subsSnap = matchRef.collection("submissions").get().await()
                if (!subsSnap.isEmpty) {
                    val subBatch = db.batch()
                    subsSnap.documents.forEach { subBatch.delete(it.reference) }
                    subBatch.commit().await()
                }
            }

            val secretRef = matchRef.collection("roomSecrets").document("credentials")
            val secretExists = runCatching { secretRef.get().await().exists() }.getOrDefault(false)
            val deleteBatch = db.batch()
            if (secretExists) {
                deleteBatch.delete(secretRef)
            }
            deleteBatch.delete(matchRef)
            deleteBatch.commit().await()

            writeAuditLog(
                actorRole,
                "matches",
                "DELETE",
                match.id,
                "Deleted room ${match.matchNumber} (${match.title}), participants=${partsSnap.size()}"
            )
            partsSnap.size()
        }

    suspend fun cancelMatchWithAutoRefund(actorRole: String, match: TournamentMatch): Result<Int> =
        runSafe(OperationType.UPDATE, "matches/${match.id}") {
            val partsSnap = db.collection("matches").document(match.id).collection("participants").get().await()
            val now = FieldValue.serverTimestamp()
            db.runTransaction { tx ->
                val matchRef = db.collection("matches").document(match.id)
                val walletRefs = partsSnap.documents.map { it.id to db.collection("wallets").document(it.id) }
                val walletSnaps = walletRefs.map { (uid, ref) -> uid to tx.get(ref) }.toMap()

                tx.update(matchRef, mapOf("status" to "CANCELLED", "updatedAt" to now))
                for (pDoc in partsSnap.documents) {
                    val uid = pDoc.id
                    val paid = pDoc.getDouble("paidEntryFee") ?: 0.0
                    val wSnap = walletSnaps[uid]
                    val dep = wSnap?.getDouble("depositBalance") ?: 0.0
                    val win = wSnap?.getDouble("winningBalance") ?: 0.0
                    if (paid > 0.0) {
                        val newDep = dep + paid
                        tx.set(
                            db.collection("wallets").document(uid),
                            mapOf("userId" to uid, "depositBalance" to newDep, "winningBalance" to win, "updatedAt" to now)
                        )
                        tx.set(
                            db.collection("transactions").document(),
                            mapOf(
                                "userId" to uid,
                                "type" to "REFUND",
                                "amount" to paid,
                                "balanceAfter" to (newDep + win),
                                "referenceId" to match.id,
                                "description" to "Auto-refund for cancelled ${match.matchNumber}",
                                "createdAt" to now,
                            )
                        )
                    }
                    tx.update(
                        db.collection("users").document(uid).collection("myMatches").document(match.id),
                        mapOf("status" to "CANCELLED")
                    )
                }
            }.await()
            writeAuditLog(actorRole, "matches", "CANCEL_REFUND", match.id, "Cancelled ${match.matchNumber}, refunded ${partsSnap.size()} players")
            partsSnap.size()
        }

    suspend fun endMatchNow(actorRole: String, match: TournamentMatch): Result<Unit> =
        runSafe(OperationType.UPDATE, "matches/${match.id}") {
            val now = FieldValue.serverTimestamp()
            val endedMillis = System.currentTimeMillis()
            val matchRef = db.collection("matches").document(match.id)
            matchRef.update(
                mapOf(
                    "status" to "COMPLETED",
                    "eventBannerMode" to "ENDED",
                    "endAtMillis" to endedMillis,
                    "updatedAt" to now,
                )
            ).await()

            runCatching {
                val partsSnap = matchRef.collection("participants").get().await()
                if (!partsSnap.isEmpty) {
                    val batch = db.batch()
                    partsSnap.documents.forEach { pDoc ->
                        val uid = pDoc.id
                        batch.update(
                            db.collection("users").document(uid).collection("myMatches").document(match.id),
                            mapOf("status" to "COMPLETED")
                        )
                        val notifDoc = db.collection("notifications").document()
                        batch.set(
                            notifDoc,
                            mapOf(
                                "userId" to uid,
                                "matchId" to match.id,
                                "titleEn" to "Match Ended • Submit Proof (${match.matchNumber})",
                                "titleBn" to "ম্যাচ শেষ হয়েছে • প্রমাণ জমা দিন (${match.matchNumber})",
                                "bodyEn" to "Submit your Kills, Rank/Score & Screenshot proof on the match page to receive your prize!",
                                "bodyBn" to "আপনার কিল, র‍্যাংক/স্কোর ও স্ক্রিনশট প্রমাণ জমা দিন পুরস্কার পেতে!",
                                "type" to "MATCH_ENDED",
                                "createdAt" to now,
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
            writeAuditLog(actorRole, "matches", "END_MATCH", match.id, "Ended match ${match.matchNumber}")
        }

    suspend fun setMatchEvent(
        actorRole: String,
        match: TournamentMatch,
        eventBannerMode: String,
        countdownStartAtMillis: Long,
        status: String,
        scheduledAtMillis: Long? = null
    ): Result<Unit> = runSafe(OperationType.UPDATE, "matches/${match.id}") {
        val now = FieldValue.serverTimestamp()
        val matchRef = db.collection("matches").document(match.id)
        val cleanStatus = status.trim().uppercase()
            .takeIf { it in listOf("UPCOMING", "LIVE", "COMPLETED", "CANCELLED") } ?: match.status
        val cleanBannerMode = eventBannerMode.trim().uppercase()
            .takeIf { it in listOf("AUTO", "COMING_SOON", "COUNTDOWN", "LIVE", "ENDED") } ?: "AUTO"
        val cleanCountdownStart = countdownStartAtMillis.coerceAtLeast(0L)

        val updates = mutableMapOf<String, Any>(
            "status" to cleanStatus,
            "eventBannerMode" to cleanBannerMode,
            "countdownStartAtMillis" to cleanCountdownStart,
            "updatedAt" to now,
        )

        if (scheduledAtMillis != null && scheduledAtMillis > 0L) {
            val dur = match.durationMinutes.coerceIn(5L, 720L)
            updates["scheduledAtMillis"] = scheduledAtMillis
            updates["endAtMillis"] = if (cleanStatus == "COMPLETED") {
                System.currentTimeMillis()
            } else {
                scheduledAtMillis + (dur * 60_000L)
            }
        } else if (cleanStatus == "COMPLETED") {
            updates["endAtMillis"] = System.currentTimeMillis()
        }

        matchRef.update(updates).await()

        if (cleanStatus != match.status) {
            runCatching {
                val partsSnap = matchRef.collection("participants").get().await()
                if (!partsSnap.isEmpty) {
                    val batch = db.batch()
                    partsSnap.documents.forEach { pDoc ->
                        batch.update(
                            db.collection("users").document(pDoc.id).collection("myMatches").document(match.id),
                            mapOf("status" to cleanStatus)
                        )
                    }
                    batch.commit().await()
                }
            }
        }

        writeAuditLog(
            actorRole,
            "matches",
            "SET_EVENT",
            match.id,
            "Event set on ${match.matchNumber}: mode=$cleanBannerMode, status=$cleanStatus, countdownStart=$cleanCountdownStart"
        )
    }

    suspend fun publishMatchResultsAndCreditPrizes(
        actorRole: String,
        match: TournamentMatch,
        playerScores: List<Triple<MatchParticipant, Long, Long>> // participant, kills, rank
    ): Result<Unit> = runSafe(OperationType.WRITE, "results/${match.id}") {
        val (actorUid, _) = requireAdminActor()
        val now = FieldValue.serverTimestamp()
        val prizeByRank = match.prizeBreakdown.associate { it.rank to it.amount }

        val computed = playerScores.map { (p, kills, rank) ->
            val rankPrize = prizeByRank[rank] ?: 0.0
            val killPrize = kills * match.perKillReward
            val totalWin = rankPrize + killPrize
            ResultPlayerEntry(
                userId = p.userId,
                username = p.username,
                inGameName = p.inGameName,
                rank = rank,
                kills = kills,
                winnings = totalWin,
                isWinner = rank in 1L..3L,
            )
        }.sortedBy { if (it.rank <= 0L) 999L else it.rank }

        db.runTransaction { tx ->
            val walletMap = computed.associate { entry ->
                entry.userId to tx.get(db.collection("wallets").document(entry.userId))
            }
            val userMap = computed.associate { entry ->
                entry.userId to tx.get(db.collection("users").document(entry.userId))
            }

            tx.update(
                db.collection("matches").document(match.id),
                mapOf("status" to "COMPLETED", "updatedAt" to now)
            )

            computed.forEach { entry ->
                tx.update(
                    db.collection("matches").document(match.id).collection("participants").document(entry.userId),
                    mapOf(
                        "kills" to entry.kills,
                        "position" to entry.rank,
                        "winningAmount" to entry.winnings,
                        "updatedAt" to now,
                    )
                )
                if (entry.winnings > 0.0) {
                    val wSnap = walletMap[entry.userId]
                    val dep = wSnap?.getDouble("depositBalance") ?: 0.0
                    val win = wSnap?.getDouble("winningBalance") ?: 0.0
                    val newWin = win + entry.winnings
                    tx.set(
                        db.collection("wallets").document(entry.userId),
                        mapOf("userId" to entry.userId, "depositBalance" to dep, "winningBalance" to newWin, "updatedAt" to now)
                    )
                    tx.set(
                        db.collection("transactions").document(),
                        mapOf(
                            "userId" to entry.userId,
                            "type" to "WINNING",
                            "amount" to entry.winnings,
                            "balanceAfter" to (dep + newWin),
                            "referenceId" to match.id,
                            "description" to "Prize won in ${match.matchNumber} (Rank #${entry.rank}, ${entry.kills} kills)",
                            "createdAt" to now,
                        )
                    )
                }
                val uSnap = userMap[entry.userId]
                if (uSnap != null && uSnap.exists()) {
                    val prevKills = uSnap.getLong("totalKills") ?: 0L
                    val prevWon = uSnap.getDouble("totalWon") ?: 0.0
                    tx.update(
                        db.collection("users").document(entry.userId),
                        mapOf(
                            "totalKills" to (prevKills + entry.kills),
                            "totalWon" to (prevWon + entry.winnings),
                            "updatedAt" to now,
                        )
                    )
                }
            }

            val resultPayload = mapOf(
                "matchId" to match.id,
                "matchNumber" to match.matchNumber,
                "title" to match.title,
                "gameId" to match.gameId,
                "modeId" to match.modeId,
                "modeName" to match.modeName,
                "prizePool" to match.prizePool,
                "perKillReward" to match.perKillReward,
                "entryFee" to match.entryFee,
                "platform" to match.platform,
                "matchType" to match.matchType,
                "mapName" to match.mapName,
                "totalPlayers" to computed.size.toLong(),
                "podium" to computed.take(3).map { e ->
                    mapOf("userId" to e.userId, "username" to e.username, "inGameName" to e.inGameName, "rank" to e.rank, "kills" to e.kills, "winnings" to e.winnings, "isWinner" to e.isWinner)
                },
                "entries" to computed.map { e ->
                    mapOf("userId" to e.userId, "username" to e.username, "inGameName" to e.inGameName, "rank" to e.rank, "kills" to e.kills, "winnings" to e.winnings, "isWinner" to e.isWinner)
                },
                "publishedBy" to actorUid,
                "publishedAt" to now,
            )
            tx.set(db.collection("results").document(match.id), resultPayload)
        }.await()

        runCatching {
            val subsSnap = db.collection("matches").document(match.id).collection("submissions").get().await()
            val batch = db.batch()
            var hasWrites = false
            subsSnap.documents.forEach { sDoc ->
                batch.update(sDoc.reference, mapOf("status" to "VERIFIED", "updatedAt" to now))
                hasWrites = true
            }
            computed.forEach { entry ->
                if (entry.winnings > 0.0) {
                    val notifDoc = db.collection("notifications").document()
                    batch.set(
                        notifDoc,
                        mapOf(
                            "userId" to entry.userId,
                            "matchId" to match.id,
                            "titleEn" to "Prize Credited! +৳${entry.winnings.toInt()} (${match.matchNumber})",
                            "titleBn" to "পুরস্কার যোগ হয়েছে! +৳${entry.winnings.toInt()} (${match.matchNumber})",
                            "bodyEn" to "Rank #${entry.rank} • ${entry.kills} Kills — ৳${entry.winnings.toInt()} credited to your Winning Balance.",
                            "bodyBn" to "র‍্যাংক #${entry.rank} • ${entry.kills} কিল — আপনার উইনিং ব্যালেন্সে ৳${entry.winnings.toInt()} যোগ করা হয়েছে।",
                            "type" to "PRIZE_CREDITED",
                            "createdAt" to now,
                        )
                    )
                    hasWrites = true
                }
            }
            if (hasWrites) batch.commit().await()
        }

        writeAuditLog(actorRole, "results", "PUBLISH", match.id, "Published result & credited ${computed.sumOf { it.winnings }} BDT")
    }

    suspend fun reviewSubmission(
        actorRole: String,
        matchId: String,
        userId: String,
        approve: Boolean,
        note: String = ""
    ): Result<Unit> = runSafe(OperationType.UPDATE, "matches/$matchId/submissions/$userId") {
        requireAdminActor()
        val newStatus = if (approve) "APPROVED" else "REJECTED"
        val cleanNote = note.trim().take(240)
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (cleanNote.isNotBlank()) updates["adminReviewNote"] = cleanNote
        db.collection("matches").document(matchId)
            .collection("submissions").document(userId)
            .update(updates)
            .await()
        writeAuditLog(
            actorRole,
            "results",
            if (approve) "APPROVE_PROOF" else "REJECT_PROOF",
            "$matchId/$userId",
            "Submission $newStatus${if (cleanNote.isNotBlank()) ": $cleanNote" else ""}"
        )
    }

    suspend fun reviewDeposit(actorRole: String, dep: DepositRequest, approve: Boolean, note: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "deposits/${dep.id}") {
            val (actorUid, _) = requireAdminActor()
            val now = FieldValue.serverTimestamp()
            db.runTransaction { tx ->
                val depRef = db.collection("deposits").document(dep.id)
                val depSnap = tx.get(depRef)
                if ((depSnap.getString("status") ?: "") != "PENDING") {
                    throw IllegalStateException("Deposit has already been processed.")
                }
                val walletRef = db.collection("wallets").document(dep.userId)
                val walletSnap = tx.get(walletRef)
                val depBal = walletSnap.getDouble("depositBalance") ?: 0.0
                val winBal = walletSnap.getDouble("winningBalance") ?: 0.0

                val nextStatus = if (approve) "APPROVED" else "REJECTED"
                val updateMap = mutableMapOf<String, Any>(
                    "status" to nextStatus,
                    "reviewedBy" to actorUid,
                    "updatedAt" to now,
                )
                if (note.isNotBlank()) updateMap["note"] = note.trim()
                tx.update(depRef, updateMap)

                if (approve) {
                    val newDep = depBal + dep.amount
                    tx.set(
                        walletRef,
                        mapOf("userId" to dep.userId, "depositBalance" to newDep, "winningBalance" to winBal, "updatedAt" to now)
                    )
                    tx.set(
                        db.collection("transactions").document(),
                        mapOf(
                            "userId" to dep.userId,
                            "type" to "DEPOSIT",
                            "amount" to dep.amount,
                            "balanceAfter" to (newDep + winBal),
                            "referenceId" to dep.id,
                            "description" to "Deposit approved (${dep.methodName} • ${dep.invoiceNumber})",
                            "createdAt" to now,
                        )
                    )
                }
            }.await()
            runCatching {
                val amtStr = dep.amount.toInt()
                val noteSuffix = if (note.isNotBlank()) " Note: ${note.trim()}" else ""
                val noteSuffixBn = if (note.isNotBlank()) " নোট: ${note.trim()}" else ""
                db.collection("notifications").document().set(
                    mapOf(
                        "userId" to dep.userId,
                        "titleEn" to (if (approve) "Deposit Approved (+৳$amtStr)" else "Deposit Rejected (${dep.invoiceNumber})").take(120),
                        "titleBn" to (if (approve) "ডিপোজিট অনুমোদিত হয়েছে (+৳$amtStr)" else "ডিপোজিট বাতিল হয়েছে (${dep.invoiceNumber})").take(160),
                        "bodyEn" to (if (approve) {
                            "Your ${dep.methodName} deposit (${dep.invoiceNumber}) of ৳$amtStr was approved & added to your Deposit Balance.$noteSuffix"
                        } else {
                            "Your ${dep.methodName} deposit (${dep.invoiceNumber}) of ৳$amtStr was rejected.$noteSuffix"
                        }).take(500),
                        "bodyBn" to (if (approve) {
                            "আপনার ${dep.methodName} ডিপোজিট (${dep.invoiceNumber}) ৳$amtStr অনুমোদিত হয়েছে এবং ওয়ালেটে যোগ হয়েছে।$noteSuffixBn"
                        } else {
                            "আপনার ${dep.methodName} ডিপোজিট (${dep.invoiceNumber}) ৳$amtStr বাতিল হয়েছে।$noteSuffixBn"
                        }).take(500),
                        "type" to "PAYMENT",
                        "createdAt" to now,
                    )
                ).await()
            }
            writeAuditLog(actorRole, "wallets", if (approve) "APPROVE_DEPOSIT" else "REJECT_DEPOSIT", dep.id, "Deposit ${dep.invoiceNumber} (${dep.amount} BDT)")
        }

    suspend fun reviewWithdrawal(actorRole: String, wd: WithdrawalRequest, targetStatus: String, note: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "withdrawals/${wd.id}") {
            val (actorUid, _) = requireAdminActor()
            val now = FieldValue.serverTimestamp()
            db.runTransaction { tx ->
                val wdRef = db.collection("withdrawals").document(wd.id)
                val wdSnap = tx.get(wdRef)
                val cur = wdSnap.getString("status") ?: "PENDING"
                if (cur !in setOf("PENDING", "APPROVED")) {
                    throw IllegalStateException("Withdrawal is already finalized ($cur).")
                }
                val walletRef = db.collection("wallets").document(wd.userId)
                val walletSnap = tx.get(walletRef)

                val updateMap = mutableMapOf<String, Any>(
                    "status" to targetStatus,
                    "reviewedBy" to actorUid,
                    "updatedAt" to now,
                )
                if (note.isNotBlank()) updateMap["adminNote"] = note.trim()
                tx.update(wdRef, updateMap)

                if (targetStatus == "REJECTED") {
                    val depBal = walletSnap.getDouble("depositBalance") ?: 0.0
                    val winBal = walletSnap.getDouble("winningBalance") ?: 0.0
                    val newWin = winBal + wd.amount
                    tx.set(
                        walletRef,
                        mapOf("userId" to wd.userId, "depositBalance" to depBal, "winningBalance" to newWin, "updatedAt" to now)
                    )
                    tx.set(
                        db.collection("transactions").document(),
                        mapOf(
                            "userId" to wd.userId,
                            "type" to "REFUND",
                            "amount" to wd.amount,
                            "balanceAfter" to (depBal + newWin),
                            "referenceId" to wd.id,
                            "description" to "Withdrawal rejected & refunded ($note)",
                            "createdAt" to now,
                        )
                    )
                }
            }.await()
            runCatching {
                val amtStr = wd.amount.toInt()
                val noteSuffix = if (note.isNotBlank()) " Note: ${note.trim()}" else ""
                val noteSuffixBn = if (note.isNotBlank()) " নোট: ${note.trim()}" else ""
                val (tEn, tBn, bEn, bBn) = when (targetStatus) {
                    "PAID" -> arrayOf(
                        "Withdrawal Paid (৳$amtStr)",
                        "উইথড্র টাকা পাঠানো হয়েছে (৳$amtStr)",
                        "৳$amtStr has been sent via ${wd.methodName} (${wd.mobileNumber}).$noteSuffix",
                        "আপনার ${wd.methodName} (${wd.mobileNumber}) নম্বরে ৳$amtStr পাঠানো হয়েছে।$noteSuffixBn"
                    )
                    "APPROVED" -> arrayOf(
                        "Withdrawal Approved (৳$amtStr)",
                        "উইথড্র অনুমোদিত হয়েছে (৳$amtStr)",
                        "Your ${wd.methodName} withdrawal of ৳$amtStr (${wd.mobileNumber}) is approved & processing.$noteSuffix",
                        "আপনার ${wd.methodName} উইথড্র ৳$amtStr (${wd.mobileNumber}) অনুমোদিত হয়েছে।$noteSuffixBn"
                    )
                    else -> arrayOf(
                        "Withdrawal Rejected & Refunded (৳$amtStr)",
                        "উইথড্র বাতিল ও রিফান্ড হয়েছে (৳$amtStr)",
                        "Your withdrawal of ৳$amtStr was rejected and refunded to your Winning Balance.$noteSuffix",
                        "আপনার ৳$amtStr উইথড্র বাতিল হয়েছে এবং উইনিং ব্যালেন্সে রিফান্ড করা হয়েছে।$noteSuffixBn"
                    )
                }
                db.collection("notifications").document().set(
                    mapOf(
                        "userId" to wd.userId,
                        "titleEn" to tEn.take(120),
                        "titleBn" to tBn.take(160),
                        "bodyEn" to bEn.take(500),
                        "bodyBn" to bBn.take(500),
                        "type" to "PAYMENT",
                        "createdAt" to now,
                    )
                ).await()
            }
            writeAuditLog(actorRole, "withdrawals", targetStatus, wd.id, "Withdrawal ${wd.amount} BDT -> $targetStatus")
        }

    suspend fun togglePlayerBan(actorRole: String, player: UserProfile, ban: Boolean): Result<Unit> =
        runSafe(OperationType.UPDATE, "users/${player.userId}") {
            db.collection("users").document(player.userId).update(
                mapOf("banned" to ban, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeAuditLog(actorRole, "players", if (ban) "BAN" else "UNBAN", player.userId, "${player.username} banned=$ban")
        }

    suspend fun deletePlayer(actorRole: String, player: UserProfile): Result<Unit> =
        runSafe(OperationType.DELETE, "users/${player.userId}") {
            val (actorUid, _) = requireAdminActor()
            if (player.userId == actorUid) {
                throw IllegalStateException("You cannot delete your own account.")
            }
            if (player.roleId == "super_admin" ||
                player.email.equals(SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
            ) {
                throw IllegalStateException("Super Admin accounts cannot be deleted.")
            }

            val userRef = db.collection("users").document(player.userId)
            val adminRef = db.collection("admins").document(player.userId)
            val adminSnap = adminRef.get().await()
            val mobileRef = if (player.mobile.isNotBlank()) db.collection("mobileIndex").document(player.mobile) else null
            val mobileSnap = mobileRef?.get()?.await()

            val batch = db.batch()
            batch.delete(userRef)
            if (adminSnap.exists()) {
                batch.delete(adminRef)
            }
            if (mobileSnap != null && mobileSnap.exists()) {
                batch.delete(mobileRef)
            }
            batch.commit().await()

            writeAuditLog(
                actorRole,
                "players",
                "DELETE",
                player.userId,
                "Deleted player ${player.username} (${player.email})"
            )
        }

    suspend fun adjustPlayerWallet(
        actorRole: String,
        player: UserProfile,
        depositDelta: Double,
        winningDelta: Double,
        reason: String
    ): Result<Unit> = runSafe(OperationType.UPDATE, "wallets/${player.userId}") {
        val now = FieldValue.serverTimestamp()
        db.runTransaction { tx ->
            val wRef = db.collection("wallets").document(player.userId)
            val wSnap = tx.get(wRef)
            val oldDep = wSnap.getDouble("depositBalance") ?: 0.0
            val oldWin = wSnap.getDouble("winningBalance") ?: 0.0
            val newDep = (oldDep + depositDelta).coerceAtLeast(0.0)
            val newWin = (oldWin + winningDelta).coerceAtLeast(0.0)
            tx.set(wRef, mapOf("userId" to player.userId, "depositBalance" to newDep, "winningBalance" to newWin, "updatedAt" to now))
            tx.set(
                db.collection("transactions").document(),
                mapOf(
                    "userId" to player.userId,
                    "type" to "ADMIN_ADJUST",
                    "amount" to (depositDelta + winningDelta),
                    "balanceAfter" to (newDep + newWin),
                    "referenceId" to player.userId,
                    "description" to "Admin adjust: $reason",
                    "createdAt" to now,
                )
            )
        }.await()
        writeAuditLog(actorRole, "players", "ADJUST_BALANCE", player.userId, "Adjusted ${player.username} (dep:$depositDelta, win:$winningDelta) - $reason")
    }

    suspend fun saveRole(actorRole: String, roleId: String, name: String, description: String, permissions: Map<String, ModulePermission>): Result<Unit> =
        runSafe(OperationType.WRITE, "roles/$roleId") {
            val now = FieldValue.serverTimestamp()
            val cleanId = roleId.lowercase().replace(Regex("[^a-z0-9_]+"), "_").ifBlank { "custom_role" }
            val ref = db.collection("roles").document(cleanId)
            val existing = ref.get().await()
            val permMaps = permissions.mapValues { it.value.toMap() }
            if (existing.exists()) {
                ref.update(mapOf("name" to name.trim(), "description" to description.trim(), "permissions" to permMaps, "updatedAt" to now)).await()
            } else {
                ref.set(mapOf("name" to name.trim(), "description" to description.trim(), "isSystem" to false, "permissions" to permMaps, "createdAt" to now, "updatedAt" to now)).await()
            }
            writeAuditLog(actorRole, "roles", "SAVE_ROLE", cleanId, "Updated RBAC permissions for $name")
        }

    suspend fun assignRoleToUser(actorRole: String, targetUser: UserProfile, role: Role): Result<Unit> =
        runSafe(OperationType.WRITE, "admins/${targetUser.userId}") {
            val (actorUid, _) = requireAdminActor()
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (role.id == "player") {
                batch.delete(db.collection("admins").document(targetUser.userId))
            } else {
                batch.set(
                    db.collection("admins").document(targetUser.userId),
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email,
                        "roleId" to role.id,
                        "roleName" to role.name,
                        "assignedBy" to actorUid,
                        "createdAt" to now,
                        "updatedAt" to now,
                    )
                )
            }
            batch.update(
                db.collection("users").document(targetUser.userId),
                mapOf("roleId" to role.id, "roleName" to role.name, "updatedAt" to now)
            )
            batch.commit().await()
            writeAuditLog(actorRole, "roles", "ASSIGN_ROLE", targetUser.userId, "Assigned ${role.name} to ${targetUser.email}")
        }

    suspend fun saveBanner(
        actorRole: String,
        bannerId: String?,
        title: String,
        titleBn: String,
        actionUrl: String,
        imageKey: String,
        imageUrl: String = "",
        buttonText: String = "",
        buttonTextBn: String = "",
        active: Boolean = true
    ): Result<Unit> = runSafe(OperationType.WRITE, "banners") {
        val now = FieldValue.serverTimestamp()
        val ref = if (!bannerId.isNullOrBlank()) {
            db.collection("banners").document(bannerId)
        } else {
            db.collection("banners").document()
        }
        val exists = !bannerId.isNullOrBlank() && ref.get().await().exists()
        val cleanTitle = title.trim()
        val cleanTitleBn = titleBn.trim().ifBlank { cleanTitle }
        val cleanBtnEn = buttonText.trim().ifBlank { "CLICK HERE" }
        val cleanBtnBn = buttonTextBn.trim().ifBlank { cleanBtnEn }
        if (exists) {
            ref.update(
                mapOf(
                    "title" to cleanTitle,
                    "titleBn" to cleanTitleBn,
                    "imageKey" to imageKey.ifBlank { "banner_telegram" },
                    "imageUrl" to imageUrl.trim().take(145000),
                    "actionUrl" to actionUrl.trim().take(400),
                    "buttonText" to cleanBtnEn.take(40),
                    "buttonTextBn" to cleanBtnBn.take(40),
                    "active" to active,
                    "updatedAt" to now,
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "title" to cleanTitle,
                    "titleBn" to cleanTitleBn,
                    "imageKey" to imageKey.ifBlank { "banner_telegram" },
                    "imageUrl" to imageUrl.trim().take(145000),
                    "actionUrl" to actionUrl.trim().take(400),
                    "buttonText" to cleanBtnEn.take(40),
                    "buttonTextBn" to cleanBtnBn.take(40),
                    "sortOrder" to 1L,
                    "active" to active,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
        writeAuditLog(actorRole, "banners", if (exists) "EDIT" else "CREATE", ref.id, "Saved banner: $cleanTitle")
    }

    suspend fun deleteBanner(actorRole: String, bannerId: String, title: String): Result<Unit> =
        runSafe(OperationType.DELETE, "banners/$bannerId") {
            db.collection("banners").document(bannerId).delete().await()
            writeAuditLog(actorRole, "banners", "DELETE", bannerId, "Deleted banner: $title")
        }

    suspend fun saveNotice(
        actorRole: String,
        noticeId: String?,
        textEn: String,
        textBn: String,
        active: Boolean = true,
        titleEn: String = "Notice",
        titleBn: String = "জরুরি নোটিশ",
        showPopup: Boolean = false
    ): Result<Unit> = runSafe(OperationType.WRITE, "notices") {
        val now = FieldValue.serverTimestamp()
        val ref = if (!noticeId.isNullOrBlank()) {
            db.collection("notices").document(noticeId)
        } else {
            db.collection("notices").document()
        }
        val exists = !noticeId.isNullOrBlank() && ref.get().await().exists()
        val cleanEn = textEn.trim().take(400).ifBlank { "Notice" }
        val cleanBn = textBn.trim().ifBlank { cleanEn }.take(400)
        val cleanTitleEn = titleEn.trim().ifBlank { "Notice" }.take(120)
        val cleanTitleBn = titleBn.trim().ifBlank { "জরুরি নোটিশ" }.take(160)
        val priorityVal = if (showPopup) 2L else 1L
        if (exists) {
            ref.update(
                mapOf(
                    "titleEn" to cleanTitleEn,
                    "titleBn" to cleanTitleBn,
                    "textEn" to cleanEn,
                    "textBn" to cleanBn,
                    "active" to active,
                    "showPopup" to showPopup,
                    "priority" to priorityVal,
                    "updatedAt" to now,
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "titleEn" to cleanTitleEn,
                    "titleBn" to cleanTitleBn,
                    "textEn" to cleanEn,
                    "textBn" to cleanBn,
                    "active" to active,
                    "showPopup" to showPopup,
                    "priority" to priorityVal,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
        writeAuditLog(actorRole, "notices", if (exists) "EDIT" else "CREATE", ref.id, "Saved notice (popup=$showPopup)")
    }

    suspend fun deleteNotice(actorRole: String, noticeId: String): Result<Unit> =
        runSafe(OperationType.DELETE, "notices/$noticeId") {
            db.collection("notices").document(noticeId).delete().await()
            writeAuditLog(actorRole, "notices", "DELETE", noticeId, "Deleted notice marquee")
        }

    suspend fun sendNotification(
        actorRole: String,
        targetUserId: String,
        type: String,
        titleEn: String,
        titleBn: String,
        bodyEn: String,
        bodyBn: String,
        matchId: String = ""
    ): Result<Unit> = runSafe(OperationType.CREATE, "notifications") {
        val now = FieldValue.serverTimestamp()
        val cleanTarget = targetUserId.trim().ifBlank { "ALL" }.take(128)
        val cleanType = type.trim().uppercase().ifBlank { "ANNOUNCEMENT" }.take(40)
        val cleanTitleEn = titleEn.trim().take(120).ifBlank { "Notice" }
        val cleanTitleBn = titleBn.trim().ifBlank { cleanTitleEn }.take(160)
        val cleanBodyEn = bodyEn.trim().take(500).ifBlank { cleanTitleEn }
        val cleanBodyBn = bodyBn.trim().ifBlank { cleanBodyEn }.take(500)
        val doc = db.collection("notifications").document()
        val payload = mutableMapOf<String, Any>(
            "userId" to cleanTarget,
            "titleEn" to cleanTitleEn,
            "titleBn" to cleanTitleBn,
            "bodyEn" to cleanBodyEn,
            "bodyBn" to cleanBodyBn,
            "type" to cleanType,
            "createdAt" to now,
        )
        if (matchId.isNotBlank()) payload["matchId"] = matchId.trim().take(128)
        doc.set(payload).await()
        writeAuditLog(actorRole, "notifications", "SEND", doc.id, "Sent $cleanType notification to $cleanTarget: $cleanTitleEn")
    }

    suspend fun deleteNotification(actorRole: String, notifId: String): Result<Unit> =
        runSafe(OperationType.DELETE, "notifications/$notifId") {
            db.collection("notifications").document(notifId).delete().await()
            writeAuditLog(actorRole, "notifications", "DELETE", notifId, "Deleted notification $notifId")
        }

    suspend fun saveRule(
        actorRole: String,
        ruleId: String?,
        modeId: String,
        modeName: String,
        titleEn: String,
        titleBn: String,
        contentEn: String,
        contentBn: String,
        sortOrder: Long = 1L,
        active: Boolean = true
    ): Result<Unit> = runSafe(OperationType.WRITE, "rules") {
        val now = FieldValue.serverTimestamp()
        val ref = if (!ruleId.isNullOrBlank()) {
            db.collection("rules").document(ruleId)
        } else {
            val autoId = "rule_${modeId.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis()}".take(48)
            db.collection("rules").document(autoId)
        }
        val exists = !ruleId.isNullOrBlank() && ref.get().await().exists()
        val cleanTitleEn = titleEn.trim().take(120)
        val cleanTitleBn = titleBn.trim().ifBlank { cleanTitleEn }.take(160)
        val cleanContentEn = contentEn.trim().take(3900)
        val cleanContentBn = contentBn.trim().ifBlank { cleanContentEn }.take(3900)
        val payload = mapOf(
            "modeId" to modeId.trim(),
            "modeName" to modeName.trim().uppercase(),
            "titleEn" to cleanTitleEn,
            "titleBn" to cleanTitleBn,
            "contentEn" to cleanContentEn,
            "contentBn" to cleanContentBn,
            "sortOrder" to sortOrder,
            "active" to active,
            "updatedAt" to now,
        )
        if (exists) {
            ref.update(payload).await()
        } else {
            ref.set(payload).await()
        }
        writeAuditLog(actorRole, "rules", if (exists) "EDIT" else "CREATE", ref.id, "Saved rules: $cleanTitleEn")
    }

    suspend fun deleteRule(actorRole: String, ruleId: String, title: String): Result<Unit> =
        runSafe(OperationType.DELETE, "rules/$ruleId") {
            db.collection("rules").document(ruleId).delete().await()
            writeAuditLog(actorRole, "rules", "DELETE", ruleId, "Deleted rules: $title")
        }

    suspend fun saveTutorial(
        actorRole: String,
        tutorialId: String?,
        titleEn: String,
        titleBn: String,
        youtubeUrl: String,
        category: String = "GENERAL",
        sortOrder: Long = 1L,
        active: Boolean = true
    ): Result<Unit> = runSafe(OperationType.WRITE, "tutorials") {
        val now = FieldValue.serverTimestamp()
        val ref = if (!tutorialId.isNullOrBlank()) {
            db.collection("tutorials").document(tutorialId)
        } else {
            db.collection("tutorials").document()
        }
        val exists = !tutorialId.isNullOrBlank() && ref.get().await().exists()
        val cleanTitleEn = titleEn.trim().take(140)
        val cleanTitleBn = titleBn.trim().ifBlank { cleanTitleEn }.take(160)
        val cleanUrl = youtubeUrl.trim().take(390)
        val payload = mapOf(
            "titleEn" to cleanTitleEn,
            "titleBn" to cleanTitleBn,
            "youtubeUrl" to cleanUrl,
            "category" to category.trim().uppercase(),
            "sortOrder" to sortOrder,
            "active" to active,
            "updatedAt" to now,
        )
        if (exists) {
            ref.update(payload).await()
        } else {
            val createPayload = payload + ("createdAt" to now)
            ref.set(createPayload).await()
        }
        writeAuditLog(actorRole, "settings", if (exists) "EDIT" else "CREATE", ref.id, "Saved tutorial video: $cleanTitleEn")
    }

    suspend fun deleteTutorial(actorRole: String, tutorialId: String, title: String): Result<Unit> =
        runSafe(OperationType.DELETE, "tutorials/$tutorialId") {
            db.collection("tutorials").document(tutorialId).delete().await()
            writeAuditLog(actorRole, "settings", "DELETE", tutorialId, "Deleted tutorial: $title")
        }

    suspend fun replyTicket(actorRole: String, ticketId: String, status: String, reply: String, assignedName: String): Result<Unit> =
        runSafe(OperationType.UPDATE, "tickets/$ticketId") {
            val (actorUid, _) = requireAdminActor()
            db.collection("tickets").document(ticketId).update(
                mapOf(
                    "status" to status,
                    "adminReply" to reply.trim(),
                    "assignedTo" to actorUid,
                    "assignedName" to assignedName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog(actorRole, "tickets", "REPLY", ticketId, "Ticket updated -> $status")
        }

    suspend fun saveSettings(
        actorRole: String,
        settings: AppSettings,
        broadcastUpdateNotification: Boolean = false
    ): Result<Unit> =
        runSafe(OperationType.UPDATE, "settings/app_config") {
            val cleanAppName = settings.appName.trim().ifBlank { "Expo Gamer" }.take(64)
            val cleanMinDep = settings.minDeposit.coerceAtLeast(1.0)
            val cleanMaxDep = settings.maxDeposit.coerceAtLeast(cleanMinDep)
            val cleanMinWithdraw = settings.minWithdrawal.coerceAtLeast(1.0)
            val cleanWithdrawLimit = settings.dailyWithdrawLimitCount.coerceIn(1L, 20L)
            val cleanCommission = settings.commissionPercent.coerceIn(0.0, 50.0)
            val cleanLatestName = settings.latestAppVersion.trim().ifBlank { "1.0.0" }.take(32)
            val cleanForceName = settings.forceUpdateVersion.trim().ifBlank { "1.0.0" }.take(24)
            val cleanLatestCode = settings.latestVersionCode.coerceIn(1L, 1_000_000L)
            val cleanMinCode = settings.minimumSupportedVersionCode.coerceIn(1L, 1_000_000L)
            val rawUpdateUrl = settings.appUpdateUrl.trim()
            val cleanUpdateUrl = if (rawUpdateUrl.isBlank()) {
                ""
            } else {
                val normalized = com.example.core.AppVersionUtil.normalizeAppUpdateUrl(rawUpdateUrl).take(500)
                if (normalized.isBlank()) {
                    throw IllegalArgumentException("Invalid App Update Link. Enter a valid https:// APK or store URL.")
                }
                normalized
            }
            if (broadcastUpdateNotification && cleanUpdateUrl.isBlank()) {
                throw IllegalArgumentException("Please enter a valid App Update Link (https://...) before pushing an update.")
            }
            val cleanUpdateMsg = settings.updateMessage.trim().take(500)
            val publishedAt = if (broadcastUpdateNotification || settings.updatePublishedAt > 0L) {
                if (broadcastUpdateNotification) System.currentTimeMillis() else settings.updatePublishedAt
            } else {
                0L
            }

            db.collection("settings").document("app_config").set(
                mapOf(
                    "appName" to cleanAppName,
                    "minDeposit" to cleanMinDep,
                    "maxDeposit" to cleanMaxDep,
                    "minWithdrawal" to cleanMinWithdraw,
                    "dailyWithdrawLimitCount" to cleanWithdrawLimit,
                    "commissionPercent" to cleanCommission,
                    "maintenanceMode" to settings.maintenanceMode,
                    "forceUpdateVersion" to cleanForceName,
                    "latestAppVersion" to cleanLatestName,
                    "latestVersionCode" to cleanLatestCode,
                    "minimumSupportedVersionCode" to cleanMinCode,
                    "updateAvailable" to (settings.updateAvailable || broadcastUpdateNotification),
                    "forceUpdate" to settings.forceUpdate,
                    "updatePublishedAt" to publishedAt,
                    "appUpdateUrl" to cleanUpdateUrl,
                    "updateMessage" to cleanUpdateMsg,
                    "telegramUrl" to settings.telegramUrl.trim().take(300),
                    "whatsappUrl" to settings.whatsappUrl.trim().take(300),
                    "messengerUrl" to settings.messengerUrl.trim().take(300),
                    "supportPhone" to settings.supportPhone.trim().take(40),
                    "tutorialAddMoneyUrl" to settings.tutorialAddMoneyUrl.trim().take(300),
                    "tutorialRoomIdUrl" to settings.tutorialRoomIdUrl.trim().take(300),
                    "tutorialJoinMatchUrl" to settings.tutorialJoinMatchUrl.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (broadcastUpdateNotification) {
                val noteEn = cleanUpdateMsg.ifBlank { "A new version (v$cleanLatestName, code $cleanLatestCode) is ready. Open the app and tap Update Now." }
                val noteBn = cleanUpdateMsg.ifBlank { "নতুন ভার্সন (v$cleanLatestName, কোড $cleanLatestCode) এসেছে। অ্যাপ খুলে এখনই আপডেট করুন।" }
                db.collection("notifications").document().set(
                    mapOf(
                        "userId" to "ALL",
                        "titleEn" to "New Update Available • v$cleanLatestName",
                        "titleBn" to "নতুন আপডেট এসেছে • v$cleanLatestName",
                        "bodyEn" to noteEn.take(500),
                        "bodyBn" to noteBn.take(500),
                        "type" to "APP_UPDATE",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            writeAuditLog(
                actorRole,
                "settings",
                if (broadcastUpdateNotification) "PUSH_UPDATE" else "UPDATE",
                "app_config",
                "Updated settings (latest=v$cleanLatestName/$cleanLatestCode, min=$cleanForceName/$cleanMinCode, force=${settings.forceUpdate}, maintenance=${settings.maintenanceMode})"
            )
        }

    suspend fun savePaymentMethod(actorRole: String, method: PaymentMethod): Result<Unit> =
        runSafe(OperationType.UPDATE, "paymentMethods/${method.id}") {
            val now = FieldValue.serverTimestamp()
            val ref = db.collection("paymentMethods").document(method.id)
            val exists = ref.get().await().exists()
            val cleanNumber = method.accountNumber.trim().take(40).ifBlank { "01700-000000" }
            val cleanFlow = if (method.flowType == "GATEWAY") "GATEWAY" else "SEND_MONEY"
            val cleanInstEn = method.instructions.trim().ifBlank { "Send Money to merchant number and submit TrxID for fast approval." }.take(390)
            val cleanInstBn = method.instructionsBn.trim().ifBlank { "উপরের নম্বরে Send Money করে সেন্ডার নম্বর এবং TrxID দিন।" }.take(390)

            if (exists) {
                ref.update(
                    mapOf(
                        "name" to method.name.trim().take(40),
                        "flowType" to cleanFlow,
                        "accountNumber" to cleanNumber,
                        "instructions" to cleanInstEn,
                        "instructionsBn" to cleanInstBn,
                        "supportsDeposit" to method.supportsDeposit,
                        "supportsWithdraw" to method.supportsWithdraw,
                        "active" to method.active,
                        "brandHex" to method.brandHex.ifBlank { "#E2136E" },
                        "updatedAt" to now,
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "name" to method.name.trim().take(40),
                        "flowType" to cleanFlow,
                        "accountNumber" to cleanNumber,
                        "instructions" to cleanInstEn,
                        "instructionsBn" to cleanInstBn,
                        "supportsDeposit" to method.supportsDeposit,
                        "supportsWithdraw" to method.supportsWithdraw,
                        "active" to method.active,
                        "brandHex" to method.brandHex.ifBlank { "#E2136E" },
                        "createdAt" to now,
                        "updatedAt" to now,
                    )
                ).await()
            }
            writeAuditLog(actorRole, "paymentMethods", if (exists) "EDIT" else "CREATE", method.id, "Saved ${method.name} ($cleanFlow, $cleanNumber)")
        }

    private suspend fun <T> runSafe(op: OperationType, path: String, block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
