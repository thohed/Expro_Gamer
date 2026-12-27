package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLang
import com.example.core.UiState
import com.example.data.*
import com.example.model.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val currentUserId: String,
    private val userEmail: String,
    private val userName: String,
    private val avatarUrl: String,
    private val tournamentRepo: TournamentRepository,
    private val walletRepo: WalletRepository,
    private val userRepo: UserAndAdminRepository,
    private val pendingUsername: String = "",
    private val pendingMobile: String = "",
    private val onRegistrationSynced: () -> Unit = {},
) : ViewModel() {

    private companion object {
        const val TAG = "PlayerVM"
        const val STOP_MS = 5000L
    }

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _roomCredentialsState = MutableStateFlow<Map<String, Result<RoomSecrets>>>(emptyMap())
    val roomCredentialsState: StateFlow<Map<String, Result<RoomSecrets>>> = _roomCredentialsState.asStateFlow()

    private val streamRetryTrigger = MutableStateFlow(0)

    private fun initProfileSync() {
        viewModelScope.launch {
            userRepo.ensureUserAndWalletInitialized(
                uid = currentUserId,
                email = userEmail,
                displayName = userName,
                avatarUrl = avatarUrl,
                pendingUsername = pendingUsername,
                pendingMobile = pendingMobile
            ).onSuccess {
                if (pendingUsername.isNotBlank() || pendingMobile.isNotBlank()) {
                    onRegistrationSynced()
                }
            }.onFailure { err ->
                Log.w(TAG, "Profile init warning", err)
                _feedbackMessage.tryEmit(err.localizedMessage ?: "Profile sync warning")
            }
            tournamentRepo.syncServerTime()
        }
    }

    init {
        initProfileSync()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> uiStateStream(label: String, source: () -> Flow<T>): StateFlow<UiState<T>> =
        streamRetryTrigger
            .flatMapLatest {
                source()
                    .map<T, UiState<T>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        val root = fsErr ?: error
                        Log.w(TAG, "Error observing $label", root)
                        emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> safeStateStream(initial: T, label: String, source: () -> Flow<T>): StateFlow<T> =
        streamRetryTrigger
            .flatMapLatest {
                source().catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Safe stream error for $label", fsErr ?: error)
                    emit(initial)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), initial)

    val userProfile: StateFlow<UserProfile?> = safeStateStream(null, "profile") {
        userRepo.observeUserProfile(currentUserId)
    }

    val adminAssignment: StateFlow<AdminAssignment?> = safeStateStream(null, "adminAssignment") {
        userRepo.observeMyAdminAssignment(currentUserId)
    }

    val roles: StateFlow<List<Role>> = safeStateStream(emptyList(), "roles") {
        userRepo.observeRoles()
    }

    val activeRole: StateFlow<Role> = combine(adminAssignment, roles) { assignment, roleList ->
        val isBootstrap = userEmail.equals(SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
        if (isBootstrap) {
            Role(
                id = "super_admin",
                name = "Super Admin",
                isSystem = true,
                permissions = RbacModule.entries.associate {
                    it.key to ModulePermission(true, true, true, true, true)
                }
            )
        } else if (assignment != null) {
            roleList.firstOrNull { it.id == assignment.roleId }
                ?: Role(id = assignment.roleId, name = assignment.roleName)
        } else {
            Role(id = "player", name = "Player")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), Role(id = "player", name = "Player"))

    val gamesState: StateFlow<UiState<List<Game>>> = uiStateStream("games") { tournamentRepo.observeGames() }
    val modesState: StateFlow<UiState<List<GameMode>>> = uiStateStream("modes") { tournamentRepo.observeModes() }
    val matchesState: StateFlow<UiState<List<TournamentMatch>>> = uiStateStream("matches") { tournamentRepo.observeMatches() }
    val myMatchesState: StateFlow<UiState<List<UserMatchRef>>> = uiStateStream("myMatches") { tournamentRepo.observeMyMatches(currentUserId) }
    val resultsState: StateFlow<UiState<List<MatchResult>>> = uiStateStream("results") { tournamentRepo.observeResults() }
    val rules: StateFlow<List<GameRule>> = safeStateStream(emptyList(), "rules") { tournamentRepo.observeRules() }
    val tutorials: StateFlow<List<TutorialVideo>> = safeStateStream(emptyList(), "tutorials") { tournamentRepo.observeTutorials() }
    val banners: StateFlow<List<Banner>> = safeStateStream(emptyList(), "banners") { tournamentRepo.observeBanners() }
    val notices: StateFlow<List<Notice>> = safeStateStream(emptyList(), "notices") { tournamentRepo.observeNotices() }
    val leaderboards: StateFlow<Map<String, Leaderboard>> = safeStateStream(emptyMap(), "leaderboards") { tournamentRepo.observeLeaderboards() }

    val wallet: StateFlow<Wallet> = safeStateStream(Wallet(userId = currentUserId), "wallet") { walletRepo.observeWallet(currentUserId) }
    val transactions: StateFlow<List<WalletTransaction>> = safeStateStream(emptyList(), "transactions") { walletRepo.observeMyTransactions(currentUserId) }
    val deposits: StateFlow<List<DepositRequest>> = safeStateStream(emptyList(), "deposits") { walletRepo.observeMyDeposits(currentUserId) }
    val withdrawals: StateFlow<List<WithdrawalRequest>> = safeStateStream(emptyList(), "withdrawals") { walletRepo.observeMyWithdrawals(currentUserId) }
    val paymentMethods: StateFlow<List<PaymentMethod>> = safeStateStream(emptyList(), "paymentMethods") { walletRepo.observePaymentMethods() }

    private val _serverSettings = MutableStateFlow<AppSettings?>(null)
    @OptIn(ExperimentalCoroutinesApi::class)
    val settings: StateFlow<AppSettings> = combine(
        streamRetryTrigger.flatMapLatest {
            userRepo.observeSettings()
                .map<AppSettings, AppSettings?> { it }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Safe stream error for settings", fsErr ?: error)
                    emit(null)
                }
        },
        _serverSettings
    ) { live, server ->
        pickLatestSettings(live, server)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun syncSettingsFromServer() {
        viewModelScope.launch {
            val fresh = userRepo.fetchLatestSettingsFromServer()
            if (fresh != null) {
                _serverSettings.value = fresh
            }
        }
    }

    val notifications: StateFlow<List<AppNotification>> = safeStateStream(emptyList(), "notifications") {
        userRepo.observeMyNotifications(currentUserId)
    }
    val tickets: StateFlow<List<SupportTicket>> = safeStateStream(emptyList(), "tickets") {
        userRepo.observeMyTickets(currentUserId)
    }

    fun observeParticipants(matchId: String): Flow<List<MatchParticipant>> =
        tournamentRepo.observeParticipants(matchId).catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }

    fun syncServerTime() {
        viewModelScope.launch {
            tournamentRepo.syncServerTime()
        }
    }

    fun observeMySubmission(matchId: String): Flow<EFootballSubmission?> =
        tournamentRepo.observeMySubmission(matchId)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uploadedScreenshotMatchIds: StateFlow<Set<String>> = combine(
        myMatchesState,
        matchesState
    ) { myState, allState ->
        val joinedIds = (myState as? UiState.Success)?.data?.map { it.matchId }?.toSet().orEmpty()
        val finishedIds = (allState as? UiState.Success)?.data
            ?.filter { it.status == "COMPLETED" || it.eventBannerMode == "ENDED" }
            ?.map { it.id }
            ?.toSet()
            .orEmpty()
        joinedIds.intersect(finishedIds).toList().sorted()
    }
        .distinctUntilChanged()
        .flatMapLatest { matchIds ->
            if (matchIds.isEmpty()) {
                flowOf(emptySet())
            } else {
                combine(
                    matchIds.map { mId ->
                        tournamentRepo.observeMySubmission(mId)
                            .map { sub -> if (sub != null && sub.screenshotUri.isNotBlank()) mId else null }
                    }
                ) { results -> results.filterNotNull().toSet() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptySet())

    fun observeSubmissions(matchId: String): Flow<List<EFootballSubmission>> =
        tournamentRepo.observeSubmissions(matchId).catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }

    fun fetchRoomCredentials(matchId: String) {
        viewModelScope.launch {
            val res = tournamentRepo.fetchRoomCredentials(matchId)
            _roomCredentialsState.update { it + (matchId to res) }
        }
    }

    fun refreshAll(lang: AppLang = AppLang.EN, activeMatchId: String? = null) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val start = System.currentTimeMillis()
            streamRetryTrigger.update { it + 1 }
            if (userProfile.value == null) {
                initProfileSync()
            }
            tournamentRepo.syncServerTime()
            val res = tournamentRepo.forceSyncServer(currentUserId)
            val freshSettings = userRepo.fetchLatestSettingsFromServer()
            if (freshSettings != null) {
                _serverSettings.value = freshSettings
            }
            if (!activeMatchId.isNullOrBlank()) {
                val creds = tournamentRepo.fetchRoomCredentials(activeMatchId)
                _roomCredentialsState.update { it + (activeMatchId to creds) }
            }
            val elapsed = System.currentTimeMillis() - start
            if (elapsed < 450L) delay(450L - elapsed)
            _isRefreshing.value = false
            res.onSuccess {
                _feedbackMessage.tryEmit(
                    if (lang == AppLang.BN) "সকল ডাটা রিফ্রেশ সম্পন্ন!" else "Refreshed!"
                )
            }.onFailure { err ->
                _feedbackMessage.tryEmit(err.localizedMessage ?: "Refresh failed")
            }
        }
    }

    fun joinMatch(
        match: TournamentMatch,
        inGameName: String,
        inGameUid: String,
        teamMembers: List<String>,
        teamName: String = "",
        partnerName: String = "",
        partnerUid: String = "",
        onJoined: () -> Unit = {}
    ) {
        val profile = userProfile.value ?: UserProfile(userId = currentUserId, username = userName, email = userEmail)
        if (profile.banned) {
            _feedbackMessage.tryEmit("Your account is restricted. Contact support.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = tournamentRepo.joinMatch(
                match = match,
                user = profile,
                inGameName = inGameName,
                inGameUid = inGameUid,
                teamMembers = teamMembers,
                teamName = teamName,
                partnerName = partnerName,
                partnerUid = partnerUid
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.tryEmit("Successfully joined ${match.matchNumber}!")
                onJoined()
            }.onFailure { err ->
                _feedbackMessage.tryEmit(err.localizedMessage ?: "Unable to join match")
            }
        }
    }

    fun submitEFootballResult(
        matchId: String,
        teamName: String,
        roomCode: String,
        claimedScore: String,
        screenshotUri: String,
        disputeReason: String,
        claimedKills: Long = 0L,
        claimedRank: Long = 0L,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val profile = userProfile.value ?: UserProfile(userId = currentUserId, username = userName, email = userEmail)
        if (profile.banned) {
            _feedbackMessage.tryEmit("Your account is banned. Contact support.")
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = tournamentRepo.submitEFootballResult(
                matchId = matchId,
                username = profile.username.ifBlank { userName.ifBlank { "Player" } },
                teamName = teamName,
                roomCode = roomCode,
                claimedScore = claimedScore,
                screenshotUri = screenshotUri,
                disputeReason = disputeReason,
                claimedKills = claimedKills,
                claimedRank = claimedRank
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.tryEmit(if (disputeReason.isNotBlank()) "Dispute escalated to Staff!" else "Screenshot submitted!")
                onComplete(true)
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Submission failed")
                onComplete(false)
            }
        }
    }

    fun submitDeposit(
        invoiceNumber: String,
        amount: Double,
        method: PaymentMethod,
        senderNumber: String,
        trxId: String,
        onDone: () -> Unit = {}
    ) {
        val profile = userProfile.value ?: UserProfile(userId = currentUserId, username = userName)
        if (profile.banned) {
            _feedbackMessage.tryEmit("Your account is banned. Contact support.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = walletRepo.submitDeposit(profile.username, invoiceNumber, amount, method, senderNumber, trxId)
            _isBusy.value = false
            res.onSuccess {
                val msg = if (method.flowType == "GATEWAY") {
                    "Gateway invoice $invoiceNumber created! Pending webhook/admin confirmation."
                } else {
                    "Send Money request submitted for verification!"
                }
                _feedbackMessage.tryEmit(msg)
                onDone()
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Deposit failed")
            }
        }
    }

    fun requestWithdrawal(methodName: String, mobileNumber: String, amount: Double, onDone: () -> Unit = {}) {
        val profile = userProfile.value ?: UserProfile(userId = currentUserId, username = userName)
        if (profile.banned) {
            _feedbackMessage.tryEmit("Your account is banned. Contact support.")
            return
        }
        val todayStart = System.currentTimeMillis() - 86_400_000L
        val todayCount = withdrawals.value.count { (it.createdAt?.toDate()?.time ?: 0L) >= todayStart && it.status != "REJECTED" }
        viewModelScope.launch {
            _isBusy.value = true
            val res = walletRepo.requestWithdrawal(profile.username, methodName, mobileNumber, amount, settings.value, todayCount)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.tryEmit("Withdrawal request submitted!")
                onDone()
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Withdrawal failed")
            }
        }
    }

    fun updateProfile(username: String, mobile: String, inGameName: String, inGameUid: String, avatarUrl: String? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.updateMyProfile(username, mobile, inGameName, inGameUid, avatarUrl)
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.tryEmit("Profile saved!") }
                .onFailure { _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun submitTicket(subject: String, category: String, message: String, onDone: () -> Unit = {}) {
        val profile = userProfile.value ?: UserProfile(userId = currentUserId, username = userName)
        viewModelScope.launch {
            _isBusy.value = true
            val res = userRepo.submitTicket(profile.username, subject, category, message)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.tryEmit("Support ticket submitted!")
                onDone()
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to submit ticket")
            }
        }
    }
}

internal fun pickLatestSettings(live: AppSettings?, server: AppSettings?): AppSettings = when {
    live == null && server == null -> AppSettings()
    server == null -> live ?: AppSettings()
    live == null -> server
    else -> {
        val liveUpdated = live.updatedAt?.toDate()?.time ?: 0L
        val serverUpdated = server.updatedAt?.toDate()?.time ?: 0L
        when {
            live.updatePublishedAt > server.updatePublishedAt -> live
            server.updatePublishedAt > live.updatePublishedAt -> server
            liveUpdated >= serverUpdated -> live
            else -> server
        }
    }
}
