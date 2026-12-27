package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.model.*
import com.example.ui.components.AnimatedReloadButton
import com.example.ui.components.ExpoCard
import com.example.ui.components.ExpoPullToRefreshContainer
import com.example.ui.components.TopBackHeader
import com.example.ui.components.formatTk
import com.example.ui.components.normalizeExternalUrl
import com.example.ui.components.openExternalUrl
import com.example.ui.components.openPhoneDialer
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep

@Composable
fun LeaderboardScreen(
    lang: AppLang,
    leaderboards: Map<String, Leaderboard>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    var period by remember { mutableStateOf("DAILY") }
    val entries = leaderboards[period]?.entries?.sortedBy { it.rank } ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "Leaderboard", "লিডারবোর্ড"),
            onBack = onBack,
            trailing = {
                AnimatedReloadButton(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    testTag = "leaderboard_reload_button"
                )
            }
        )

        // Daily / Weekly / Monthly Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, label) ->
                val active = period == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (active) Modifier.background(expo.leaderboardTabGradient)
                            else Modifier.background(expo.cardBg)
                        )
                        .clickable { period = key }
                        .testTag("leaderboard_tab_$key"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else expo.mutedText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 480.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            if (entries.size >= 3) {
                item {
                    val p1 = entries[0]
                    val p2 = entries[1]
                    val p3 = entries[2]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        LeaderboardPodiumCard(p2, "#2", 185.dp, lang, Modifier.weight(1f))
                        LeaderboardPodiumCard(p1, "#1", 210.dp, lang, Modifier.weight(1f))
                        LeaderboardPodiumCard(p3, "#3", 180.dp, lang, Modifier.weight(1f))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Rank", color = expo.mutedText, style = MaterialTheme.typography.labelMedium)
                    Text("Player", color = expo.mutedText, style = MaterialTheme.typography.labelMedium)
                    Text("Won", color = expo.mutedText, style = MaterialTheme.typography.labelMedium)
                }
            }

            items(entries.drop(if (entries.size >= 3) 3 else 0), key = { "${period}_${it.rank}_${it.username}" }) { row ->
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val rankStr = if (lang == AppLang.BN) AppStrings.toBengaliDigits("${row.rank}") else "${row.rank}"
                        Text(rankStr, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(30.dp))
                        Surface(shape = CircleShape, color = expo.inputBg, modifier = Modifier.size(38.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(row.username.take(1).uppercase(), color = expo.accentAmber, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.username, fontWeight = FontWeight.Bold)
                            val killsMatchesStr = if (lang == AppLang.BN) {
                                "${AppStrings.toBengaliDigits("${row.kills}")} কিল | ${AppStrings.toBengaliDigits("${row.matches}")} ম্যাচ"
                            } else {
                                "${row.kills} kills | ${row.matches} matches"
                            }
                            Text(killsMatchesStr, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                        }
                        Text(formatTk(row.wonAmount, lang), color = expo.accentAmber, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun LeaderboardPodiumCard(
    entry: LeaderboardEntry,
    badge: String,
    heightDp: androidx.compose.ui.unit.Dp,
    lang: AppLang,
    modifier: Modifier = Modifier
) {
    val expo = LocalExpoColors.current
    ExpoCard(modifier = modifier.height(heightDp)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(badge, color = expo.accentAmber, fontWeight = FontWeight.ExtraBold)
            Surface(
                shape = CircleShape,
                border = BorderStroke(2.dp, expo.success),
                color = if (entry.avatarUrl.isNotBlank()) expo.inputBg else Color(0xFF010000),
                modifier = Modifier.size(52.dp)
            ) {
                if (entry.avatarUrl.isNotBlank()) {
                    AsyncImage(model = entry.avatarUrl, contentDescription = entry.username, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Image(painter = painterResource(R.drawable.ic_expo_gamer_logo), contentDescription = entry.username, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(2.dp))
                }
            }
            Text(entry.username, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            Text(formatTk(entry.wonAmount, lang), color = expo.accentAmber, fontWeight = FontWeight.ExtraBold)
            val kStr = if (lang == AppLang.BN) "${AppStrings.toBengaliDigits("${entry.kills}")} কিল" else "${entry.kills} kills"
            Text(kStr, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
        }
    }
}

@Composable
fun NotificationsScreen(
    lang: AppLang,
    notifications: List<AppNotification>,
    seenIds: Set<String>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenMatch: (String) -> Unit,
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    var selectedCategory by remember { mutableStateOf("ALL") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val latestMarkAllRead by rememberUpdatedState(onMarkAllRead)
    DisposableEffect(Unit) {
        onDispose {
            latestMarkAllRead()
        }
    }

    fun categoryFor(type: String): String = when (type.uppercase()) {
        "PAYMENT", "DEPOSIT", "WITHDRAW", "REFUND" -> "PAYMENT"
        "ROOM_RELEASED", "MATCH_STARTING", "MATCH_ENDED" -> "MATCH"
        "PRIZE_CREDITED", "REWARD", "PROMO" -> "REWARD"
        else -> "NOTICE"
    }

    val unreadAll = remember(notifications, seenIds) { notifications.count { it.id !in seenIds } }
    val unreadByCat = remember(notifications, seenIds) {
        mapOf(
            "ALL" to notifications.count { it.id !in seenIds },
            "PAYMENT" to notifications.count { categoryFor(it.type) == "PAYMENT" && it.id !in seenIds },
            "MATCH" to notifications.count { categoryFor(it.type) == "MATCH" && it.id !in seenIds },
            "REWARD" to notifications.count { categoryFor(it.type) == "REWARD" && it.id !in seenIds },
            "NOTICE" to notifications.count { categoryFor(it.type) == "NOTICE" && it.id !in seenIds },
        )
    }

    val filteredNotifications = remember(notifications, selectedCategory) {
        if (selectedCategory == "ALL") notifications
        else notifications.filter { categoryFor(it.type) == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header Row with Mark All Read action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onMarkAllRead()
                    onBack()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = AppStrings.tr(lang, "Back", "ফিরে যান"),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = AppStrings.tr(lang, "Notifications", "নোটিফিকেশন"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            AnimatedReloadButton(
                isRefreshing = isRefreshing,
                onRefresh = {
                    nowMillis = System.currentTimeMillis()
                    onRefresh()
                },
                contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                testTag = "notifications_reload_button"
            )
            TextButton(
                onClick = onMarkAllRead,
                enabled = notifications.isNotEmpty() && unreadAll > 0,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("notifications_mark_all_read")
            ) {
                Text(
                    text = if (unreadAll > 0) {
                        AppStrings.tr(lang, "Mark all read", "সব পড়া হয়েছে")
                    } else {
                        AppStrings.tr(lang, "All Seen ✓", "সব দেখা হয়েছে ✓")
                    },
                    color = if (unreadAll > 0) expo.accentAmber else expo.success,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Category Tabs
        val tabs = listOf(
            "ALL" to AppStrings.tr(lang, "All", "সব"),
            "PAYMENT" to AppStrings.tr(lang, "Payment", "পেমেন্ট"),
            "MATCH" to AppStrings.tr(lang, "Match", "ম্যাচ"),
            "REWARD" to AppStrings.tr(lang, "Reward", "রিওয়ার্ড"),
            "NOTICE" to AppStrings.tr(lang, "Notice", "ঘোষণা")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            tabs.forEach { (key, label) ->
                val isSelected = selectedCategory == key
                val tabUnread = unreadByCat[key] ?: 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { selectedCategory = key }
                        .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                        .testTag("notif_tab_$key")
                ) {
                    BadgedBox(
                        badge = {
                            if (tabUnread > 0) {
                                Badge(
                                    containerColor = Color(0xFFEF4444),
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        if (lang == AppLang.BN) AppStrings.toBengaliDigits("$tabUnread") else "$tabUnread"
                                    )
                                }
                            }
                        }
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else expo.mutedText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isSelected) expo.accentAmber else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = expo.cardBorder)

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = {
                nowMillis = System.currentTimeMillis()
                onRefresh()
            },
            modifier = Modifier.weight(1f)
        ) {
            if (filteredNotifications.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.NotificationsNone, null, tint = expo.mutedText, modifier = Modifier.size(44.dp))
                        Text(
                            AppStrings.tr(lang, "No notifications in this category.", "এই বিভাগে কোনো নোটিফিকেশন নেই।"),
                            color = expo.mutedText
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 480.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                items(filteredNotifications, key = { it.id }) { n ->
                    val isUnread = n.id !in seenIds
                    val cat = categoryFor(n.type)
                    val (badgeText, badgeBg) = when (cat) {
                        "PAYMENT" -> AppStrings.tr(lang, "Payment", "পেমেন্ট") to expo.success
                        "MATCH" -> AppStrings.tr(lang, "Match", "ম্যাচ") to expo.accentAmber
                        "REWARD" -> AppStrings.tr(lang, "Reward", "রিওয়ার্ড") to InfoBlue
                        else -> AppStrings.tr(lang, "Notice", "ঘোষণা") to Color(0xFFDC2626)
                    }
                    val badgeTextColor = if (cat == "MATCH") NavyDeep else Color.White
                    val createdMillis = n.createdAt?.toDate()?.time ?: 0L
                    val timeLabel = AppStrings.formatNotificationTimestamp(createdMillis, nowMillis, lang)

                    ExpoCard(
                        onClick = {
                            onMarkNotificationRead(n.id)
                            if (n.matchId.isNotBlank()) {
                                onOpenMatch(n.matchId)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notif_card_${n.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = badgeTextColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (timeLabel.isNotBlank()) {
                                    Text(
                                        text = timeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = expo.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                if (isUnread) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(expo.accentAmber)
                                    )
                                } else {
                                    Text(
                                        text = AppStrings.tr(lang, "Seen ✓", "দেখা হয়েছে ✓"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expo.success,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Text(
                                text = if (lang == AppLang.BN) n.titleBn.ifBlank { n.titleEn } else n.titleEn.ifBlank { n.titleBn },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (lang == AppLang.BN) n.bodyBn.ifBlank { n.bodyEn } else n.bodyEn.ifBlank { n.bodyBn },
                                style = MaterialTheme.typography.bodyMedium,
                                color = expo.mutedText
                            )
                            if (n.matchId.isNotBlank()) {
                                Text(
                                    text = AppStrings.tr(lang, "Tap to view match & Room ID ->", "ম্যাচ ও রুম আইডি দেখতে ট্যাপ করুন ->"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = expo.accentAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun SupportScreen(
    lang: AppLang,
    settings: AppSettings,
    tickets: List<SupportTicket>,
    isBusy: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onSubmitTicket: (subject: String, category: String, message: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    var subject by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Deposit/Withdraw") }
    var message by remember { mutableStateOf("") }
    var subjectErr by remember { mutableStateOf<String?>(null) }
    var messageErr by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "24/7 Customer Support", "২৪/৭ কাস্টমার সাপোর্ট"),
            onBack = onBack,
            trailing = {
                AnimatedReloadButton(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    testTag = "support_reload_button"
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val channels = buildList {
                if (settings.supportPhone.isNotBlank()) {
                    add(Triple(AppStrings.tr(lang, "Call (${settings.supportPhone})", "কল (${settings.supportPhone})"), expo.accentAmber, Icons.Filled.Call) to {
                        openPhoneDialer(context, settings.supportPhone)
                    })
                }
                if (settings.telegramUrl.isNotBlank()) {
                    add(Triple("Telegram", InfoBlue, Icons.Filled.Send) to {
                        openExternalUrl(context, normalizeExternalUrl(settings.telegramUrl, isTelegram = true))
                    })
                }
                if (settings.whatsappUrl.isNotBlank()) {
                    add(Triple("WhatsApp", expo.success, Icons.Filled.Chat) to {
                        openExternalUrl(context, normalizeExternalUrl(settings.whatsappUrl, isWhatsApp = true))
                    })
                }
                if (settings.messengerUrl.isNotBlank()) {
                    add(Triple("Messenger", InfoBlue, Icons.Filled.Forum) to {
                        openExternalUrl(context, normalizeExternalUrl(settings.messengerUrl))
                    })
                }
            }

            if (channels.isEmpty()) {
                Text(
                    text = AppStrings.tr(lang, "Use the support ticket form below to contact staff.", "সাপোর্টের সাথে যোগাযোগ করতে নিচের টিকেট ফর্ম ব্যবহার করুন।"),
                    style = MaterialTheme.typography.bodySmall,
                    color = expo.mutedText
                )
            } else {
                val rows = if (channels.size > 3) channels.chunked(2) else listOf(channels)
                rows.forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { (meta, action) ->
                            SupportChannelButton(
                                title = meta.first,
                                color = meta.second,
                                icon = meta.third,
                                modifier = Modifier.weight(1f),
                                onClick = action
                            )
                        }
                        if (rowItems.size == 1 && rows.size > 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(AppStrings.tr(lang, "Create Support Ticket", "সাপোর্ট টিকেট তৈরি করুন"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Deposit/Withdraw", "Room/Match", "eFootball Dispute").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, maxLines = 1, softWrap = false) })
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = subject,
                            onValueChange = {
                                subject = it.take(80)
                                subjectErr = if (it.trim().length >= 3) null else "Enter descriptive subject"
                            },
                            label = { Text("Subject (e.g. Deposit TrxID issue)") },
                            singleLine = true,
                            isError = subjectErr != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (subjectErr != null) {
                            Text(subjectErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = message,
                            onValueChange = {
                                message = it.take(1000)
                                messageErr = if (it.trim().length >= 5) null else "Describe your issue with Match # or TrxID"
                            },
                            label = { Text("Describe your issue (Include Match # or TrxID)") },
                            minLines = 3,
                            isError = messageErr != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (messageErr != null) {
                            Text(messageErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                        }
                    }

                    Button(
                        onClick = {
                            var valid = true
                            if (subject.trim().length < 3) {
                                subjectErr = "Enter subject"
                                valid = false
                            }
                            if (message.trim().length < 5) {
                                messageErr = "Describe your issue"
                                valid = false
                            }
                            if (!valid) return@Button
                            onSubmitTicket(subject.trim(), category, message.trim())
                            subject = ""
                            message = ""
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(AppStrings.tr(lang, "Submit Ticket", "টিকেট সাবমিট করুন"), fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (tickets.isNotEmpty()) {
                Text(AppStrings.tr(lang, "My Tickets", "আমার টিকেটসমূহ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                tickets.forEach { t ->
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t.subject, fontWeight = FontWeight.Bold)
                                Text(
                                    t.status,
                                    color = if (t.status == "RESOLVED") expo.success else expo.accentAmber,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Text(t.message, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                            if (t.adminReply.isNotBlank()) {
                                Surface(color = expo.success.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text("Staff Reply: ${t.adminReply}", color = expo.success, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportChannelButton(
    title: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.Forum,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ExpoCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = color)
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DeveloperProfileScreen(lang: AppLang, settings: AppSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        TopBackHeader(title = AppStrings.tr(lang, "Developer Profile", "ডেভেলপার পরিচিতি"), onBack = onBack)
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .align(Alignment.CenterHorizontally)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExpoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF010000),
                        border = BorderStroke(2.dp, expo.accentAmber),
                        modifier = Modifier.size(86.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_expo_gamer_logo),
                            contentDescription = "Expo Gamer",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                    Text("Expo Gamer Esports Platform", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Version ${com.example.BuildConfig.VERSION_NAME} (Latest: ${settings.latestAppVersion.ifBlank { settings.forceUpdateVersion }}) • Bangladesh Esports Edition",
                        color = expo.mutedText
                    )
                    HorizontalDivider(color = expo.cardBorder)
                    Text(
                        "Built with Kotlin, Jetpack Compose, Material 3, Firebase Auth & Cloud Firestore with Zero-Trust RBAC and real-time room credential vaults.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = expo.mutedText
                    )
                    if (settings.telegramUrl.isNotBlank()) {
                        Button(
                            onClick = { openExternalUrl(context, normalizeExternalUrl(settings.telegramUrl, isTelegram = true)) },
                            colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Join Official Telegram", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
