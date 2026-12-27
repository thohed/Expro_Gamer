package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.UiState
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lang: AppLang,
    user: UserProfile?,
    localAvatarPath: String,
    wallet: Wallet,
    banners: List<Banner>,
    notices: List<Notice>,
    settings: AppSettings,
    gamesState: UiState<List<Game>>,
    modesState: UiState<List<GameMode>>,
    matchesState: UiState<List<TournamentMatch>>,
    notificationsCount: Int,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    dismissedPopupNoticeKey: String = "",
    onDismissPopupNotice: (String) -> Unit = {},
    onOpenNotifications: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenMode: (Game, GameMode) -> Unit,
    onOpenMatch: (TournamentMatch) -> Unit = {},
    onChangeLanguage: (AppLang) -> Unit = {},
    onCompleteMobileOnboarding: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current

    val activeBanners = remember(banners) {
        banners.filter { it.active }.ifEmpty {
            listOf(
                Banner(
                    id = "default",
                    title = "Join Telegram for Free Matches!",
                    titleBn = "ফ্রি ম্যাচ খেলতে টেলিগ্রামে জয়েন হন",
                    imageKey = "banner_telegram",
                    actionUrl = "https://t.me/expogamerbd"
                )
            )
        }
    }

    val pagerState = rememberPagerState(pageCount = { activeBanners.size })
    LaunchedEffect(activeBanners.size) {
        if (activeBanners.size > 1) {
            while (true) {
                delay(4000L)
                val next = (pagerState.currentPage + 1) % activeBanners.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    val activeNoticeText = remember(notices, lang) {
        val list = notices.filter { it.active }
        if (list.isEmpty()) {
            AppStrings.tr(
                lang,
                "Room ID & Password unlock 5 minutes before match start. Join Telegram for instant support!",
                "ম্যাচ শুরুর ৫ মিনিট আগে রুম আইডি ও পাসওয়ার্ড পাবেন। যেকোনো প্রয়োজনে টেলিগ্রামে জয়েন করুন।"
            )
        } else {
            list.joinToString("   •   ") { if (lang == AppLang.BN) it.textBn else it.textEn }
        }
    }

    val games = remember(gamesState) {
        ((gamesState as? UiState.Success)?.data ?: emptyList())
            .filter { it.active }
            .sortedBy { it.sortOrder }
    }
    val modes = remember(modesState) {
        ((modesState as? UiState.Success)?.data ?: emptyList())
            .filter { it.active }
            .sortedBy { it.sortOrder }
    }
    val matches = (matchesState as? UiState.Success)?.data ?: emptyList()

    var selectedGameId by remember { mutableStateOf<String?>(null) }
    val selectedGame = remember(games, selectedGameId) {
        games.firstOrNull { it.id == selectedGameId }
    }

    var nowMillis by remember { mutableLongStateOf(com.example.core.ServerClock.nowMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = com.example.core.ServerClock.nowMillis()
        }
    }

    var showProfileSheet by remember { mutableStateOf(false) }
    LaunchedEffect(user?.mobile) {
        if (user != null && user.mobile.isBlank()) {
            showProfileSheet = true
        }
    }

    ExpoPullToRefreshContainer(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpoAvatarImage(
                        avatarUrl = user?.avatarUrl,
                        localAvatarPath = localAvatarPath,
                        contentDescription = "Avatar",
                        size = 40.dp,
                        borderColor = expo.accentAmber
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppStrings.welcome(lang, user?.username ?: "Gamer"),
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val pCode = user?.playerCode?.ifBlank { "#328536" } ?: "#328536"
                            Text(
                                text = "ID: ${if (lang == AppLang.BN) AppStrings.toBengaliDigits(pCode) else pCode}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { copyToClipboard(context, "Expo ID", pCode) }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy Player ID",
                                    tint = expo.mutedText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    val hasUnreadNotifs = notificationsCount > 0
                    val bellRotation by if (hasUnreadNotifs) {
                        val inf = rememberInfiniteTransition(label = "bell_ring_anim")
                        inf.animateFloat(
                            initialValue = 0f,
                            targetValue = 0f,
                            animationSpec = infiniteRepeatable(
                                animation = keyframes {
                                    durationMillis = 1500
                                    0f at 0
                                    -20f at 120 using FastOutSlowInEasing
                                    20f at 260 using FastOutSlowInEasing
                                    -16f at 400 using FastOutSlowInEasing
                                    16f at 540 using FastOutSlowInEasing
                                    -8f at 680 using FastOutSlowInEasing
                                    0f at 820 using LinearEasing
                                    0f at 1500
                                },
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "bell_swing_deg"
                        )
                    } else {
                        remember { mutableFloatStateOf(0f) }
                    }
                    val bellPulseScale by if (hasUnreadNotifs) {
                        val inf = rememberInfiniteTransition(label = "bell_pulse_anim")
                        inf.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.12f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "bell_pulse_scale"
                        )
                    } else {
                        remember { mutableFloatStateOf(1f) }
                    }

                    Spacer(Modifier.width(4.dp))

                    BadgedBox(
                        badge = {
                            if (hasUnreadNotifs) {
                                Badge(
                                    containerColor = Color(0xFFEF4444),
                                    contentColor = Color.White,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = bellPulseScale
                                        scaleY = bellPulseScale
                                    }
                                ) {
                                    Text(
                                        text = if (lang == AppLang.BN) AppStrings.toBengaliDigits("$notificationsCount") else "$notificationsCount",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (hasUnreadNotifs) expo.accentAmber.copy(alpha = 0.14f) else expo.cardBg,
                            border = BorderStroke(if (hasUnreadNotifs) 2.dp else 1.5.dp, expo.accentAmber),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenNotifications)
                                .testTag("home_notifications_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = AppStrings.tr(lang, "Notifications", "নোটিফিকেশন"),
                                    tint = expo.accentAmber,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            rotationZ = bellRotation
                                            scaleX = if (hasUnreadNotifs) bellPulseScale else 1f
                                            scaleY = if (hasUnreadNotifs) bellPulseScale else 1f
                                            transformOrigin = TransformOrigin(0.5f, 0.15f)
                                        }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = expo.cardBg,
                        border = BorderStroke(1.5.dp, expo.accentAmber),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenWallet)
                            .testTag("home_wallet_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = formatTk(wallet.totalBalance, lang),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 2. Auto-sliding Banner Carousel
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val b = activeBanners[page]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { openExternalUrl(context, b.actionUrl) }
                        ) {
                            CategoryThumbnailImage(
                                bannerUrl = b.imageUrl,
                                bannerKey = b.imageKey.ifBlank { "banner_telegram" },
                                contentDescription = b.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (lang == AppLang.BN) b.titleBn else b.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val ctaText = if (lang == AppLang.BN) {
                                    b.buttonTextBn.ifBlank { b.buttonText.ifBlank { "এখানে দেখুন" } }
                                } else {
                                    b.buttonText.ifBlank { "CLICK HERE" }
                                }
                                Surface(
                                    color = expo.accentAmber,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = ctaText,
                                        color = NavyDeep,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF010000),
                        border = BorderStroke(1.2.dp, expo.accentAmber.copy(alpha = 0.85f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .size(34.dp)
                    ) {
                        AsyncImage(
                            model = R.drawable.ic_expo_gamer_logo,
                            contentDescription = "Expo Gamer",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        repeat(activeBanners.size) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(width = if (pagerState.currentPage == idx) 16.dp else 6.dp, height = 6.dp)
                                    .clip(CircleShape)
                                    .background(if (pagerState.currentPage == idx) Color.White else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }

            // 3. Need Help 24/7 Support Card
            item {
                ExpoCard(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_support_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(1.5.dp, expo.accentAmber),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.HeadsetMic,
                                            contentDescription = "Support",
                                            tint = expo.accentAmber,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(expo.success)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = AppStrings.needHelp(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(expo.success)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = AppStrings.support247(lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = expo.mutedText
                                    )
                                }
                            }
                            Surface(
                                color = expo.accentAmber,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable(onClick = onOpenSupport)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = AppStrings.contact(lang),
                                        color = NavyDeep,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = NavyDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (settings.supportPhone.isNotBlank() || settings.telegramUrl.isNotBlank() || settings.whatsappUrl.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (settings.supportPhone.isNotBlank()) {
                                    SupportQuickChip(
                                        icon = Icons.Filled.Call,
                                        label = AppStrings.tr(lang, "Call", "কল"),
                                        tint = expo.accentAmber,
                                        modifier = Modifier.weight(1f),
                                        onClick = { openPhoneDialer(context, settings.supportPhone) }
                                    )
                                }
                                if (settings.telegramUrl.isNotBlank()) {
                                    SupportQuickChip(
                                        icon = Icons.Filled.Send,
                                        label = "Telegram",
                                        tint = InfoBlue,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            openExternalUrl(context, normalizeExternalUrl(settings.telegramUrl, isTelegram = true))
                                        }
                                    )
                                }
                                if (settings.whatsappUrl.isNotBlank()) {
                                    SupportQuickChip(
                                        icon = Icons.Filled.Chat,
                                        label = "WhatsApp",
                                        tint = expo.success,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            openExternalUrl(context, normalizeExternalUrl(settings.whatsappUrl, isWhatsApp = true))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Scrolling Notice Marquee
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = InfoBlue.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, InfoBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(30.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Lightbulb, null, tint = InfoBlue, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Campaign, null, tint = expo.danger, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "NOTICE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InfoBlue,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = activeNoticeText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                        }
                    }
                }
            }

            // 5. Game Category Selector (FreeFire, PUBG, eFootball, Other & Admin Custom Games) + Filtered Events/Modes
            if (gamesState is UiState.Error) {
                item(key = "games_error_card") {
                    ExpoCard(modifier = Modifier.fillMaxWidth().testTag("home_games_error_card")) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.WifiOff, null, tint = expo.danger, modifier = Modifier.size(40.dp))
                            Text(
                                text = AppStrings.tr(lang, "Could not load tournaments", "টুর্নামেন্ট লোড করা যায়নি"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = gamesState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText
                            )
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(AppStrings.tr(lang, "Retry", "আবার চেষ্টা করুন"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (gamesState is UiState.Loading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ShimmerCard(modifier = Modifier.weight(1f), height = 84.dp)
                            ShimmerCard(modifier = Modifier.weight(1f), height = 84.dp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ShimmerCard(modifier = Modifier.weight(1f), height = 160.dp)
                            ShimmerCard(modifier = Modifier.weight(1f), height = 160.dp)
                        }
                    }
                }
            } else if (games.isEmpty()) {
                item {
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.SportsEsports, null, tint = expo.accentAmber, modifier = Modifier.size(44.dp))
                            Text(
                                text = AppStrings.tr(lang, "No Tournaments Available Yet", "এখনো কোনো টুর্নামেন্ট যুক্ত হয়নি"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = AppStrings.tr(lang, "Tap Refresh to check for new games and matches.", "নতুন গেম ও ম্যাচ দেখতে রিফ্রেশ করুন।"),
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText
                            )
                            OutlinedButton(
                                onClick = onRefresh,
                                border = BorderStroke(1.dp, expo.accentAmber),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_empty_refresh_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(AppStrings.tr(lang, "Refresh", "রিফ্রেশ"), color = expo.accentAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                val partialError = (matchesState as? UiState.Error)?.message ?: (modesState as? UiState.Error)?.message
                if (partialError != null) {
                    item(key = "home_partial_error_banner") {
                        Surface(
                            color = expo.danger.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = expo.danger, modifier = Modifier.size(20.dp))
                                Text(
                                    text = AppStrings.tr(
                                        lang,
                                        "Some live matches failed to sync. Tap Retry.",
                                        "কিছু লাইভ ম্যাচ সিঙ্ক হয়নি। আবার চেষ্টা করুন।"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("home_partial_retry_button")
                                ) {
                                    Text(AppStrings.tr(lang, "Retry", "রিফ্রেশ"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                item(key = "game_categories_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.tr(lang, "Choose Game", "গেম সিলেক্ট করুন"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (selectedGame != null) {
                            FilterChip(
                                selected = false,
                                onClick = { selectedGameId = null },
                                label = {
                                    Text(
                                        text = AppStrings.tr(lang, "All Games", "সব গেম"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("home_all_games_chip")
                            )
                        }
                    }
                }

                val gameRows = games.chunked(2)
                items(gameRows.size, key = { "game_selector_row_$it" }) { rowIdx ->
                    val pair = gameRows[rowIdx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { game ->
                            val eventCount = matches.count {
                                it.gameId == game.id && it.status in listOf("UPCOMING", "LIVE") && it.eventBannerMode != "ENDED"
                            }
                            val modeCount = modes.count { it.gameId == game.id }
                            HomeGameCategoryCard(
                                game = game,
                                lang = lang,
                                eventCount = eventCount,
                                modeCount = modeCount,
                                selected = selectedGame?.id == game.id,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedGameId = if (selectedGameId == game.id) null else game.id
                                }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (selectedGame != null) {
                    val gameModes = modes.filter { it.gameId == selectedGame.id }
                    val gameEvents = matches.filter { m ->
                        m.gameId == selectedGame.id && m.status != "CANCELLED"
                    }.sortedWith(
                        compareBy<TournamentMatch> { m ->
                            val isEnded = m.status == "COMPLETED" || m.eventBannerMode == "ENDED"
                            when {
                                m.status == "LIVE" && !isEnded -> 0
                                m.status == "UPCOMING" && !isEnded -> 1
                                else -> 2
                            }
                        }.thenBy { it.scheduledAtMillis }
                    )

                    item(key = "selected_game_banner_${selectedGame.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (lang == AppLang.BN) "${selectedGame.nameBn.ifBlank { selectedGame.name }} • ইভেন্ট ও মোড" else "${selectedGame.name} • Events & Modes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = expo.accentAmber
                                )
                                Text(
                                    text = AppStrings.tr(
                                        lang,
                                        "${gameEvents.size} events • ${gameModes.size} modes",
                                        "${AppStrings.toBengaliDigits("${gameEvents.size}")}টি ইভেন্ট • ${AppStrings.toBengaliDigits("${gameModes.size}")}টি মোড"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = expo.mutedText
                                )
                            }
                        }
                    }

                    if (gameEvents.isNotEmpty()) {
                        item(key = "selected_events_title_${selectedGame.id}") {
                            Text(
                                text = AppStrings.tr(lang, "All Events", "সকল ইভেন্ট"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        items(gameEvents, key = { "home_event_${it.id}" }) { match ->
                            HomeEventMatchCard(
                                match = match,
                                games = games,
                                modes = modes,
                                lang = lang,
                                nowMillis = nowMillis,
                                onClick = { onOpenMatch(match) }
                            )
                        }
                    }

                    if (gameModes.isNotEmpty()) {
                        item(key = "selected_modes_title_${selectedGame.id}") {
                            Text(
                                text = AppStrings.tr(lang, "Game Modes", "গেম মোডসমূহ"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        val rows = gameModes.chunked(2)
                        items(rows.size, key = { "sel_${selectedGame.id}_row_$it" }) { rowIdx ->
                            val pair = rows[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { mode ->
                                    val count = matches.count {
                                        it.modeId == mode.id && it.status in listOf("UPCOMING", "LIVE")
                                    }
                                    GameModeCard(
                                        mode = mode,
                                        lang = lang,
                                        matchCount = count,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenMode(selectedGame, mode) }
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (gameEvents.isEmpty() && gameModes.isEmpty()) {
                        item(key = "selected_empty_${selectedGame.id}") {
                            EmptyStateView(
                                icon = Icons.Filled.SportsEsports,
                                title = AppStrings.tr(lang, "No Events Yet", "কোনো ইভেন্ট পাওয়া যায়নি"),
                                description = AppStrings.tr(
                                    lang,
                                    "No rooms or modes are active for ${selectedGame.name} right now. Check back soon!",
                                    "${selectedGame.nameBn.ifBlank { selectedGame.name }}-এ এখনো কোনো ম্যাচ বা মোড নেই। শীঘ্রই যুক্ত করা হবে।"
                                )
                            )
                        }
                    }
                } else {
                    val activeEvents = matches.filter {
                        it.status in listOf("UPCOMING", "LIVE") && it.eventBannerMode != "ENDED"
                    }.sortedWith(
                        compareBy<TournamentMatch> { if (it.status == "LIVE") 0 else 1 }
                            .thenBy { it.scheduledAtMillis }
                    )
                    if (activeEvents.isNotEmpty()) {
                        item(key = "all_upcoming_events_header") {
                            Text(
                                text = AppStrings.tr(lang, "Upcoming & Live Events (${activeEvents.size})", "চলমান ও আসন্ন ইভেন্ট (${AppStrings.toBengaliDigits("${activeEvents.size}")})"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = expo.accentAmber,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(activeEvents.take(6), key = { "home_all_event_${it.id}" }) { match ->
                            HomeEventMatchCard(
                                match = match,
                                games = games,
                                modes = modes,
                                lang = lang,
                                nowMillis = nowMillis,
                                onClick = { onOpenMatch(match) }
                            )
                        }
                    }

                    games.forEach { game ->
                        val gameModes = modes.filter { it.gameId == game.id }
                        if (gameModes.isNotEmpty()) {
                            item(key = "header_${game.id}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (lang == AppLang.BN) "${game.name} • ${game.nameBn}" else game.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { selectedGameId = game.id }) {
                                        Text(
                                            text = AppStrings.tr(lang, "View Events", "সব ইভেন্ট"),
                                            color = expo.accentAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            val rows = gameModes.chunked(2)
                            items(rows.size, key = { "${game.id}_row_$it" }) { rowIdx ->
                                val pair = rows[rowIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { mode ->
                                        val count = matches.count {
                                            it.modeId == mode.id && it.status in listOf("UPCOMING", "LIVE")
                                        }
                                        GameModeCard(
                                            mode = mode,
                                            lang = lang,
                                            matchCount = count,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onOpenMode(game, mode) }
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileSheet && user != null) {
        CompleteProfileBottomSheet(
            lang = lang,
            initialUsername = user.username,
            onDismiss = { showProfileSheet = false },
            onSave = { uname, mobile, ign ->
                onCompleteMobileOnboarding(uname, mobile, ign)
                showProfileSheet = false
            }
        )
    }

    val popupNotice = remember(notices) {
        notices.filter { it.active && (it.showPopup || it.priority >= 2L) }
            .sortedWith(
                compareByDescending<Notice> { it.priority }
                    .thenByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            )
            .firstOrNull()
    }
    if (popupNotice != null && !showProfileSheet) {
        val popupVersionKey = remember(popupNotice) {
            "${popupNotice.id}_${popupNotice.updatedAt?.seconds ?: 0L}_${popupNotice.textEn.hashCode()}_${popupNotice.textBn.hashCode()}"
        }
        if (popupVersionKey != dismissedPopupNoticeKey) {
            HomeNoticePopupDialog(
                lang = lang,
                notice = popupNotice,
                onDismiss = { onDismissPopupNotice(popupVersionKey) }
            )
        }
    }
}

@Composable
private fun HomeNoticePopupDialog(
    lang: AppLang,
    notice: Notice,
    onDismiss: () -> Unit
) {
    val titleText = if (lang == AppLang.BN) {
        notice.titleBn.ifBlank { notice.titleEn.ifBlank { "জরুরি নোটিশ" } }
    } else {
        notice.titleEn.ifBlank { "Notice" }
    }
    val bodyText = if (lang == AppLang.BN) {
        notice.textBn.ifBlank { notice.textEn }
    } else {
        notice.textEn.ifBlank { notice.textBn }
    }
    val buttonText = AppStrings.tr(lang, "Got it", "বুঝেছি")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFFFFFFFF),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 400.dp)
                .testTag("home_notice_popup_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF59E0B),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = titleText,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = Color(0xFFE5E7EB))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp, max = 340.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                        color = Color(0xFF374151)
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF5820D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("home_notice_popup_got_it")
                ) {
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun GameModeCard(
    mode: GameMode,
    lang: AppLang,
    matchCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    ExpoCard(
        onClick = onClick,
        modifier = modifier.testTag("mode_card_${mode.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
        ) {
            CategoryThumbnailImage(
                bannerUrl = mode.bannerUrl,
                bannerKey = mode.bannerKey,
                contentDescription = mode.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            ModeTagPill(
                tag = mode.tag,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            )
        }
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (lang == AppLang.BN) mode.nameBn else mode.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = AppStrings.matchesFound(lang, matchCount),
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompleteProfileBottomSheet(
    lang: AppLang,
    initialUsername: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val expo = LocalExpoColors.current
    var username by remember { mutableStateOf(initialUsername) }
    var mobile by remember { mutableStateOf("") }
    var ign by remember { mutableStateOf("") }
    var usernameErr by remember { mutableStateOf<String?>(null) }
    var mobileErr by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = expo.cardBg,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Surface(
                modifier = Modifier.padding(vertical = 12.dp),
                color = expo.cardBorder,
                shape = RoundedCornerShape(50)
            ) {
                Box(Modifier.size(width = 44.dp, height = 4.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = AppStrings.tr(lang, "Complete Player Profile", "প্লেয়ার প্রোফাইল সম্পূর্ণ করুন"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = expo.accentAmber
            )
            Text(
                text = AppStrings.tr(
                    lang,
                    "Enter your Bangladesh mobile number (01XXXXXXXXX) and gaming nickname for match rooms & fast payouts.",
                    "ম্যাচ রুম অ্যাক্সেস এবং উত্তোলনের জন্য আপনার ১১ ডিজিটের মোবাইল নম্বর ও ইন-গেম নাম দিন।"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText
            )

            Column {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.take(20)
                        usernameErr = if (it.trim().length in 3..20) null else "Username must be 3-20 characters"
                    },
                    label = { Text("Username") },
                    singleLine = true,
                    isError = usernameErr != null,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_username_input")
                )
                if (usernameErr != null) {
                    Text(usernameErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                }
            }

            Column {
                OutlinedTextField(
                    value = mobile,
                    onValueChange = {
                        val filtered = it.filter { ch -> ch.isDigit() }.take(11)
                        mobile = filtered
                        mobileErr = when {
                            filtered.isEmpty() -> null
                            filtered.length < 11 -> "Enter complete 11-digit mobile number"
                            !AppStrings.isValidBdMobile(filtered) -> "Must be a valid BD number (e.g. 017xxxxxxxx)"
                            else -> null
                        }
                    },
                    label = { Text("Mobile Number (01XXXXXXXXX)") },
                    singleLine = true,
                    isError = mobileErr != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_mobile_input")
                )
                if (mobileErr != null) {
                    Text(mobileErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                }
            }

            OutlinedTextField(
                value = ign,
                onValueChange = { ign = it.take(30) },
                label = { Text("In-Game Name / Nickname") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_ign_input")
            )

            Spacer(Modifier.height(4.dp))

            GradientCtaButton(
                text = AppStrings.tr(lang, "Save & Continue", "সেভ করে এগিয়ে যান"),
                onClick = {
                    if (username.trim().length !in 3..20) {
                        usernameErr = "Username must be 3-20 characters"
                        return@GradientCtaButton
                    }
                    if (!AppStrings.isValidBdMobile(mobile)) {
                        mobileErr = "Enter valid 11-digit BD mobile (013..019)"
                        return@GradientCtaButton
                    }
                    onSave(username.trim(), mobile.trim(), ign.trim())
                },
                testTag = "onboarding_save_button"
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SupportQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    Surface(
        onClick = onClick,
        color = expo.inputBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
        modifier = modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun HomeGameCategoryCard(
    game: Game,
    lang: AppLang,
    eventCount: Int,
    modeCount: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    val titleText = if (lang == AppLang.BN) game.nameBn.ifBlank { game.name } else game.name
    val subtitleText = if (eventCount > 0) {
        AppStrings.tr(lang, "$eventCount Events", "${AppStrings.toBengaliDigits("$eventCount")}টি ইভেন্ট")
    } else {
        AppStrings.tr(lang, "$modeCount Modes", "${AppStrings.toBengaliDigits("$modeCount")}টি মোড")
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) expo.accentAmber.copy(alpha = 0.14f) else expo.cardBg,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) expo.accentAmber else expo.cardBorder
        ),
        shadowElevation = if (selected) 4.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 72.dp)
            .testTag("home_game_card_${game.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryThumbnailImage(
                bannerUrl = game.bannerUrl,
                bannerKey = game.bannerKey.ifBlank { game.id },
                contentDescription = titleText,
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) expo.accentAmber else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (eventCount > 0) expo.success.copy(alpha = 0.16f) else expo.inputBg
                ) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (eventCount > 0) expo.success else expo.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeEventMatchCard(
    match: TournamentMatch,
    games: List<Game>,
    modes: List<GameMode>,
    lang: AppLang,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    val isRoomFull = match.maxPlayers > 0L && match.joinedCount >= match.maxPlayers
    val isEnded = match.status == "COMPLETED" || match.eventBannerMode == "ENDED"
    val hasDelayedCountdown = match.countdownStartAtMillis > 0L && nowMillis < match.countdownStartAtMillis
    val statusText = when {
        isEnded -> AppStrings.tr(lang, "Ended", "শেষ")
        match.status == "LIVE" || match.eventBannerMode == "LIVE" -> AppStrings.tr(lang, "LIVE NOW", "লাইভ চলছে")
        isRoomFull -> AppStrings.tr(lang, "ROOM FULL", "রুম ফুল")
        match.eventBannerMode == "COMING_SOON" -> AppStrings.tr(lang, "Coming Soon", "শীঘ্রই আসছে")
        hasDelayedCountdown -> AppStrings.tr(
            lang,
            "Starts in ${AppStrings.formatMatchBannerCountdown(match.countdownStartAtMillis, nowMillis, lang)}",
            "শুরু ${AppStrings.formatMatchBannerCountdown(match.countdownStartAtMillis, nowMillis, lang)}"
        )
        match.scheduledAtMillis > nowMillis -> AppStrings.formatMatchBannerCountdown(match.scheduledAtMillis, nowMillis, lang)
        else -> AppStrings.tr(lang, "Coming Soon", "শীঘ্রই আসছে")
    }
    val statusColor = when {
        isEnded -> expo.success
        match.status == "LIVE" || match.eventBannerMode == "LIVE" -> expo.accentAmber
        isRoomFull -> expo.danger
        else -> InfoBlue
    }

    ExpoCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_event_card_${match.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatchThumbnailImage(
                    match = match,
                    games = games,
                    modes = modes,
                    contentDescription = match.gameName,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = match.gameName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = expo.accentAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = match.matchNumber,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = expo.mutedText
                        )
                    }
                    Text(
                        text = if (lang == AppLang.BN && match.titleBn.isNotBlank()) match.titleBn else match.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${match.modeName} • ${match.matchType} • ${match.joinedCount}/${match.maxPlayers}",
                    style = MaterialTheme.typography.labelSmall,
                    color = expo.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${AppStrings.tr(lang, "Win", "পুরস্কার")}: ${formatTk(match.prizePool, lang)} • ${AppStrings.tr(lang, "Fee", "ফি")}: ${if (match.entryFee <= 0.0) AppStrings.tr(lang, "Free", "ফ্রি") else formatTk(match.entryFee, lang)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = expo.accentAmber,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

