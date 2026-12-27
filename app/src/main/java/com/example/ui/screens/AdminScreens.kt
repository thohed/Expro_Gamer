package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import com.example.R
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AvatarStorage
import com.example.model.*
import com.example.ui.components.AnimatedReloadButton
import com.example.ui.components.CategoryThumbnailImage
import com.example.ui.components.ExpoCard
import com.example.ui.components.MatchThumbnailImage
import com.example.ui.components.ProofScreenshotImage
import com.example.ui.components.TopBackHeader
import com.example.ui.components.formatTk
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    REPORTS("Reports & Hisab"),
    MATCHES("Matches & Room"),
    FINANCE("Deposits & Withdraws"),
    PLAYERS("Players"),
    CONTENT("Games & Content"),
    RBAC_SETTINGS("RBAC & Settings"),
}

@Composable
fun AdminPanelScreen(
    lang: AppLang,
    activeRole: Role,
    playerVm: PlayerViewModel,
    adminVm: AdminViewModel,
    matches: List<TournamentMatch>,
    games: List<Game>,
    modes: List<GameMode>,
    banners: List<Banner>,
    notices: List<Notice>,
    roles: List<Role>,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    val users by adminVm.allUsers.collectAsState()
    val wallets by adminVm.allWallets.collectAsState()
    val deposits by adminVm.allDeposits.collectAsState()
    val withdrawals by adminVm.allWithdrawals.collectAsState()
    val tickets by adminVm.allTickets.collectAsState()
    val admins by adminVm.allAdmins.collectAsState()
    val auditLogs by adminVm.auditLogs.collectAsState()
    val paymentMethods by adminVm.allPaymentMethods.collectAsState()
    val adminNotifications by adminVm.allNotifications.collectAsState()
    val rules by playerVm.rules.collectAsState()
    val tutorials by playerVm.tutorials.collectAsState()
    val isSaving by adminVm.isSaving.collectAsState()
    val isAdminRefreshing by adminVm.isRefreshing.collectAsState()

    val availableSections = remember(activeRole) {
        buildList {
            add(AdminSection.OVERVIEW)
            if (activeRole.has(RbacModule.WALLETS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.WITHDRAWALS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.MATCHES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.AUDIT_LOGS, RbacAction.VIEW)
            ) add(AdminSection.REPORTS)
            if (activeRole.has(RbacModule.MATCHES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.ROOM_RELEASE, RbacAction.VIEW) ||
                activeRole.has(RbacModule.RESULTS, RbacAction.VIEW)
            ) add(AdminSection.MATCHES)
            if (activeRole.has(RbacModule.WALLETS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.WITHDRAWALS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.PAYMENT_METHODS, RbacAction.VIEW)
            ) add(AdminSection.FINANCE)
            if (activeRole.has(RbacModule.PLAYERS, RbacAction.VIEW)) add(AdminSection.PLAYERS)
            if (activeRole.has(RbacModule.GAMES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.BANNERS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.NOTICES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.CREATE) ||
                activeRole.has(RbacModule.RULES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.SETTINGS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.TICKETS, RbacAction.VIEW)
            ) add(AdminSection.CONTENT)
            if (activeRole.has(RbacModule.ROLES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.SETTINGS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.AUDIT_LOGS, RbacAction.VIEW)
            ) add(AdminSection.RBAC_SETTINGS)
        }
    }

    var currentSection by remember(availableSections) { mutableStateOf(availableSections.first()) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = expo.cardBg,
                modifier = Modifier.width(280.dp)
            ) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF010000),
                        border = BorderStroke(1.5.dp, expo.accentAmber),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_expo_gamer_logo),
                            contentDescription = "Expo Gamer",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Expo Admin", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(activeRole.name, style = MaterialTheme.typography.labelSmall, color = expo.accentAmber)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = expo.cardBorder)
                availableSections.forEach { sec ->
                    val icon = when (sec) {
                        AdminSection.OVERVIEW -> Icons.Filled.Dashboard
                        AdminSection.REPORTS -> Icons.Filled.Assessment
                        AdminSection.MATCHES -> Icons.Filled.SportsEsports
                        AdminSection.FINANCE -> Icons.Filled.AccountBalanceWallet
                        AdminSection.PLAYERS -> Icons.Filled.People
                        AdminSection.CONTENT -> Icons.Filled.Category
                        AdminSection.RBAC_SETTINGS -> Icons.Filled.Security
                    }
                    NavigationDrawerItem(
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(sec.label, fontWeight = FontWeight.SemiBold) },
                        selected = currentSection == sec,
                        onClick = {
                            currentSection = sec
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = expo.accentAmber.copy(alpha = 0.2f),
                            selectedIconColor = expo.accentAmber,
                            selectedTextColor = expo.accentAmber
                        )
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
        ) {
            TopBackHeader(
                title = AppStrings.tr(lang, "Admin Panel", "অ্যাডমিন প্যানেল"),
                onBack = onBack,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedReloadButton(
                            isRefreshing = isAdminRefreshing,
                            onRefresh = {
                                adminVm.refreshAll()
                                playerVm.refreshAll(lang)
                            },
                            contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                            testTag = "admin_reload_button"
                        )
                        Surface(shape = RoundedCornerShape(50), color = expo.accentAmber.copy(alpha = 0.2f)) {
                            Text(
                                activeRole.name,
                                color = expo.accentAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = expo.accentAmber)
                        }
                    }
                }
            )

            if (isSaving) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = expo.accentAmber)
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(availableSections) { sec ->
                    FilterChip(
                        selected = currentSection == sec,
                        onClick = { currentSection = sec },
                        label = { Text(sec.label, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("admin_tab_${sec.name}")
                    )
                }
            }

            when (currentSection) {
                AdminSection.OVERVIEW -> AdminOverviewTab(
                    activeRole = activeRole,
                    users = users,
                    matches = matches,
                    deposits = deposits,
                    withdrawals = withdrawals,
                    tickets = tickets,
                    onSeedData = { adminVm.seedSampleCatalog() },
                    onNavigateSection = { currentSection = it }
                )

                AdminSection.REPORTS -> AdminReportsTab(
                    lang = lang,
                    activeRole = activeRole,
                    deposits = deposits,
                    withdrawals = withdrawals,
                    matches = matches,
                    auditLogs = auditLogs,
                    onReviewDeposit = { dep, ok, note -> adminVm.reviewDeposit(dep, ok, note) },
                    onReviewWithdrawal = { wd, status, note -> adminVm.reviewWithdrawal(wd, status, note) }
                )

                AdminSection.MATCHES -> AdminMatchesTab(
                    activeRole = activeRole,
                    games = games,
                    modes = modes,
                    matches = matches,
                    observeParticipants = { playerVm.observeParticipants(it) },
                    observeSubmissions = { playerVm.observeSubmissions(it) },
                    loadRoomCredentials = { adminVm.loadRoomCredentials(it) },
                    onCreateMatches = { title, titleBn, game, mode, mapName, platform, matchType, startMillis, fee, kill, prize, maxP, repeat, rId, rPass, relMode, durationMins, breakdown, eventBannerMode, countdownStartAtMillis, bannerUrl ->
                        adminVm.createMatches(
                            title, titleBn, game, mode, mapName, platform, matchType,
                            startMillis, fee, kill, prize, maxP, repeat, rId, rPass, relMode, durationMins, breakdown,
                            eventBannerMode, countdownStartAtMillis, bannerUrl
                        )
                    },
                    onUpdateMatch = { match, title, titleBn, game, mode, mapName, matchType, schedMillis, durMins, fee, kill, prize, maxP, status, relMode, rId, rPass, breakdown, eventBannerMode, countdownStartAtMillis, bannerUrl ->
                        adminVm.updateMatch(
                            match, title, titleBn, game, mode, mapName, matchType,
                            schedMillis, durMins, fee, kill, prize, maxP, status, relMode, rId, rPass, breakdown,
                            eventBannerMode, countdownStartAtMillis, bannerUrl
                        )
                    },
                    onSetMatchEvent = { match, eventBannerMode, countdownStartAtMillis, status, schedMillis ->
                        adminVm.setMatchEvent(match, eventBannerMode, countdownStartAtMillis, status, schedMillis)
                    },
                    onReleaseRoom = { mId, rId, rPass, now, timing -> adminVm.releaseRoom(mId, rId, rPass, now, timing) },
                    onEndMatch = { adminVm.endMatch(it) },
                    onCancelMatch = { adminVm.cancelMatch(it) },
                    onDeleteMatch = { adminVm.deleteMatch(it) },
                    onPublishResults = { match, scores -> adminVm.publishResults(match, scores) },
                    onReviewSubmission = { matchId, userId, approve, note ->
                        adminVm.reviewSubmission(matchId, userId, approve, note)
                    }
                )

                AdminSection.FINANCE -> AdminFinanceTab(
                    activeRole = activeRole,
                    deposits = deposits,
                    withdrawals = withdrawals,
                    paymentMethods = paymentMethods,
                    onReviewDeposit = { dep, ok, note -> adminVm.reviewDeposit(dep, ok, note) },
                    onReviewWithdrawal = { wd, status, note -> adminVm.reviewWithdrawal(wd, status, note) },
                    onSavePaymentMethod = { adminVm.savePaymentMethod(it) }
                )

                AdminSection.PLAYERS -> AdminPlayersTab(
                    activeRole = activeRole,
                    users = users,
                    wallets = wallets,
                    onToggleBan = { user, ban -> adminVm.toggleBan(user, ban) },
                    onAdjustWallet = { user, dep, win, reason -> adminVm.adjustWallet(user, dep, win, reason) },
                    onDeletePlayer = { user -> adminVm.deletePlayer(user) }
                )

                AdminSection.CONTENT -> AdminContentTab(
                    activeRole = activeRole,
                    games = games,
                    modes = modes,
                    banners = banners,
                    notices = notices,
                    rules = rules,
                    tutorials = tutorials,
                    settings = settings,
                    tickets = tickets,
                    users = users,
                    adminNotifications = adminNotifications,
                    onSaveGame = { id, name, nameBn, slug, key, url, active -> adminVm.saveGame(id, name, nameBn, slug, key, url, active) },
                    onDeleteGame = { g -> adminVm.deleteGame(g.id, g.name) },
                    onSaveMode = { id, gId, name, nameBn, tag, type, key, url, active -> adminVm.saveMode(id, gId, name, nameBn, tag, type, key, url, active) },
                    onDeleteMode = { mode -> adminVm.deleteMode(mode.id, mode.name) },
                    onSaveBanner = { id, title, titleBn, url, key, imgUrl, btnEn, btnBn, active ->
                        adminVm.saveBanner(id, title, titleBn, url, key, imgUrl, btnEn, btnBn, active)
                    },
                    onDeleteBanner = { b -> adminVm.deleteBanner(b) },
                    onSaveNotice = { id, en, bn, active, tEn, tBn, popup ->
                        adminVm.saveNotice(id, en, bn, active, tEn, tBn, popup)
                    },
                    onDeleteNotice = { n -> adminVm.deleteNotice(n) },
                    onSendNotification = { targetUid, type, tEn, tBn, bEn, bBn ->
                        adminVm.sendNotification(targetUid, type, tEn, tBn, bEn, bBn)
                    },
                    onDeleteNotification = { nf -> adminVm.deleteNotification(nf) },
                    onSaveRule = { id, mId, mName, tEn, tBn, cEn, cBn, sort, active ->
                        adminVm.saveRule(id, mId, mName, tEn, tBn, cEn, cBn, sort, active)
                    },
                    onDeleteRule = { r -> adminVm.deleteRule(r) },
                    onSaveTutorial = { id, tEn, tBn, url, cat, sort, active ->
                        adminVm.saveTutorial(id, tEn, tBn, url, cat, sort, active)
                    },
                    onDeleteTutorial = { t -> adminVm.deleteTutorial(t) },
                    onSaveSettings = { adminVm.saveSettings(it) },
                    onReplyTicket = { tId, status, reply -> adminVm.replyTicket(tId, status, reply, activeRole.name) }
                )

                AdminSection.RBAC_SETTINGS -> AdminRbacAndSettingsTab(
                    activeRole = activeRole,
                    roles = roles,
                    users = users,
                    admins = admins,
                    settings = settings,
                    auditLogs = auditLogs,
                    onSaveRole = { id, name, desc, perms -> adminVm.saveRole(id, name, desc, perms) },
                    onAssignRole = { user, role -> adminVm.assignRole(user, role) },
                    onDeletePlayer = { user -> adminVm.deletePlayer(user) },
                    onSaveSettings = { adminVm.saveSettings(it, broadcastUpdate = false) },
                    onPushUpdate = { adminVm.saveSettings(it, broadcastUpdate = true) }
                )
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    activeRole: Role,
    users: List<UserProfile>,
    matches: List<TournamentMatch>,
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    tickets: List<SupportTicket>,
    onSeedData: () -> Unit,
    onNavigateSection: (AdminSection) -> Unit
) {
    val expo = LocalExpoColors.current
    val approvedDeposits = deposits.filter { it.status == "APPROVED" }.sumOf { it.amount }
    val pendingDeposits = deposits.count { it.status == "PENDING" }
    val pendingWithdrawals = withdrawals.count { it.status == "PENDING" }
    val paidWithdrawals = withdrawals.filter { it.status == "PAID" || it.status == "APPROVED" }.sumOf { it.amount }
    val openTickets = tickets.count { it.status != "RESOLVED" }
    val liveMatches = matches.count { it.status == "LIVE" || it.status == "UPCOMING" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Approved Deposits", formatTk(approvedDeposits), expo.success, Modifier.weight(1f))
                KpiCard("Withdrawals Paid", formatTk(paidWithdrawals), InfoBlue, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Pending Approvals", "${pendingDeposits + pendingWithdrawals}", expo.accentAmber, Modifier.weight(1f))
                KpiCard("Active Matches", "$liveMatches", expo.tagPink, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Registered Players", "${users.size}", InfoBlue, Modifier.weight(1f))
                KpiCard("Open Tickets", "$openTickets", expo.danger, Modifier.weight(1f))
            }
        }

        // Visual Volume Chart
        item {
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Platform Financial Volume (BDT)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val totalEntry = matches.sumOf { it.entryFee * it.joinedCount }
                    val maxVal = maxOf(approvedDeposits, paidWithdrawals, totalEntry, 100.0).toFloat()
                    Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                        val bars = listOf(
                            Triple("Deposits", approvedDeposits.toFloat(), Color(0xFF22C55E)),
                            Triple("Entries", totalEntry.toFloat(), Color(0xFFFFC107)),
                            Triple("Payouts", paidWithdrawals.toFloat(), Color(0xFF3B82F6))
                        )
                        val barW = size.width / (bars.size * 2f)
                        bars.forEachIndexed { idx, (_, value, color) ->
                            val ratio = (value / maxVal).coerceIn(0.08f, 1f)
                            val h = size.height * ratio
                            val left = (idx * 2 + 0.5f) * barW
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        Text("Deposits", color = expo.success, style = MaterialTheme.typography.labelSmall)
                        Text("Match Entries", color = expo.accentAmber, style = MaterialTheme.typography.labelSmall)
                        Text("Payouts", color = InfoBlue, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (activeRole.has(RbacModule.GAMES, RbacAction.CREATE)) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quick Catalog Bootstrap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Seed sample Free Fire, PUBG, eFootball games, modes, matches, rules & payment methods.",
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText
                        )
                        Button(
                            onClick = onSeedData,
                            colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                            modifier = Modifier.fillMaxWidth().testTag("admin_seed_data_button")
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Seed Sample Data", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeRole.has(RbacModule.WALLETS, RbacAction.APPROVE)) {
                        OutlinedButton(onClick = { onNavigateSection(AdminSection.FINANCE) }, modifier = Modifier.weight(1f)) {
                            Text("Review Finance ($pendingDeposits/$pendingWithdrawals)")
                        }
                    }
                    if (activeRole.has(RbacModule.MATCHES, RbacAction.VIEW)) {
                        OutlinedButton(onClick = { onNavigateSection(AdminSection.MATCHES) }, modifier = Modifier.weight(1f)) {
                            Text("Manage Matches")
                        }
                    }
                }
                OutlinedButton(
                    onClick = { onNavigateSection(AdminSection.REPORTS) },
                    modifier = Modifier.fillMaxWidth().testTag("overview_open_reports_button")
                ) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date-Wise Reports, Total Hisab & Room History", color = expo.accentAmber, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    ExpoCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = LocalExpoColors.current.mutedText)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
        }
    }
}

@Composable
private fun AdminMatchesTab(
    activeRole: Role,
    games: List<Game>,
    modes: List<GameMode>,
    matches: List<TournamentMatch>,
    observeParticipants: (String) -> Flow<List<MatchParticipant>>,
    observeSubmissions: (String) -> Flow<List<EFootballSubmission>>,
    loadRoomCredentials: suspend (String) -> RoomSecrets?,
    onCreateMatches: (String, String, Game, GameMode, String, String, String, Long, Double, Double, Double, Long, Int, String, String, String, Long, List<PrizeTier>, String, Long, String) -> Unit,
    onUpdateMatch: (TournamentMatch, String, String, Game, GameMode, String, String, Long, Long, Double, Double, Double, Long, String, String, String?, String?, List<PrizeTier>, String, Long, String) -> Unit,
    onSetMatchEvent: (TournamentMatch, String, Long, String, Long?) -> Unit,
    onReleaseRoom: (String, String, String, Boolean, String) -> Unit,
    onEndMatch: (TournamentMatch) -> Unit,
    onCancelMatch: (TournamentMatch) -> Unit,
    onDeleteMatch: (TournamentMatch) -> Unit,
    onPublishResults: (TournamentMatch, List<Triple<MatchParticipant, Long, Long>>) -> Unit,
    onReviewSubmission: (matchId: String, userId: String, approve: Boolean, note: String) -> Unit = { _, _, _, _ -> }
) {
    val expo = LocalExpoColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var eventTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var roomTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var resultTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var endTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var cancelTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var deleteTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var participantsTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var submissionsTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var prizePoolTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedGameFilter by remember { mutableStateOf("ALL") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var nowMillis by remember { mutableLongStateOf(com.example.core.ServerClock.nowMillis()) }

    val sortedGames = remember(games) { games.sortedBy { it.sortOrder } }
    val filteredMatches = remember(matches, searchQuery, selectedGameFilter, selectedStatusFilter) {
        val q = searchQuery.trim().lowercase()
        matches.filter { m ->
            val gameOk = selectedGameFilter == "ALL" || m.gameId == selectedGameFilter
            val isEnded = m.status == "COMPLETED" || m.eventBannerMode == "ENDED"
            val isFull = m.maxPlayers > 0L && m.joinedCount >= m.maxPlayers
            val statusOk = when (selectedStatusFilter) {
                "UPCOMING" -> m.status == "UPCOMING" && !isEnded
                "LIVE" -> (m.status == "LIVE" || m.eventBannerMode == "LIVE") && !isEnded
                "COMPLETED" -> isEnded
                "FULL" -> isFull
                "CANCELLED" -> m.status == "CANCELLED"
                else -> true
            }
            val queryOk = q.isBlank() ||
                m.matchNumber.lowercase().contains(q) ||
                m.title.lowercase().contains(q) ||
                m.titleBn.lowercase().contains(q) ||
                m.gameName.lowercase().contains(q) ||
                m.modeName.lowercase().contains(q) ||
                m.matchType.lowercase().contains(q) ||
                m.mapName.lowercase().contains(q) ||
                m.status.lowercase().contains(q)
            gameOk && statusOk && queryOk
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = com.example.core.ServerClock.nowMillis()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeRole.has(RbacModule.MATCHES, RbacAction.CREATE) && games.isNotEmpty() && modes.isNotEmpty()) {
            item {
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_create_match_button")
                ) {
                    Icon(Icons.Filled.AddCircle, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create / Bulk-Schedule Match", fontWeight = FontWeight.Bold)
                }
            }
        }

        item(key = "admin_matches_search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search match #, title, game, mode, map...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_matches_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedGameFilter == "ALL",
                            onClick = { selectedGameFilter = "ALL" },
                            label = { Text("All Games (${matches.size})", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("admin_filter_game_ALL")
                        )
                    }
                    items(sortedGames, key = { "filter_chip_${it.id}" }) { g ->
                        val gCount = matches.count { it.gameId == g.id }
                        FilterChip(
                            selected = selectedGameFilter == g.id,
                            onClick = {
                                selectedGameFilter = if (selectedGameFilter == g.id) "ALL" else g.id
                            },
                            label = { Text("${g.name} ($gCount)", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("admin_filter_game_${g.id}")
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "ALL" to "All Status",
                            "UPCOMING" to "Upcoming",
                            "LIVE" to "Live",
                            "COMPLETED" to "Ended",
                            "FULL" to "Full",
                            "CANCELLED" to "Cancelled"
                        )
                    ) { (stKey, stLabel) ->
                        FilterChip(
                            selected = selectedStatusFilter == stKey,
                            onClick = { selectedStatusFilter = stKey },
                            label = { Text(stLabel) },
                            modifier = Modifier.testTag("admin_filter_status_$stKey")
                        )
                    }
                }

                if (searchQuery.isNotBlank() || selectedGameFilter != "ALL" || selectedStatusFilter != "ALL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${filteredMatches.size} of ${matches.size} rooms",
                            style = MaterialTheme.typography.labelMedium,
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedGameFilter = "ALL"
                                selectedStatusFilter = "ALL"
                            }
                        ) {
                            Text("Reset Filters", color = expo.danger, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (filteredMatches.isEmpty()) {
            item(key = "admin_matches_empty") {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.SearchOff, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(36.dp))
                        Text(
                            text = if (matches.isEmpty()) "No match rooms created yet" else "No rooms match your filter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (matches.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedGameFilter = "ALL"
                                    selectedStatusFilter = "ALL"
                                }
                            ) {
                                Text("Show All Rooms")
                            }
                        }
                    }
                }
            }
        }

        items(filteredMatches, key = { it.id }) { m ->
            val unlockLabel = when {
                m.roomReleased -> "Room Released"
                m.roomUnlockAtMillis > m.scheduledAtMillis && m.scheduledAtMillis > 0L -> {
                    val mins = ((m.roomUnlockAtMillis - m.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                    "Vault +${mins}m after start"
                }
                else -> "Vault ${m.roomReleaseMinutesBefore}m prior"
            }
            val endAtMillis = when {
                m.endAtMillis > 0L -> m.endAtMillis
                m.scheduledAtMillis > 0L -> m.scheduledAtMillis + (m.durationMinutes.coerceAtLeast(5L) * 60_000L)
                else -> 0L
            }
            val isRoomFull = m.maxPlayers > 0L && m.joinedCount >= m.maxPlayers
            val isEnded = m.status == "COMPLETED" || m.eventBannerMode == "ENDED"
            val hasDelayedCountdown = m.countdownStartAtMillis > 0L && nowMillis < m.countdownStartAtMillis
            val timerLine = when {
                isEnded -> "Ended • Duration: ${m.durationMinutes}m"
                m.status == "CANCELLED" -> "Match Cancelled"
                m.eventBannerMode == "COMING_SOON" -> "Event: Coming Soon (${AppStrings.formatDateTime(m.scheduledAtMillis)})"
                hasDelayedCountdown -> "Countdown starts in ${AppStrings.formatMatchBannerCountdown(m.countdownStartAtMillis, nowMillis)}"
                m.status == "LIVE" || m.eventBannerMode == "LIVE" -> {
                    if (endAtMillis > nowMillis) "LIVE • Ends in ${AppStrings.formatMatchBannerCountdown(endAtMillis, nowMillis)} (${m.durationMinutes}m)"
                    else "LIVE NOW • In Progress"
                }
                m.scheduledAtMillis > nowMillis -> "Starts in ${AppStrings.formatMatchBannerCountdown(m.scheduledAtMillis, nowMillis)} • Dur: ${m.durationMinutes}m"
                else -> "Coming Soon • Waiting Start (${AppStrings.formatDateTime(m.scheduledAtMillis)})"
            }
            val statusColor = when {
                isEnded -> expo.success
                m.status == "CANCELLED" -> expo.danger
                m.status == "LIVE" || m.eventBannerMode == "LIVE" -> expo.accentAmber
                else -> InfoBlue
            }
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatchThumbnailImage(
                            match = m,
                            games = games,
                            modes = modes,
                            contentDescription = m.title,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "${m.matchNumber} • ${m.gameName}",
                            color = expo.accentAmber,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isRoomFull) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = expo.danger.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "FULL",
                                    color = expo.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (m.eventBannerMode != "AUTO") {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = expo.accentAmber.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = m.eventBannerMode.replace("_", " "),
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = m.status,
                                color = statusColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = m.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "Mode: ${m.modeName} (${m.matchType}) • Joined: ${m.joinedCount}/${m.maxPlayers} • Fee: ${formatTk(m.entryFee)} • Prize: ${formatTk(m.prizePool)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (m.roomReleased) expo.success.copy(alpha = 0.16f) else InfoBlue.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = unlockLabel,
                                color = if (m.roomReleased) expo.success else InfoBlue,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = timerLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (m.status == "COMPLETED") expo.success else expo.accentAmber,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeRole.has(RbacModule.ROOM_RELEASE, RbacAction.EDIT) && m.status in listOf("UPCOMING", "LIVE")) {
                            OutlinedButton(
                                onClick = { roomTarget = m },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.8f)),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Room ID",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (activeRole.has(RbacModule.RESULTS, RbacAction.CREATE) && m.status != "CANCELLED") {
                            Button(
                                onClick = { resultTarget = m },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Results",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (activeRole.has(RbacModule.MATCHES, RbacAction.EDIT) && m.status in listOf("UPCOMING", "LIVE")) {
                            OutlinedButton(
                                onClick = { endTarget = m },
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.8f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("admin_end_match_${m.id}"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Finish Match",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (m.status != "CANCELLED") {
                            OutlinedButton(
                                onClick = { submissionsTarget = m },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("admin_scores_proofs_${m.id}"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Scores & Proofs",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { participantsTarget = m },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, InfoBlue.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Entry UIDs (${m.joinedCount}/${m.maxPlayers})",
                                color = InfoBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeRole.has(RbacModule.MATCHES, RbacAction.EDIT)) {
                            OutlinedButton(
                                onClick = { eventTarget = m },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("admin_set_event_${m.id}"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, InfoBlue.copy(alpha = 0.8f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Filled.Event, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Set Event",
                                    color = InfoBlue,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { prizePoolTarget = m },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("admin_prize_pool_${m.id}"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Prize Pool (${formatTk(m.prizePool)})",
                                color = expo.accentAmber,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (activeRole.has(RbacModule.MATCHES, RbacAction.EDIT) || activeRole.has(RbacModule.MATCHES, RbacAction.DELETE)) {
                        if (activeRole.has(RbacModule.MATCHES, RbacAction.EDIT)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { editTarget = m },
                                    border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.85f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("admin_edit_room_${m.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Room", tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Edit / Update Room",
                                        color = expo.accentAmber,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (m.status in listOf("UPCOMING", "LIVE")) {
                                    OutlinedButton(
                                        onClick = { cancelTarget = m },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = expo.danger),
                                        border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = expo.danger, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Cancel & Refund",
                                            color = expo.danger,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (activeRole.has(RbacModule.MATCHES, RbacAction.DELETE)) {
                            OutlinedButton(
                                onClick = { deleteTarget = m },
                                border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("admin_delete_room_${m.id}")
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = "Delete Room", tint = expo.danger, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Delete Room",
                                    color = expo.danger,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && games.isNotEmpty() && modes.isNotEmpty()) {
        CreateMatchDialog(
            games = games,
            modes = modes,
            initialGameId = selectedGameFilter.takeIf { it != "ALL" },
            onDismiss = { showCreateDialog = false },
            onCreate = { title, titleBn, game, mode, mapName, platform, type, startMillis, fee, kill, prize, maxP, repeat, rId, rPass, relMode, durationMins, breakdown, eventBannerMode, countdownStartAtMillis, bannerUrl ->
                onCreateMatches(title, titleBn, game, mode, mapName, platform, type, startMillis, fee, kill, prize, maxP, repeat, rId, rPass, relMode, durationMins, breakdown, eventBannerMode, countdownStartAtMillis, bannerUrl)
                showCreateDialog = false
            }
        )
    }

    editTarget?.let { target ->
        if (games.isNotEmpty() && modes.isNotEmpty()) {
            EditMatchDialog(
                match = target,
                games = games,
                modes = modes,
                loadCredentials = { loadRoomCredentials(target.id) },
                onDismiss = { editTarget = null },
                onUpdate = { title, titleBn, game, mode, mapName, matchType, schedMillis, durMins, fee, kill, prize, maxP, status, relMode, rId, rPass, breakdown, eventBannerMode, countdownStartAtMillis, bannerUrl ->
                    onUpdateMatch(
                        target, title, titleBn, game, mode, mapName, matchType,
                        schedMillis, durMins, fee, kill, prize, maxP, status, relMode, rId, rPass, breakdown,
                        eventBannerMode, countdownStartAtMillis, bannerUrl
                    )
                    editTarget = null
                }
            )
        }
    }

    eventTarget?.let { target ->
        SetMatchEventDialog(
            match = target,
            onDismiss = { eventTarget = null },
            onApply = { bannerMode, countdownStartMillis, status, schedMillis ->
                onSetMatchEvent(target, bannerMode, countdownStartMillis, status, schedMillis)
                eventTarget = null
            }
        )
    }

    roomTarget?.let { target ->
        ReleaseRoomDialog(
            match = target,
            loadCredentials = { loadRoomCredentials(target.id) },
            onDismiss = { roomTarget = null },
            onSave = { rId, rPass, releaseNow, releaseTiming ->
                onReleaseRoom(target.id, rId, rPass, releaseNow, releaseTiming)
                roomTarget = null
            }
        )
    }

    endTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { endTarget = null },
            icon = {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(30.dp))
            },
            title = { Text("Finish Match • ${target.matchNumber}?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Mark '${target.title}' as FINISHED now and notify all joined players (${target.joinedCount}) to submit their screenshot proof?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEndMatch(target)
                        endTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep)
                ) { Text("Yes, Finish Match", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { endTarget = null }) { Text("No") }
            }
        )
    }

    submissionsTarget?.let { target ->
        MatchSubmissionsAdminDialog(
            match = target,
            submissionsFlow = observeSubmissions(target.id),
            participantsFlow = observeParticipants(target.id),
            canReview = activeRole.has(RbacModule.RESULTS, RbacAction.EDIT),
            onReviewSubmission = { userId, approve, note ->
                onReviewSubmission(target.id, userId, approve, note)
            },
            onDismiss = { submissionsTarget = null },
            onOpenCreditResults = {
                submissionsTarget = null
                resultTarget = target
            }
        )
    }

    resultTarget?.let { target ->
        EnterResultsDialog(
            match = target,
            participantsFlow = observeParticipants(target.id),
            submissionsFlow = observeSubmissions(target.id),
            onDismiss = { resultTarget = null },
            onPublish = { scores ->
                onPublishResults(target, scores)
                resultTarget = null
            }
        )
    }

    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel Match • ${target.matchNumber}") },
            text = {
                Text("Are you sure you want to cancel '${target.title}'? All joined players will be immediately refunded their entry fee (${formatTk(target.entryFee)}).")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelMatch(target)
                        cancelTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger)
                ) { Text("Confirm Refund & Cancel", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep Match") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = expo.danger,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Delete Room • ${target.matchNumber}?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (target.status in listOf("UPCOMING", "LIVE") && target.joinedCount > 0L) {
                        "Are you sure you want to permanently delete '${target.title}'? Joined players (${target.joinedCount}) will be refunded their entry fee and the room will be removed."
                    } else {
                        "Are you sure you want to permanently delete '${target.title}'? This action cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMatch(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger, contentColor = Color.White)
                ) { Text("Yes, Delete Room", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteTarget = null }) { Text("No, Cancel") }
            }
        )
    }

    participantsTarget?.let { target ->
        MatchParticipantsAdminDialog(
            match = target,
            participantsFlow = observeParticipants(target.id),
            onDismiss = { participantsTarget = null }
        )
    }

    prizePoolTarget?.let { target ->
        PrizePoolDialog(
            match = target,
            lang = AppLang.EN,
            onDismiss = { prizePoolTarget = null }
        )
    }
}

@Composable
private fun MatchSubmissionsAdminDialog(
    match: TournamentMatch,
    submissionsFlow: Flow<List<EFootballSubmission>>,
    participantsFlow: Flow<List<MatchParticipant>>,
    canReview: Boolean = false,
    onReviewSubmission: (userId: String, approve: Boolean, note: String) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    onOpenCreditResults: () -> Unit
) {
    val expo = LocalExpoColors.current
    val submissions by submissionsFlow.collectAsState(initial = emptyList())
    val participants by participantsFlow.collectAsState(initial = emptyList())
    val participantMap = remember(participants) { participants.associateBy { it.userId } }
    var filterKey by remember { mutableStateOf("ALL") }
    var previewImageUri by remember { mutableStateOf<String?>(null) }

    val visibleSubmissions = remember(submissions, filterKey) {
        when (filterKey) {
            "PENDING" -> submissions.filter { it.status in listOf("PENDING", "DISPUTED") }
            "APPROVED" -> submissions.filter { it.status in listOf("APPROVED", "VERIFIED") }
            "REJECTED" -> submissions.filter { it.status == "REJECTED" }
            else -> submissions
        }.sortedBy {
            when (it.status.uppercase()) {
                "DISPUTED" -> 0
                "PENDING" -> 1
                "APPROVED", "VERIFIED" -> 2
                else -> 3
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${match.matchNumber} • ${match.gameName}",
                    color = expo.accentAmber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Submitted Screenshots (${submissions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterKey == "ALL",
                        onClick = { filterKey = "ALL" },
                        label = { Text("All (${submissions.size})") }
                    )
                    FilterChip(
                        selected = filterKey == "PENDING",
                        onClick = { filterKey = "PENDING" },
                        label = { Text("Pending") }
                    )
                    FilterChip(
                        selected = filterKey == "APPROVED",
                        onClick = { filterKey = "APPROVED" },
                        label = { Text("Approved") }
                    )
                    FilterChip(
                        selected = filterKey == "REJECTED",
                        onClick = { filterKey = "REJECTED" },
                        label = { Text("Rejected") }
                    )
                }

                if (visibleSubmissions.isEmpty()) {
                    Text(
                        text = if (submissions.isEmpty()) "No players have submitted score/screenshot proofs yet."
                        else "No submissions match this filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        visibleSubmissions.forEach { s ->
                            val participant = participantMap[s.userId]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = expo.inputBg,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (s.status.equals("DISPUTED", ignoreCase = true)) {
                                        expo.danger.copy(alpha = 0.65f)
                                    } else {
                                        expo.cardBorder
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = participant?.inGameName?.ifBlank { s.username } ?: s.username,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = when (s.status.uppercase()) {
                                                        "APPROVED", "VERIFIED" -> expo.success.copy(alpha = 0.18f)
                                                        "REJECTED", "DISPUTED" -> expo.danger.copy(alpha = 0.18f)
                                                        else -> expo.accentAmber.copy(alpha = 0.18f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = s.status,
                                                        color = when (s.status.uppercase()) {
                                                            "APPROVED", "VERIFIED" -> expo.success
                                                            "REJECTED", "DISPUTED" -> expo.danger
                                                            else -> expo.accentAmber
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "@${s.username} • Join UID: ${participant?.inGameUid?.ifBlank { "-" } ?: "-"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = expo.mutedText
                                            )
                                            Text(
                                                text = buildString {
                                                    if (s.claimedRank > 0L) append("Rank #${s.claimedRank}")
                                                    if (s.claimedKills > 0L || !match.eFootball) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append("Kills: ${s.claimedKills}")
                                                    }
                                                    if (s.claimedScore.isNotBlank()) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append(s.claimedScore)
                                                    }
                                                }.ifBlank { "Screenshot proof submitted" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = expo.accentAmber,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (s.disputeReason.isNotBlank()) {
                                                Text(
                                                    text = "Note/Dispute: ${s.disputeReason}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = expo.danger
                                                )
                                            }
                                        }

                                        if (s.screenshotUri.isNotBlank()) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.clickable { previewImageUri = s.screenshotUri }
                                            ) {
                                                ProofScreenshotImage(
                                                    uriString = s.screenshotUri,
                                                    contentDescription = "Proof screenshot",
                                                    modifier = Modifier
                                                        .size(68.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                                Text("Tap Zoom", style = MaterialTheme.typography.labelSmall, color = expo.accentAmber)
                                            }
                                        }
                                    }

                                    if (canReview) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { onReviewSubmission(s.userId, true, "") },
                                                enabled = s.status !in listOf("APPROVED", "VERIFIED"),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = expo.success,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("admin_approve_proof_${s.userId}")
                                            ) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { onReviewSubmission(s.userId, false, "Rejected by admin after screenshot review") },
                                                enabled = s.status != "REJECTED",
                                                border = BorderStroke(1.dp, expo.danger),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = expo.danger),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("admin_reject_proof_${s.userId}")
                                            ) {
                                                Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reject", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenCreditResults,
                colors = ButtonDefaults.buttonColors(containerColor = expo.success, contentColor = Color.White)
            ) {
                Text("Enter Results & Credit", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    previewImageUri?.let { imgUri ->
        ZoomableProofScreenshotDialog(
            uriString = imgUri,
            title = "${match.matchNumber} • Player Proof Screenshot",
            onDismiss = { previewImageUri = null }
        )
    }
}

@Composable
private fun MatchParticipantsAdminDialog(
    match: TournamentMatch,
    participantsFlow: Flow<List<MatchParticipant>>,
    onDismiss: () -> Unit
) {
    val expo = LocalExpoColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val participants by participantsFlow.collectAsState(initial = emptyList())
    var search by remember { mutableStateOf("") }

    val filtered = remember(participants, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) participants
        else participants.filter {
            it.inGameName.lowercase().contains(q) ||
                it.inGameUid.lowercase().contains(q) ||
                it.partnerName.lowercase().contains(q) ||
                it.partnerUid.lowercase().contains(q) ||
                it.username.lowercase().contains(q) ||
                it.playerCode.lowercase().contains(q) ||
                it.teamName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${match.matchNumber} • ${match.gameName}",
                    color = expo.accentAmber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Joined Players & Entry UIDs (${participants.size}/${match.maxPlayers})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search IGN, UID, username...") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = if (participants.isEmpty()) "No players have joined this match yet."
                        else "No participants match \"$search\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filtered.forEachIndexed { index, p ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = expo.inputBg,
                                border = BorderStroke(1.dp, expo.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${index + 1} • ${p.inGameName}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatTk(p.paidEntryFee),
                                            color = expo.success,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = expo.accentAmber.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "UID / Game ID: ${p.inGameUid.ifBlank { "-" }}",
                                                color = expo.accentAmber,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (p.inGameUid.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(p.inGameUid))
                                                    Toast.makeText(context, "Copied UID: ${p.inGameUid}", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = "Copy UID",
                                                    tint = expo.accentAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (p.partnerName.isNotBlank() || p.partnerUid.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = InfoBlue.copy(alpha = 0.14f),
                                                modifier = Modifier.weight(1f, fill = false)
                                            ) {
                                                Text(
                                                    text = "Partner: ${p.partnerName.ifBlank { "-" }} • UID: ${p.partnerUid.ifBlank { "-" }}",
                                                    color = InfoBlue,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            if (p.partnerUid.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(p.partnerUid))
                                                        Toast.makeText(context, "Copied Partner UID: ${p.partnerUid}", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ContentCopy,
                                                        contentDescription = "Copy Partner UID",
                                                        tint = InfoBlue,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "@${p.username} ${p.playerCode}".trim(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expo.mutedText
                                    )

                                    if (p.teamName.isNotBlank()) {
                                        Text(
                                            text = "Team: ${p.teamName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InfoBlue
                                        )
                                    }
                                    val otherTeammates = if (p.partnerName.isNotBlank() || p.partnerUid.isNotBlank()) {
                                        p.teamMembers.drop(1)
                                    } else {
                                        p.teamMembers
                                    }
                                    if (otherTeammates.isNotEmpty()) {
                                        Text(
                                            text = "Teammates: ${otherTeammates.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = expo.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CreateMatchDialog(
    games: List<Game>,
    modes: List<GameMode>,
    initialGameId: String? = null,
    onDismiss: () -> Unit,
    onCreate: (String, String, Game, GameMode, String, String, String, Long, Double, Double, Double, Long, Int, String, String, String, Long, List<PrizeTier>, String, Long, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val expo = LocalExpoColors.current
    var selectedGame by remember(initialGameId, games) {
        mutableStateOf(games.firstOrNull { it.id == initialGameId } ?: games.first())
    }
    val gameModes = modes.filter { it.gameId == selectedGame.id }.ifEmpty { modes }
    var selectedMode by remember(selectedGame) { mutableStateOf(gameModes.first()) }

    val isEf = selectedGame.slug.contains("efootball", ignoreCase = true) || selectedGame.id.contains("efootball", ignoreCase = true)

    val categoryOptions = listOf(
        "Solo Match",
        "Duo Match",
        "Squad",
        "Custom",
        "Tournament",
        "Solo vs Solo",
        "Duo vs Duo"
    )
    var selectedCategory by remember(selectedMode) {
        val def = selectedMode.defaultType
        val matched = when {
            def.contains("Duo", true) -> "Duo Match"
            def.contains("Squad", true) || def.contains("4v4", true) -> "Squad"
            def.contains("2v2", true) -> "Duo vs Duo"
            def.contains("1v1", true) -> "Solo vs Solo"
            else -> "Solo Match"
        }
        mutableStateOf(matched)
    }

    var daysText by remember { mutableStateOf("0") }
    var hoursText by remember { mutableStateOf("0") }
    var minsText by remember { mutableStateOf("30") }
    var durationMinutes by remember { mutableLongStateOf(30L) }
    var releaseMode by remember { mutableStateOf("AFTER_5") }
    var eventBannerMode by remember { mutableStateOf("AUTO") }
    var countdownDelayDaysText by remember { mutableStateOf("0") }
    var title by remember { mutableStateOf("CUSTOM TOURNAMENT MATCH") }
    var titleBn by remember { mutableStateOf("কাস্টম টুর্নামেন্ট ম্যাচ") }
    var mapName by remember { mutableStateOf("Bermuda") }
    var feeText by remember { mutableStateOf("10") }
    var killOrGoalText by remember { mutableStateOf(if (isEf) "50" else "6") }

    var p1Text by remember { mutableStateOf("200") }
    var p2Text by remember { mutableStateOf("100") }
    var p3Text by remember { mutableStateOf("50") }
    var p4Text by remember { mutableStateOf("30") }
    var p5Text by remember { mutableStateOf("20") }
    var totalPrizeText by remember { mutableStateOf("400") }
    var totalPrizeManuallyEdited by remember { mutableStateOf(false) }

    fun syncTierSumIfAuto(
        p1Str: String = p1Text,
        p2Str: String = p2Text,
        p3Str: String = p3Text,
        p4Str: String = p4Text,
        p5Str: String = p5Text
    ) {
        if (!totalPrizeManuallyEdited) {
            val sum = (p1Str.toDoubleOrNull() ?: 0.0) +
                (p2Str.toDoubleOrNull() ?: 0.0) +
                (p3Str.toDoubleOrNull() ?: 0.0) +
                (p4Str.toDoubleOrNull() ?: 0.0) +
                (p5Str.toDoubleOrNull() ?: 0.0)
            totalPrizeText = if (sum % 1.0 == 0.0) sum.toLong().toString() else sum.toString()
        }
    }

    var maxText by remember { mutableStateOf("48") }
    var repeatText by remember { mutableStateOf("1") }
    var roomId by remember { mutableStateOf("99112233") }
    var roomPass by remember { mutableStateOf("EXPO99") }
    var bannerUrl by remember { mutableStateOf("") }
    val matchImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    AvatarStorage.encodePickedBannerAsDataUri(context, uri)
                }
                if (encoded != null) {
                    bannerUrl = encoded
                } else {
                    Toast.makeText(context, "Image too large or unreadable. Please choose another image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Room / Match (Schedule & Tiers)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Game", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(games) { g ->
                        FilterChip(selected = selectedGame.id == g.id, onClick = { selectedGame = g }, label = { Text(g.name) })
                    }
                }
                Text("Mode", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(gameModes) { m ->
                        FilterChip(selected = selectedMode.id == m.id, onClick = { selectedMode = m }, label = { Text(m.name) })
                    }
                }
                Text("Room Category (Match Type)", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categoryOptions) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Text("Match Start Time (Days / Hours / Minutes)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Days") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter { c -> c.isDigit() } },
                        label = { Text("Hours") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = minsText,
                        onValueChange = { minsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Mins") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "Now" to Triple("0", "0", "0"),
                            "+15m" to Triple("0", "0", "15"),
                            "+1h" to Triple("0", "1", "0"),
                            "+1 Day" to Triple("1", "0", "0"),
                            "+3 Days" to Triple("3", "0", "0"),
                            "+7 Days" to Triple("7", "0", "0"),
                            "+15 Days" to Triple("15", "0", "0"),
                            "+30 Days" to Triple("30", "0", "0")
                        )
                    ) { (lbl, triple) ->
                        AssistChip(
                            onClick = {
                                daysText = triple.first
                                hoursText = triple.second
                                minsText = triple.third
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
                val previewSched = System.currentTimeMillis() +
                    ((daysText.toLongOrNull() ?: 0L) * 86400_000L) +
                    ((hoursText.toLongOrNull() ?: 0L) * 3600_000L) +
                    ((minsText.toLongOrNull() ?: 0L) * 60_000L)
                Text(
                    "Scheduled Start: ${AppStrings.formatDateTime(previewSched)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.accentAmber,
                    fontWeight = FontWeight.SemiBold
                )

                Text("Event Display & Countdown Delay", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "AUTO" to "Auto Countdown",
                            "COMING_SOON" to "Coming Soon",
                            "COUNTDOWN" to "Force Countdown",
                            "LIVE" to "Live Now"
                        )
                    ) { (modeKey, lbl) ->
                        FilterChip(
                            selected = eventBannerMode == modeKey,
                            onClick = { eventBannerMode = modeKey },
                            label = { Text(lbl) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = countdownDelayDaysText,
                        onValueChange = { countdownDelayDaysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Start Countdown After (Days)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "0" to "Start Now",
                            "7" to "After 7d",
                            "15" to "After 15d",
                            "30" to "After 30d"
                        )
                    ) { (dVal, lbl) ->
                        FilterChip(
                            selected = countdownDelayDaysText == dVal,
                            onClick = { countdownDelayDaysText = dVal },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text("Match End Time (Duration)", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(15L, 30L, 45L, 60L, 90L)) { dur ->
                        FilterChip(
                            selected = durationMinutes == dur,
                            onClick = { durationMinutes = dur },
                            label = { Text("${dur}m") }
                        )
                    }
                }

                Text("Room ID & Pass Release", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "AFTER_5" to "5m After Start",
                            "AFTER_10" to "10m After Start",
                            "BEFORE_5" to "5m Before Start",
                            "IMMEDIATE" to "Release Now"
                        )
                    ) { (key, lbl) ->
                        FilterChip(
                            selected = releaseMode == key,
                            onClick = { releaseMode = key },
                            label = { Text(lbl) }
                        )
                    }
                }

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (EN)") })
                OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text("Title (BN)") })
                OutlinedTextField(value = mapName, onValueChange = { mapName = it }, label = { Text("Map") })

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = feeText, onValueChange = { feeText = it }, label = { Text("Fee ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(
                        value = killOrGoalText,
                        onValueChange = { killOrGoalText = it },
                        label = { Text(if (isEf) "Per Goal ৳" else "Per Kill ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                Text("Prize Tiers (1st to 5th Place ৳)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = p1Text,
                        onValueChange = { p1Text = it; syncTierSumIfAuto(p1Str = it) },
                        label = { Text("1st ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = p2Text,
                        onValueChange = { p2Text = it; syncTierSumIfAuto(p2Str = it) },
                        label = { Text("2nd ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = p3Text,
                        onValueChange = { p3Text = it; syncTierSumIfAuto(p3Str = it) },
                        label = { Text("3rd ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = p4Text,
                        onValueChange = { p4Text = it; syncTierSumIfAuto(p4Str = it) },
                        label = { Text("4th ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = p5Text,
                        onValueChange = { p5Text = it; syncTierSumIfAuto(p5Str = it) },
                        label = { Text("5th ৳") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(value = maxText, onValueChange = { maxText = it }, label = { Text("Slots") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(
                    value = totalPrizeText,
                    onValueChange = {
                        totalPrizeText = it
                        totalPrizeManuallyEdited = true
                    },
                    label = { Text("Total Win Prize Pool ৳ (inc. Kill Pool)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(value = repeatText, onValueChange = { repeatText = it }, label = { Text("Bulk Schedule Count (every 30m, 1..10)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = roomId, onValueChange = { roomId = it }, label = { Text("Room ID") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = roomPass, onValueChange = { roomPass = it }, label = { Text("Password") }, modifier = Modifier.weight(1f))
                }

                MatchImagePickerSection(
                    bannerUrl = bannerUrl,
                    fallbackBannerKey = selectedMode.bannerKey.ifBlank { selectedGame.bannerKey.ifBlank { "game_freefire" } },
                    fallbackUrl = selectedMode.bannerUrl.ifBlank { selectedGame.bannerUrl },
                    onPickImage = {
                        matchImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onUrlChange = { bannerUrl = it },
                    onClear = { bannerUrl = "" }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val days = daysText.toLongOrNull() ?: 0L
                val hours = hoursText.toLongOrNull() ?: 0L
                val mins = minsText.toLongOrNull() ?: 0L
                val startMillis = System.currentTimeMillis() + (days * 86400_000L) + (hours * 3600_000L) + (mins * 60_000L)

                val p1 = p1Text.toDoubleOrNull() ?: 0.0
                val p2 = p2Text.toDoubleOrNull() ?: 0.0
                val p3 = p3Text.toDoubleOrNull() ?: 0.0
                val p4 = p4Text.toDoubleOrNull() ?: 0.0
                val p5 = p5Text.toDoubleOrNull() ?: 0.0
                val tierSum = p1 + p2 + p3 + p4 + p5
                val totalPrize = totalPrizeText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: tierSum

                val breakdown = buildList {
                    if (p1 > 0.0) add(PrizeTier(1L, "1st Place", p1))
                    if (p2 > 0.0) add(PrizeTier(2L, "2nd Place", p2))
                    if (p3 > 0.0) add(PrizeTier(3L, "3rd Place", p3))
                    if (p4 > 0.0) add(PrizeTier(4L, "4th Place", p4))
                    if (p5 > 0.0) add(PrizeTier(5L, "5th Place", p5))
                }.ifEmpty { listOf(PrizeTier(1L, "1st Place", totalPrize.takeIf { it > 0.0 } ?: 300.0)) }

                val countdownDelayDays = countdownDelayDaysText.toLongOrNull() ?: 0L
                val countdownStartAtMillis = if (countdownDelayDays > 0L) {
                    System.currentTimeMillis() + (countdownDelayDays * 86400_000L)
                } else {
                    0L
                }

                onCreate(
                    title, titleBn, selectedGame, selectedMode, mapName, "Mobile", selectedCategory,
                    startMillis,
                    feeText.toDoubleOrNull() ?: 10.0,
                    killOrGoalText.toDoubleOrNull() ?: (if (isEf) 50.0 else 6.0),
                    totalPrize.takeIf { it > 0.0 } ?: 300.0,
                    maxText.toLongOrNull() ?: 48L,
                    repeatText.toIntOrNull() ?: 1,
                    roomId, roomPass, releaseMode, durationMinutes, breakdown,
                    eventBannerMode, countdownStartAtMillis, bannerUrl.trim()
                )
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditMatchDialog(
    match: TournamentMatch,
    games: List<Game>,
    modes: List<GameMode>,
    loadCredentials: suspend () -> RoomSecrets?,
    onDismiss: () -> Unit,
    onUpdate: (String, String, Game, GameMode, String, String, Long, Long, Double, Double, Double, Long, String, String, String?, String?, List<PrizeTier>, String, Long, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val expo = LocalExpoColors.current
    var selectedGame by remember(match.id, games) {
        mutableStateOf(games.firstOrNull { it.id == match.gameId } ?: games.first())
    }
    val gameModes = modes.filter { it.gameId == selectedGame.id }.ifEmpty { modes }
    var selectedMode by remember(selectedGame, match.id) {
        mutableStateOf(
            gameModes.firstOrNull { it.id == match.modeId } ?: gameModes.first()
        )
    }

    val isEf = selectedGame.slug.contains("efootball", ignoreCase = true) || selectedGame.id.contains("efootball", ignoreCase = true)

    val categoryOptions = listOf(
        "Solo Match",
        "Duo Match",
        "Squad",
        "Custom",
        "Tournament",
        "Solo vs Solo",
        "Duo vs Duo"
    )
    var selectedCategory by remember(match.id) {
        mutableStateOf(
            categoryOptions.firstOrNull { it.equals(match.matchType, ignoreCase = true) }
                ?: match.matchType.ifBlank { "Solo Match" }
        )
    }
    var status by remember(match.id) { mutableStateOf(match.status.ifBlank { "UPCOMING" }) }
    var eventBannerMode by remember(match.id) { mutableStateOf(match.eventBannerMode.ifBlank { "AUTO" }) }
    var countdownStartAtMillis by remember(match.id) { mutableLongStateOf(match.countdownStartAtMillis) }
    var countdownDelayDaysText by remember(match.id) { mutableStateOf("0") }
    var scheduledMillis by remember(match.id) {
        mutableLongStateOf(if (match.scheduledAtMillis > 0L) match.scheduledAtMillis else System.currentTimeMillis() + 15 * 60_000L)
    }
    var durationText by remember(match.id) { mutableStateOf(match.durationMinutes.coerceIn(5L, 720L).toString()) }
    var releaseMode by remember(match.id) { mutableStateOf("KEEP") }
    var title by remember(match.id) { mutableStateOf(match.title) }
    var titleBn by remember(match.id) { mutableStateOf(match.titleBn.ifBlank { match.title }) }
    var mapName by remember(match.id) { mutableStateOf(match.mapName.ifBlank { "Bermuda" }) }
    var feeText by remember(match.id) { mutableStateOf(match.entryFee.toLong().toString()) }
    var killOrGoalText by remember(match.id) { mutableStateOf(match.perKillReward.toLong().toString()) }

    val defaultTiers = match.prizeBreakdown
    var p1Text by remember(match.id) { mutableStateOf((defaultTiers.firstOrNull { it.rank == 1L }?.amount ?: match.prizePool * 0.5).toLong().toString()) }
    var p2Text by remember(match.id) { mutableStateOf((defaultTiers.firstOrNull { it.rank == 2L }?.amount ?: match.prizePool * 0.3).toLong().toString()) }
    var p3Text by remember(match.id) { mutableStateOf((defaultTiers.firstOrNull { it.rank == 3L }?.amount ?: match.prizePool * 0.2).toLong().toString()) }
    var p4Text by remember(match.id) { mutableStateOf((defaultTiers.firstOrNull { it.rank == 4L }?.amount ?: 0.0).toLong().toString()) }
    var p5Text by remember(match.id) { mutableStateOf((defaultTiers.firstOrNull { it.rank == 5L }?.amount ?: 0.0).toLong().toString()) }
    var totalPrizeText by remember(match.id) {
        mutableStateOf(if (match.prizePool % 1.0 == 0.0) match.prizePool.toLong().toString() else match.prizePool.toString())
    }
    var offsetDaysText by remember(match.id) { mutableStateOf("0") }
    var offsetHoursText by remember(match.id) { mutableStateOf("0") }
    var offsetMinsText by remember(match.id) { mutableStateOf("0") }

    var maxText by remember(match.id) { mutableStateOf(match.maxPlayers.toString()) }
    var roomId by remember(match.id) { mutableStateOf("") }
    var roomPass by remember(match.id) { mutableStateOf("") }
    var bannerUrl by remember(match.id) { mutableStateOf(match.bannerUrl) }
    var credsLoaded by remember(match.id) { mutableStateOf(false) }
    val matchImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    AvatarStorage.encodePickedBannerAsDataUri(context, uri)
                }
                if (encoded != null) {
                    bannerUrl = encoded
                } else {
                    Toast.makeText(context, "Image too large or unreadable. Please choose another image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(match.id) {
        val creds = loadCredentials()
        if (creds != null) {
            roomId = creds.roomId.takeIf { it != "TBD" } ?: ""
            roomPass = creds.roomPassword.takeIf { it != "TBD" } ?: ""
        }
        credsLoaded = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "UPDATE ROOM • ${match.matchNumber}",
                    color = expo.accentAmber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Edit Schedule, Tiers & Room Details", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Game", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(games) { g ->
                        FilterChip(selected = selectedGame.id == g.id, onClick = { selectedGame = g }, label = { Text(g.name) })
                    }
                }
                Text("Mode", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(gameModes) { m ->
                        FilterChip(selected = selectedMode.id == m.id, onClick = { selectedMode = m }, label = { Text(m.name) })
                    }
                }
                Text("Room Category (Match Type)", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categoryOptions) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Match Status", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("UPCOMING", "LIVE", "COMPLETED", "CANCELLED")) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }

                Text(
                    "Start Time: ${AppStrings.formatDateTime(scheduledMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.accentAmber,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = offsetDaysText,
                        onValueChange = { offsetDaysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Days") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = offsetHoursText,
                        onValueChange = { offsetHoursText = it.filter { c -> c.isDigit() } },
                        label = { Text("Hours") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = offsetMinsText,
                        onValueChange = { offsetMinsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Mins") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    FilledTonalButton(
                        onClick = {
                            val d = offsetDaysText.toLongOrNull() ?: 0L
                            val h = offsetHoursText.toLongOrNull() ?: 0L
                            val m = offsetMinsText.toLongOrNull() ?: 0L
                            scheduledMillis = System.currentTimeMillis() + (d * 86400_000L) + (h * 3600_000L) + (m * 60_000L)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Set", fontWeight = FontWeight.Bold) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "RESET_KEEP" to "Keep Original",
                            "NOW" to "Start Now",
                            "PLUS_15" to "+15m",
                            "PLUS_60" to "+1h",
                            "PLUS_1D" to "+1 Day",
                            "PLUS_3D" to "+3 Days",
                            "PLUS_7D" to "+7 Days",
                            "PLUS_15D" to "+15 Days",
                            "PLUS_30D" to "+30 Days"
                        )
                    ) { (op, lbl) ->
                        AssistChip(
                            onClick = {
                                val now = System.currentTimeMillis()
                                scheduledMillis = when (op) {
                                    "RESET_KEEP" -> match.scheduledAtMillis.takeIf { it > 0L } ?: now
                                    "NOW" -> now
                                    "PLUS_15" -> scheduledMillis + 15 * 60_000L
                                    "PLUS_60" -> scheduledMillis + 60 * 60_000L
                                    "PLUS_1D" -> scheduledMillis + 86400_000L
                                    "PLUS_3D" -> scheduledMillis + 3 * 86400_000L
                                    "PLUS_7D" -> now + 7 * 86400_000L
                                    "PLUS_15D" -> now + 15 * 86400_000L
                                    "PLUS_30D" -> now + 30 * 86400_000L
                                    else -> scheduledMillis
                                }
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text("Event Banner Display Mode", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "AUTO" to "Auto",
                            "COMING_SOON" to "Coming Soon",
                            "COUNTDOWN" to "Countdown",
                            "LIVE" to "Live",
                            "ENDED" to "Ended"
                        )
                    ) { (modeKey, lbl) ->
                        FilterChip(
                            selected = eventBannerMode == modeKey,
                            onClick = { eventBannerMode = modeKey },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text(
                    text = if (countdownStartAtMillis > System.currentTimeMillis()) {
                        "Countdown Starts: ${AppStrings.formatDateTime(countdownStartAtMillis)}"
                    } else {
                        "Countdown Starts: Immediately"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = InfoBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = countdownDelayDaysText,
                        onValueChange = { countdownDelayDaysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Delay Days") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    FilledTonalButton(
                        onClick = {
                            val d = countdownDelayDaysText.toLongOrNull() ?: 0L
                            countdownStartAtMillis = if (d > 0L) System.currentTimeMillis() + (d * 86400_000L) else 0L
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Set Delay", fontWeight = FontWeight.Bold) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            0L to "Start Now",
                            7L to "+7 Days",
                            15L to "+15 Days",
                            30L to "+30 Days"
                        )
                    ) { (dVal, lbl) ->
                        AssistChip(
                            onClick = {
                                countdownDelayDaysText = dVal.toString()
                                countdownStartAtMillis = if (dVal > 0L) System.currentTimeMillis() + (dVal * 86400_000L) else 0L
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text("Match Duration (Minutes)", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(15L, 30L, 45L, 60L, 90L)) { dur ->
                        FilterChip(
                            selected = durationText.toLongOrNull() == dur,
                            onClick = { durationText = dur.toString() },
                            label = { Text("${dur}m") }
                        )
                    }
                }

                Text("Room ID & Pass Release", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "KEEP" to "Keep Current",
                            "IMMEDIATE" to "Release Now",
                            "AFTER_5" to "5m After Start",
                            "AFTER_10" to "10m After Start",
                            "BEFORE_5" to "5m Before Start"
                        )
                    ) { (key, lbl) ->
                        FilterChip(
                            selected = releaseMode == key,
                            onClick = { releaseMode = key },
                            label = { Text(lbl) }
                        )
                    }
                }

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (EN)") })
                OutlinedTextField(value = titleBn, onValueChange = { titleBn = it }, label = { Text("Title (BN)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = mapName,
                        onValueChange = { mapName = it },
                        label = { Text("Map") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Dur (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Fee ৳") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = killOrGoalText,
                        onValueChange = { killOrGoalText = it },
                        label = { Text(if (isEf) "Per Goal ৳" else "Per Kill ৳") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Prize Tiers (1st to 5th Place ৳)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(value = p1Text, onValueChange = { p1Text = it }, label = { Text("1st ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = p2Text, onValueChange = { p2Text = it }, label = { Text("2nd ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = p3Text, onValueChange = { p3Text = it }, label = { Text("3rd ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = p4Text, onValueChange = { p4Text = it }, label = { Text("4th ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = p5Text, onValueChange = { p5Text = it }, label = { Text("5th ৳") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Slots (≥${match.joinedCount})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                val tierSumNow = (p1Text.toDoubleOrNull() ?: 0.0) +
                    (p2Text.toDoubleOrNull() ?: 0.0) +
                    (p3Text.toDoubleOrNull() ?: 0.0) +
                    (p4Text.toDoubleOrNull() ?: 0.0) +
                    (p5Text.toDoubleOrNull() ?: 0.0)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = totalPrizeText,
                        onValueChange = { totalPrizeText = it },
                        label = { Text("Total Win Prize Pool ৳") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    AssistChip(
                        onClick = {
                            totalPrizeText = if (tierSumNow % 1.0 == 0.0) tierSumNow.toLong().toString() else tierSumNow.toString()
                        },
                        label = { Text("= Sum ৳${tierSumNow.toLong()}") }
                    )
                }

                if (!credsLoaded) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = expo.accentAmber)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = roomId,
                        onValueChange = { roomId = it },
                        label = { Text("Room ID") },
                        placeholder = { Text("Optional") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = roomPass,
                        onValueChange = { roomPass = it },
                        label = { Text("Password") },
                        placeholder = { Text("Optional") },
                        modifier = Modifier.weight(1f)
                    )
                }

                MatchImagePickerSection(
                    bannerUrl = bannerUrl,
                    fallbackBannerKey = selectedMode.bannerKey.ifBlank { selectedGame.bannerKey.ifBlank { "game_freefire" } },
                    fallbackUrl = selectedMode.bannerUrl.ifBlank { selectedGame.bannerUrl },
                    onPickImage = {
                        matchImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onUrlChange = { bannerUrl = it },
                    onClear = { bannerUrl = "" }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = (durationText.toLongOrNull() ?: match.durationMinutes).coerceIn(5L, 720L)
                    val maxP = (maxText.toLongOrNull() ?: match.maxPlayers).coerceAtLeast(maxOf(2L, match.joinedCount))

                    val p1 = p1Text.toDoubleOrNull() ?: 0.0
                    val p2 = p2Text.toDoubleOrNull() ?: 0.0
                    val p3 = p3Text.toDoubleOrNull() ?: 0.0
                    val p4 = p4Text.toDoubleOrNull() ?: 0.0
                    val p5 = p5Text.toDoubleOrNull() ?: 0.0
                    val tierSum = p1 + p2 + p3 + p4 + p5
                    val totalPrize = totalPrizeText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: tierSum

                    val breakdown = buildList {
                        if (p1 > 0.0) add(PrizeTier(1L, "1st Place", p1))
                        if (p2 > 0.0) add(PrizeTier(2L, "2nd Place", p2))
                        if (p3 > 0.0) add(PrizeTier(3L, "3rd Place", p3))
                        if (p4 > 0.0) add(PrizeTier(4L, "4th Place", p4))
                        if (p5 > 0.0) add(PrizeTier(5L, "5th Place", p5))
                    }.ifEmpty { listOf(PrizeTier(1L, "1st Place", totalPrize.takeIf { it > 0.0 } ?: match.prizePool)) }

                    onUpdate(
                        title.trim().ifBlank { match.title },
                        titleBn.trim().ifBlank { title.trim().ifBlank { match.title } },
                        selectedGame,
                        selectedMode,
                        mapName.trim().ifBlank { match.mapName },
                        selectedCategory,
                        scheduledMillis,
                        dur,
                        feeText.toDoubleOrNull() ?: match.entryFee,
                        killOrGoalText.toDoubleOrNull() ?: match.perKillReward,
                        totalPrize.takeIf { it > 0.0 } ?: match.prizePool,
                        maxP,
                        status,
                        releaseMode,
                        roomId.trim().takeIf { it.isNotBlank() },
                        roomPass.trim().takeIf { it.isNotBlank() },
                        breakdown,
                        eventBannerMode,
                        countdownStartAtMillis,
                        bannerUrl.trim()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep)
            ) { Text("Update Room", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MatchImagePickerSection(
    bannerUrl: String,
    fallbackBannerKey: String,
    fallbackUrl: String,
    onPickImage: () -> Unit,
    onUrlChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val expo = LocalExpoColors.current
    val previewUrl = bannerUrl.ifBlank { fallbackUrl }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = expo.inputBg,
        border = BorderStroke(1.dp, expo.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Match / Event Cover Image (Syncs across all devices)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = expo.accentAmber
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, expo.accentAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                CategoryThumbnailImage(
                    bannerUrl = previewUrl,
                    bannerKey = fallbackBannerKey,
                    contentDescription = "Match Cover Preview",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                Text(
                    text = if (bannerUrl.isNotBlank()) "Custom Match Image Active" else "Inherits Category / Game Image",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPickImage,
                    colors = ButtonDefaults.buttonColors(containerColor = expo.cardBorder, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("match_pick_image_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload Image", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                if (bannerUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("match_clear_image_button")
                    ) {
                        Icon(Icons.Filled.Clear, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (bannerUrl.startsWith("data:image", ignoreCase = true)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = expo.success.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, expo.success.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Cloud Image Uploaded (Syncs across all devices)",
                            color = expo.success,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onClear,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Remove", color = expo.danger)
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = bannerUrl,
                    onValueChange = onUrlChange,
                    label = { Text("Or Paste Image URL (https://...)") },
                    placeholder = { Text("https://example.com/match.jpg") },
                    singleLine = true,
                    trailingIcon = {
                        if (bannerUrl.isNotBlank()) {
                            IconButton(onClick = onClear) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear URL", tint = expo.mutedText)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SetMatchEventDialog(
    match: TournamentMatch,
    onDismiss: () -> Unit,
    onApply: (eventBannerMode: String, countdownStartAtMillis: Long, status: String, scheduledAtMillis: Long?) -> Unit
) {
    val expo = LocalExpoColors.current
    var status by remember(match.id) { mutableStateOf(match.status.ifBlank { "UPCOMING" }) }
    var eventBannerMode by remember(match.id) { mutableStateOf(match.eventBannerMode.ifBlank { "AUTO" }) }
    var countdownStartAtMillis by remember(match.id) { mutableLongStateOf(match.countdownStartAtMillis) }
    var scheduledMillis by remember(match.id) {
        mutableLongStateOf(if (match.scheduledAtMillis > 0L) match.scheduledAtMillis else System.currentTimeMillis() + 15 * 60_000L)
    }
    var scheduleChanged by remember(match.id) { mutableStateOf(false) }
    var countdownDaysText by remember(match.id) { mutableStateOf("15") }
    var schedDaysText by remember(match.id) { mutableStateOf("0") }
    var schedHoursText by remember(match.id) { mutableStateOf("0") }
    var schedMinsText by remember(match.id) { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "SET EVENT • ${match.matchNumber}",
                    color = expo.accentAmber,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Control Countdown, Status & Schedule", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Quick Event Presets", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "Coming Soon" to {
                                status = "UPCOMING"
                                eventBannerMode = "COMING_SOON"
                            },
                            "Countdown +15d" to {
                                status = "UPCOMING"
                                eventBannerMode = "COUNTDOWN"
                                val now = System.currentTimeMillis()
                                countdownStartAtMillis = now + 15L * 86400_000L
                                if (scheduledMillis <= now) {
                                    scheduledMillis = now + 16L * 86400_000L
                                    scheduleChanged = true
                                }
                            },
                            "Countdown Now" to {
                                status = "UPCOMING"
                                eventBannerMode = "COUNTDOWN"
                                countdownStartAtMillis = 0L
                            },
                            "Go Live" to {
                                status = "LIVE"
                                eventBannerMode = "LIVE"
                                countdownStartAtMillis = 0L
                            },
                            "End Match" to {
                                status = "COMPLETED"
                                eventBannerMode = "ENDED"
                            }
                        )
                    ) { (lbl, action) ->
                        AssistChip(
                            onClick = action,
                            label = { Text(lbl) }
                        )
                    }
                }

                Text("Match Status", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("UPCOMING", "LIVE", "COMPLETED", "CANCELLED")) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                if (st == "COMPLETED") eventBannerMode = "ENDED"
                            },
                            label = { Text(st) }
                        )
                    }
                }

                Text("Banner Event Mode", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "AUTO" to "Auto",
                            "COMING_SOON" to "Coming Soon",
                            "COUNTDOWN" to "Countdown",
                            "LIVE" to "Live",
                            "ENDED" to "Ended"
                        )
                    ) { (modeKey, lbl) ->
                        FilterChip(
                            selected = eventBannerMode == modeKey,
                            onClick = { eventBannerMode = modeKey },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text(
                    text = if (countdownStartAtMillis > System.currentTimeMillis()) {
                        "Countdown Begins: ${AppStrings.formatDateTime(countdownStartAtMillis)}"
                    } else {
                        "Countdown Begins: Immediately"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = InfoBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = countdownDaysText,
                        onValueChange = { countdownDaysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Start After (Days)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    FilledTonalButton(
                        onClick = {
                            val d = countdownDaysText.toLongOrNull() ?: 0L
                            countdownStartAtMillis = if (d > 0L) System.currentTimeMillis() + (d * 86400_000L) else 0L
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Apply Days", fontWeight = FontWeight.Bold) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0L to "Now", 7L to "+7d", 15L to "+15d", 30L to "+30d")) { (dVal, lbl) ->
                        AssistChip(
                            onClick = {
                                countdownDaysText = dVal.toString()
                                countdownStartAtMillis = if (dVal > 0L) System.currentTimeMillis() + (dVal * 86400_000L) else 0L
                            },
                            label = { Text(lbl) }
                        )
                    }
                }

                Text(
                    text = "Match Start Time: ${AppStrings.formatDateTime(scheduledMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.accentAmber,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = schedDaysText,
                        onValueChange = { schedDaysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Days") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = schedHoursText,
                        onValueChange = { schedHoursText = it.filter { c -> c.isDigit() } },
                        label = { Text("Hrs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = schedMinsText,
                        onValueChange = { schedMinsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Min") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    FilledTonalButton(
                        onClick = {
                            val d = schedDaysText.toLongOrNull() ?: 0L
                            val h = schedHoursText.toLongOrNull() ?: 0L
                            val m = schedMinsText.toLongOrNull() ?: 0L
                            scheduledMillis = System.currentTimeMillis() + (d * 86400_000L) + (h * 3600_000L) + (m * 60_000L)
                            scheduleChanged = true
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text("Set", fontWeight = FontWeight.Bold) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(1L to "+1d", 7L to "+7d", 15L to "+15d", 30L to "+30d")) { (dVal, lbl) ->
                        AssistChip(
                            onClick = {
                                scheduledMillis = System.currentTimeMillis() + (dVal * 86400_000L)
                                scheduleChanged = true
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        eventBannerMode,
                        countdownStartAtMillis,
                        status,
                        if (scheduleChanged) scheduledMillis else null
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                modifier = Modifier.testTag("admin_set_event_confirm_button")
            ) { Text("Save Event", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReleaseRoomDialog(
    match: TournamentMatch,
    loadCredentials: suspend () -> RoomSecrets?,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, String) -> Unit
) {
    val expo = LocalExpoColors.current
    var roomId by remember { mutableStateOf("") }
    var roomPass by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var releaseTiming by remember {
        mutableStateOf(
            when {
                match.roomReleased -> "IMMEDIATE"
                match.roomUnlockAtMillis >= match.scheduledAtMillis + 9 * 60_000L -> "AFTER_10"
                match.roomUnlockAtMillis > match.scheduledAtMillis -> "AFTER_5"
                else -> "IMMEDIATE"
            }
        )
    }

    LaunchedEffect(match.id) {
        isLoading = true
        val existing = loadCredentials()
        roomId = existing?.roomId?.takeIf { it.isNotBlank() && it != "TBD" } ?: "78451290"
        roomPass = existing?.roomPassword?.takeIf { it.isNotBlank() && it != "TBD" } ?: "EXPO26"
        if (existing != null) {
            releaseTiming = when {
                existing.released -> "IMMEDIATE"
                existing.unlockAtMillis >= match.scheduledAtMillis + 9 * 60_000L -> "AFTER_10"
                existing.unlockAtMillis > match.scheduledAtMillis -> "AFTER_5"
                else -> "IMMEDIATE"
            }
        }
        isLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Room Vault • ${match.matchNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Joined Players: ${match.joinedCount}/${match.maxPlayers} • ${match.gameName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = expo.accentAmber,
                    fontWeight = FontWeight.SemiBold
                )
                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = expo.accentAmber)
                }
                OutlinedTextField(
                    value = roomId,
                    onValueChange = { roomId = it },
                    label = { Text("Room ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roomPass,
                    onValueChange = { roomPass = it },
                    label = { Text("Room Password") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Release & Player Notification Timing:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            "IMMEDIATE" to "Release Now",
                            "AFTER_5" to "5m After Start",
                            "AFTER_10" to "10m After Start",
                            "BEFORE_5" to "5m Before Start"
                        )
                    ) { (key, label) ->
                        FilterChip(
                            selected = releaseTiming == key,
                            onClick = { releaseTiming = key },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    text = if (releaseTiming == "IMMEDIATE") {
                        "Releases Room ID & Password immediately and sends a push/in-app notification to all ${match.joinedCount} joined player(s)."
                    } else {
                        "Saves Room ID & Password and schedules automatic unlock & player notification ($releaseTiming)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = expo.mutedText
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading && roomId.isNotBlank() && roomPass.isNotBlank(),
                onClick = { onSave(roomId.trim(), roomPass.trim(), releaseTiming == "IMMEDIATE", releaseTiming) }
            ) {
                Text(if (releaseTiming == "IMMEDIATE") "Release & Notify" else "Save Schedule")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun EnterResultsDialog(
    match: TournamentMatch,
    participantsFlow: Flow<List<MatchParticipant>>,
    submissionsFlow: Flow<List<EFootballSubmission>>,
    onDismiss: () -> Unit,
    onPublish: (List<Triple<MatchParticipant, Long, Long>>) -> Unit
) {
    val expo = LocalExpoColors.current
    val participants by participantsFlow.collectAsState(initial = emptyList())
    val submissions by submissionsFlow.collectAsState(initial = emptyList())
    val submissionByUser = remember(submissions) { submissions.associateBy { it.userId } }

    val killsMap = remember(match.id) { mutableStateMapOf<String, String>() }
    val rankMap = remember(match.id) { mutableStateMapOf<String, String>() }
    val editedKillsKeys = remember(match.id) { mutableSetOf<String>() }
    val editedRankKeys = remember(match.id) { mutableSetOf<String>() }
    var previewImageUri by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(participants, submissions) {
        participants.forEachIndexed { idx, p ->
            val sub = submissionByUser[p.userId]
            val subKills = sub?.claimedKills ?: 0L
            val subRank = sub?.claimedRank ?: 0L
            if (p.userId !in editedKillsKeys) {
                val initialKills = when {
                    p.kills > 0L -> p.kills
                    subKills > 0L -> subKills
                    else -> 0L
                }
                killsMap[p.userId] = initialKills.toString()
            }
            if (p.userId !in editedRankKeys) {
                val initialRank = when {
                    p.position > 0L -> p.position
                    subRank > 0L -> subRank
                    else -> (idx + 1L)
                }
                rankMap[p.userId] = initialRank.toString()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Publish Results & Credit • ${match.matchNumber}", fontWeight = FontWeight.Bold)
                Text(
                    "Prize Pool: ${formatTk(match.prizePool)} • Per Kill: ${formatTk(match.perKillReward)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.accentAmber
                )
            }
        },
        text = {
            if (participants.isEmpty()) {
                Text("No joined participants in this match yet.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    participants.forEachIndexed { idx, p ->
                        val sub = submissionByUser[p.userId]
                        val currentRank = rankMap[p.userId]?.toLongOrNull() ?: (idx + 1L)
                        val currentKills = killsMap[p.userId]?.toLongOrNull() ?: 0L
                        val rankPrize = match.prizeBreakdown.firstOrNull { it.rank == currentRank }?.amount ?: 0.0
                        val killPrize = currentKills * match.perKillReward
                        val totalCredit = rankPrize + killPrize

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = expo.inputBg,
                            border = BorderStroke(1.dp, expo.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.inGameName} (@${p.username})", fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "UID / Game ID: ${p.inGameUid.ifBlank { "-" }}" +
                                                if (p.teamName.isNotBlank()) " • Team: ${p.teamName}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = expo.accentAmber,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (sub != null && sub.screenshotUri.isNotBlank()) {
                                        ProofScreenshotImage(
                                            uriString = sub.screenshotUri,
                                            contentDescription = "Player proof screenshot",
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { previewImageUri = sub.screenshotUri }
                                        )
                                    }
                                }

                                if (sub != null) {
                                    Text(
                                        text = "Submitted Proof: Rank #${if (sub.claimedRank > 0L) sub.claimedRank else "-"} • ${sub.claimedKills} Kills • ${sub.claimedScore}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InfoBlue
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = rankMap[p.userId] ?: "${idx + 1}",
                                        onValueChange = {
                                            editedRankKeys.add(p.userId)
                                            rankMap[p.userId] = it.filter { c -> c.isDigit() }
                                        },
                                        label = { Text("Rank") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    OutlinedTextField(
                                        value = killsMap[p.userId] ?: "0",
                                        onValueChange = {
                                            editedKillsKeys.add(p.userId)
                                            killsMap[p.userId] = it.filter { c -> c.isDigit() }
                                        },
                                        label = { Text("Kills") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }

                                Text(
                                    text = "Winning Credit: ${formatTk(totalCredit)}" +
                                        if (rankPrize > 0.0 || killPrize > 0.0) " (Rank ${formatTk(rankPrize)} + Kills ${formatTk(killPrize)})" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (totalCredit > 0.0) expo.success else expo.mutedText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = participants.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = expo.success, contentColor = Color.White),
                onClick = {
                    val scores = participants.map { p ->
                        Triple(
                            p,
                            killsMap[p.userId]?.toLongOrNull() ?: 0L,
                            rankMap[p.userId]?.toLongOrNull() ?: 99L
                        )
                    }
                    onPublish(scores)
                }
            ) { Text("Credit & Publish", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    previewImageUri?.let { imgUri ->
        ZoomableProofScreenshotDialog(
            uriString = imgUri,
            title = "${match.matchNumber} • Player Proof Screenshot",
            onDismiss = { previewImageUri = null }
        )
    }
}

@Composable
private fun ZoomableProofScreenshotDialog(
    uriString: String,
    title: String,
    onDismiss: () -> Unit
) {
    val expo = LocalExpoColors.current
    var scale by remember(uriString) { mutableFloatStateOf(1f) }
    var offset by remember(uriString) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(candidate: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = ((targetScale - 1f) * containerSize.width) / 2f
        val maxY = ((targetScale - 1f) * containerSize.height) / 2f
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = Color(0xF5070B14),
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pinch or double-tap to zoom (${String.format(Locale.US, "%.1fx", scale)})",
                            color = expo.accentAmber,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(
                        onClick = {
                            val next = (scale - 0.5f).coerceIn(1f, 5f)
                            scale = next
                            offset = clampOffset(offset, next)
                        }
                    ) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            val next = (scale + 0.75f).coerceIn(1f, 5f)
                            scale = next
                            offset = clampOffset(offset, next)
                        }
                    ) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = expo.accentAmber)
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset zoom", tint = Color.White)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("admin_proof_fullscreen_close_icon")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close screenshot", tint = Color.White)
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .clipToBounds()
                        .onSizeChanged { containerSize = it }
                        .pointerInput(uriString) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .pointerInput(uriString) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                val nextOffset = if (nextScale > 1f) {
                                    clampOffset(offset + pan, nextScale)
                                } else {
                                    Offset.Zero
                                }
                                scale = nextScale
                                offset = nextOffset
                            }
                        }
                ) {
                    ProofScreenshotImage(
                        uriString = uriString,
                        contentDescription = "Full-screen zoomable player proof screenshot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                        border = BorderStroke(1.dp, expo.accentAmber),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = if (scale > 1.2f) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                            contentDescription = null,
                            tint = expo.accentAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (scale > 1.2f) "Reset 1x" else "Zoom 2.5x",
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_proof_fullscreen_close_button")
                    ) {
                        Text("Close Screenshot", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminFinanceTab(
    activeRole: Role,
    deposits: List<DepositRequest>,
    withdrawals: List<WithdrawalRequest>,
    paymentMethods: List<PaymentMethod>,
    onReviewDeposit: (DepositRequest, Boolean, String) -> Unit,
    onReviewWithdrawal: (WithdrawalRequest, String, String) -> Unit,
    onSavePaymentMethod: (PaymentMethod) -> Unit
) {
    val expo = LocalExpoColors.current
    var selectedSubTab by remember { mutableStateOf("DEPOSITS") }
    var rejectDepositTarget by remember { mutableStateOf<DepositRequest?>(null) }
    var rejectWithdrawalTarget by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var editMethodTarget by remember { mutableStateOf<PaymentMethod?>(null) }

    val displayMethods = remember(paymentMethods) {
        paymentMethods.ifEmpty {
            listOf(
                PaymentMethod("bkash", "bKash", "SEND_MONEY", "01711-000111", supportsWithdraw = true, brandHex = "#E2136E"),
                PaymentMethod("nagad", "Nagad", "SEND_MONEY", "01811-222333", supportsWithdraw = true, brandHex = "#F7941D"),
                PaymentMethod("rocket", "Rocket", "SEND_MONEY", "01911-444555", supportsWithdraw = true, brandHex = "#8C3494"),
                PaymentMethod("upay", "Upay", "SEND_MONEY", "01611-666777", supportsWithdraw = true, brandHex = "#005DAA"),
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedSubTab == "DEPOSITS",
                    onClick = { selectedSubTab = "DEPOSITS" },
                    label = { Text("Deposits (${deposits.count { it.status == "PENDING" }})") }
                )
            }
            item {
                FilterChip(
                    selected = selectedSubTab == "WITHDRAWALS",
                    onClick = { selectedSubTab = "WITHDRAWALS" },
                    label = { Text("Withdrawals (${withdrawals.count { it.status == "PENDING" }})") }
                )
            }
            if (activeRole.has(RbacModule.PAYMENT_METHODS, RbacAction.VIEW)) {
                item {
                    FilterChip(
                        selected = selectedSubTab == "METHODS",
                        onClick = { selectedSubTab = "METHODS" },
                        label = { Text("Payment Numbers") }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedSubTab) {
                "DEPOSITS" -> {
                    items(deposits, key = { it.id }) { dep ->
                        ExpoCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${dep.username} • ${dep.methodName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(formatTk(dep.amount), color = expo.accentAmber, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                }
                                Text("Invoice: ${dep.invoiceNumber} • TrxID: ${dep.trxId.ifBlank { "GATEWAY" }} • From: ${dep.senderNumber.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                Text("Status: ${dep.status}", color = if (dep.status == "APPROVED") expo.success else expo.accentAmber, fontWeight = FontWeight.Bold)
                                if (dep.status == "PENDING" && activeRole.has(RbacModule.WALLETS, RbacAction.APPROVE)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onReviewDeposit(dep, true, "Verified by staff") },
                                            colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Approve", color = Color.White) }
                                        OutlinedButton(
                                            onClick = { rejectDepositTarget = dep },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject", color = expo.danger) }
                                    }
                                }
                            }
                        }
                    }
                }
                "WITHDRAWALS" -> {
                    items(withdrawals, key = { it.id }) { wd ->
                        ExpoCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${wd.username} • ${wd.methodName}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(formatTk(wd.amount), color = expo.success, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                }
                                Text("Pay To: ${wd.mobileNumber} • Status: ${wd.status}", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                if (wd.status in listOf("PENDING", "APPROVED") && activeRole.has(RbacModule.WITHDRAWALS, RbacAction.APPROVE)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onReviewWithdrawal(wd, "PAID", "Sent via ${wd.methodName}") },
                                            colors = ButtonDefaults.buttonColors(containerColor = expo.success),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Mark Paid", color = Color.White) }
                                        OutlinedButton(
                                            onClick = { rejectWithdrawalTarget = wd },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Reject & Refund", color = expo.danger) }
                                    }
                                }
                            }
                        }
                    }
                }
                "METHODS" -> {
                    items(displayMethods, key = { it.id }) { method ->
                        ExpoCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(method.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (method.flowType == "SEND_MONEY") expo.accentAmber.copy(alpha = 0.16f) else expo.success.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = if (method.flowType == "SEND_MONEY") "Send Money" else "Gateway",
                                                color = if (method.flowType == "SEND_MONEY") expo.accentAmber else expo.success,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text("Number: ${method.accountNumber}", color = expo.accentAmber, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Active: ${if (method.active) "Yes" else "No"} • Withdraw: ${if (method.supportsWithdraw) "Yes" else "No"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expo.mutedText
                                    )
                                }
                                if (activeRole.has(RbacModule.PAYMENT_METHODS, RbacAction.EDIT)) {
                                    OutlinedButton(onClick = { editMethodTarget = method }) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editMethodTarget?.let { target ->
        var accountNumber by remember(target.id) { mutableStateOf(target.accountNumber) }
        var flowType by remember(target.id) { mutableStateOf(target.flowType.ifBlank { "SEND_MONEY" }) }
        var instructions by remember(target.id) { mutableStateOf(target.instructions) }
        var instructionsBn by remember(target.id) { mutableStateOf(target.instructionsBn) }
        var active by remember(target.id) { mutableStateOf(target.active) }
        var supportsWithdraw by remember(target.id) { mutableStateOf(target.supportsWithdraw) }

        AlertDialog(
            onDismissRequest = { editMethodTarget = null },
            title = { Text("Edit ${target.name} Payment Setup", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Flow Mode", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = flowType == "SEND_MONEY",
                            onClick = { flowType = "SEND_MONEY" },
                            label = { Text("Send Money") }
                        )
                        FilterChip(
                            selected = flowType == "GATEWAY",
                            onClick = { flowType = "GATEWAY" },
                            label = { Text("Gateway") }
                        )
                    }
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it },
                        label = { Text("Merchant / Personal Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Instructions (EN)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = instructionsBn,
                        onValueChange = { instructionsBn = it },
                        label = { Text("Instructions (BN)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Active for Deposits")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Supports Withdrawals")
                        Switch(checked = supportsWithdraw, onCheckedChange = { supportsWithdraw = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = accountNumber.isNotBlank(),
                    onClick = {
                        val finalInstr = if (flowType == "GATEWAY" && !instructions.contains("[GATEWAY_MODE]")) {
                            "[GATEWAY_MODE] $instructions".trim()
                        } else if (flowType == "SEND_MONEY") {
                            instructions.replace("[GATEWAY_MODE]", "").trim()
                                .ifBlank { "Send Money to the number above, then enter your sender number and TrxID." }
                        } else instructions
                        onSavePaymentMethod(
                            target.copy(
                                accountNumber = accountNumber.trim(),
                                flowType = flowType,
                                instructions = finalInstr,
                                instructionsBn = instructionsBn.trim(),
                                active = active,
                                supportsWithdraw = supportsWithdraw
                            )
                        )
                        editMethodTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editMethodTarget = null }) { Text("Cancel") }
            }
        )
    }

    rejectDepositTarget?.let { dep ->
        AlertDialog(
            onDismissRequest = { rejectDepositTarget = null },
            title = { Text("Reject Deposit • ${dep.invoiceNumber}") },
            text = { Text("Are you sure you want to reject ${formatTk(dep.amount)} deposit from ${dep.username}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewDeposit(dep, false, "Invalid TrxID / Rejected by staff")
                        rejectDepositTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger)
                ) { Text("Reject Deposit", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { rejectDepositTarget = null }) { Text("Cancel") } }
        )
    }

    rejectWithdrawalTarget?.let { wd ->
        AlertDialog(
            onDismissRequest = { rejectWithdrawalTarget = null },
            title = { Text("Reject & Refund Withdrawal") },
            text = { Text("Are you sure you want to reject ${formatTk(wd.amount)} withdrawal to ${wd.mobileNumber}? The amount will be refunded to user's winning balance.") },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewWithdrawal(wd, "REJECTED", "Rejected & refunded by staff")
                        rejectWithdrawalTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger)
                ) { Text("Reject & Refund", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { rejectWithdrawalTarget = null }) { Text("Cancel") } }
        )
    }
}