package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminOperationsRepository
import com.example.data.SeedData
import com.example.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class AdminViewModel(
    private val db: FirebaseFirestore,
    private val adminRepo: AdminOperationsRepository,
    private val activeRoleFlow: StateFlow<Role>,
) : ViewModel() {

    private val _adminToast = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val adminToast: SharedFlow<String> = _adminToast.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun <T> permissionGatedFlow(
        module: RbacModule,
        initial: T,
        stream: () -> Flow<T>
    ): StateFlow<T> = activeRoleFlow
        .map { it.has(module, RbacAction.VIEW) }
        .distinctUntilChanged()
        .flatMapLatest { allowed ->
            if (!allowed) flowOf(initial)
            else stream().catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                Log.w("AdminVM", "Stream error for ${module.key}", fsErr ?: err)
                emit(initial)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val allUsers: StateFlow<List<UserProfile>> = permissionGatedFlow(RbacModule.PLAYERS, emptyList()) {
        adminRepo.observeAllUsers()
    }

    val allWallets: StateFlow<Map<String, Wallet>> = permissionGatedFlow(RbacModule.WALLETS, emptyMap()) {
        adminRepo.observeAllWallets()
    }

    val allDeposits: StateFlow<List<DepositRequest>> = permissionGatedFlow(RbacModule.WALLETS, emptyList()) {
        adminRepo.observeAllDeposits()
    }

    val allWithdrawals: StateFlow<List<WithdrawalRequest>> = permissionGatedFlow(RbacModule.WITHDRAWALS, emptyList()) {
        adminRepo.observeAllWithdrawals()
    }

    val allTickets: StateFlow<List<SupportTicket>> = permissionGatedFlow(RbacModule.TICKETS, emptyList()) {
        adminRepo.observeAllTickets()
    }

    val allAdmins: StateFlow<List<AdminAssignment>> = permissionGatedFlow(RbacModule.ROLES, emptyList()) {
        adminRepo.observeAdmins()
    }

    val auditLogs: StateFlow<List<AuditLog>> = permissionGatedFlow(RbacModule.AUDIT_LOGS, emptyList()) {
        adminRepo.observeAuditLogs()
    }

    val allPaymentMethods: StateFlow<List<PaymentMethod>> = permissionGatedFlow(RbacModule.PAYMENT_METHODS, emptyList()) {
        adminRepo.observeAllPaymentMethods()
    }

    val allNotifications: StateFlow<List<AppNotification>> = permissionGatedFlow(RbacModule.NOTIFICATIONS, emptyList()) {
        adminRepo.observeAllNotifications()
    }

    private fun actorRoleName() = activeRoleFlow.value.name

    fun seedSampleCatalog() {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                SeedData.seedIfEmpty(db, force = true)
                _adminToast.tryEmit("Sample games, modes, matches & settings seeded!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _adminToast.tryEmit(e.localizedMessage ?: "Seed failed")
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun refreshAll() {
        if (_isRefreshing.value) return
        val role = activeRoleFlow.value
        viewModelScope.launch {
            _isRefreshing.value = true
            val start = System.currentTimeMillis()
            runCatching {
                withTimeoutOrNull(4500L) {
                    supervisorScope {
                        val tasks = buildList {
                            add(async { runCatching { db.collection("matches").get(Source.SERVER).await() } })
                            add(async { runCatching { db.collection("games").get(Source.SERVER).await() } })
                            add(async { runCatching { db.collection("modes").get(Source.SERVER).await() } })
                            add(async { runCatching { db.collection("banners").get(Source.SERVER).await() } })
                            add(async { runCatching { db.collection("notices").get(Source.SERVER).await() } })
                            if (role.has(RbacModule.PLAYERS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("users").get(Source.SERVER).await() } })
                            }
                            if (role.has(RbacModule.WALLETS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("wallets").get(Source.SERVER).await() } })
                                add(async { runCatching { db.collection("deposits").get(Source.SERVER).await() } })
                            }
                            if (role.has(RbacModule.WITHDRAWALS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("withdrawals").get(Source.SERVER).await() } })
                            }
                            if (role.has(RbacModule.NOTIFICATIONS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("notifications").get(Source.SERVER).await() } })
                            }
                            if (role.has(RbacModule.TICKETS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("tickets").get(Source.SERVER).await() } })
                            }
                            if (role.has(RbacModule.AUDIT_LOGS, RbacAction.VIEW)) {
                                add(async { runCatching { db.collection("auditLogs").get(Source.SERVER).await() } })
                            }
                        }
                        tasks.awaitAll()
                    }
                }
            }
            val elapsed = System.currentTimeMillis() - start
            if (elapsed < 450L) delay(450L - elapsed)
            _isRefreshing.value = false
            _adminToast.tryEmit("Admin data refreshed!")
        }
    }

    fun saveGame(gameId: String?, name: String, nameBn: String, slug: String, bannerKey: String, bannerUrl: String = "", active: Boolean = true) =
        runOp("Game saved!") {
            adminRepo.saveGame(actorRoleName(), gameId, name, nameBn, slug, bannerKey, bannerUrl, active)
        }

    fun deleteGame(gameId: String, gameName: String) = runOp("Game deleted!") {
        adminRepo.deleteGame(actorRoleName(), gameId, gameName)
    }

    fun saveMode(modeId: String?, gameId: String, name: String, nameBn: String, tag: String, type: String, bannerKey: String, bannerUrl: String = "", active: Boolean = true) =
        runOp("Category/Mode saved!") {
            adminRepo.saveMode(actorRoleName(), modeId, gameId, name, nameBn, tag, type, bannerKey, bannerUrl, active)
        }

    fun deleteMode(modeId: String, modeName: String) = runOp("Category/Mode deleted!") {
        adminRepo.deleteMode(actorRoleName(), modeId, modeName)
    }

    fun createMatches(
        title: String, titleBn: String, game: Game, mode: GameMode, mapName: String,
        platform: String, matchType: String, startMillis: Long, entryFee: Double,
        perKillReward: Double, prizePool: Double, maxPlayers: Long, repeatCount: Int,
        roomId: String, roomPass: String, releaseMode: String = "BEFORE_5", durationMinutes: Long = 30L,
        prizeBreakdown: List<PrizeTier> = emptyList(),
        eventBannerMode: String = "AUTO",
        countdownStartAtMillis: Long = 0L,
        bannerUrl: String = ""
    ) = runOp("Match(es) created!") {
        adminRepo.createOrBulkCreateMatches(
            actorRoleName(), title, titleBn, game, mode, mapName, platform, matchType,
            startMillis, entryFee, perKillReward, prizePool, maxPlayers, repeatCount, 30L,
            roomId, roomPass, releaseMode, durationMinutes, prizeBreakdown, eventBannerMode, countdownStartAtMillis,
            bannerUrl
        )
    }

    fun updateMatch(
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
        releaseMode: String,
        roomId: String?,
        roomPass: String?,
        prizeBreakdown: List<PrizeTier> = emptyList(),
        eventBannerMode: String = match.eventBannerMode,
        countdownStartAtMillis: Long = match.countdownStartAtMillis,
        bannerUrl: String = match.bannerUrl
    ) = runOp("Room ${match.matchNumber} updated!") {
        adminRepo.updateMatch(
            actorRole = actorRoleName(),
            match = match,
            title = title,
            titleBn = titleBn,
            game = game,
            mode = mode,
            mapName = mapName,
            matchType = matchType,
            scheduledAtMillis = scheduledAtMillis,
            durationMinutes = durationMinutes,
            entryFee = entryFee,
            perKillReward = perKillReward,
            prizePool = prizePool,
            maxPlayers = maxPlayers,
            status = status,
            releaseMode = releaseMode,
            roomId = roomId,
            roomPass = roomPass,
            prizeBreakdown = prizeBreakdown,
            eventBannerMode = eventBannerMode,
            countdownStartAtMillis = countdownStartAtMillis,
            bannerUrl = bannerUrl
        )
    }

    fun setMatchEvent(
        match: TournamentMatch,
        eventBannerMode: String,
        countdownStartAtMillis: Long,
        status: String,
        scheduledAtMillis: Long? = null
    ) = runOp("Event updated for ${match.matchNumber}!") {
        adminRepo.setMatchEvent(actorRoleName(), match, eventBannerMode, countdownStartAtMillis, status, scheduledAtMillis)
    }

    suspend fun loadRoomCredentials(matchId: String): RoomSecrets? =
        adminRepo.getRoomCredentials(matchId).getOrNull()

    fun releaseRoom(
        matchId: String,
        roomId: String,
        roomPassword: String,
        releaseNow: Boolean,
        releaseTiming: String = if (releaseNow) "IMMEDIATE" else "BEFORE_5"
    ) = runOp(if (releaseNow || releaseTiming == "IMMEDIATE") "Room ID released & players notified!" else "Room credentials scheduled!") {
        adminRepo.releaseRoomCredentials(actorRoleName(), matchId, roomId, roomPassword, releaseNow, releaseTiming)
    }

    fun cancelMatch(match: TournamentMatch) = runOp("Match cancelled & players refunded!") {
        adminRepo.cancelMatchWithAutoRefund(actorRoleName(), match)
    }

    fun endMatch(match: TournamentMatch) = runOp("Match ${match.matchNumber} ended & players notified!") {
        adminRepo.endMatchNow(actorRoleName(), match)
    }

    fun deleteMatch(match: TournamentMatch) = runOp("Room ${match.matchNumber} deleted!") {
        adminRepo.deleteMatch(actorRoleName(), match)
    }

    fun publishResults(match: TournamentMatch, scores: List<Triple<MatchParticipant, Long, Long>>) = runOp("Results published & prizes credited!") {
        adminRepo.publishMatchResultsAndCreditPrizes(actorRoleName(), match, scores)
    }

    fun reviewDeposit(dep: DepositRequest, approve: Boolean, note: String) = runOp(if (approve) "Deposit approved!" else "Deposit rejected") {
        adminRepo.reviewDeposit(actorRoleName(), dep, approve, note)
    }

    fun reviewWithdrawal(wd: WithdrawalRequest, status: String, note: String) = runOp("Withdrawal marked $status!") {
        adminRepo.reviewWithdrawal(actorRoleName(), wd, status, note)
    }

    fun toggleBan(player: UserProfile, ban: Boolean) = runOp(if (ban) "Player banned" else "Player unbanned") {
        adminRepo.togglePlayerBan(actorRoleName(), player, ban)
    }

    fun deletePlayer(player: UserProfile) = runOp("Player ${player.username} deleted") {
        adminRepo.deletePlayer(actorRoleName(), player)
    }

    fun adjustWallet(player: UserProfile, depDelta: Double, winDelta: Double, reason: String) = runOp("Wallet adjusted!") {
        adminRepo.adjustPlayerWallet(actorRoleName(), player, depDelta, winDelta, reason)
    }

    fun saveRole(roleId: String, name: String, desc: String, perms: Map<String, ModulePermission>) = runOp("Role permissions saved!") {
        adminRepo.saveRole(actorRoleName(), roleId, name, desc, perms)
    }

    fun assignRole(user: UserProfile, role: Role) = runOp("Assigned ${role.name} to ${user.username}") {
        adminRepo.assignRoleToUser(actorRoleName(), user, role)
    }

    fun saveBanner(
        bannerId: String?,
        title: String,
        titleBn: String,
        url: String,
        imageKey: String,
        imageUrl: String = "",
        buttonText: String = "",
        buttonTextBn: String = "",
        active: Boolean = true
    ) = runOp(if (bannerId == null) "Banner added!" else "Banner updated!") {
        adminRepo.saveBanner(actorRoleName(), bannerId, title, titleBn, url, imageKey, imageUrl, buttonText, buttonTextBn, active)
    }

    fun deleteBanner(banner: Banner) = runOp("Banner deleted!") {
        adminRepo.deleteBanner(actorRoleName(), banner.id, banner.title)
    }

    fun saveNotice(
        noticeId: String?,
        textEn: String,
        textBn: String,
        active: Boolean = true,
        titleEn: String = "Notice",
        titleBn: String = "জরুরি নোটিশ",
        showPopup: Boolean = false
    ) =
        runOp(if (noticeId == null) "Notice published!" else "Notice updated!") {
            adminRepo.saveNotice(actorRoleName(), noticeId, textEn, textBn, active, titleEn, titleBn, showPopup)
        }

    fun deleteNotice(notice: Notice) = runOp("Notice deleted!") {
        adminRepo.deleteNotice(actorRoleName(), notice.id)
    }

    fun sendNotification(
        targetUserId: String,
        type: String,
        titleEn: String,
        titleBn: String,
        bodyEn: String,
        bodyBn: String,
        matchId: String = ""
    ) = runOp("Notification sent!") {
        adminRepo.sendNotification(actorRoleName(), targetUserId, type, titleEn, titleBn, bodyEn, bodyBn, matchId)
    }

    fun deleteNotification(notif: AppNotification) = runOp("Notification deleted!") {
        adminRepo.deleteNotification(actorRoleName(), notif.id)
    }

    fun saveRule(
        ruleId: String?,
        modeId: String,
        modeName: String,
        titleEn: String,
        titleBn: String,
        contentEn: String,
        contentBn: String,
        sortOrder: Long = 1L,
        active: Boolean = true
    ) = runOp(if (ruleId == null) "Rule added!" else "Rule updated!") {
        adminRepo.saveRule(actorRoleName(), ruleId, modeId, modeName, titleEn, titleBn, contentEn, contentBn, sortOrder, active)
    }

    fun deleteRule(rule: GameRule) = runOp("Rule deleted!") {
        adminRepo.deleteRule(actorRoleName(), rule.id, rule.titleEn)
    }

    fun saveTutorial(
        tutorialId: String?,
        titleEn: String,
        titleBn: String,
        youtubeUrl: String,
        category: String = "GENERAL",
        sortOrder: Long = 1L,
        active: Boolean = true
    ) = runOp(if (tutorialId == null) "YouTube tutorial added!" else "YouTube tutorial updated!") {
        adminRepo.saveTutorial(actorRoleName(), tutorialId, titleEn, titleBn, youtubeUrl, category, sortOrder, active)
    }

    fun deleteTutorial(tutorial: TutorialVideo) = runOp("YouTube tutorial deleted!") {
        adminRepo.deleteTutorial(actorRoleName(), tutorial.id, tutorial.titleEn)
    }

    fun replyTicket(ticketId: String, status: String, reply: String, assignedName: String) = runOp("Ticket updated!") {
        adminRepo.replyTicket(actorRoleName(), ticketId, status, reply, assignedName)
    }

    fun saveSettings(settings: AppSettings, broadcastUpdate: Boolean = false) = runOp(
        if (broadcastUpdate) "Update pushed to all player devices!" else "Settings & Support Contacts updated!"
    ) {
        adminRepo.saveSettings(actorRoleName(), settings, broadcastUpdateNotification = broadcastUpdate)
    }

    fun savePaymentMethod(method: PaymentMethod) = runOp("Updated ${method.name} (${method.flowType})!") {
        adminRepo.savePaymentMethod(actorRoleName(), method)
    }

    fun reviewSubmission(matchId: String, userId: String, approve: Boolean, note: String = "") = runOp(
        if (approve) "Screenshot approved!" else "Screenshot rejected!"
    ) {
        adminRepo.reviewSubmission(actorRoleName(), matchId, userId, approve, note)
    }

    private fun <T> runOp(successMsg: String, block: suspend () -> Result<T>) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = block()
            _isSaving.value = false
            res.onSuccess { _adminToast.tryEmit(successMsg) }
                .onFailure { _adminToast.tryEmit(it.localizedMessage ?: "Operation failed") }
        }
    }
}
