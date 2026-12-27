package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AppVersionUtil
import com.example.core.AvatarStorage
import com.example.core.GameIdentity
import com.example.core.LocalMatchNotification
import com.example.core.MatchReminderScheduler
import com.example.core.NotificationHelper
import com.example.core.OfflineBanner
import com.example.core.PendingRegistration
import com.example.core.PreferencesStore
import com.example.core.ServerClock
import com.example.core.UiState
import com.example.core.UserPreferences
import com.example.core.rememberIsOnline
import com.example.data.*
import com.example.data.AuthManager.authStateFlow
import com.example.model.AppNotification
import com.example.model.UserProfile
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.ExpoGamerTheme
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.PlayerViewModel
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

object Routes {
    const val HOME = "home"
    const val MY_MATCHES = "my_matches"
    const val ADD_MONEY = "add_money"
    const val RESULTS = "results"
    const val PROFILE = "profile"
    const val MATCH_LIST = "match_list/{gameId}/{modeId}"
    const val MATCH_DETAIL = "match_detail/{matchId}"
    const val RESULT_DETAIL = "result_detail/{matchId}"
    const val WALLET = "wallet"
    const val WITHDRAW = "withdraw"
    const val MY_PROFILE = "my_profile"
    const val ALL_RULES = "all_rules"
    const val LEADERBOARD = "leaderboard"
    const val NOTIFICATIONS = "notifications"
    const val SUPPORT = "support"
    const val DEVELOPER = "developer"
    const val ADMIN = "admin"

    fun matchList(gameId: String, modeId: String) = "match_list/$gameId/$modeId"
    fun matchDetail(matchId: String) = "match_detail/$matchId"
    fun resultDetail(matchId: String) = "result_detail/$matchId"
}

class MainActivity : ComponentActivity() {
    private val pendingNavIntentState = mutableStateOf<Pair<String, String?>?>(null)

    private fun extractNavIntent(intent: Intent?): Pair<String, String?>? {
        val target = intent?.getStringExtra(NotificationHelper.EXTRA_NAV_TARGET) ?: return null
        val matchId = intent.getStringExtra(NotificationHelper.EXTRA_MATCH_ID)
        return target to matchId
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNavIntent(intent)?.let { pendingNavIntentState.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { it.remove() }
        }
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(applicationContext)
        pendingNavIntentState.value = extractNavIntent(intent)

        setContent {
            val context = LocalContext.current
            val prefsStore = remember { PreferencesStore(context.applicationContext) }
            val prefs by prefsStore.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val savedAccounts by prefsStore.savedAccounts.collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()
            val pendingNav by pendingNavIntentState

            ExpoGamerTheme(darkTheme = prefs.darkTheme) {
                var showSplash by remember { mutableStateOf(true) }
                var mountAppContent by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    delay(350L)
                    mountAppContent = true
                }

                val contentAlpha by animateFloatAsState(
                    targetValue = if (showSplash) 0f else 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    label = "launch_content_alpha"
                )
                val contentScale by animateFloatAsState(
                    targetValue = if (showSplash) 0.95f else 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    label = "launch_content_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (mountAppContent) {
                        val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
                            initialValue = Firebase.auth.currentUser
                        )
                        LaunchedEffect(currentUser?.uid) {
                            if (currentUser == null) {
                                MatchReminderScheduler.syncJoinedMatchAlarms(
                                    context = context.applicationContext,
                                    userId = "",
                                    lang = prefs.language,
                                    matches = emptyList(),
                                    joinedMatchIds = emptySet()
                                )
                            }
                        }
                        AnimatedContent(
                            targetState = currentUser,
                            contentKey = { it?.uid ?: "logged_out" },
                            transitionSpec = {
                                (fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.95f, animationSpec = tween(320, easing = FastOutSlowInEasing))) togetherWith
                                    (fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                                        scaleOut(targetScale = 1.03f, animationSpec = tween(220)))
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = contentAlpha
                                    scaleX = contentScale
                                    scaleY = contentScale
                                },
                            label = "auth_to_shell_transition"
                        ) { authUser ->
                            if (authUser == null) {
                                AuthScreen(
                                    lang = prefs.language,
                                    rememberMe = prefs.rememberMe,
                                    lastUsername = prefs.lastUsername,
                                    savedAccounts = savedAccounts,
                                    splashActive = showSplash,
                                    onToggleLang = {
                                        val next = if (prefs.language == AppLang.BN) AppLang.EN else AppLang.BN
                                        scope.launch { prefsStore.setLanguage(next) }
                                    },
                                    onToggleRememberMe = { checked ->
                                        scope.launch { prefsStore.setRememberMe(checked) }
                                    },
                                    onCreatePlayerAccount = { account ->
                                        prefsStore.savePlayerAccountAndPending(account)
                                    },
                                    onRememberUsername = { uname ->
                                        prefsStore.setLastUsername(uname)
                                    },
                                    onAuthSuccess = {}
                                )
                            } else {
                                key(authUser.uid) {
                                    MainAppShell(
                                        uid = authUser.uid,
                                        email = authUser.email ?: "",
                                        displayName = authUser.displayName ?: "Gamer",
                                        avatarUrl = authUser.photoUrl?.toString() ?: "",
                                        prefs = prefs,
                                        prefsStore = prefsStore,
                                        splashActive = showSplash,
                                        pendingNotificationNav = pendingNav,
                                        onConsumeNotificationNav = { pendingNavIntentState.value = null }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedSplashOverlay(
                        visible = showSplash,
                        lang = prefs.language,
                        onSplashFinished = { showSplash = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainAppShell(
    uid: String,
    email: String,
    displayName: String,
    avatarUrl: String,
    prefs: UserPreferences,
    prefsStore: PreferencesStore,
    splashActive: Boolean,
    pendingNotificationNav: Pair<String, String?>?,
    onConsumeNotificationNav: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val db = remember { FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)) }
    val auth = remember { Firebase.auth }
    val initialPending = remember(uid) { prefs.pendingRegistration }

    val playerVm: PlayerViewModel = viewModel(
        key = "player_$uid",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PlayerViewModel(
                    currentUserId = uid,
                    userEmail = email,
                    userName = displayName,
                    avatarUrl = avatarUrl,
                    tournamentRepo = TournamentRepository(db, auth),
                    walletRepo = WalletRepository(db, auth),
                    userRepo = UserAndAdminRepository(db, auth),
                    pendingUsername = initialPending?.username ?: "",
                    pendingMobile = initialPending?.mobile ?: "",
                    onRegistrationSynced = {
                        scope.launch { prefsStore.bindPendingRegistrationToUid(uid) }
                    }
                ) as T
            }
        }
    )

    val adminVm: AdminViewModel = viewModel(
        key = "admin_$uid",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AdminViewModel(
                    db = db,
                    adminRepo = AdminOperationsRepository(db, auth),
                    activeRoleFlow = playerVm.activeRole
                ) as T
            }
        }
    )

    val user by playerVm.userProfile.collectAsStateWithLifecycle()
    val activeRole by playerVm.activeRole.collectAsStateWithLifecycle()
    val roles by playerVm.roles.collectAsStateWithLifecycle()
    val gamesState by playerVm.gamesState.collectAsStateWithLifecycle()
    val modesState by playerVm.modesState.collectAsStateWithLifecycle()
    val matchesState by playerVm.matchesState.collectAsStateWithLifecycle()
    val myMatchesState by playerVm.myMatchesState.collectAsStateWithLifecycle()
    val resultsState by playerVm.resultsState.collectAsStateWithLifecycle()
    val rules by playerVm.rules.collectAsStateWithLifecycle()
    val tutorials by playerVm.tutorials.collectAsStateWithLifecycle()
    val banners by playerVm.banners.collectAsStateWithLifecycle()
    val notices by playerVm.notices.collectAsStateWithLifecycle()
    val leaderboards by playerVm.leaderboards.collectAsStateWithLifecycle()
    val wallet by playerVm.wallet.collectAsStateWithLifecycle()
    val transactions by playerVm.transactions.collectAsStateWithLifecycle()
    val deposits by playerVm.deposits.collectAsStateWithLifecycle()
    val withdrawals by playerVm.withdrawals.collectAsStateWithLifecycle()
    val paymentMethods by playerVm.paymentMethods.collectAsStateWithLifecycle()
    val settings by playerVm.settings.collectAsStateWithLifecycle()
    val notifications by playerVm.notifications.collectAsStateWithLifecycle()
    val tickets by playerVm.tickets.collectAsStateWithLifecycle()
    val isBusy by playerVm.isBusy.collectAsStateWithLifecycle()
    val isRefreshing by playerVm.isRefreshing.collectAsStateWithLifecycle()
    val roomSecretsMap by playerVm.roomCredentialsState.collectAsStateWithLifecycle()
    val uploadedScreenshotMatchIds by playerVm.uploadedScreenshotMatchIds.collectAsStateWithLifecycle()
    val savedGameIdentities by prefsStore.observeGameIdentities(uid).collectAsStateWithLifecycle(emptyMap())
    val localAvatarPath by prefsStore.observeLocalAvatar(uid).collectAsStateWithLifecycle("")
    val seenNotifIds by prefsStore.observeSeenNotificationIds(uid).collectAsStateWithLifecycle(emptySet())
    val alertedMatchKeys by prefsStore.observeAlertedMatchKeys(uid).collectAsStateWithLifecycle(emptySet())
    val localNotifs by prefsStore.observeLocalNotifications(uid).collectAsStateWithLifecycle(emptyList())
    val dismissedPopupNoticeKey by prefsStore.observeDismissedPopupNoticeKey(uid).collectAsStateWithLifecycle("")

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(uid) {
        playerVm.syncSettingsFromServer()
        while (true) {
            delay(5 * 60_000L)
            playerVm.syncSettingsFromServer()
        }
    }
    DisposableEffect(lifecycleOwner, playerVm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                playerVm.syncSettingsFromServer()
                playerVm.syncServerTime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uid, splashActive) {
        NotificationHelper.ensureChannel(context.applicationContext)
        if (!splashActive &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(playerVm, adminVm) {
        launch {
            playerVm.feedbackMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
        }
        launch {
            adminVm.adminToast.collect { msg -> snackbarHostState.showSnackbar(msg) }
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    LaunchedEffect(pendingNotificationNav) {
        val nav = pendingNotificationNav ?: return@LaunchedEffect
        val targetMatchId = nav.second
        if (nav.first == NotificationHelper.TARGET_MATCH_DETAIL && !targetMatchId.isNullOrBlank()) {
            navController.navigate(Routes.matchDetail(targetMatchId))
        } else {
            navController.navigate(Routes.NOTIFICATIONS)
        }
        onConsumeNotificationNav()
    }

    val mainTabs = setOf(Routes.HOME, Routes.MY_MATCHES, Routes.ADD_MONEY, Routes.RESULTS, Routes.PROFILE)
    val showBottomBar = currentRoute in mainTabs
    val selectedTab = when (currentRoute) {
        Routes.MY_MATCHES -> MainTab.MY_MATCHES
        Routes.ADD_MONEY -> MainTab.TOPUP
        Routes.RESULTS -> MainTab.RESULTS
        Routes.PROFILE -> MainTab.PROFILE
        else -> MainTab.PLAY
    }

    val gamesList = (gamesState as? UiState.Success)?.data ?: emptyList()
    val modesList = (modesState as? UiState.Success)?.data ?: emptyList()
    val matchesList = (matchesState as? UiState.Success)?.data ?: emptyList()
    val resultsList = (resultsState as? UiState.Success)?.data ?: emptyList()
    val hasJoinedListReady = myMatchesState is UiState.Success
    val hasMatchesReady = matchesState is UiState.Success
    val joinedMatchIds = ((myMatchesState as? UiState.Success)?.data ?: emptyList()).map { it.matchId }.toSet()
    val publishedResultMatchIds = remember(resultsList) { resultsList.map { it.matchId }.toSet() }

    val allNotifications = remember(notifications, localNotifs, uid, joinedMatchIds, hasJoinedListReady) {
        val localAsApp = localNotifs.map { ln ->
            AppNotification(
                id = ln.id,
                userId = uid,
                matchId = ln.matchId,
                titleEn = ln.titleEn,
                titleBn = ln.titleBn,
                bodyEn = ln.bodyEn,
                bodyBn = ln.bodyBn,
                type = ln.type,
                createdAt = Timestamp(Date(ln.createdAtMillis))
            )
        }
        (localAsApp + notifications)
            .filter { n ->
                val isRoomOrMatchAlert = n.matchId.isNotBlank() &&
                    n.type in setOf("ROOM_RELEASED", "MATCH_STARTING", "MATCH_ENDED")
                if (!isRoomOrMatchAlert) true
                else if (!hasJoinedListReady) false
                else n.matchId in joinedMatchIds
            }
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }
    val unreadNotificationsCount = remember(allNotifications, seenNotifIds) {
        allNotifications.count { it.id !in seenNotifIds }
    }

    // Automatic Notification Watcher & Background Alarm Sync strictly for Joined Matches:
    // 1) Fires 5-10 minutes before match start ("after 5-10 mins starting match")
    // 2) Fires when the Room Vault unlock window arrives (5-10m after start or 5m prior)
    // 3) Fires when Admin/Staff releases Room ID & Password (`roomReleased == true` or valid secret unlocked)
    // Non-joined users receive zero room/match notifications.
    val currentLang by rememberUpdatedState(prefs.language)
    val latestAlertedKeys by rememberUpdatedState(alertedMatchKeys)
    val latestSecretsMap by rememberUpdatedState(roomSecretsMap)
    val firedInSession = remember(uid) { mutableSetOf<String>() }

    LaunchedEffect(uid, hasJoinedListReady, hasMatchesReady, joinedMatchIds, matchesList, currentLang) {
        if (hasJoinedListReady && hasMatchesReady) {
            MatchReminderScheduler.syncJoinedMatchAlarms(
                context = context.applicationContext,
                userId = uid,
                lang = currentLang,
                matches = matchesList,
                joinedMatchIds = joinedMatchIds
            )
        }
    }

    LaunchedEffect(uid, hasJoinedListReady, hasMatchesReady, joinedMatchIds, matchesList) {
        if (!hasJoinedListReady || !hasMatchesReady) return@LaunchedEffect
        while (true) {
            val now = ServerClock.nowMillis()
            val joinedActive = matchesList.filter {
                it.id in joinedMatchIds && it.status in listOf("UPCOMING", "LIVE")
            }
            for (m in joinedActive) {
                val effectiveUnlock = MatchReminderScheduler.computeEffectiveUnlockAtMillis(m)
                val loadedSecret = latestSecretsMap[m.id]?.getOrNull()
                val needsFetch = loadedSecret == null || loadedSecret.roomId.isBlank() || loadedSecret.roomId == "TBD"
                if (needsFetch && (m.roomReleased || (effectiveUnlock > 0L && now >= effectiveUnlock - 15_000L && now <= m.scheduledAtMillis + 2 * 3600_000L))) {
                    playerVm.fetchRoomCredentials(m.id)
                }

                val hasValidSecret = loadedSecret != null &&
                    loadedSecret.roomId.isNotBlank() &&
                    loadedSecret.roomId != "TBD" &&
                    (loadedSecret.released || m.roomReleased || (loadedSecret.unlockAtMillis > 0L && now >= loadedSecret.unlockAtMillis))

                val roomKey = "room_${m.id}"
                if ((m.roomReleased || hasValidSecret) && roomKey !in latestAlertedKeys && roomKey !in firedInSession) {
                    firedInSession.add(roomKey)
                    playerVm.fetchRoomCredentials(m.id)
                    val titleEn = "Room ID & Password Released (${m.matchNumber})"
                    val titleBn = "রুম আইডি ও পাসওয়ার্ড দেওয়া হয়েছে (${m.matchNumber})"
                    val bodyEn = if (hasValidSecret) {
                        "Room ID: ${loadedSecret.roomId} | Pass: ${loadedSecret.roomPassword} — Copy & join now!"
                    } else {
                        "${m.title} credentials are unlocked! Copy Room ID & Password and join now."
                    }
                    val bodyBn = if (hasValidSecret) {
                        "${m.matchNumber} রুম আইডি: ${loadedSecret.roomId} | পাসওয়ার্ড: ${loadedSecret.roomPassword} — কপি করে গেমে জয়েন করুন!"
                    } else {
                        "${m.titleBn.ifBlank { m.title }} এর রুম আইডি ও পাসওয়ার্ড আনলক হয়েছে। কপি করে গেমে জয়েন করুন!"
                    }
                    val recorded = prefsStore.recordMatchNotificationIfNew(
                        userId = uid,
                        alertKey = roomKey,
                        item = LocalMatchNotification(
                            id = roomKey,
                            matchId = m.id,
                            titleEn = titleEn,
                            titleBn = titleBn,
                            bodyEn = bodyEn,
                            bodyBn = bodyBn,
                            type = "ROOM_RELEASED",
                            createdAtMillis = now
                        )
                    )
                    if (recorded) {
                        NotificationHelper.postMatchNotification(
                            context = context.applicationContext,
                            notificationId = roomKey.hashCode(),
                            title = if (currentLang == AppLang.BN) titleBn else titleEn,
                            body = if (currentLang == AppLang.BN) bodyBn else bodyEn,
                            matchId = m.id
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(if (currentLang == AppLang.BN) titleBn else titleEn)
                        }
                    }
                }

                // 5-10 minute pre-start match reminder ONLY for joined players
                val preStartKey = "prestart_${m.id}_${m.scheduledAtMillis}"
                val legacyPre5Key = "pre5_${m.id}"
                val preAlertAtMillis = m.scheduledAtMillis - 10 * 60_000L
                val msToMatchStart = m.scheduledAtMillis - now
                if (m.scheduledAtMillis > 0L &&
                    now >= preAlertAtMillis &&
                    msToMatchStart >= -12 * 60_000L &&
                    preStartKey !in latestAlertedKeys &&
                    legacyPre5Key !in latestAlertedKeys &&
                    preStartKey !in firedInSession
                ) {
                    firedInSession.add(preStartKey)
                    playerVm.fetchRoomCredentials(m.id)
                    val minsLeft = ((msToMatchStart + 59_999L) / 60_000L).coerceAtLeast(0L)
                    val titleEn = if (minsLeft > 0) "Match Starting in ${minsLeft}m! (${m.matchNumber})" else "Match Starting Now! (${m.matchNumber})"
                    val titleBn = if (minsLeft > 0) "${AppStrings.toBengaliDigits("$minsLeft")} মিনিট পর ম্যাচ শুরু! (${m.matchNumber})" else "ম্যাচ এখনই শুরু হচ্ছে! (${m.matchNumber})"
                    val bodyEn = if (effectiveUnlock > m.scheduledAtMillis) {
                        val afterM = ((effectiveUnlock - m.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                        "${m.title} — Starting soon! Room ID & Password unlock ${afterM}m after start."
                    } else {
                        "${m.title} — Starting soon! Check Room ID & Password and join your slot."
                    }
                    val bodyBn = if (effectiveUnlock > m.scheduledAtMillis) {
                        val afterM = ((effectiveUnlock - m.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                        "${m.titleBn.ifBlank { m.title }} — ম্যাচ শুরু হচ্ছে! শুরুর ${AppStrings.toBengaliDigits("$afterM")} মিনিট পর রুম আইডি আনলক হবে।"
                    } else {
                        "${m.titleBn.ifBlank { m.title }} — ম্যাচ শুরু হতে যাচ্ছে! সময়মতো রুম আইডি ও পাসওয়ার্ড দেখে কাস্টম রুমে জয়েন করুন।"
                    }
                    val recorded = prefsStore.recordMatchNotificationIfNew(
                        userId = uid,
                        alertKey = preStartKey,
                        item = LocalMatchNotification(
                            id = preStartKey,
                            matchId = m.id,
                            titleEn = titleEn,
                            titleBn = titleBn,
                            bodyEn = bodyEn,
                            bodyBn = bodyBn,
                            type = "MATCH_STARTING",
                            createdAtMillis = now
                        )
                    )
                    if (recorded) {
                        NotificationHelper.postMatchNotification(
                            context = context.applicationContext,
                            notificationId = preStartKey.hashCode(),
                            title = if (currentLang == AppLang.BN) titleBn else titleEn,
                            body = if (currentLang == AppLang.BN) bodyBn else bodyEn,
                            matchId = m.id
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(if (currentLang == AppLang.BN) titleBn else titleEn)
                        }
                    }
                }

                // 5-10m after-start (or scheduled unlock) alert if Room ID isn't released yet when unlock window starts
                val unlockWaitKey = "unlock_wait_${m.id}_$effectiveUnlock"
                if (effectiveUnlock > 0L &&
                    !m.roomReleased &&
                    !hasValidSecret &&
                    now >= effectiveUnlock &&
                    now <= m.scheduledAtMillis + 30 * 60_000L &&
                    unlockWaitKey !in latestAlertedKeys &&
                    unlockWaitKey !in firedInSession &&
                    roomKey !in latestAlertedKeys
                ) {
                    firedInSession.add(unlockWaitKey)
                    playerVm.fetchRoomCredentials(m.id)
                    val isAfterStart = effectiveUnlock > m.scheduledAtMillis
                    val titleEn = if (isAfterStart) "Room ID Unlocked Now! (${m.matchNumber})" else "Room Vault Active! (${m.matchNumber})"
                    val titleBn = if (isAfterStart) "রুম আইডি আনলক সময় হয়েছে! (${m.matchNumber})" else "রুম ভল্ট অ্যাক্টিভ হয়েছে! (${m.matchNumber})"
                    val bodyEn = "${m.title} — Tap to open Match Details and check Room ID & Password."
                    val bodyBn = "${m.titleBn.ifBlank { m.title }} — রুম আইডি ও পাসওয়ার্ড দেখতে এখনই ট্যাপ করুন।"
                    val recorded = prefsStore.recordMatchNotificationIfNew(
                        userId = uid,
                        alertKey = unlockWaitKey,
                        item = LocalMatchNotification(
                            id = unlockWaitKey,
                            matchId = m.id,
                            titleEn = titleEn,
                            titleBn = titleBn,
                            bodyEn = bodyEn,
                            bodyBn = bodyBn,
                            type = "ROOM_RELEASED",
                            createdAtMillis = now
                        )
                    )
                    if (recorded) {
                        NotificationHelper.postMatchNotification(
                            context = context.applicationContext,
                            notificationId = unlockWaitKey.hashCode(),
                            title = if (currentLang == AppLang.BN) titleBn else titleEn,
                            body = if (currentLang == AppLang.BN) bodyBn else bodyEn,
                            matchId = m.id
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(if (currentLang == AppLang.BN) titleBn else titleEn)
                        }
                    }
                }
            }
            delay(5_000L)
        }
    }

    // Also post Android notification when a Firestore notification document arrives strictly for this user & joined room (or recent admin broadcast)
    LaunchedEffect(uid, hasJoinedListReady, notifications, joinedMatchIds) {
        if (!hasJoinedListReady) return@LaunchedEffect
        val now = System.currentTimeMillis()
        for (n in notifications) {
            val isRoomOrMatchAlert = n.matchId.isNotBlank() &&
                n.type in setOf("ROOM_RELEASED", "MATCH_STARTING", "MATCH_ENDED")
            if (isRoomOrMatchAlert && n.matchId !in joinedMatchIds) continue

            val isDirectToUser = n.userId == uid
            val isRecentBroadcast = n.userId == "ALL" &&
                !isRoomOrMatchAlert &&
                (n.createdAt?.toDate()?.time?.let { now - it <= 86_400_000L } ?: true)
            if (!isDirectToUser && !isRecentBroadcast) continue

            val fsKey = "fs_${n.id}"
            val roomKey = if (n.type == "ROOM_RELEASED" && n.matchId.isNotBlank()) "room_${n.matchId}" else ""
            if (fsKey !in latestAlertedKeys && fsKey !in firedInSession &&
                (roomKey.isEmpty() || (roomKey !in latestAlertedKeys && roomKey !in firedInSession))
            ) {
                firedInSession.add(fsKey)
                prefsStore.markMatchAlerted(uid, fsKey)
                if (roomKey.isNotEmpty()) {
                    firedInSession.add(roomKey)
                    prefsStore.markMatchAlerted(uid, roomKey)
                }
                NotificationHelper.postMatchNotification(
                    context = context.applicationContext,
                    notificationId = fsKey.hashCode(),
                    title = if (currentLang == AppLang.BN) n.titleBn else n.titleEn,
                    body = if (currentLang == AppLang.BN) n.bodyBn else n.bodyEn,
                    matchId = n.matchId.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    val handleAvatarUpdate: (Uri) -> Unit = { pickedUri ->
        scope.launch {
            val savedLocalUri = withContext(Dispatchers.IO) {
                AvatarStorage.savePickedAvatarLocally(context.applicationContext, uid, pickedUri)
            }
            if (savedLocalUri != null) {
                prefsStore.saveLocalAvatar(uid, savedLocalUri)
                val u = user
                if (u != null) {
                    playerVm.updateProfile(u.username, u.mobile, u.inGameName, u.inGameUid, savedLocalUri)
                } else {
                    snackbarHostState.showSnackbar(
                        AppStrings.tr(prefs.language, "Profile photo updated!", "প্রোফাইল ছবি আপডেট হয়েছে!")
                    )
                }
            } else {
                snackbarHostState.showSnackbar(
                    AppStrings.tr(prefs.language, "Unable to save selected photo", "ছবিটি সেভ করা যায়নি")
                )
            }
        }
    }

    val forceUpdateNeeded = remember(
        settings.latestAppVersion,
        settings.latestVersionCode,
        settings.forceUpdateVersion,
        settings.minimumSupportedVersionCode,
        settings.forceUpdate
    ) {
        AppVersionUtil.isForceUpdateRequiredForBuild(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            latestVersionName = settings.latestAppVersion,
            latestVersionCode = settings.latestVersionCode,
            forceUpdateVersionName = settings.forceUpdateVersion,
            minimumSupportedVersionCode = settings.minimumSupportedVersionCode,
            forceUpdateFlag = settings.forceUpdate
        )
    }
    val optionalUpdateAvailable = remember(
        forceUpdateNeeded,
        settings.latestAppVersion,
        settings.latestVersionCode
    ) {
        !forceUpdateNeeded && AppVersionUtil.isUpdateAvailableForBuild(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            latestVersionName = settings.latestAppVersion,
            latestVersionCode = settings.latestVersionCode
        )
    }
    val updateDismissKey = remember(
        settings.latestAppVersion,
        settings.latestVersionCode,
        settings.updatePublishedAt
    ) {
        AppVersionUtil.buildUpdateDismissKey(
            latestVersionName = settings.latestAppVersion,
            latestVersionCode = settings.latestVersionCode,
            updatePublishedAt = settings.updatePublishedAt
        )
    }
    var dismissedUpdateKey by rememberSaveable { mutableStateOf("") }
    val isSuperAdminInAdminPanel = activeRole.id == "super_admin" && currentRoute == Routes.ADMIN
    val normalizedUpdateUrl = AppVersionUtil.normalizeAppUpdateUrl(settings.appUpdateUrl)
    val hasValidUpdateUrl = AppVersionUtil.isValidAppUpdateUrl(normalizedUpdateUrl)
    val showAppUpdateDialog = when {
        forceUpdateNeeded -> !(isSuperAdminInAdminPanel && dismissedUpdateKey == updateDismissKey)
        optionalUpdateAvailable -> dismissedUpdateKey != updateDismissKey
        else -> false
    }

    if (showAppUpdateDialog) {
        val targetVersionLabel = settings.latestAppVersion.trim()
            .ifBlank { settings.forceUpdateVersion.trim() }
            .ifBlank { BuildConfig.VERSION_NAME }
        val targetVersionCode = maxOf(
            settings.latestVersionCode,
            if (forceUpdateNeeded) settings.minimumSupportedVersionCode else 0L
        )
        val telegramFallback = normalizeExternalUrl(settings.telegramUrl, isTelegram = true)
        val customNote = settings.updateMessage.trim()
        val canDismiss = !forceUpdateNeeded || isSuperAdminInAdminPanel || !hasValidUpdateUrl
        AlertDialog(
            onDismissRequest = {
                if (canDismiss) {
                    dismissedUpdateKey = updateDismissKey
                }
            },
            properties = DialogProperties(
                dismissOnBackPress = canDismiss,
                dismissOnClickOutside = canDismiss
            ),
            icon = {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = LocalExpoColors.current.accentAmber,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (forceUpdateNeeded) {
                        AppStrings.tr(prefs.language, "Required Update Available!", "জরুরি অ্যাপ আপডেট এসেছে!")
                    } else {
                        AppStrings.tr(prefs.language, "New Update Available!", "নতুন আপডেট পাওয়া গেছে!")
                    },
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = AppStrings.tr(
                                    prefs.language,
                                    "Current version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                                    "বর্তমান ভার্সন: v${BuildConfig.VERSION_NAME} (কোড ${BuildConfig.VERSION_CODE})"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalExpoColors.current.mutedText
                            )
                            Text(
                                text = if (targetVersionCode > 0L) {
                                    AppStrings.tr(
                                        prefs.language,
                                        "Latest version: v$targetVersionLabel (Code $targetVersionCode)",
                                        "নতুন ভার্সন: v$targetVersionLabel (কোড $targetVersionCode)"
                                    )
                                } else {
                                    AppStrings.tr(
                                        prefs.language,
                                        "Latest version: v$targetVersionLabel",
                                        "নতুন ভার্সন: v$targetVersionLabel"
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = LocalExpoColors.current.accentAmber
                            )
                        }
                    }
                    Text(
                        text = when {
                            !hasValidUpdateUrl -> AppStrings.tr(
                                prefs.language,
                                "An update is listed, but the download link is not set yet. Check Telegram or contact support.",
                                "নতুন ভার্সনের তথ্য দেওয়া হয়েছে, তবে ডাউনলোড লিংক এখনো সেট করা হয়নি। টেলিগ্রাম বা সাপোর্টে যোগাযোগ করুন।"
                            )
                            forceUpdateNeeded -> AppStrings.tr(
                                prefs.language,
                                "This update is mandatory to keep playing tournaments safely.",
                                "টুর্নামেন্ট খেলা চালিয়ে যেতে এই আপডেটটি অবশ্যই ইনস্টল করতে হবে।"
                            )
                            else -> AppStrings.tr(
                                prefs.language,
                                "A newer version is ready with improvements and real-time fixes.",
                                "নতুন সুবিধা ও দ্রুত আপডেটসহ নতুন ভার্সনটি প্রস্তুত আছে।"
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (customNote.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = AppStrings.tr(prefs.language, "What's New:", "নতুন কী আছে:"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = customNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalExpoColors.current.accentAmber
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when {
                    hasValidUpdateUrl -> {
                        Button(
                            onClick = { openExternalUrl(context, normalizedUpdateUrl) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalExpoColors.current.accentAmber,
                                contentColor = NavyDeep
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("app_update_now_button")
                        ) {
                            Text(
                                text = AppStrings.tr(prefs.language, "Update Now", "এখনই আপডেট করুন"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    telegramFallback.isNotBlank() -> {
                        Button(
                            onClick = { openExternalUrl(context, telegramFallback) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalExpoColors.current.accentAmber,
                                contentColor = NavyDeep
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("app_update_now_button")
                        ) {
                            Text(
                                text = AppStrings.tr(prefs.language, "Get Update on Telegram", "টেলিগ্রাম থেকে আপডেট নিন"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = { dismissedUpdateKey = updateDismissKey },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalExpoColors.current.accentAmber,
                                contentColor = NavyDeep
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("app_update_now_button")
                        ) {
                            Text(
                                text = AppStrings.tr(prefs.language, "OK", "ঠিক আছে"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            dismissButton = {
                if (canDismiss && (hasValidUpdateUrl || telegramFallback.isNotBlank())) {
                    TextButton(
                        onClick = { dismissedUpdateKey = updateDismissKey },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("app_update_later_button")
                    ) {
                        Text(
                            if (forceUpdateNeeded && isSuperAdminInAdminPanel) {
                                AppStrings.tr(prefs.language, "Fix in Settings", "সেটিংসে ঠিক করুন")
                            } else {
                                AppStrings.tr(prefs.language, "Remind Me Later", "পরে মনে করান")
                            }
                        )
                    }
                }
            },
            modifier = Modifier.testTag("app_update_dialog")
        )
    }

    if (settings.maintenanceMode && !activeRole.hasAnyAdminAccess()) {
        MaintenanceModeScreen(
            lang = prefs.language,
            telegramUrl = settings.telegramUrl,
            supportPhone = settings.supportPhone,
            isRefreshing = isRefreshing,
            onRetry = { playerVm.refreshAll(prefs.language) },
            onLogout = { AuthManager.signOut(credentialManager, scope) }
        )
        return
    }

    val isBootstrapSuperAdmin = email.equals(SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
    val bannedUser = user
    if (bannedUser?.banned == true && !isBootstrapSuperAdmin) {
        BannedAccountScreen(
            lang = prefs.language,
            user = bannedUser,
            telegramUrl = settings.telegramUrl,
            onLogout = { AuthManager.signOut(credentialManager, scope) }
        )
        return
    }

    val isOnline = rememberIsOnline()
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = currentRoute == Routes.HOME) {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? ComponentActivity)?.finish()
        } else {
            lastBackPressTime = now
            Toast.makeText(
                context,
                if (prefs.language == AppLang.BN) "অ্যাপ থেকে বের হতে আবার ব্যাক চাপুন" else "Press back again to exit",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    BackHandler(enabled = currentRoute in setOf(Routes.MY_MATCHES, Routes.ADD_MONEY, Routes.RESULTS, Routes.PROFILE)) {
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }



    val isAdminRoute = currentRoute == Routes.ADMIN
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showBottomBar) {
                        ExpoBottomBar(
                            selectedTab = selectedTab,
                            lang = prefs.language,
                            onSelectTab = { tab ->
                                val target = when (tab) {
                                    MainTab.PLAY -> Routes.HOME
                                    MainTab.MY_MATCHES -> Routes.MY_MATCHES
                                    MainTab.TOPUP -> Routes.ADD_MONEY
                                    MainTab.RESULTS -> Routes.RESULTS
                                    MainTab.PROFILE -> Routes.PROFILE
                                }
                                navController.navigate(target) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
                ) {
                    if (!isOnline) {
                        OfflineBanner(lang = prefs.language)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    enterTransition = {
                        fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 14 }
                    },
                    exitTransition = {
                        fadeOut(tween(160, easing = FastOutSlowInEasing))
                    },
                    popEnterTransition = {
                        fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 16 }
                    },
                    popExitTransition = {
                        fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 12 }
                    }
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            lang = prefs.language,
                            user = user,
                            localAvatarPath = localAvatarPath,
                            wallet = wallet,
                            banners = banners,
                            notices = notices,
                            settings = settings,
                            gamesState = gamesState,
                            modesState = modesState,
                            matchesState = matchesState,
                            notificationsCount = unreadNotificationsCount,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            dismissedPopupNoticeKey = dismissedPopupNoticeKey,
                            onDismissPopupNotice = { key ->
                                scope.launch { prefsStore.dismissPopupNotice(uid, key) }
                            },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenWallet = { navController.navigate(Routes.WALLET) },
                            onOpenSupport = { navController.navigate(Routes.SUPPORT) },
                            onOpenMode = { game, mode -> navController.navigate(Routes.matchList(game.id, mode.id)) },
                            onOpenMatch = { match -> navController.navigate(Routes.matchDetail(match.id)) },
                            onChangeLanguage = { nextLang ->
                                scope.launch { prefsStore.setLanguage(nextLang) }
                            },
                            onCompleteMobileOnboarding = { uname, mobile, ign ->
                                playerVm.updateProfile(uname, mobile, ign, user?.inGameUid ?: "")
                            }
                        )
                    }

                    composable(
                        route = Routes.MATCH_LIST,
                        arguments = listOf(
                            navArgument("gameId") { type = NavType.StringType },
                            navArgument("modeId") { type = NavType.StringType }
                        )
                    ) { entry ->
                        val gId = entry.arguments?.getString("gameId") ?: ""
                        val mId = entry.arguments?.getString("modeId") ?: ""
                        MatchListScreen(
                            lang = prefs.language,
                            game = gamesList.firstOrNull { it.id == gId },
                            mode = modesList.firstOrNull { it.id == mId },
                            games = gamesList,
                            modes = modesList,
                            matches = matchesList,
                            joinedMatchIds = joinedMatchIds,
                            uploadedScreenshotMatchIds = uploadedScreenshotMatchIds,
                            publishedResultMatchIds = publishedResultMatchIds,
                            isBusy = isBusy,
                            isLoading = matchesState is UiState.Loading,
                            errorMessage = (matchesState as? UiState.Error)?.message,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onBack = { navController.popBackStack() },
                            onOpenMatchDetail = { m -> navController.navigate(Routes.matchDetail(m.id)) },
                            onViewResult = { m -> navController.navigate(Routes.resultDetail(m.id)) },
                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            onUploadScreenshot = { matchId, shotUri, onComplete ->
                                playerVm.submitEFootballResult(
                                    matchId = matchId,
                                    teamName = user?.inGameName?.ifBlank { user?.username ?: "Player" } ?: "Player",
                                    roomCode = "N/A",
                                    claimedScore = "Screenshot Submitted",
                                    screenshotUri = shotUri,
                                    disputeReason = "",
                                    onComplete = onComplete
                                )
                            }
                        )
                    }

                    composable(
                        route = Routes.MATCH_DETAIL,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId") ?: ""
                        val match = matchesList.firstOrNull { it.id == matchId }
                        if (match == null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                TopBackHeader(
                                    title = AppStrings.tr(prefs.language, "Match Details", "ম্যাচের বিস্তারিত"),
                                    onBack = { navController.popBackStack() }
                                )
                                when (val mState = matchesState) {
                                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = LocalExpoColors.current.accentAmber)
                                    }
                                    is UiState.Error -> EmptyStateView(
                                        icon = Icons.Filled.SportsEsports,
                                        title = AppStrings.tr(prefs.language, "Unable to load match", "ম্যাচ লোড করা যায়নি"),
                                        description = mState.message,
                                        actionButtonText = AppStrings.tr(prefs.language, "Retry", "আবার চেষ্টা করুন"),
                                        onActionClick = { playerVm.refreshAll(prefs.language, activeMatchId = matchId) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    is UiState.Success -> EmptyStateView(
                                        icon = Icons.Filled.SportsEsports,
                                        title = AppStrings.tr(prefs.language, "Match not available", "ম্যাচটি পাওয়া যায়নি"),
                                        description = AppStrings.tr(
                                            prefs.language,
                                            "This match may have been removed or is not yet synced.",
                                            "ম্যাচটি সরানো হয়েছে অথবা এখনো সিঙ্ক হয়নি।"
                                        ),
                                        actionButtonText = AppStrings.tr(prefs.language, "Refresh", "রিফ্রেশ"),
                                        onActionClick = { playerVm.refreshAll(prefs.language, activeMatchId = matchId) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        } else {
                            val participants by playerVm.observeParticipants(matchId).collectAsStateWithLifecycle(emptyList())
                            val mySubmission by playerVm.observeMySubmission(matchId).collectAsStateWithLifecycle(null)
                            val gameKey = PreferencesStore.normalizeGameKey(match.gameId.ifBlank { match.gameName })
                            val savedIdentity = savedGameIdentities[gameKey]
                                ?: savedGameIdentities[PreferencesStore.normalizeGameKey(match.gameName)]
                            MatchDetailScreen(
                                lang = prefs.language,
                                match = match,
                                games = gamesList,
                                modes = modesList,
                                user = user,
                                wallet = wallet,
                                participants = participants,
                                mySubmission = mySubmission,
                                roomSecretResult = roomSecretsMap[matchId],
                                savedGameIdentity = savedIdentity,
                                isBusy = isBusy,
                                isRefreshing = isRefreshing,
                                onRefresh = { playerVm.refreshAll(prefs.language, activeMatchId = matchId) },
                                onBack = { navController.popBackStack() },
                                onFetchRoomCredentials = { playerVm.fetchRoomCredentials(matchId) },
                                onJoinMatch = { ign, inGameUid, members, teamName, idType, partnerName, partnerUid ->
                                    playerVm.joinMatch(match, ign, inGameUid, members, teamName, partnerName, partnerUid) {
                                        scope.launch {
                                            prefsStore.saveGameIdentity(
                                                uid,
                                                match.gameId.ifBlank { match.gameName },
                                                GameIdentity(ign, inGameUid, idType)
                                            )
                                        }
                                    }
                                },
                                onSubmitResult = { tName, rCode, score, shot, dispute, kills, rank ->
                                    playerVm.submitEFootballResult(
                                        matchId = matchId,
                                        teamName = tName,
                                        roomCode = rCode,
                                        claimedScore = score,
                                        screenshotUri = shot,
                                        disputeReason = dispute,
                                        claimedKills = kills,
                                        claimedRank = rank
                                    )
                                },
                                onOpenAddMoney = { navController.navigate(Routes.ADD_MONEY) }
                            )
                        }
                    }

                    composable(Routes.MY_MATCHES) {
                        MyMatchesScreen(
                            lang = prefs.language,
                            myMatchesState = myMatchesState,
                            allMatches = matchesList,
                            games = gamesList,
                            modes = modesList,
                            roomSecretsMap = roomSecretsMap,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onFetchRoom = { playerVm.fetchRoomCredentials(it) },
                            onOpenMatch = { m -> navController.navigate(Routes.matchDetail(m.id)) }
                        )
                    }

                    composable(Routes.ADD_MONEY) {
                        AddMoneyScreen(
                            lang = prefs.language,
                            user = user,
                            paymentMethods = paymentMethods,
                            settings = settings,
                            isBusy = isBusy,
                            onSubmitDeposit = { invoice, amt, method, sender, trxId ->
                                playerVm.submitDeposit(invoice, amt, method, sender, trxId) {
                                    navController.navigate(Routes.WALLET) {
                                        popUpTo(Routes.ADD_MONEY) { inclusive = true }
                                    }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.RESULTS) {
                        ResultsScreen(
                            lang = prefs.language,
                            modes = modesList,
                            games = gamesList,
                            matches = matchesList,
                            resultsState = resultsState,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onOpenResult = { res -> navController.navigate(Routes.resultDetail(res.matchId)) }
                        )
                    }

                    composable(
                        route = Routes.RESULT_DETAIL,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                    ) { entry ->
                        val mId = entry.arguments?.getString("matchId") ?: ""
                        val res = resultsList.firstOrNull { it.matchId == mId }
                        if (res != null) {
                            ResultDetailScreen(
                                lang = prefs.language,
                                result = res,
                                isRefreshing = isRefreshing,
                                onRefresh = { playerVm.refreshAll(prefs.language) },
                                onBack = { navController.popBackStack() }
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                TopBackHeader(
                                    title = AppStrings.tr(prefs.language, "Match Result", "ম্যাচ রেজাল্ট"),
                                    onBack = { navController.popBackStack() }
                                )
                                when (val rState = resultsState) {
                                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = LocalExpoColors.current.accentAmber)
                                    }
                                    is UiState.Error -> EmptyStateView(
                                        icon = Icons.Filled.EmojiEvents,
                                        title = AppStrings.tr(prefs.language, "Unable to load result", "রেজাল্ট লোড করা যায়নি"),
                                        description = rState.message,
                                        actionButtonText = AppStrings.tr(prefs.language, "Retry", "আবার চেষ্টা করুন"),
                                        onActionClick = { playerVm.refreshAll(prefs.language) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    is UiState.Success -> EmptyStateView(
                                        icon = Icons.Filled.EmojiEvents,
                                        title = AppStrings.tr(prefs.language, "Result has not been published yet", "রেজাল্ট এখনো প্রকাশ হয়নি"),
                                        description = AppStrings.tr(
                                            prefs.language,
                                            "Please check back after the admin finishes reviewing submissions.",
                                            "অ্যাডমিন যাচাই শেষ করে রেজাল্ট প্রকাশ করলে এখানে দেখতে পাবেন।"
                                        ),
                                        actionButtonText = AppStrings.tr(prefs.language, "Refresh", "রিফ্রেশ"),
                                        onActionClick = { playerVm.refreshAll(prefs.language) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            lang = prefs.language,
                            prefs = prefs,
                            user = user,
                            localAvatarPath = localAvatarPath,
                            wallet = wallet,
                            activeRole = activeRole,
                            onUpdateAvatar = handleAvatarUpdate,
                            onToggleTheme = { enabled -> scope.launch { prefsStore.setDarkTheme(enabled) } },
                            onToggleLanguage = { next -> scope.launch { prefsStore.setLanguage(next) } },
                            onOpenWallet = { navController.navigate(Routes.WALLET) },
                            onOpenWithdraw = { navController.navigate(Routes.WITHDRAW) },
                            onOpenMyProfile = { navController.navigate(Routes.MY_PROFILE) },
                            onOpenAllRules = { navController.navigate(Routes.ALL_RULES) },
                            onOpenLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                            onOpenSupport = { navController.navigate(Routes.SUPPORT) },
                            onOpenDeveloper = { navController.navigate(Routes.DEVELOPER) },
                            onOpenAdminPanel = { navController.navigate(Routes.ADMIN) },
                            onLogout = { AuthManager.signOut(credentialManager, scope) }
                        )
                    }

                    composable(Routes.WALLET) {
                        WalletScreen(
                            lang = prefs.language,
                            wallet = wallet,
                            transactions = transactions,
                            deposits = deposits,
                            withdrawals = withdrawals,
                            settings = settings,
                            tutorials = tutorials,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onAddMoney = { navController.navigate(Routes.ADD_MONEY) },
                            onWithdraw = { navController.navigate(Routes.WITHDRAW) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.WITHDRAW) {
                        WithdrawScreen(
                            lang = prefs.language,
                            wallet = wallet,
                            withdrawals = withdrawals,
                            paymentMethods = paymentMethods,
                            settings = settings,
                            isBusy = isBusy,
                            onRequestWithdraw = { method, mobile, amt ->
                                playerVm.requestWithdrawal(method, mobile, amt)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.MY_PROFILE) {
                        MyProfileScreen(
                            lang = prefs.language,
                            user = user,
                            localAvatarPath = localAvatarPath,
                            games = gamesList,
                            savedGameIdentities = savedGameIdentities,
                            isBusy = isBusy,
                            onUpdateAvatar = handleAvatarUpdate,
                            onSaveIgn = { uname, mob, ign, igUid ->
                                playerVm.updateProfile(uname, mob, ign, igUid)
                            },
                            onSaveGameIdentity = { gameId, identity ->
                                scope.launch {
                                    prefsStore.saveGameIdentity(uid, gameId, identity)
                                    snackbarHostState.showSnackbar("Saved ID for $gameId!")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ALL_RULES) {
                        AllRulesScreen(
                            lang = prefs.language,
                            rules = rules,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.LEADERBOARD) {
                        LeaderboardScreen(
                            lang = prefs.language,
                            leaderboards = leaderboards,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            lang = prefs.language,
                            notifications = allNotifications,
                            seenIds = seenNotifIds,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onMarkNotificationRead = { notifId ->
                                scope.launch {
                                    prefsStore.markNotificationsSeen(uid, listOf(notifId))
                                }
                            },
                            onMarkAllRead = {
                                scope.launch {
                                    prefsStore.markNotificationsSeen(uid, allNotifications.map { it.id })
                                }
                            },
                            onOpenMatch = { mId -> navController.navigate(Routes.matchDetail(mId)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SUPPORT) {
                        SupportScreen(
                            lang = prefs.language,
                            settings = settings,
                            tickets = tickets,
                            isBusy = isBusy,
                            isRefreshing = isRefreshing,
                            onRefresh = { playerVm.refreshAll(prefs.language) },
                            onSubmitTicket = { sub, cat, msg -> playerVm.submitTicket(sub, cat, msg) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.DEVELOPER) {
                        DeveloperProfileScreen(
                            lang = prefs.language,
                            settings = settings,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ADMIN) {
                        AdminPanelScreen(
                            lang = prefs.language,
                            activeRole = activeRole,
                            playerVm = playerVm,
                            adminVm = adminVm,
                            matches = matchesList,
                            games = gamesList,
                            modes = modesList,
                            banners = banners,
                            notices = notices,
                            roles = roles,
                            settings = settings,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    if (!isKeyboardOpen && currentRoute == Routes.HOME) {
        FloatingLanguageToggle(
            lang = prefs.language,
            onChangeLanguage = { nextLang ->
                scope.launch { prefsStore.setLanguage(nextLang) }
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 18.dp, bottom = 86.dp)
        )
    }

    if (!isKeyboardOpen && currentRoute in setOf(Routes.HOME, Routes.MY_MATCHES, Routes.RESULTS, Routes.PROFILE)) {
        DraggableSupportFab(
            onClick = { navController.navigate(Routes.SUPPORT) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 86.dp)
        )
    }
}
}
}

@Composable
private fun BannedAccountScreen(
    lang: AppLang,
    user: UserProfile,
    telegramUrl: String,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = expo.cardBg,
            border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = null,
                    tint = expo.danger,
                    modifier = Modifier.size(60.dp)
                )
                Text(
                    text = AppStrings.tr(lang, "Account Banned", "অ্যাকাউন্ট ব্যান করা হয়েছে"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = expo.danger,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = AppStrings.tr(
                        lang,
                        "Your account (${user.username} • ${user.playerCode}) has been suspended by an administrator. Match entry and withdrawals are restricted.",
                        "অ্যাডমিন আপনার অ্যাকাউন্ট (${user.username} • ${user.playerCode}) ব্যান করেছেন। ব্যান থাকা অবস্থায় ম্যাচ জয়েন বা টাকা উত্তোলন করা যাবে না।"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = expo.mutedText,
                    textAlign = TextAlign.Center
                )
                if (telegramUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, telegramUrl) },
                        border = BorderStroke(1.dp, expo.accentAmber),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("banned_support_button")
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = expo.accentAmber)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = AppStrings.tr(lang, "Contact Support", "সাপোর্টে যোগাযোগ করুন"),
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("banned_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AppStrings.tr(lang, "Logout", "লগআউট করুন"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MaintenanceModeScreen(
    lang: AppLang,
    telegramUrl: String,
    supportPhone: String,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = expo.cardBg,
            border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("maintenance_mode_screen")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Build,
                    contentDescription = null,
                    tint = expo.accentAmber,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = AppStrings.tr(lang, "Scheduled Maintenance", "সাময়িক রক্ষণাবেক্ষণ"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = AppStrings.tr(
                        lang,
                        "Expo Gamer servers are currently paused by the admin for maintenance. Tap Check Again once it reopens.",
                        "অ্যাডমিন সাময়িকভাবে অ্যাপটি রক্ষণাবেক্ষণের জন্য বন্ধ রেখেছেন। চালু হলে নিচের বাটনে ট্যাপ করে আবার চেষ্টা করুন।"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = expo.mutedText,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    enabled = !isRefreshing,
                    colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("maintenance_retry_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NavyDeep,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AppStrings.tr(lang, "Check Again", "আবার চেক করুন"),
                        fontWeight = FontWeight.Bold
                    )
                }
                if (telegramUrl.isNotBlank() || supportPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            if (telegramUrl.isNotBlank()) {
                                openExternalUrl(context, normalizeExternalUrl(telegramUrl, isTelegram = true))
                            } else {
                                openPhoneDialer(context, supportPhone)
                            }
                        },
                        border = BorderStroke(1.dp, expo.accentAmber),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("maintenance_support_button")
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = expo.accentAmber)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = AppStrings.tr(lang, "Contact Support", "সাপোর্টে যোগাযোগ করুন"),
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                TextButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("maintenance_logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = AppStrings.tr(lang, "Switch Account / Logout", "অ্যাকাউন্ট পরিবর্তন / লগআউট"),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}


