package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AppVersionUtil
import com.example.core.AvatarStorage
import com.example.model.*
import com.example.ui.components.CategoryThumbnailImage
import com.example.ui.components.ExpoCard
import com.example.ui.components.ModeTagPill
import com.example.ui.components.drawableResForKey
import com.example.ui.components.formatTk
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.PurpleIndigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminPlayersTab(
    activeRole: Role,
    users: List<UserProfile>,
    wallets: Map<String, Wallet>,
    onToggleBan: (UserProfile, Boolean) -> Unit,
    onAdjustWallet: (UserProfile, Double, Double, String) -> Unit,
    onDeletePlayer: (UserProfile) -> Unit
) {
    val expo = LocalExpoColors.current
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // "ALL", "ACTIVE", "BANNED"
    var adjustTarget by remember { mutableStateOf<UserProfile?>(null) }
    var banConfirmTarget by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<UserProfile?>(null) }

    val activeCount = remember(users) { users.count { !it.banned } }
    val bannedCount = remember(users) { users.count { it.banned } }

    val filtered = remember(users, search, statusFilter) {
        val byStatus = when (statusFilter) {
            "ACTIVE" -> users.filter { !it.banned }
            "BANNED" -> users.filter { it.banned }
            else -> users
        }
        val sorted = byStatus.sortedWith(
            compareByDescending<UserProfile> { it.banned }
                .thenBy { it.username.lowercase() }
        )
        if (search.isBlank()) sorted
        else sorted.filter {
            it.username.contains(search, true) ||
                it.email.contains(search, true) ||
                it.mobile.contains(search, true) ||
                it.playerCode.contains(search, true) ||
                it.inGameName.contains(search, true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search users by name, email, ID, mobile") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == "ALL",
                    onClick = { statusFilter = "ALL" },
                    label = { Text("All (${users.size})", maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = statusFilter == "ACTIVE",
                    onClick = { statusFilter = "ACTIVE" },
                    label = { Text("Active ($activeCount)", maxLines = 1, softWrap = false) }
                )
                FilterChip(
                    selected = statusFilter == "BANNED",
                    onClick = { statusFilter = "BANNED" },
                    label = { Text("Banned ($bannedCount)", maxLines = 1, softWrap = false) }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No users found matching current filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = expo.mutedText,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        items(filtered, key = { it.userId }) { u ->
            val w = wallets[u.userId]
            val isProtectedAdmin = u.roleId == "super_admin" ||
                u.email.equals(com.example.data.SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${u.username.ifBlank { "Player" }} (${u.playerCode})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (u.banned) expo.danger.copy(alpha = 0.2f) else expo.success.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (u.banned) "BANNED" else "ACTIVE",
                                    color = if (u.banned) expo.danger else expo.success,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = u.roleName,
                                color = expo.accentAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = "${u.email} • ${u.mobile.ifBlank { "No mobile" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText
                    )
                    if (u.inGameName.isNotBlank() || u.inGameUid.isNotBlank()) {
                        Text(
                            text = "IGN: ${u.inGameName.ifBlank { "-" }} • UID: ${u.inGameUid.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText
                        )
                    }
                    Text(
                        text = "Matches: ${u.matchesPlayed} • Kills: ${u.totalKills} • Won: ${formatTk(u.totalWon)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = expo.mutedText
                    )
                    if (w != null) {
                        Text(
                            text = "Deposit: ${formatTk(w.depositBalance)} | Winning: ${formatTk(w.winningBalance)}",
                            color = InfoBlue,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeRole.has(RbacModule.PLAYERS, RbacAction.EDIT)) {
                            if (!isProtectedAdmin) {
                                OutlinedButton(
                                    onClick = { banConfirmTarget = Pair(u, !u.banned) },
                                    border = BorderStroke(
                                        1.dp,
                                        if (u.banned) expo.success.copy(alpha = 0.7f) else expo.danger.copy(alpha = 0.7f)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (u.banned) Icons.Filled.CheckCircle else Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = if (u.banned) expo.success else expo.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (u.banned) "Unban" else "Ban",
                                        color = if (u.banned) expo.success else expo.danger,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Button(
                                onClick = { adjustTarget = u },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("Adjust Wallet", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                        if (activeRole.id == "super_admin" && !isProtectedAdmin) {
                            OutlinedButton(
                                onClick = { deleteConfirmTarget = u },
                                border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.85f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = "Delete Player",
                                    tint = expo.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    banConfirmTarget?.let { (target, shouldBan) ->
        AlertDialog(
            onDismissRequest = { banConfirmTarget = null },
            icon = {
                Icon(
                    imageVector = if (shouldBan) Icons.Filled.Block else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (shouldBan) expo.danger else expo.success,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (shouldBan) "Ban Player?" else "Unban Player?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (shouldBan) {
                        "Are you sure you want to ban ${target.username} (${target.email})? They will be blocked from entering matches and withdrawing funds until unbanned."
                    } else {
                        "Are you sure you want to unban ${target.username} (${target.email}) and restore full access?"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleBan(target, shouldBan)
                        banConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (shouldBan) expo.danger else expo.success,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (shouldBan) "Yes, Ban" else "Yes, Unban", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { banConfirmTarget = null }) {
                    Text("No, Cancel")
                }
            }
        )
    }

    adjustTarget?.let { target ->
        var depDelta by remember { mutableStateOf("0") }
        var winDelta by remember { mutableStateOf("0") }
        var reason by remember { mutableStateOf("Bonus / Correction") }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("Adjust Wallet • ${target.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = depDelta, onValueChange = { depDelta = it }, label = { Text("Deposit Delta (+/- BDT)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = winDelta, onValueChange = { winDelta = it }, label = { Text("Winning Delta (+/- BDT)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAdjustWallet(target, depDelta.toDoubleOrNull() ?: 0.0, winDelta.toDoubleOrNull() ?: 0.0, reason)
                    adjustTarget = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text("Cancel") } }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = expo.danger,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Delete Player Account?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to permanently delete ${target.username} (${target.email}) from Expo Gamer? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlayer(target)
                        deleteConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger, contentColor = Color.White)
                ) {
                    Text("Yes, Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteConfirmTarget = null }) {
                    Text("No, Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminContentTab(
    activeRole: Role,
    games: List<Game>,
    modes: List<GameMode>,
    banners: List<Banner>,
    notices: List<Notice>,
    rules: List<GameRule>,
    tutorials: List<TutorialVideo>,
    settings: AppSettings,
    tickets: List<SupportTicket>,
    users: List<UserProfile> = emptyList(),
    adminNotifications: List<AppNotification> = emptyList(),
    onSaveGame: (String?, String, String, String, String, String, Boolean) -> Unit,
    onDeleteGame: (Game) -> Unit,
    onSaveMode: (String?, String, String, String, String, String, String, String, Boolean) -> Unit,
    onDeleteMode: (GameMode) -> Unit,
    onSaveBanner: (String?, String, String, String, String, String, String, String, Boolean) -> Unit,
    onDeleteBanner: (Banner) -> Unit,
    onSaveNotice: (String?, String, String, Boolean, String, String, Boolean) -> Unit,
    onDeleteNotice: (Notice) -> Unit,
    onSendNotification: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteNotification: (AppNotification) -> Unit = {},
    onSaveRule: (String?, String, String, String, String, String, String, Long, Boolean) -> Unit,
    onDeleteRule: (GameRule) -> Unit,
    onSaveTutorial: (String?, String, String, String, String, Long, Boolean) -> Unit,
    onDeleteTutorial: (TutorialVideo) -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onReplyTicket: (String, String, String) -> Unit
) {
    val expo = LocalExpoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sectionFilter by remember { mutableStateOf("ALL") }

    // Game form state
    var editingGameId by remember { mutableStateOf<String?>(null) }
    var gameName by remember { mutableStateOf("") }
    var gameNameBn by remember { mutableStateOf("") }
    var gameBannerKey by remember { mutableStateOf("banner_telegram") }
    var gameBannerUrl by remember { mutableStateOf("") }

    // Category / Mode form state
    var editingModeId by remember { mutableStateOf<String?>(null) }
    var selectedGameId by remember(games) { mutableStateOf(games.firstOrNull()?.id ?: "free_fire") }
    var modeName by remember { mutableStateOf("") }
    var modeNameBn by remember { mutableStateOf("") }
    var modeTag by remember { mutableStateOf("CUSTOM") }
    var modeType by remember { mutableStateOf("Solo Match") }
    var modeBannerKey by remember { mutableStateOf("game_freefire") }
    var modeBannerUrl by remember { mutableStateOf("") }

    val modeImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encodedUri = withContext(Dispatchers.IO) {
                    AvatarStorage.encodePickedBannerAsDataUri(context.applicationContext, uri)
                }
                if (encodedUri != null) {
                    modeBannerUrl = encodedUri
                } else {
                    android.widget.Toast.makeText(context, "Unable to process image. Try a smaller photo.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val gameImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encodedUri = withContext(Dispatchers.IO) {
                    AvatarStorage.encodePickedBannerAsDataUri(context.applicationContext, uri)
                }
                if (encodedUri != null) {
                    gameBannerUrl = encodedUri
                } else {
                    android.widget.Toast.makeText(context, "Unable to process image. Try a smaller photo.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Banner form state
    var editingBannerId by remember { mutableStateOf<String?>(null) }
    var bannerTitle by remember { mutableStateOf("") }
    var bannerTitleBn by remember { mutableStateOf("") }
    var bannerButtonText by remember { mutableStateOf("CLICK HERE") }
    var bannerButtonTextBn by remember { mutableStateOf("এখানে দেখুন") }
    var bannerUrl by remember { mutableStateOf("https://t.me/expogamerbd") }
    var bannerImageKey by remember { mutableStateOf("banner_telegram") }
    var bannerImageUrl by remember { mutableStateOf("") }

    val bannerImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encodedUri = withContext(Dispatchers.IO) {
                    AvatarStorage.encodePickedBannerAsDataUri(context.applicationContext, uri)
                }
                if (encodedUri != null) {
                    bannerImageUrl = encodedUri
                } else {
                    android.widget.Toast.makeText(context, "Unable to process image. Try a smaller photo.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Notice form state
    var editingNoticeId by remember { mutableStateOf<String?>(null) }
    var noticeTitleEn by remember { mutableStateOf("Notice") }
    var noticeTitleBn by remember { mutableStateOf("জরুরি নোটিশ") }
    var noticeEn by remember { mutableStateOf("") }
    var noticeBn by remember { mutableStateOf("") }
    var noticeActive by remember { mutableStateOf(true) }
    var noticeShowPopup by remember { mutableStateOf(false) }

    // Push / In-app notification composer state
    var notifTargetMode by remember { mutableStateOf("ALL") }
    var notifPlayerQuery by remember { mutableStateOf("") }
    var notifSelectedUser by remember { mutableStateOf<UserProfile?>(null) }
    var notifCategory by remember { mutableStateOf("ANNOUNCEMENT") }
    var notifTitleEn by remember { mutableStateOf("") }
    var notifTitleBn by remember { mutableStateOf("") }
    var notifBodyEn by remember { mutableStateOf("") }
    var notifBodyBn by remember { mutableStateOf("") }

    // Customer support contacts state
    var supportPhone by remember(settings) { mutableStateOf(settings.supportPhone) }
    var telegramUrl by remember(settings) { mutableStateOf(settings.telegramUrl) }
    var whatsappUrl by remember(settings) { mutableStateOf(settings.whatsappUrl) }
    var messengerUrl by remember(settings) { mutableStateOf(settings.messengerUrl) }

    // Rules form state
    var editingRuleId by remember { mutableStateOf<String?>(null) }
    var ruleModeId by remember(modes) { mutableStateOf(modes.firstOrNull()?.id ?: "general") }
    var ruleModeName by remember(modes) { mutableStateOf(modes.firstOrNull()?.name ?: "GENERAL RULES") }
    var ruleTitleEn by remember { mutableStateOf("") }
    var ruleTitleBn by remember { mutableStateOf("") }
    var ruleContentEn by remember { mutableStateOf("") }
    var ruleContentBn by remember { mutableStateOf("") }
    var ruleSortOrder by remember { mutableStateOf((rules.size + 1).toString()) }
    var ruleActive by remember { mutableStateOf(true) }

    // YouTube tutorials form state
    var editingTutorialId by remember { mutableStateOf<String?>(null) }
    var tutorialTitleEn by remember { mutableStateOf("") }
    var tutorialTitleBn by remember { mutableStateOf("") }
    var tutorialYoutubeUrl by remember { mutableStateOf("") }
    var tutorialCategory by remember { mutableStateOf("ADD_MONEY") }
    var tutorialSortOrder by remember { mutableStateOf((tutorials.size + 1).toString()) }
    var tutorialActive by remember { mutableStateOf(true) }

    // Confirmations & dialogs
    var ticketReplyTarget by remember { mutableStateOf<SupportTicket?>(null) }
    var deleteBannerTarget by remember { mutableStateOf<Banner?>(null) }
    var deleteNoticeTarget by remember { mutableStateOf<Notice?>(null) }
    var deleteNotifTarget by remember { mutableStateOf<AppNotification?>(null) }
    var deleteGameTarget by remember { mutableStateOf<Game?>(null) }
    var deleteModeTarget by remember { mutableStateOf<GameMode?>(null) }
    var deleteRuleTarget by remember { mutableStateOf<GameRule?>(null) }
    var deleteTutorialTarget by remember { mutableStateOf<TutorialVideo?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "ALL" to "All",
                        "NOTIF_PUSH" to "Notifications (${adminNotifications.size})",
                        "NOTICES" to "Notices & Popup (${notices.size})",
                        "BANNERS" to "Banners (${banners.size})",
                        "SUPPORT" to "Need Help Contacts",
                        "CATEGORIES" to "Categories & Games",
                        "RULES" to "Rules (${rules.size})",
                        "TUTORIALS" to "YouTube Videos (${tutorials.size})",
                        "TICKETS" to "Tickets (${tickets.size})"
                    )
                ) { (key, label) ->
                    FilterChip(
                        selected = sectionFilter == key,
                        onClick = { sectionFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_content_filter_$key")
                    )
                }
            }
        }

        // 1. BANNERS CRUD
        if ((sectionFilter == "ALL" || sectionFilter == "BANNERS") &&
            (activeRole.has(RbacModule.BANNERS, RbacAction.VIEW) || activeRole.has(RbacModule.BANNERS, RbacAction.CREATE) || activeRole.has(RbacModule.BANNERS, RbacAction.EDIT))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (editingBannerId != null) "Edit Home Banner" else "Home Banners (${banners.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            if (editingBannerId != null) {
                                TextButton(onClick = {
                                    editingBannerId = null
                                    bannerTitle = ""; bannerTitleBn = ""
                                    bannerButtonText = "CLICK HERE"; bannerButtonTextBn = "এখানে দেখুন"
                                    bannerUrl = "https://t.me/expogamerbd"; bannerImageUrl = ""
                                }) { Text("Cancel Edit") }
                            }
                        }

                        if (activeRole.has(RbacModule.BANNERS, RbacAction.CREATE) || activeRole.has(RbacModule.BANNERS, RbacAction.EDIT)) {
                            OutlinedTextField(
                                value = bannerTitle,
                                onValueChange = { bannerTitle = it },
                                label = { Text("Banner Text (EN)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bannerTitleBn,
                                onValueChange = { bannerTitleBn = it },
                                label = { Text("Banner Text (BN)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = bannerButtonText,
                                    onValueChange = { bannerButtonText = it },
                                    label = { Text("Button (EN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = bannerButtonTextBn,
                                    onValueChange = { bannerButtonTextBn = it },
                                    label = { Text("Button (BN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = bannerUrl,
                                onValueChange = { bannerUrl = it },
                                label = { Text("Button Action Link (URL)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Banner Background Artwork / Image", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(
                                    listOf(
                                        "banner_telegram" to "Telegram Art",
                                        "game_freefire" to "Free Fire",
                                        "game_pubg" to "PUBG",
                                        "game_efootball" to "eFootball"
                                    )
                                ) { (k, lbl) ->
                                    FilterChip(
                                        selected = bannerImageKey == k && bannerImageUrl.isBlank(),
                                        onClick = { bannerImageKey = k; bannerImageUrl = "" },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (bannerImageUrl.startsWith("data:image", ignoreCase = true)) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = expo.success.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, expo.success.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Cloud Image Ready (All Devices)",
                                                color = expo.success,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { bannerImageUrl = "" }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                                Text("Clear", color = expo.danger)
                                            }
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = bannerImageUrl,
                                        onValueChange = { bannerImageUrl = it },
                                        label = { Text("Image URL (https://...)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        bannerImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pick")
                                }
                            }
                            Button(
                                onClick = {
                                    if (bannerTitle.isNotBlank()) {
                                        onSaveBanner(
                                            editingBannerId,
                                            bannerTitle,
                                            bannerTitleBn.ifBlank { bannerTitle },
                                            bannerUrl,
                                            bannerImageKey,
                                            bannerImageUrl,
                                            bannerButtonText,
                                            bannerButtonTextBn,
                                            true
                                        )
                                        editingBannerId = null
                                        bannerTitle = ""; bannerTitleBn = ""
                                        bannerButtonText = "CLICK HERE"; bannerButtonTextBn = "এখানে দেখুন"
                                        bannerImageUrl = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (editingBannerId != null) "Update Banner" else "Add Banner", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (banners.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            banners.forEach { b ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp, 40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        ) {
                                            CategoryThumbnailImage(
                                                bannerUrl = b.imageUrl,
                                                bannerKey = b.imageKey,
                                                contentDescription = b.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(b.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "Btn: ${b.buttonText.ifBlank { "CLICK HERE" }} • ${b.actionUrl.ifBlank { "No link" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = expo.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (activeRole.has(RbacModule.BANNERS, RbacAction.EDIT)) {
                                            IconButton(
                                                onClick = {
                                                    editingBannerId = b.id
                                                    bannerTitle = b.title
                                                    bannerTitleBn = b.titleBn
                                                    bannerButtonText = b.buttonText.ifBlank { "CLICK HERE" }
                                                    bannerButtonTextBn = b.buttonTextBn.ifBlank { "এখানে দেখুন" }
                                                    bannerUrl = b.actionUrl
                                                    bannerImageKey = b.imageKey.ifBlank { "banner_telegram" }
                                                    bannerImageUrl = b.imageUrl
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.Edit, "Edit Banner", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (activeRole.has(RbacModule.BANNERS, RbacAction.DELETE)) {
                                            IconButton(
                                                onClick = { deleteBannerTarget = b },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Banner", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. NOTICES & HOME POPUP MODAL CRUD
        if ((sectionFilter == "ALL" || sectionFilter == "NOTICES") &&
            (activeRole.has(RbacModule.NOTICES, RbacAction.VIEW) || activeRole.has(RbacModule.NOTICES, RbacAction.CREATE) || activeRole.has(RbacModule.NOTICES, RbacAction.EDIT))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (editingNoticeId != null) "Edit Notice / Home Popup" else "Notices & Home Popup (${notices.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            if (editingNoticeId != null) {
                                TextButton(onClick = {
                                    editingNoticeId = null
                                    noticeTitleEn = "Notice"
                                    noticeTitleBn = "জরুরি নোটিশ"
                                    noticeEn = ""
                                    noticeBn = ""
                                    noticeActive = true
                                    noticeShowPopup = false
                                }) {
                                    Text("Cancel Edit")
                                }
                            }
                        }
                        if (activeRole.has(RbacModule.NOTICES, RbacAction.CREATE) || activeRole.has(RbacModule.NOTICES, RbacAction.EDIT)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = noticeTitleEn,
                                    onValueChange = { noticeTitleEn = it.take(80) },
                                    label = { Text("Popup Title (EN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = noticeTitleBn,
                                    onValueChange = { noticeTitleBn = it.take(100) },
                                    label = { Text("Popup Title (BN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = noticeEn,
                                onValueChange = { noticeEn = it.take(400) },
                                label = { Text("Notice Message (EN, max 400)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("admin_notice_en_input")
                            )
                            OutlinedTextField(
                                value = noticeBn,
                                onValueChange = { noticeBn = it.take(400) },
                                label = { Text("Notice Message (BN, max 400)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("admin_notice_bn_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Show as Home Popup Modal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text("Opens notice dialog when players open Home", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                }
                                Switch(
                                    checked = noticeShowPopup,
                                    onCheckedChange = { noticeShowPopup = it },
                                    modifier = Modifier.testTag("admin_notice_popup_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Active Notice", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Switch(checked = noticeActive, onCheckedChange = { noticeActive = it })
                            }
                            Button(
                                onClick = {
                                    if (noticeEn.isNotBlank() || noticeBn.isNotBlank()) {
                                        val enBody = noticeEn.ifBlank { noticeBn }
                                        val bnBody = noticeBn.ifBlank { noticeEn }
                                        onSaveNotice(
                                            editingNoticeId,
                                            enBody,
                                            bnBody,
                                            noticeActive,
                                            noticeTitleEn.ifBlank { "Notice" },
                                            noticeTitleBn.ifBlank { noticeTitleEn.ifBlank { "জরুরি নোটিশ" } },
                                            noticeShowPopup
                                        )
                                        editingNoticeId = null
                                        noticeTitleEn = "Notice"
                                        noticeTitleBn = "জরুরি নোটিশ"
                                        noticeEn = ""
                                        noticeBn = ""
                                        noticeActive = true
                                        noticeShowPopup = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_publish_notice_button")
                            ) {
                                Text(if (editingNoticeId != null) "Update Notice" else "Publish Notice", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (notices.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            notices.forEach { n ->
                                val isPopup = n.showPopup || n.priority >= 2L
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (isPopup) {
                                                    Surface(shape = RoundedCornerShape(4.dp), color = expo.accentAmber.copy(alpha = 0.2f)) {
                                                        Text(
                                                            "POPUP",
                                                            color = expo.accentAmber,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (!n.active) {
                                                    Surface(shape = RoundedCornerShape(4.dp), color = expo.danger.copy(alpha = 0.16f)) {
                                                        Text(
                                                            "INACTIVE",
                                                            color = expo.danger,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    n.titleEn.ifBlank { "Notice" },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = expo.accentAmber,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(n.textEn, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            if (n.textBn.isNotBlank() && n.textBn != n.textEn) {
                                                Text(n.textBn, style = MaterialTheme.typography.labelSmall, color = expo.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (activeRole.has(RbacModule.NOTICES, RbacAction.EDIT)) {
                                            IconButton(
                                                onClick = {
                                                    editingNoticeId = n.id
                                                    noticeTitleEn = n.titleEn.ifBlank { "Notice" }
                                                    noticeTitleBn = n.titleBn.ifBlank { "জরুরি নোটিশ" }
                                                    noticeEn = n.textEn
                                                    noticeBn = n.textBn
                                                    noticeActive = n.active
                                                    noticeShowPopup = n.showPopup || n.priority >= 2L
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.Edit, "Edit Notice", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (activeRole.has(RbacModule.NOTICES, RbacAction.DELETE)) {
                                            IconButton(
                                                onClick = { deleteNoticeTarget = n },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Notice", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2B. PUSH & IN-APP NOTIFICATIONS MANAGER
        if ((sectionFilter == "ALL" || sectionFilter == "NOTIF_PUSH") &&
            (activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.CREATE) ||
                activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.DELETE))
        ) {
            item {
                val filteredPlayers = remember(users, notifPlayerQuery) {
                    val q = notifPlayerQuery.trim()
                    if (q.isBlank()) users.take(8)
                    else users.filter {
                        it.username.contains(q, ignoreCase = true) ||
                            it.email.contains(q, ignoreCase = true) ||
                            it.id.contains(q, ignoreCase = true) ||
                            it.playerCode.contains(q, ignoreCase = true) ||
                            it.inGameUid.contains(q, ignoreCase = true)
                    }.take(8)
                }
                val nowMillis = System.currentTimeMillis()
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Player Notifications Manager (${adminNotifications.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = expo.accentAmber
                        )

                        if (activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.CREATE)) {
                            Text("Target Audience", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = notifTargetMode == "ALL",
                                    onClick = { notifTargetMode = "ALL"; notifSelectedUser = null },
                                    label = { Text("All Players (Broadcast)") }
                                )
                                FilterChip(
                                    selected = notifTargetMode == "PLAYER",
                                    onClick = { notifTargetMode = "PLAYER" },
                                    label = { Text("Specific Player") }
                                )
                            }

                            if (notifTargetMode == "PLAYER") {
                                OutlinedTextField(
                                    value = notifPlayerQuery,
                                    onValueChange = { notifPlayerQuery = it },
                                    label = { Text("Search Player (Name / Email / UID)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                notifSelectedUser?.let { sel ->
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
                                                "Selected: ${sel.username} (${sel.email.ifBlank { sel.id }})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = expo.success,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { notifSelectedUser = null }) { Text("Clear") }
                                        }
                                    }
                                }
                                if (filteredPlayers.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(filteredPlayers, key = { it.id }) { u ->
                                            FilterChip(
                                                selected = notifSelectedUser?.id == u.id,
                                                onClick = { notifSelectedUser = u },
                                                label = { Text(u.username.ifBlank { u.email.ifBlank { u.id.take(8) } }) }
                                            )
                                        }
                                    }
                                }
                            }

                            Text("Category", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("ANNOUNCEMENT", "PROMO", "REWARD", "PAYMENT", "MATCH_STARTING")) { cat ->
                                    FilterChip(
                                        selected = notifCategory == cat,
                                        onClick = { notifCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = notifTitleEn,
                                    onValueChange = { notifTitleEn = it.take(120) },
                                    label = { Text("Title (EN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("admin_notif_title_en")
                                )
                                OutlinedTextField(
                                    value = notifTitleBn,
                                    onValueChange = { notifTitleBn = it.take(160) },
                                    label = { Text("Title (BN)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("admin_notif_title_bn")
                                )
                            }
                            OutlinedTextField(
                                value = notifBodyEn,
                                onValueChange = { notifBodyEn = it.take(500) },
                                label = { Text("Message Body (EN)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("admin_notif_body_en")
                            )
                            OutlinedTextField(
                                value = notifBodyBn,
                                onValueChange = { notifBodyBn = it.take(500) },
                                label = { Text("Message Body (BN)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("admin_notif_body_bn")
                            )

                            val targetId = if (notifTargetMode == "ALL") "ALL" else (notifSelectedUser?.id ?: "")
                            val canSendNotif = (notifTitleEn.isNotBlank() || notifTitleBn.isNotBlank()) &&
                                (notifBodyEn.isNotBlank() || notifBodyBn.isNotBlank()) &&
                                targetId.isNotBlank()
                            Button(
                                onClick = {
                                    if (canSendNotif) {
                                        val tEn = notifTitleEn.ifBlank { notifTitleBn }
                                        val tBn = notifTitleBn.ifBlank { notifTitleEn }
                                        val bEn = notifBodyEn.ifBlank { notifBodyBn }
                                        val bBn = notifBodyBn.ifBlank { notifBodyEn }
                                        onSendNotification(targetId, notifCategory, tEn, tBn, bEn, bBn)
                                        notifTitleEn = ""
                                        notifTitleBn = ""
                                        notifBodyEn = ""
                                        notifBodyBn = ""
                                    }
                                },
                                enabled = canSendNotif,
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_send_notification_button")
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send Notification", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (adminNotifications.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            adminNotifications.take(40).forEach { itemNotif ->
                                val targetLabel = if (itemNotif.userId == "ALL") {
                                    "ALL PLAYERS"
                                } else {
                                    users.firstOrNull { it.id == itemNotif.userId }?.username?.ifBlank { itemNotif.userId.take(10) }
                                        ?: itemNotif.userId.take(12)
                                }
                                val tsMillis = itemNotif.createdAt?.toDate()?.time ?: 0L
                                val timeText = AppStrings.formatNotificationTimestamp(tsMillis, nowMillis, AppLang.EN)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Surface(shape = RoundedCornerShape(4.dp), color = InfoBlue.copy(alpha = 0.16f)) {
                                                    Text(
                                                        itemNotif.type,
                                                        color = InfoBlue,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    "To: $targetLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = expo.accentAmber,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(itemNotif.titleEn, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(itemNotif.bodyEn, style = MaterialTheme.typography.labelSmall, color = expo.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            if (timeText.isNotBlank()) {
                                                Text(timeText, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                            }
                                        }
                                        if (activeRole.has(RbacModule.NOTIFICATIONS, RbacAction.DELETE)) {
                                            IconButton(
                                                onClick = { deleteNotifTarget = itemNotif },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Notification", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. CONNECT NEED HELP / CUSTOMER SUPPORT CONTACTS CRUD
        if ((sectionFilter == "ALL" || sectionFilter == "SUPPORT") &&
            (activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT) || activeRole.has(RbacModule.SETTINGS, RbacAction.VIEW))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Need Help • Customer Support Contacts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = expo.accentAmber
                        )
                        Text(
                            "Add, update, or clear (delete) Support Number, Telegram, WhatsApp & Messenger shown in Need Help and Support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText
                        )

                        OutlinedTextField(
                            value = supportPhone,
                            onValueChange = { supportPhone = it },
                            label = { Text("Customer Support Phone Number") },
                            placeholder = { Text("+8801700000000") },
                            leadingIcon = { Icon(Icons.Filled.Phone, null, tint = expo.accentAmber) },
                            trailingIcon = {
                                if (supportPhone.isNotBlank()) {
                                    IconButton(onClick = { supportPhone = "" }) {
                                        Icon(Icons.Filled.DeleteOutline, "Remove Phone", tint = expo.danger)
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = telegramUrl,
                            onValueChange = { telegramUrl = it },
                            label = { Text("Telegram Link or @username") },
                            placeholder = { Text("https://t.me/expogamerbd") },
                            leadingIcon = { Icon(Icons.Filled.Send, null, tint = InfoBlue) },
                            trailingIcon = {
                                if (telegramUrl.isNotBlank()) {
                                    IconButton(onClick = { telegramUrl = "" }) {
                                        Icon(Icons.Filled.DeleteOutline, "Remove Telegram", tint = expo.danger)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = whatsappUrl,
                            onValueChange = { whatsappUrl = it },
                            label = { Text("WhatsApp Number or Link") },
                            placeholder = { Text("01700000000 or https://wa.me/88017...") },
                            leadingIcon = { Icon(Icons.Filled.Chat, null, tint = expo.success) },
                            trailingIcon = {
                                if (whatsappUrl.isNotBlank()) {
                                    IconButton(onClick = { whatsappUrl = "" }) {
                                        Icon(Icons.Filled.DeleteOutline, "Remove WhatsApp", tint = expo.danger)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = messengerUrl,
                            onValueChange = { messengerUrl = it },
                            label = { Text("Messenger Link (Optional)") },
                            placeholder = { Text("https://m.me/expogamerbd") },
                            leadingIcon = { Icon(Icons.Filled.Forum, null, tint = InfoBlue) },
                            trailingIcon = {
                                if (messengerUrl.isNotBlank()) {
                                    IconButton(onClick = { messengerUrl = "" }) {
                                        Icon(Icons.Filled.DeleteOutline, "Remove Messenger", tint = expo.danger)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT)) {
                            Button(
                                onClick = {
                                    onSaveSettings(
                                        settings.copy(
                                            supportPhone = supportPhone.trim(),
                                            telegramUrl = telegramUrl.trim(),
                                            whatsappUrl = whatsappUrl.trim(),
                                            messengerUrl = messengerUrl.trim()
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Support Contacts", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 4. GAMES & CATEGORIES (MODES) CRUD
        if ((sectionFilter == "ALL" || sectionFilter == "CATEGORIES") &&
            (activeRole.has(RbacModule.GAMES, RbacAction.VIEW) || activeRole.has(RbacModule.GAMES, RbacAction.CREATE) || activeRole.has(RbacModule.GAMES, RbacAction.EDIT))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (editingGameId != null) "Edit Game" else "Dynamic Games (${games.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            if (editingGameId != null) {
                                TextButton(onClick = {
                                    editingGameId = null
                                    gameName = ""
                                    gameNameBn = ""
                                    gameBannerKey = "banner_telegram"
                                    gameBannerUrl = ""
                                }) {
                                    Text("Cancel Edit")
                                }
                            }
                        }
                        if (activeRole.has(RbacModule.GAMES, RbacAction.CREATE) || activeRole.has(RbacModule.GAMES, RbacAction.EDIT)) {
                            OutlinedTextField(
                                value = gameName,
                                onValueChange = { gameName = it },
                                label = { Text("Game Title (e.g. FREE FIRE, PUBG MOBILE)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = gameNameBn,
                                onValueChange = { gameNameBn = it },
                                label = { Text("Bangla Title (e.g. ফ্রি ফায়ার)") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Game Thumbnail & Cover Section
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = expo.inputBg,
                                border = BorderStroke(1.dp, expo.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Game Thumbnail / Banner Image:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, expo.accentAmber),
                                            modifier = Modifier.size(72.dp, 52.dp)
                                        ) {
                                            CategoryThumbnailImage(
                                                bannerUrl = gameBannerUrl,
                                                bannerKey = gameBannerKey,
                                                contentDescription = "Game Preview",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                            Button(
                                                onClick = {
                                                    gameImagePicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = expo.cardBorder, contentColor = Color.White),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Icon(Icons.Filled.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Upload Game Image", style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (gameBannerUrl.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = { gameBannerUrl = "" },
                                                    modifier = Modifier.fillMaxWidth().height(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.Clear, null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Reset to Preset", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }

                                    if (gameBannerUrl.startsWith("data:image", ignoreCase = true)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = expo.success.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, expo.success.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Cloud Image Uploaded (Syncs across all devices)",
                                                    color = expo.success,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = { gameBannerUrl = "" }) {
                                                    Text("Remove", color = expo.danger)
                                                }
                                            }
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = gameBannerUrl,
                                            onValueChange = { gameBannerUrl = it },
                                            label = { Text("Or Paste Image URL (https://...)") },
                                            placeholder = { Text("https://example.com/game.jpg") },
                                            singleLine = true,
                                            trailingIcon = {
                                                if (gameBannerUrl.isNotBlank()) {
                                                    IconButton(onClick = { gameBannerUrl = "" }) {
                                                        Icon(Icons.Filled.Clear, "Clear", tint = expo.mutedText)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Text("Preset Game Covers:", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                    val gameKeyPresets = listOf(
                                        "game_freefire" to "Free Fire",
                                        "game_pubg" to "PUBG Mobile",
                                        "game_efootball" to "eFootball",
                                        "banner_telegram" to "Tournament",
                                        "ic_expo_gamer_logo" to "Expo Logo"
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(gameKeyPresets) { (k, name) ->
                                            FilterChip(
                                                selected = gameBannerKey == k && gameBannerUrl.isBlank(),
                                                onClick = { gameBannerKey = k; gameBannerUrl = "" },
                                                label = { Text(name) }
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (gameName.isNotBlank()) {
                                        onSaveGame(editingGameId, gameName, gameNameBn.ifBlank { gameName }, gameName, gameBannerKey, gameBannerUrl, true)
                                        editingGameId = null
                                        gameName = ""
                                        gameNameBn = ""
                                        gameBannerKey = "banner_telegram"
                                        gameBannerUrl = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (editingGameId != null) "Update Game" else "Save Game", fontWeight = FontWeight.Bold) }
                        }

                        if (games.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            games.forEach { g ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, expo.cardBorder),
                                            modifier = Modifier.size(52.dp, 38.dp)
                                        ) {
                                            CategoryThumbnailImage(
                                                bannerUrl = g.bannerUrl,
                                                bannerKey = g.bannerKey.ifBlank { "banner_telegram" },
                                                contentDescription = g.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(g.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                            Text(g.nameBn, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                        }
                                        if (activeRole.has(RbacModule.GAMES, RbacAction.EDIT)) {
                                            IconButton(onClick = {
                                                editingGameId = g.id
                                                gameName = g.name
                                                gameNameBn = g.nameBn
                                                gameBannerKey = g.bannerKey.ifBlank { "banner_telegram" }
                                                gameBannerUrl = g.bannerUrl
                                            }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Filled.Edit, "Edit Game", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (activeRole.has(RbacModule.GAMES, RbacAction.DELETE)) {
                                            IconButton(onClick = { deleteGameTarget = g }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Game", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (editingModeId != null) "Edit Category / Mode" else "Match Categories & Modes (${modes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            if (editingModeId != null) {
                                TextButton(onClick = {
                                    editingModeId = null
                                    modeName = ""
                                    modeNameBn = ""
                                    modeTag = "BR"
                                    modeType = "Solo Match"
                                    modeBannerKey = "game_freefire"
                                    modeBannerUrl = ""
                                }) {
                                    Text("Cancel Edit")
                                }
                            }
                        }
                        Text("Select Game for Category:", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(games) { g ->
                                FilterChip(selected = selectedGameId == g.id, onClick = { selectedGameId = g.id }, label = { Text(g.name) })
                            }
                        }
                        if (activeRole.has(RbacModule.GAMES, RbacAction.CREATE) || activeRole.has(RbacModule.GAMES, RbacAction.EDIT)) {
                            Text("Quick Category Presets (Tap to fill):", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            val presets = listOf(
                                Triple("BR DUO MATCH", "বিআর ডুও ম্যাচ", "BR") to "Duo Match",
                                Triple("BR SOLO MATCH", "বিআর সোলো ম্যাচ", "BR") to "Solo Match",
                                Triple("CS 1V1...2V2", "সিএস ১ভ১...২ভ২", "CS") to "Duo Match",
                                Triple("EXPO SPECIAL MODE", "এক টাকার স্পেশাল ম্যাচ", "SPECIAL MODE") to "Solo Match",
                                Triple("FREE MATCH", "ফ্রি ম্যাচ গিভঅ্যাওয়ে", "FREE") to "Solo Match",
                                Triple("SQUAD SURVIVAL", "স্কোয়াড ম্যাচ", "SQUAD") to "Squad",
                                Triple("CUSTOM TOURNAMENT", "কাস্টম টুর্নামেন্ট", "CUSTOM") to "Custom",
                                Triple("SOLO VS SOLO", "সোলো বনাম সোলো", "1V1") to "Solo vs Solo",
                                Triple("DUO VS DUO", "ডুও বনাম ডুও", "2V2") to "Duo vs Duo",
                                Triple("TOURNAMENT CUP", "টুর্নামেন্ট", "CUP") to "Tournament"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(presets) { (meta, defType) ->
                                    AssistChip(
                                        onClick = {
                                            modeName = meta.first
                                            modeNameBn = meta.second
                                            modeTag = meta.third
                                            modeType = defType
                                            modeBannerKey = when {
                                                selectedGameId.contains("pubg", true) -> "game_pubg"
                                                selectedGameId.contains("efootball", true) -> "game_efootball"
                                                else -> "game_freefire"
                                            }
                                        },
                                        label = { Text(meta.first) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = modeName,
                                onValueChange = { modeName = it },
                                label = { Text("Category / Mode Name (EN) (e.g. BR DUO MATCH)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = modeNameBn,
                                onValueChange = { modeNameBn = it },
                                label = { Text("Category / Mode Name (BN) (e.g. বিআর ডুও ম্যাচ)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = modeTag,
                                    onValueChange = { modeTag = it },
                                    label = { Text("Tag Pill (e.g. BR, CS, FREE)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = modeType,
                                    onValueChange = { modeType = it },
                                    label = { Text("Match Type (Solo, Duo, Squad)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }

                            // Category Thumbnail / Image Upload & Live Preview Section
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = expo.inputBg,
                                border = BorderStroke(1.dp, expo.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Category Thumbnail / Image:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                                        ModeTagPill(tag = modeTag.ifBlank { "TAG" })
                                    }

                                    // Live 4:3 Aspect Ratio Card Preview (Matches Home Screen)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, expo.accentAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    ) {
                                        CategoryThumbnailImage(
                                            bannerUrl = modeBannerUrl,
                                            bannerKey = modeBannerKey,
                                            contentDescription = "Category Thumbnail Preview",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                                    )
                                                )
                                        )
                                        ModeTagPill(
                                            tag = modeTag.ifBlank { "BR" },
                                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                                        )
                                        Column(
                                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                        ) {
                                            Text(
                                                text = modeName.ifBlank { "Category Name Preview" },
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = if (modeBannerUrl.isNotBlank()) "Custom Image Loaded" else "Preset Cover: $modeBannerKey",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = expo.accentAmber
                                            )
                                        }
                                    }

                                    // Upload & Clear Buttons
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = {
                                                modeImagePicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = expo.cardBorder, contentColor = Color.White),
                                            modifier = Modifier.weight(1f).height(38.dp)
                                        ) {
                                            Icon(Icons.Filled.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Upload Image", style = MaterialTheme.typography.labelMedium)
                                        }
                                        if (modeBannerUrl.isNotBlank()) {
                                            OutlinedButton(
                                                onClick = { modeBannerUrl = "" },
                                                modifier = Modifier.height(38.dp)
                                            ) {
                                                Icon(Icons.Filled.Clear, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reset", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }

                                    if (modeBannerUrl.startsWith("data:image", ignoreCase = true)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = expo.success.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, expo.success.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "Cloud Image Uploaded (Syncs across all devices)",
                                                    color = expo.success,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = { modeBannerUrl = "" }) {
                                                    Text("Remove", color = expo.danger)
                                                }
                                            }
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = modeBannerUrl,
                                            onValueChange = { modeBannerUrl = it },
                                            label = { Text("Or Paste Image URL (https://...)") },
                                            placeholder = { Text("https://example.com/category.jpg") },
                                            singleLine = true,
                                            trailingIcon = {
                                                if (modeBannerUrl.isNotBlank()) {
                                                    IconButton(onClick = { modeBannerUrl = "" }) {
                                                        Icon(Icons.Filled.Clear, "Clear", tint = expo.mutedText)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Text("Preset Artwork Covers:", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                    val modeKeyPresets = listOf(
                                        "game_freefire" to "Free Fire BR",
                                        "game_pubg" to "PUBG / BGMI",
                                        "game_efootball" to "eFootball",
                                        "banner_telegram" to "Tournament",
                                        "ic_expo_gamer_logo" to "Expo Crest"
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(modeKeyPresets) { (k, label) ->
                                            FilterChip(
                                                selected = modeBannerKey == k && modeBannerUrl.isBlank(),
                                                onClick = { modeBannerKey = k; modeBannerUrl = "" },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (modeName.isNotBlank()) {
                                        onSaveMode(
                                            editingModeId,
                                            selectedGameId,
                                            modeName,
                                            modeNameBn.ifBlank { modeName },
                                            modeTag,
                                            modeType,
                                            modeBannerKey,
                                            modeBannerUrl,
                                            true
                                        )
                                        editingModeId = null
                                        modeName = ""
                                        modeNameBn = ""
                                        modeTag = "BR"
                                        modeType = "Solo Match"
                                        modeBannerKey = "game_freefire"
                                        modeBannerUrl = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (editingModeId != null) "Update Category" else "Add Category Under Game", fontWeight = FontWeight.Bold) }
                        }

                        val gameModes = modes.filter { it.gameId == selectedGameId }
                        if (gameModes.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            Text("Categories Under Selected Game (${gameModes.size}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            gameModes.forEach { m ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // 60x45dp thumbnail preview with rounded corners and tag pill
                                        Box(
                                            modifier = Modifier
                                                .size(60.dp, 45.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, expo.cardBorder, RoundedCornerShape(8.dp))
                                        ) {
                                            CategoryThumbnailImage(
                                                bannerUrl = m.bannerUrl,
                                                bannerKey = m.bannerKey.ifBlank { "game_freefire" },
                                                contentDescription = m.name,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            ModeTagPill(
                                                tag = m.tag,
                                                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                            Text("${m.nameBn} • ${m.defaultType}", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                            if (m.bannerUrl.isNotBlank()) {
                                                Text("Custom Image Active", style = MaterialTheme.typography.labelSmall, color = expo.accentAmber)
                                            }
                                        }
                                        if (activeRole.has(RbacModule.GAMES, RbacAction.EDIT)) {
                                            IconButton(onClick = {
                                                editingModeId = m.id
                                                selectedGameId = m.gameId
                                                modeName = m.name
                                                modeNameBn = m.nameBn
                                                modeTag = m.tag
                                                modeType = m.defaultType
                                                modeBannerKey = m.bannerKey.ifBlank { "game_freefire" }
                                                modeBannerUrl = m.bannerUrl
                                            }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Filled.Edit, "Edit Category", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (activeRole.has(RbacModule.GAMES, RbacAction.DELETE)) {
                                            IconButton(onClick = { deleteModeTarget = m }, modifier = Modifier.size(34.dp)) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Category", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. TOURNAMENT & PLAYER RULES CRUD
        if ((sectionFilter == "ALL" || sectionFilter == "RULES") &&
            (activeRole.has(RbacModule.RULES, RbacAction.VIEW) ||
                activeRole.has(RbacModule.RULES, RbacAction.EDIT) ||
                activeRole.has(RbacModule.GAMES, RbacAction.EDIT))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Gavel, null, tint = expo.accentAmber, modifier = Modifier.size(20.dp))
                                Text(
                                    text = if (editingRuleId != null) "Edit Match Rules" else "Player Rules & Policies (${rules.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = expo.accentAmber
                                )
                            }
                            if (editingRuleId != null) {
                                TextButton(onClick = {
                                    editingRuleId = null
                                    ruleTitleEn = ""
                                    ruleTitleBn = ""
                                    ruleContentEn = ""
                                    ruleContentBn = ""
                                    ruleSortOrder = (rules.size + 1).toString()
                                    ruleActive = true
                                }) { Text("Cancel Edit") }
                            }
                        }

                        if (activeRole.has(RbacModule.RULES, RbacAction.CREATE) ||
                            activeRole.has(RbacModule.RULES, RbacAction.EDIT) ||
                            activeRole.has(RbacModule.GAMES, RbacAction.EDIT)
                        ) {
                            Text("Select Category / Mode for Rules:", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            val ruleCategoryOptions = remember(modes) {
                                buildList {
                                    add("general" to "GENERAL RULES")
                                    add("wallet_fair_play" to "WALLET & FAIR PLAY")
                                    modes.forEach { m -> add(m.id to m.name.uppercase()) }
                                }.distinctBy { it.second }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ruleCategoryOptions) { (mId, mName) ->
                                    FilterChip(
                                        selected = ruleModeName.equals(mName, ignoreCase = true),
                                        onClick = {
                                            ruleModeId = mId
                                            ruleModeName = mName
                                        },
                                        label = { Text(mName) }
                                    )
                                }
                            }

                            Text("Quick Rule Templates (Tap to fill):", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            val rulePresets = listOf(
                                Triple("Anti-Hack & Fair Play", "হ্যাক ও ফেয়ার প্লে নিয়ম", "1. No emulators, GFX tools, or third-party scripts.\n2. Teaming with opponents results in permanent ban without refund.\n3. Screen recording is mandatory for dispute appeals.\n4. Always join using your registered in-game UID."),
                                Triple("Room ID & Entry Timing", "রুম আইডি ও জয়েনিং নিয়ম", "1. Room ID & Password unlock 5 minutes prior to match start.\n2. Do not share Room ID & Password with outsiders.\n3. Join your exact assigned slot; wrong slot players may be kicked.\n4. Match starts on time — no rematch for late entry."),
                                Triple("Screenshot & Prize Claim", "স্ক্রিনশট ও পুরস্কার নিয়ম", "1. Take a full scoreboard screenshot immediately after match end.\n2. Submit your kills, rank, and proof inside Match Detail.\n3. Fake or edited screenshots lead to wallet freeze.\n4. Winning rewards are credited within 30 minutes of verification.")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(rulePresets) { (tEn, tBn, bodyEn) ->
                                    AssistChip(
                                        onClick = {
                                            if (ruleTitleEn.isBlank()) ruleTitleEn = tEn
                                            if (ruleTitleBn.isBlank()) ruleTitleBn = tBn
                                            ruleContentEn = if (ruleContentEn.isBlank()) bodyEn else "$ruleContentEn\n$bodyEn"
                                        },
                                        label = { Text(tEn) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = ruleModeName,
                                onValueChange = { ruleModeName = it.uppercase() },
                                label = { Text("Category Tab Label (e.g. BR DUO MATCH, GENERAL RULES)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = ruleTitleEn,
                                onValueChange = { ruleTitleEn = it },
                                label = { Text("Rule Heading (EN)") },
                                placeholder = { Text("e.g. BR Duo Classic Match Rules") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = ruleTitleBn,
                                onValueChange = { ruleTitleBn = it },
                                label = { Text("Rule Heading (BN)") },
                                placeholder = { Text("যেমন: বিআর ডুও ম্যাচের নিয়মাবলী") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Rules List (EN) — one rule per line", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                TextButton(
                                    onClick = {
                                        val nextNum = ruleContentEn.lines().count { it.isNotBlank() } + 1
                                        val prefix = if (ruleContentEn.isBlank()) "" else "\n"
                                        ruleContentEn = "$ruleContentEn$prefix$nextNum. "
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Rule Line")
                                }
                            }
                            OutlinedTextField(
                                value = ruleContentEn,
                                onValueChange = { ruleContentEn = it },
                                label = { Text("Rules Content (EN)") },
                                placeholder = { Text("1. No vehicles allowed.\n2. Snipers are banned.\n3. Room ID unlocks 5 min before match.") },
                                minLines = 4,
                                maxLines = 12,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Rules List (BN) — প্রতি লাইনে একটি নিয়ম", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                TextButton(
                                    onClick = {
                                        val nextNum = ruleContentBn.lines().count { it.isNotBlank() } + 1
                                        val prefix = if (ruleContentBn.isBlank()) "" else "\n"
                                        ruleContentBn = "$ruleContentBn$prefix$nextNum. "
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add BN Line")
                                }
                            }
                            OutlinedTextField(
                                value = ruleContentBn,
                                onValueChange = { ruleContentBn = it },
                                label = { Text("Rules Content (BN)") },
                                placeholder = { Text("১. কোনো গাড়ি চালানো যাবে না।\n২. স্নাইপার গান নিষিদ্ধ।") },
                                minLines = 4,
                                maxLines = 12,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = ruleSortOrder,
                                    onValueChange = { ruleSortOrder = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Sort Order") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Visible", style = MaterialTheme.typography.labelMedium)
                                    Switch(checked = ruleActive, onCheckedChange = { ruleActive = it })
                                }
                            }

                            Button(
                                onClick = {
                                    if (ruleModeName.isNotBlank() && ruleTitleEn.isNotBlank() && ruleContentEn.isNotBlank()) {
                                        onSaveRule(
                                            editingRuleId,
                                            ruleModeId.ifBlank { "general" },
                                            ruleModeName.trim().uppercase(),
                                            ruleTitleEn.trim(),
                                            ruleTitleBn.ifBlank { ruleTitleEn.trim() },
                                            ruleContentEn.trim(),
                                            ruleContentBn.ifBlank { ruleContentEn.trim() },
                                            ruleSortOrder.toLongOrNull() ?: (rules.size + 1L),
                                            ruleActive
                                        )
                                        editingRuleId = null
                                        ruleTitleEn = ""
                                        ruleTitleBn = ""
                                        ruleContentEn = ""
                                        ruleContentBn = ""
                                        ruleSortOrder = (rules.size + 1).toString()
                                        ruleActive = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (editingRuleId != null) "Update Rule Set" else "Add Rules for Players", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (rules.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            Text("Published Rules (${rules.size}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            rules.forEach { rule ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = expo.accentAmber.copy(alpha = 0.18f)
                                                ) {
                                                    Text(
                                                        text = rule.modeName.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = expo.accentAmber,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                if (!rule.active) {
                                                    Text("HIDDEN", style = MaterialTheme.typography.labelSmall, color = expo.danger, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Row {
                                                if (activeRole.has(RbacModule.RULES, RbacAction.EDIT) || activeRole.has(RbacModule.GAMES, RbacAction.EDIT)) {
                                                    IconButton(onClick = {
                                                        editingRuleId = rule.id
                                                        ruleModeId = rule.modeId.ifBlank { "general" }
                                                        ruleModeName = rule.modeName.ifBlank { "GENERAL RULES" }
                                                        ruleTitleEn = rule.titleEn
                                                        ruleTitleBn = rule.titleBn
                                                        ruleContentEn = rule.contentEn
                                                        ruleContentBn = rule.contentBn
                                                        ruleSortOrder = rule.sortOrder.toString()
                                                        ruleActive = rule.active
                                                    }, modifier = Modifier.size(34.dp)) {
                                                        Icon(Icons.Filled.Edit, "Edit Rule", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                if (activeRole.has(RbacModule.RULES, RbacAction.DELETE) || activeRole.has(RbacModule.GAMES, RbacAction.DELETE)) {
                                                    IconButton(onClick = { deleteRuleTarget = rule }, modifier = Modifier.size(34.dp)) {
                                                        Icon(Icons.Filled.DeleteForever, "Delete Rule", tint = expo.danger, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Text(rule.titleEn, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            rule.contentEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = expo.mutedText,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. YOUTUBE TUTORIAL VIDEOS CRUD (How to Add Money, Collect Room ID, Join Match, etc.)
        if ((sectionFilter == "ALL" || sectionFilter == "TUTORIALS") &&
            (activeRole.has(RbacModule.SETTINGS, RbacAction.VIEW) ||
                activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT) ||
                activeRole.has(RbacModule.BANNERS, RbacAction.EDIT))
        ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.PlayCircle, null, tint = expo.danger, modifier = Modifier.size(22.dp))
                                Text(
                                    text = if (editingTutorialId != null) "Edit YouTube Tutorial" else "YouTube How-To Videos (${tutorials.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = expo.accentAmber
                                )
                            }
                            if (editingTutorialId != null) {
                                TextButton(onClick = {
                                    editingTutorialId = null
                                    tutorialTitleEn = ""
                                    tutorialTitleBn = ""
                                    tutorialYoutubeUrl = ""
                                    tutorialCategory = "ADD_MONEY"
                                    tutorialSortOrder = (tutorials.size + 1).toString()
                                    tutorialActive = true
                                }) { Text("Cancel Edit") }
                            }
                        }

                        if (activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT) || activeRole.has(RbacModule.BANNERS, RbacAction.EDIT)) {
                            Text("Quick Tutorial Presets (Tap to fill):", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            val tutPresets = listOf(
                                Triple("How to Add Money?", "কিভাবে টাকা অ্যাড করবেন?", "ADD_MONEY"),
                                Triple("How to Collect Room ID?", "কিভাবে রুম আইডি সংগ্রহ করবেন?", "ROOM_ID"),
                                Triple("How to Join a Match?", "কিভাবে ম্যাচে জয়েন করবেন?", "JOIN_MATCH"),
                                Triple("How to Withdraw Money?", "কিভাবে টাকা উত্তোলন করবেন?", "WITHDRAW"),
                                Triple("How to Submit Score Proof?", "কিভাবে স্কোর ও স্ক্রিনশট প্রুফ পাঠাবেন?", "PROOF")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(tutPresets) { (tEn, tBn, cat) ->
                                    FilterChip(
                                        selected = tutorialCategory == cat && tutorialTitleEn == tEn,
                                        onClick = {
                                            tutorialTitleEn = tEn
                                            tutorialTitleBn = tBn
                                            tutorialCategory = cat
                                        },
                                        label = { Text(tEn) }
                                    )
                                }
                            }

                            val catChoices = listOf("ADD_MONEY", "ROOM_ID", "JOIN_MATCH", "WITHDRAW", "PROOF", "GENERAL")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(catChoices) { cat ->
                                    FilterChip(
                                        selected = tutorialCategory == cat,
                                        onClick = { tutorialCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = tutorialTitleEn,
                                onValueChange = { tutorialTitleEn = it },
                                label = { Text("Tutorial Title (EN) (e.g. How to Add Money?)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = tutorialTitleBn,
                                onValueChange = { tutorialTitleBn = it },
                                label = { Text("Tutorial Title (BN) (যেমন: কিভাবে টাকা অ্যাড করবেন?)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = tutorialYoutubeUrl,
                                onValueChange = { tutorialYoutubeUrl = it },
                                label = { Text("YouTube Video URL") },
                                placeholder = { Text("https://www.youtube.com/watch?v=... or https://youtu.be/...") },
                                singleLine = true,
                                trailingIcon = {
                                    if (tutorialYoutubeUrl.isNotBlank()) {
                                        IconButton(onClick = { openExternalUrl(context, tutorialYoutubeUrl.trim()) }) {
                                            Icon(Icons.Filled.OpenInNew, "Test YouTube Link", tint = expo.accentAmber)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = tutorialSortOrder,
                                    onValueChange = { tutorialSortOrder = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Sort Order") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Active", style = MaterialTheme.typography.labelMedium)
                                    Switch(checked = tutorialActive, onCheckedChange = { tutorialActive = it })
                                }
                            }

                            Button(
                                onClick = {
                                    if (tutorialTitleEn.isNotBlank() && tutorialYoutubeUrl.isNotBlank()) {
                                        onSaveTutorial(
                                            editingTutorialId,
                                            tutorialTitleEn.trim(),
                                            tutorialTitleBn.ifBlank { tutorialTitleEn.trim() },
                                            tutorialYoutubeUrl.trim(),
                                            tutorialCategory.ifBlank { "GENERAL" },
                                            tutorialSortOrder.toLongOrNull() ?: (tutorials.size + 1L),
                                            tutorialActive
                                        )
                                        editingTutorialId = null
                                        tutorialTitleEn = ""
                                        tutorialTitleBn = ""
                                        tutorialYoutubeUrl = ""
                                        tutorialSortOrder = (tutorials.size + 1).toString()
                                        tutorialActive = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (editingTutorialId != null) "Update YouTube Link" else "Add YouTube Tutorial", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (tutorials.isNotEmpty()) {
                            HorizontalDivider(color = expo.cardBorder)
                            Text("All YouTube Tutorials (${tutorials.size}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            tutorials.forEach { tut ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = expo.inputBg,
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayCircle, null, tint = expo.danger, modifier = Modifier.size(28.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tut.titleEn, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                            Text("${tut.titleBn} • ${tut.category}", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                            Text(
                                                tut.youtubeUrl,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InfoBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { openExternalUrl(context, tut.youtubeUrl) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, "Open YouTube", tint = expo.mutedText, modifier = Modifier.size(16.dp))
                                        }
                                        if (activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT) || activeRole.has(RbacModule.BANNERS, RbacAction.EDIT)) {
                                            IconButton(
                                                onClick = {
                                                    editingTutorialId = tut.id
                                                    tutorialTitleEn = tut.titleEn
                                                    tutorialTitleBn = tut.titleBn
                                                    tutorialYoutubeUrl = tut.youtubeUrl
                                                    tutorialCategory = tut.category
                                                    tutorialSortOrder = tut.sortOrder.toString()
                                                    tutorialActive = tut.active
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Filled.Edit, "Edit Tutorial", tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (activeRole.has(RbacModule.SETTINGS, RbacAction.DELETE) || activeRole.has(RbacModule.BANNERS, RbacAction.DELETE)) {
                                            IconButton(
                                                onClick = { deleteTutorialTarget = tut },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Filled.DeleteForever, "Delete Tutorial", tint = expo.danger, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. SUPPORT TICKETS
        if ((sectionFilter == "ALL" || sectionFilter == "TICKETS") && activeRole.has(RbacModule.TICKETS, RbacAction.VIEW)) {
            item { Text("Support Tickets (${tickets.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(tickets, key = { it.id }) { t ->
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.username} • ${t.subject}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(t.status, color = if (t.status == "RESOLVED") expo.success else expo.accentAmber, fontWeight = FontWeight.Bold)
                        }
                        Text(t.message, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                        if (activeRole.has(RbacModule.TICKETS, RbacAction.EDIT)) {
                            Button(onClick = { ticketReplyTarget = t }) { Text("Reply / Resolve") }
                        }
                    }
                }
            }
        }
    }

    ticketReplyTarget?.let { t ->
        var reply by remember { mutableStateOf(t.adminReply) }
        var resolved by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { ticketReplyTarget = null },
            title = { Text("Reply Ticket • ${t.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("Staff Reply") }, minLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = resolved, onCheckedChange = { resolved = it })
                        Text("Mark as RESOLVED")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReplyTicket(t.id, if (resolved) "RESOLVED" else "IN_PROGRESS", reply)
                    ticketReplyTarget = null
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { ticketReplyTarget = null }) { Text("Cancel") } }
        )
    }

    deleteBannerTarget?.let { b ->
        ConfirmDeleteDialog(
            title = "Delete Banner?",
            body = "Are you sure you want to delete banner '${b.title}'?",
            onConfirm = { onDeleteBanner(b); deleteBannerTarget = null },
            onDismiss = { deleteBannerTarget = null }
        )
    }

    deleteNoticeTarget?.let { n ->
        ConfirmDeleteDialog(
            title = "Delete Notice?",
            body = "Are you sure you want to delete this notice message?\n\"${n.textEn.take(80)}\"",
            onConfirm = { onDeleteNotice(n); deleteNoticeTarget = null },
            onDismiss = { deleteNoticeTarget = null }
        )
    }

    deleteNotifTarget?.let { nf ->
        ConfirmDeleteDialog(
            title = "Delete Notification?",
            body = "Delete notification '${nf.titleEn.take(60)}'?",
            onConfirm = { onDeleteNotification(nf); deleteNotifTarget = null },
            onDismiss = { deleteNotifTarget = null }
        )
    }

    deleteGameTarget?.let { g ->
        ConfirmDeleteDialog(
            title = "Delete Game?",
            body = "Are you sure you want to delete '${g.name}' from the home catalog?",
            onConfirm = { onDeleteGame(g); deleteGameTarget = null },
            onDismiss = { deleteGameTarget = null }
        )
    }

    deleteModeTarget?.let { m ->
        ConfirmDeleteDialog(
            title = "Delete Category / Mode?",
            body = "Are you sure you want to delete '${m.name}'?",
            onConfirm = { onDeleteMode(m); deleteModeTarget = null },
            onDismiss = { deleteModeTarget = null }
        )
    }

    deleteRuleTarget?.let { r ->
        ConfirmDeleteDialog(
            title = "Delete Rule Set?",
            body = "Are you sure you want to delete rules '${r.titleEn}' (${r.modeName})?",
            onConfirm = { onDeleteRule(r); deleteRuleTarget = null },
            onDismiss = { deleteRuleTarget = null }
        )
    }

    deleteTutorialTarget?.let { t ->
        ConfirmDeleteDialog(
            title = "Delete YouTube Tutorial?",
            body = "Are you sure you want to delete tutorial '${t.titleEn}'?",
            onConfirm = { onDeleteTutorial(t); deleteTutorialTarget = null },
            onDismiss = { deleteTutorialTarget = null }
        )
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    body: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val expo = LocalExpoColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DeleteForever, null, tint = expo.danger, modifier = Modifier.size(32.dp)) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = expo.danger, contentColor = Color.White)
            ) { Text("Yes, Delete", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("No, Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminRbacAndSettingsTab(
    activeRole: Role,
    roles: List<Role>,
    users: List<UserProfile>,
    admins: List<AdminAssignment>,
    settings: AppSettings,
    auditLogs: List<AuditLog>,
    onSaveRole: (String, String, String, Map<String, ModulePermission>) -> Unit,
    onAssignRole: (UserProfile, Role) -> Unit,
    onDeletePlayer: (UserProfile) -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onPushUpdate: (AppSettings) -> Unit = { onSaveSettings(it) }
) {
    val expo = LocalExpoColors.current
    val context = LocalContext.current
    var selectedRoleForEdit by remember(roles) { mutableStateOf(roles.firstOrNull { it.id == "staff" } ?: roles.firstOrNull()) }
    var newRoleName by remember { mutableStateOf("") }
    var assignUserId by remember(users) { mutableStateOf(users.firstOrNull()?.userId ?: "") }
    var assignRoleId by remember(roles) { mutableStateOf("staff") }
    var userSearchQuery by remember { mutableStateOf("") }
    var roleChangeConfirmation by remember { mutableStateOf<Pair<UserProfile, Role>?>(null) }
    var deleteUserConfirmation by remember { mutableStateOf<UserProfile?>(null) }

    var minDeposit by remember(settings) { mutableStateOf(settings.minDeposit.toInt().toString()) }
    var maxDeposit by remember(settings) { mutableStateOf(settings.maxDeposit.toInt().toString()) }
    var minWithdraw by remember(settings) { mutableStateOf(settings.minWithdrawal.toInt().toString()) }
    var withdrawLimit by remember(settings) { mutableStateOf(settings.dailyWithdrawLimitCount.toString()) }
    var maintenance by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var latestAppVersion by remember(settings) { mutableStateOf(settings.latestAppVersion.ifBlank { BuildConfig.VERSION_NAME }) }
    var latestVersionCode by remember(settings) { mutableStateOf(settings.latestVersionCode.coerceAtLeast(1L).toString()) }
    var forceUpdateVersion by remember(settings) { mutableStateOf(settings.forceUpdateVersion.ifBlank { BuildConfig.VERSION_NAME }) }
    var minSupportedVersionCode by remember(settings) { mutableStateOf(settings.minimumSupportedVersionCode.coerceAtLeast(1L).toString()) }
    var forceUpdateFlag by remember(settings) { mutableStateOf(settings.forceUpdate) }
    var appUpdateUrl by remember(settings) { mutableStateOf(settings.appUpdateUrl) }
    var updateMessage by remember(settings) { mutableStateOf(settings.updateMessage) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeRole.has(RbacModule.ROLES, RbacAction.VIEW)) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Dynamic RBAC Roles & Permissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            roles.filter { it.id != "player" }.forEach { r ->
                                FilterChip(
                                    selected = selectedRoleForEdit?.id == r.id,
                                    onClick = { selectedRoleForEdit = r },
                                    label = { Text(r.name) }
                                )
                            }
                        }
                        if (activeRole.has(RbacModule.ROLES, RbacAction.CREATE)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newRoleName,
                                    onValueChange = { newRoleName = it },
                                    label = { Text("New Custom Role (e.g. Result Operator)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                Button(onClick = {
                                    if (newRoleName.isNotBlank()) {
                                        onSaveRole(newRoleName, newRoleName, "Custom staff role", emptyMap())
                                        newRoleName = ""
                                    }
                                }) { Text("Add") }
                            }
                        }

                        selectedRoleForEdit?.let { role ->
                            val permState = remember(role.id, role.permissions) {
                                mutableStateMapOf<String, ModulePermission>().apply {
                                    RbacModule.entries.forEach { m ->
                                        put(m.key, role.permissions[m.key] ?: ModulePermission())
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RbacModule.entries.forEach { mod ->
                                    val p = permState[mod.key] ?: ModulePermission()
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(mod.labelEn, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        CompactPermToggle("V", p.view) { permState[mod.key] = p.copy(view = it) }
                                        CompactPermToggle("C", p.create) { permState[mod.key] = p.copy(create = it) }
                                        CompactPermToggle("E", p.edit) { permState[mod.key] = p.copy(edit = it) }
                                        CompactPermToggle("D", p.delete) { permState[mod.key] = p.copy(delete = it) }
                                        CompactPermToggle("A", p.approve) { permState[mod.key] = p.copy(approve = it) }
                                    }
                                }
                                if (activeRole.has(RbacModule.ROLES, RbacAction.EDIT) && role.id != "super_admin") {
                                    Button(
                                        onClick = { onSaveRole(role.id, role.name, role.description, permState.toMap()) },
                                        colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Save ${role.name} Permissions", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            }

            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Role & Access Control",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = expo.accentAmber.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    "${admins.size} Staff/Admin",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = userSearchQuery,
                            onValueChange = { userSearchQuery = it },
                            placeholder = { Text("Search by name, email, phone, ID...") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = expo.mutedText)
                            },
                            trailingIcon = {
                                if (userSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { userSearchQuery = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = expo.mutedText)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val staffRole = roles.firstOrNull { it.id == "staff" } ?: Role(id = "staff", name = "Staff")
                        val adminRole = roles.firstOrNull { it.id == "admin" } ?: Role(id = "admin", name = "Admin")
                        val superAdminRole = roles.firstOrNull { it.id == "super_admin" } ?: Role(id = "super_admin", name = "Super Admin")
                        val playerRole = Role(id = "player", name = "Player")

                        val displayUsers = remember(users, userSearchQuery, admins) {
                            val q = userSearchQuery.trim().lowercase()
                            val sorted = users.sortedWith(
                                compareByDescending<UserProfile> { it.roleId == "super_admin" }
                                    .thenByDescending { it.roleId == "admin" }
                                    .thenByDescending { it.roleId == "staff" }
                                    .thenByDescending { admins.any { a -> a.userId == it.userId } }
                                    .thenBy { it.username.lowercase() }
                            )
                            if (q.isBlank()) {
                                sorted.take(15)
                            } else {
                                sorted.filter {
                                    it.username.lowercase().contains(q) ||
                                        it.email.lowercase().contains(q) ||
                                        it.mobile.lowercase().contains(q) ||
                                        it.playerCode.lowercase().contains(q) ||
                                        it.roleName.lowercase().contains(q)
                                }.take(30)
                            }
                        }

                        if (displayUsers.isEmpty()) {
                            Text(
                                "No users found matching \"$userSearchQuery\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            displayUsers.forEach { u ->
                                val isSuper = u.roleId == "super_admin"
                                val isAdmin = u.roleId == "admin"
                                val isStaff = u.roleId == "staff"
                                val hasPrivilege = isSuper || isAdmin || isStaff || admins.any { it.userId == u.userId }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, expo.cardBorder.copy(alpha = 0.5f)),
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f, fill = false)
                                            ) {
                                                Text(
                                                    u.username.ifBlank { "User" },
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                if (u.playerCode.isNotBlank()) {
                                                    Text(
                                                        "#${u.playerCode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = expo.mutedText
                                                    )
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = when {
                                                    isSuper -> expo.accentAmber.copy(alpha = 0.25f)
                                                    isAdmin -> InfoBlue.copy(alpha = 0.25f)
                                                    isStaff -> PurpleIndigo.copy(alpha = 0.25f)
                                                    else -> expo.cardBorder.copy(alpha = 0.3f)
                                                }
                                            ) {
                                                Text(
                                                    text = when {
                                                        isSuper -> "Super Admin"
                                                        isAdmin -> "Admin"
                                                        isStaff -> "Staff"
                                                        else -> "Player"
                                                    },
                                                    color = when {
                                                        isSuper -> expo.accentAmber
                                                        isAdmin -> InfoBlue
                                                        isStaff -> PurpleIndigo
                                                        else -> expo.mutedText
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = "${u.email} • ${u.mobile.ifBlank { "No phone" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = expo.mutedText
                                        )

                                        if (activeRole.has(RbacModule.ROLES, RbacAction.EDIT)) {
                                            val isProtectedSuper = isSuper ||
                                                u.email.equals(com.example.data.SeedData.BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true)
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (!isStaff) {
                                                    OutlinedButton(
                                                        onClick = { roleChangeConfirmation = Pair(u, staffRole) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Text("Staff", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                if (!isAdmin) {
                                                    OutlinedButton(
                                                        onClick = { roleChangeConfirmation = Pair(u, adminRole) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Text("Admin", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                if (!isSuper && activeRole.id == "super_admin") {
                                                    OutlinedButton(
                                                        onClick = { roleChangeConfirmation = Pair(u, superAdminRole) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.7f)),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Text("+ Super", color = expo.accentAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                if (hasPrivilege) {
                                                    OutlinedButton(
                                                        onClick = { roleChangeConfirmation = Pair(u, playerRole) },
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.8f)),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.PersonRemove,
                                                            contentDescription = null,
                                                            tint = expo.danger,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(Modifier.width(3.dp))
                                                        Text("Remove", color = expo.danger, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                if (activeRole.id == "super_admin" && !isProtectedSuper) {
                                                    OutlinedButton(
                                                        onClick = { deleteUserConfirmation = u },
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, expo.danger),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.DeleteForever,
                                                            contentDescription = null,
                                                            tint = expo.danger,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(Modifier.width(3.dp))
                                                        Text("Delete", color = expo.danger, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeRole.has(RbacModule.SETTINGS, RbacAction.EDIT)) {
            item {
                val parsedLatestCode = (latestVersionCode.toLongOrNull() ?: settings.latestVersionCode).coerceAtLeast(1L)
                val parsedMinCode = (minSupportedVersionCode.toLongOrNull() ?: settings.minimumSupportedVersionCode).coerceAtLeast(1L)
                val previewForce = AppVersionUtil.isForceUpdateRequiredForBuild(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    latestVersionName = latestAppVersion.trim(),
                    latestVersionCode = parsedLatestCode,
                    forceUpdateVersionName = forceUpdateVersion.trim(),
                    minimumSupportedVersionCode = parsedMinCode,
                    forceUpdateFlag = forceUpdateFlag
                )
                val previewOptional = !previewForce && AppVersionUtil.isUpdateAvailableForBuild(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    latestVersionName = latestAppVersion.trim(),
                    latestVersionCode = parsedLatestCode
                )
                val normalizedUpdateUrl = AppVersionUtil.normalizeAppUpdateUrl(appUpdateUrl)
                val isUpdateUrlInvalid = appUpdateUrl.isNotBlank() && normalizedUpdateUrl.isBlank()
                val buildUpdatedSettings: (Boolean) -> AppSettings = { isBroadcast ->
                    val nextAvailable = AppVersionUtil.isUpdateAvailableForBuild(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        latestVersionName = latestAppVersion.trim(),
                        latestVersionCode = parsedLatestCode
                    ) || isBroadcast
                    settings.copy(
                        minDeposit = minDeposit.toDoubleOrNull() ?: settings.minDeposit,
                        maxDeposit = maxDeposit.toDoubleOrNull() ?: settings.maxDeposit,
                        minWithdrawal = minWithdraw.toDoubleOrNull() ?: settings.minWithdrawal,
                        dailyWithdrawLimitCount = withdrawLimit.toLongOrNull() ?: settings.dailyWithdrawLimitCount,
                        maintenanceMode = maintenance,
                        latestAppVersion = latestAppVersion.trim().ifBlank { BuildConfig.VERSION_NAME },
                        forceUpdateVersion = forceUpdateVersion.trim().ifBlank { BuildConfig.VERSION_NAME },
                        latestVersionCode = parsedLatestCode,
                        minimumSupportedVersionCode = parsedMinCode,
                        updateAvailable = nextAvailable,
                        forceUpdate = forceUpdateFlag,
                        updatePublishedAt = if (isBroadcast) System.currentTimeMillis() else settings.updatePublishedAt,
                        appUpdateUrl = normalizedUpdateUrl.ifBlank { appUpdateUrl.trim() },
                        updateMessage = updateMessage.trim()
                    )
                }

                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Platform Settings & App Version Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                        Text(
                            text = "Installed Build: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) • Increase Latest Version Name or Version Code to trigger Update Now on all older devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText
                        )
                        val previewBg = when {
                            previewForce -> MaterialTheme.colorScheme.errorContainer
                            previewOptional -> expo.accentAmber.copy(alpha = 0.16f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        }
                        val previewFg = when {
                            previewForce -> MaterialTheme.colorScheme.onErrorContainer
                            previewOptional -> expo.accentAmber
                            else -> expo.mutedText
                        }
                        val previewLabel = when {
                            previewForce -> "Preview on this build: MANDATORY UPDATE (blocks app until updated)"
                            previewOptional -> "Preview on this build: OPTIONAL UPDATE (shows Update Now + Later)"
                            else -> "Preview on this build: UP TO DATE (no popup for v${BuildConfig.VERSION_NAME} / Code ${BuildConfig.VERSION_CODE})"
                        }
                        Surface(
                            color = previewBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("settings_update_preview_banner")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = previewLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = previewFg
                                )
                                if (settings.updatePublishedAt > 0L) {
                                    Text(
                                        text = "Last pushed: ${com.example.core.AdminReportsHelper.formatFullDateTime(settings.updatePublishedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expo.mutedText
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minDeposit, onValueChange = { minDeposit = it }, label = { Text("Min Deposit") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = maxDeposit, onValueChange = { maxDeposit = it }, label = { Text("Max Deposit") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minWithdraw, onValueChange = { minWithdraw = it }, label = { Text("Min Withdraw") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = withdrawLimit, onValueChange = { withdrawLimit = it }, label = { Text("Daily Withdraw Limit") }, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = latestAppVersion,
                                onValueChange = { latestAppVersion = it },
                                label = { Text("Latest Version") },
                                placeholder = { Text("1.1") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_latest_version_input")
                            )
                            OutlinedTextField(
                                value = latestVersionCode,
                                onValueChange = { latestVersionCode = it.filter(Char::isDigit) },
                                label = { Text("Latest Code") },
                                placeholder = { Text("2") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_latest_code_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = forceUpdateVersion,
                                onValueChange = { forceUpdateVersion = it },
                                label = { Text("Min Version Name") },
                                placeholder = { Text("1.0") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_force_version_input")
                            )
                            OutlinedTextField(
                                value = minSupportedVersionCode,
                                onValueChange = { minSupportedVersionCode = it.filter(Char::isDigit) },
                                label = { Text("Min Version Code") },
                                placeholder = { Text("1") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("settings_min_code_input")
                            )
                        }
                        OutlinedTextField(
                            value = appUpdateUrl,
                            onValueChange = { appUpdateUrl = it.take(500) },
                            label = { Text("App Update Link (HTTPS APK / Play Store)") },
                            placeholder = { Text("https://drive.google.com/... or https://.../app.apk") },
                            isError = isUpdateUrlInvalid,
                            supportingText = {
                                Text(
                                    text = when {
                                        isUpdateUrlInvalid -> "Enter a valid https:// download link (no spaces)."
                                        normalizedUpdateUrl.isBlank() -> "Required before pushing Update Now to player devices."
                                        else -> "Ready: $normalizedUpdateUrl"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                if (normalizedUpdateUrl.isNotBlank()) {
                                    IconButton(
                                        onClick = { openExternalUrl(context, normalizedUpdateUrl) },
                                        modifier = Modifier.testTag("settings_test_update_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Test App Update Link"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_update_url_input")
                        )
                        OutlinedTextField(
                            value = updateMessage,
                            onValueChange = { updateMessage = it.take(500) },
                            label = { Text("What's New / Release Notes") },
                            placeholder = { Text("New tournaments, bug fixes & faster room updates!") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("settings_update_message_input")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mandatory Update (Force Update)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Require older devices to update before playing",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = expo.mutedText
                                )
                            }
                            Switch(
                                checked = forceUpdateFlag,
                                onCheckedChange = { forceUpdateFlag = it },
                                modifier = Modifier.testTag("settings_force_update_switch")
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Maintenance Mode", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (maintenance) {
                                        "ACTIVE: Regular players currently see the Maintenance screen. Turn OFF & Save to restore live access."
                                    } else {
                                        "Blocks all regular players from opening the app (admins can still sign in)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (maintenance) MaterialTheme.colorScheme.error else expo.mutedText
                                )
                            }
                            Switch(
                                checked = maintenance,
                                onCheckedChange = { maintenance = it },
                                modifier = Modifier.testTag("settings_maintenance_switch")
                            )
                        }
                        Button(
                            onClick = { onPushUpdate(buildUpdatedSettings(true)) },
                            enabled = normalizedUpdateUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_push_update_button")
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save & Push \"Update Now\" to All Devices", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onSaveSettings(buildUpdatedSettings(false)) },
                            enabled = !isUpdateUrlInvalid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_button")
                        ) { Text("Save Settings Only", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        if (activeRole.has(RbacModule.AUDIT_LOGS, RbacAction.VIEW)) {
            item { Text("Recent Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(auditLogs.take(20), key = { it.id }) { log ->
                val ts = log.createdAt?.toDate()?.time ?: 0L
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${log.module.uppercase()} • ${log.action} (${log.actorRole})", color = expo.accentAmber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "By ${log.actorEmail} • ${com.example.core.AdminReportsHelper.formatFullDateTime(ts)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = expo.mutedText
                        )
                    }
                }
            }
        }
    }

    roleChangeConfirmation?.let { (targetUser, targetRole) ->
        val isRemoval = targetRole.id == "player"
        AlertDialog(
            onDismissRequest = { roleChangeConfirmation = null },
            icon = {
                Icon(
                    imageVector = if (isRemoval) Icons.Filled.PersonRemove else Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = if (isRemoval) expo.danger else expo.accentAmber,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = if (isRemoval) "Remove Admin/Staff Access?" else "Change User Role?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isRemoval) {
                        Text(
                            "Are you sure you want to remove all admin/staff privileges from ${targetUser.username} (${targetUser.email})?",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "This user will be demoted to regular 'Player' and will no longer have access to the admin panel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.danger
                        )
                    } else {
                        Text(
                            "Are you sure you want to change the role for ${targetUser.username} (${targetUser.email}) to ${targetRole.name}?",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = expo.accentAmber.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Current: ${targetUser.roleName}", style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = expo.accentAmber)
                                Text("New: ${targetRole.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = expo.accentAmber)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAssignRole(targetUser, targetRole)
                        roleChangeConfirmation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRemoval) expo.danger else expo.accentAmber,
                        contentColor = if (isRemoval) Color.White else NavyDeep
                    )
                ) {
                    Text(
                        text = if (isRemoval) "Yes, Remove Access" else "Yes, Confirm",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { roleChangeConfirmation = null }
                ) {
                    Text("No, Cancel")
                }
            }
        )
    }

    deleteUserConfirmation?.let { targetUser ->
        AlertDialog(
            onDismissRequest = { deleteUserConfirmation = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = expo.danger,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text("Delete Player Account?", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Are you sure you want to permanently delete ${targetUser.username} (${targetUser.email})?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "This removes the player profile and any admin access from the system.",
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.danger
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlayer(targetUser)
                        deleteUserConfirmation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expo.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Yes, Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteUserConfirmation = null }) {
                    Text("No, Cancel")
                }
            }
        )
    }
}

@Composable
private fun CompactPermToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(30.dp))
    }
}
