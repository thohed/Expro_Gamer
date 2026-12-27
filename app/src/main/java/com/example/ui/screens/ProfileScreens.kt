package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.GameIdentity
import com.example.core.PreferencesStore
import com.example.core.UserPreferences
import com.example.model.Game
import com.example.model.GameRule
import com.example.model.Role
import com.example.model.UserProfile
import com.example.model.Wallet
import com.example.ui.components.*
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep

@Composable
fun ProfileScreen(
    lang: AppLang,
    prefs: UserPreferences,
    user: UserProfile?,
    localAvatarPath: String,
    wallet: Wallet,
    activeRole: Role,
    onUpdateAvatar: (Uri) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onToggleLanguage: (AppLang) -> Unit,
    onOpenWallet: () -> Unit,
    onOpenWithdraw: () -> Unit,
    onOpenMyProfile: () -> Unit,
    onOpenAllRules: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenDeveloper: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAvatar(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        ExpoCard(modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("profile_avatar_button")
                ) {
                    ExpoAvatarImage(
                        avatarUrl = user?.avatarUrl,
                        localAvatarPath = localAvatarPath,
                        contentDescription = "Avatar",
                        size = 84.dp,
                        borderColor = expo.accentAmber,
                        borderWidth = 2.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = expo.accentAmber,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CameraAlt, "Upload Avatar", tint = NavyDeep, modifier = Modifier.size(15.dp))
                        }
                    }
                }
                Text(
                    user?.username ?: "Player",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val code = user?.playerCode?.ifBlank { "#328536" } ?: "#328536"
                    Text(
                        "Expo ID ${if (lang == AppLang.BN) AppStrings.toBengaliDigits(code) else code}",
                        color = expo.mutedText,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Icon(
                        Icons.Filled.ContentCopy,
                        "Copy ID",
                        tint = expo.accentAmber,
                        modifier = Modifier.size(16.dp).clickable { copyToClipboard(context, "Expo ID", code) }
                    )
                }

                // Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val matchCountStr = if (lang == AppLang.BN) AppStrings.toBengaliDigits("${user?.matchesPlayed ?: 0L}") else "${user?.matchesPlayed ?: 0L}"
                    ProfileStatItem(matchCountStr, AppStrings.tr(lang, "Matches", "ম্যাচ"), expo.accentAmber)
                    ProfileStatItem(formatTk(wallet.totalBalance, lang), AppStrings.tr(lang, "Balance", "ব্যালেন্স"), InfoBlue)
                    ProfileStatItem(formatTk(user?.totalWon ?: 0.0, lang), AppStrings.tr(lang, "Won", "জয়"), expo.success)
                }
            }
        }

        // Admin Panel Shortcut
        if (activeRole.hasAnyAdminAccess()) {
            ExpoCard(
                onClick = onOpenAdminPanel,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .testTag("profile_admin_panel_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(expo.accentAmber.copy(alpha = 0.14f))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, null, tint = expo.accentAmber, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            AppStrings.tr(lang, "Admin & Staff Panel", "অ্যাডমিন ও স্টাফ প্যানেল"),
                            fontWeight = FontWeight.ExtraBold,
                            color = expo.accentAmber
                        )
                        Text(
                            "Role: ${activeRole.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = expo.accentAmber)
                }
            }
        }

        // Menu Rows
        ExpoCard(modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)) {
            Column {
                ProfileMenuRow(Icons.Filled.AccountBalanceWallet, AppStrings.tr(lang, "My Wallet", "আমার ওয়ালেট"), "wallet_menu", onOpenWallet)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.Payments, AppStrings.tr(lang, "Withdraw", "টাকা উত্তোলন"), "withdraw_menu", onOpenWithdraw)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.Person, AppStrings.tr(lang, "My Profile", "আমার প্রোফাইল"), "my_profile_menu", onOpenMyProfile)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.Gavel, AppStrings.tr(lang, "All Rules", "সকল নিয়মাবলী"), "rules_menu", onOpenAllRules)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.EmojiEvents, AppStrings.tr(lang, "Top Players Leaderboard", "শীর্ষ প্লেয়ার লিডারবোর্ড"), "leaderboard_menu", onOpenLeaderboard)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.SupportAgent, AppStrings.tr(lang, "24/7 Support & Tickets", "২৪/৭ সাপোর্ট ও টিকেট"), "support_menu", onOpenSupport)
                HorizontalDivider(color = expo.cardBorder)
                ProfileMenuRow(Icons.Filled.Code, AppStrings.tr(lang, "Developer Profile", "ডেভেলপার পরিচিতি"), "dev_menu", onOpenDeveloper)
            }
        }

        // Theme & Language Toggles
        ExpoCard(modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DarkMode, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(AppStrings.tr(lang, "Dark Theme", "ডার্ক থিম"), fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = prefs.darkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }
                HorizontalDivider(color = expo.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Translate, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(AppStrings.tr(lang, "Language (EN / বাংলা)", "ভাষা (EN / বাংলা)"), fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = lang == AppLang.EN,
                            onClick = { onToggleLanguage(AppLang.EN) },
                            label = { Text("EN") }
                        )
                        FilterChip(
                            selected = lang == AppLang.BN,
                            onClick = { onToggleLanguage(AppLang.BN) },
                            label = { Text("বাংলা") }
                        )
                    }
                }
            }
        }

        // Logout Button
        OutlinedButton(
            onClick = { showLogoutConfirm = true },
            border = BorderStroke(1.dp, expo.danger),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = expo.danger),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .height(50.dp)
                .testTag("logout_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, null)
            Spacer(Modifier.width(8.dp))
            Text(AppStrings.tr(lang, "Logout", "লগআউট"), fontWeight = FontWeight.Bold)
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(AppStrings.tr(lang, "Confirm Logout", "লগআউট নিশ্চিতকরণ")) },
            text = { Text(AppStrings.tr(lang, "Are you sure you want to sign out from Expo Gamer?", "আপনি কি নিশ্চিতভাবে এক্সপো গেমার থেকে লগআউট করতে চান?")) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = expo.danger)
                ) {
                    Text(AppStrings.tr(lang, "Logout", "লগআউট"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(AppStrings.tr(lang, "Cancel", "বাতিল"))
                }
            }
        )
    }
}

@Composable
private fun ProfileStatItem(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = LocalExpoColors.current.mutedText)
    }
}

@Composable
private fun ProfileMenuRow(icon: ImageVector, title: String, tag: String, onClick: () -> Unit) {
    val expo = LocalExpoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = expo.accentAmber, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = expo.mutedText)
    }
}

@Composable
fun MyProfileScreen(
    lang: AppLang,
    user: UserProfile?,
    localAvatarPath: String,
    games: List<Game>,
    savedGameIdentities: Map<String, GameIdentity>,
    isBusy: Boolean,
    onUpdateAvatar: (Uri) -> Unit,
    onSaveIgn: (username: String, mobile: String, ign: String, uid: String) -> Unit,
    onSaveGameIdentity: (gameId: String, identity: GameIdentity) -> Unit,
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    var username by remember(user?.username) { mutableStateOf(user?.username ?: "") }
    var mobile by remember(user?.mobile) { mutableStateOf(user?.mobile ?: "") }
    var ign by remember(user?.inGameName) { mutableStateOf(user?.inGameName ?: "") }
    var inGameUid by remember(user?.inGameUid) { mutableStateOf(user?.inGameUid ?: "") }
    var usernameErr by remember { mutableStateOf<String?>(null) }
    var mobileErr by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAvatar(uri)
        }
    }

    val availableGames = remember(games) {
        games.ifEmpty {
            listOf(
                Game(id = "free_fire", name = "FREE FIRE"),
                Game(id = "pubg_mobile", name = "PUBG MOBILE"),
                Game(id = "efootball", name = "EFOOTBALL"),
                Game(id = "other_custom", name = "CUSTOM GAMES"),
            )
        }
    }
    var selectedGameId by remember(availableGames) { mutableStateOf(availableGames.first().id) }
    val selectedGameKey = PreferencesStore.normalizeGameKey(selectedGameId)
    val currentSaved = savedGameIdentities[selectedGameKey]
    var gameIgn by remember(selectedGameKey, currentSaved) { mutableStateOf(currentSaved?.inGameName ?: "") }
    var gameUid by remember(selectedGameKey, currentSaved) { mutableStateOf(currentSaved?.inGameUid ?: "") }
    var gameIdType by remember(selectedGameKey, currentSaved) {
        mutableStateOf(
            currentSaved?.idType ?: if (selectedGameId.contains("efootball", true) || selectedGameId.contains("other", true)) "GAME_ID" else "UID"
        )
    }
    var gameSavedMsg by remember(selectedGameKey) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopBackHeader(title = AppStrings.tr(lang, "My profile", "আমার প্রোফাইল"), onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = Modifier
                                .clickable {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("my_profile_avatar_button")
                        ) {
                            ExpoAvatarImage(
                                avatarUrl = user?.avatarUrl,
                                localAvatarPath = localAvatarPath,
                                contentDescription = "Profile Photo",
                                size = 64.dp,
                                borderColor = expo.accentAmber,
                                borderWidth = 2.dp
                            )
                            Surface(
                                shape = CircleShape,
                                color = expo.accentAmber,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CameraAlt, "Change Photo", tint = NavyDeep, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user?.username ?: "Gamer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val code = user?.playerCode ?: "#328536"
                            Text("Expo ID ${if (lang == AppLang.BN) AppStrings.toBengaliDigits(code) else code}", color = expo.mutedText, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            border = BorderStroke(1.dp, expo.accentAmber),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = AppStrings.tr(lang, "Edit Photo", "ছবি বদলান"),
                                color = expo.accentAmber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = expo.cardBorder)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Email, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Email", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            Text(user?.email ?: "-", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Phone, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Mobile number", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                            val mob = user?.mobile?.ifBlank { "Not set" } ?: "Not set"
                            Text(if (lang == AppLang.BN && mob != "Not set") AppStrings.toBengaliDigits(mob) else mob, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Text(
                        AppStrings.tr(lang, "You can update your profile photo, name, mobile number, and game IDs below.", "নিচে আপনার প্রোফাইল ছবি, নাম, মোবাইল নম্বর এবং গেম আইডি পরিবর্তন করতে পারবেন।"),
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText
                    )
                }
            }

            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        AppStrings.tr(lang, "Edit Profile & Details", "প্রোফাইল ও তথ্য এডিট করুন"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Column {
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it.take(20)
                                usernameErr = if (it.trim().length in 3..20) null else "Username must be 3-20 characters"
                            },
                            label = { Text("Display Username") },
                            singleLine = true,
                            isError = usernameErr != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (usernameErr != null) {
                            Text(usernameErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = {
                                val filtered = it.filter { ch -> ch.isDigit() }.take(11)
                                mobile = filtered
                                mobileErr = if (filtered.isBlank() || AppStrings.isValidBdMobile(filtered)) null else "Must be valid 11-digit BD mobile (013..019)"
                            },
                            label = { Text("Mobile Number (01XXXXXXXXX)") },
                            singleLine = true,
                            isError = mobileErr != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (mobileErr != null) {
                            Text(mobileErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    OutlinedTextField(
                        value = ign,
                        onValueChange = { ign = it.take(30) },
                        label = { Text("Default In-Game Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = inGameUid,
                        onValueChange = { inGameUid = it.take(30) },
                        label = { Text("Default In-Game UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (username.trim().length !in 3..20) {
                                usernameErr = "Username must be 3-20 characters"
                                return@Button
                            }
                            if (mobile.isNotBlank() && !AppStrings.isValidBdMobile(mobile)) {
                                mobileErr = "Enter valid 11-digit BD mobile (013..019)"
                                return@Button
                            }
                            onSaveIgn(username.trim(), mobile.trim(), ign.trim(), inGameUid.trim())
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(AppStrings.tr(lang, "Save Profile", "প্রোফাইল সেভ করুন"), fontWeight = FontWeight.Bold)
                    }
                }
            }

            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        AppStrings.tr(lang, "Per-Game ID & UID Vault", "প্রতিটি গেমের আলাদা আইডি ও UID"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = expo.accentAmber
                    )
                    Text(
                        AppStrings.tr(
                            lang,
                            "Save separate In-Game Names & UIDs for PUBG, Free Fire, eFootball, and other games.",
                            "পাবজি, ফ্রি ফায়ার, ই-ফুটবল ও অন্যান্য গেমের জন্য আলাদা নাম ও UID সেভ করুন।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableGames, key = { it.id }) { g ->
                            val hasSaved = savedGameIdentities[PreferencesStore.normalizeGameKey(g.id)]?.inGameUid?.isNotBlank() == true
                            FilterChip(
                                selected = selectedGameId == g.id,
                                onClick = { selectedGameId = g.id },
                                leadingIcon = if (hasSaved) {
                                    { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = expo.success) }
                                } else null,
                                label = { Text(g.name, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = gameIdType == "UID",
                            onClick = { gameIdType = "UID" },
                            label = { Text("Game UID", maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = gameIdType == "GAME_ID",
                            onClick = { gameIdType = "GAME_ID" },
                            label = { Text("Game ID / Player ID", maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = gameIgn,
                        onValueChange = { gameIgn = it.take(30); gameSavedMsg = null },
                        label = { Text("In-Game Name (IGN)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gameUid,
                        onValueChange = { gameUid = it.take(40); gameSavedMsg = null },
                        label = { Text(if (gameIdType == "UID") "Game UID" else "Game ID / Player ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (gameSavedMsg != null) {
                        Text(gameSavedMsg!!, color = expo.success, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            if (gameIgn.isNotBlank() && gameUid.isNotBlank()) {
                                onSaveGameIdentity(selectedGameId, GameIdentity(gameIgn.trim(), gameUid.trim(), gameIdType))
                                gameSavedMsg = "Saved for ${availableGames.firstOrNull { it.id == selectedGameId }?.name ?: selectedGameId}!"
                            }
                        },
                        border = BorderStroke(1.dp, expo.accentAmber),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text(
                            AppStrings.tr(lang, "Save Game ID", "গেম আইডি সেভ করুন"),
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AllRulesScreen(
    lang: AppLang,
    rules: List<GameRule>,
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    val activeRules = remember(rules) { rules.filter { it.active } }
    val categories = remember(activeRules) {
        activeRules.map { it.modeName.uppercase().ifBlank { "GENERAL RULES" } }.distinct()
    }
    var selectedCategory by remember(categories) {
        mutableStateOf(categories.firstOrNull() ?: "")
    }
    val selectedRules = remember(activeRules, selectedCategory) {
        activeRules.filter {
            it.modeName.uppercase().ifBlank { "GENERAL RULES" } == selectedCategory
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        TopBackHeader(title = AppStrings.tr(lang, "All Rules", "সকল নিয়মাবলী"), onBack = onBack)

        if (activeRules.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Gavel, null, tint = expo.mutedText, modifier = Modifier.size(44.dp))
                    Text(
                        AppStrings.tr(lang, "No rules published yet.", "কোনো নিয়ম এখনো যুক্ত হয়নি।"),
                        color = expo.mutedText
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    val isSelected = category == selectedCategory
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) expo.accentAmber else expo.cardBg,
                        border = BorderStroke(1.dp, if (isSelected) expo.accentAmber else expo.cardBorder),
                        modifier = Modifier.clickable { selectedCategory = category }
                    ) {
                        Text(
                            text = category,
                            color = if (isSelected) NavyDeep else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 480.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                selectedRules.forEach { rule ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Gavel, null, tint = expo.accentAmber, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (lang == AppLang.BN) rule.titleBn else rule.titleEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expo.accentAmber
                            )
                        }
                        ExpoCard(modifier = Modifier.fillMaxWidth()) {
                            val rawText = if (lang == AppLang.BN) rule.contentBn else rule.contentEn
                            val lines = remember(rawText) {
                                rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            }
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                lines.forEachIndexed { idx, line ->
                                    val cleaned = line.replace(Regex("^([0-9০-৯]+[.)]\\s*)"), "").trim()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = expo.accentAmber.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(24.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (lang == AppLang.BN) AppStrings.toBengaliDigits("${idx + 1}") else "${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = expo.accentAmber
                                                )
                                            }
                                        }
                                        Text(
                                            text = cleaned.ifEmpty { line },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 22.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (idx < lines.lastIndex) {
                                        HorizontalDivider(color = expo.cardBorder.copy(alpha = 0.5f))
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

