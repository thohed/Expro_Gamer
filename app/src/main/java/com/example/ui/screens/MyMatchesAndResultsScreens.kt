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
import androidx.compose.material.icons.Icons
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
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AppVersionUtil
import com.example.core.AvatarStorage
import com.example.core.ServerClock
import com.example.core.UiState
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep

@Composable
fun MyMatchesScreen(
    lang: AppLang,
    myMatchesState: UiState<List<UserMatchRef>>,
    allMatches: List<TournamentMatch>,
    games: List<Game> = emptyList(),
    modes: List<GameMode> = emptyList(),
    roomSecretsMap: Map<String, Result<RoomSecrets>>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onFetchRoom: (String) -> Unit,
    onOpenMatch: (TournamentMatch) -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    var selectedTab by remember { mutableStateOf("UPCOMING") }
    var prizePoolTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var nowMillis by remember { mutableLongStateOf(ServerClock.nowMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000L)
            nowMillis = ServerClock.nowMillis()
        }
    }
    val matchLookup = remember(allMatches) { allMatches.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AppStrings.tr(lang, "My Matches", "আমার ম্যাচসমূহ"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            AnimatedReloadButton(
                isRefreshing = isRefreshing,
                onRefresh = {
                    nowMillis = ServerClock.nowMillis()
                    onRefresh()
                },
                contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                testTag = "my_matches_reload_button"
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "UPCOMING" to AppStrings.tr(lang, "Upcoming", "আসন্ন"),
                "LIVE" to AppStrings.tr(lang, "Live", "লাইভ"),
                "COMPLETED" to AppStrings.tr(lang, "Completed", "সম্পন্ন")
            ).forEach { (key, label) ->
                val active = selectedTab == key
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) expo.accentAmber else expo.cardBg,
                    border = BorderStroke(1.dp, if (active) expo.accentAmber else expo.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clickable { selectedTab = key }
                        .testTag("my_matches_tab_$key")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            color = if (active) NavyDeep else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = {
                nowMillis = ServerClock.nowMillis()
                onRefresh()
            },
            modifier = Modifier.weight(1f)
        ) {
        when (myMatchesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = expo.accentAmber)
                }
            }
            is UiState.Error -> {
                EmptyStateView(
                    icon = Icons.Filled.WifiOff,
                    title = AppStrings.tr(lang, "Could not load your matches", "আপনার ম্যাচ লোড করা যায়নি"),
                    description = myMatchesState.message,
                    actionButtonText = AppStrings.tr(lang, "Retry", "আবার চেষ্টা করুন"),
                    onActionClick = onRefresh,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is UiState.Success -> {
                val filtered = myMatchesState.data.filter { ref ->
                    val liveStatus = matchLookup[ref.matchId]?.status ?: ref.status
                    when (selectedTab) {
                        "UPCOMING" -> liveStatus == "UPCOMING"
                        "LIVE" -> liveStatus == "LIVE"
                        else -> liveStatus in listOf("COMPLETED", "CANCELLED")
                    }
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.ReceiptLong, null, tint = expo.accentAmber, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                AppStrings.tr(lang, "No matches in this tab yet", "এই বিভাগে কোনো ম্যাচ নেই"),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.matchId }) { ref ->
                            val liveMatch = matchLookup[ref.matchId]
                            val secret = roomSecretsMap[ref.matchId]?.getOrNull()
                            val unlockAt = liveMatch?.roomUnlockAtMillis?.takeIf { it > 0L }
                                ?: (ref.scheduledAtMillis - ((liveMatch?.roomReleaseMinutesBefore ?: 5L) * 60_000L))
                            val canAutoFetch = (liveMatch?.roomReleased == true) || (unlockAt > 0L && ServerClock.nowMillis() >= unlockAt)
                            val hasValidSecret = secret != null && secret.roomId.isNotBlank() && secret.roomId != "TBD"

                            LaunchedEffect(ref.matchId, liveMatch?.roomReleased, liveMatch?.updatedAt, canAutoFetch) {
                                if (canAutoFetch && !hasValidSecret) {
                                    onFetchRoom(ref.matchId)
                                }
                            }

                            ExpoCard(
                                onClick = { liveMatch?.let(onOpenMatch) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val fallbackGameId = games.firstOrNull {
                                                it.name.equals(ref.gameName, ignoreCase = true) ||
                                                    it.nameBn.equals(ref.gameName, ignoreCase = true)
                                            }?.id.orEmpty()
                                            val fallbackModeId = modes.firstOrNull {
                                                it.name.equals(ref.modeName, ignoreCase = true) ||
                                                    it.nameBn.equals(ref.modeName, ignoreCase = true)
                                            }?.id.orEmpty()
                                            MatchThumbnailImage(
                                                match = liveMatch ?: TournamentMatch(
                                                    id = ref.matchId,
                                                    gameId = fallbackGameId,
                                                    gameName = ref.gameName,
                                                    modeId = fallbackModeId,
                                                    modeName = ref.modeName,
                                                    title = ref.title
                                                ),
                                                games = games,
                                                modes = modes,
                                                contentDescription = ref.title,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(ref.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${ref.matchNumber} • ${ref.modeName} • IGN: ${ref.inGameName}", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                            }
                                            Text(formatTk(liveMatch?.prizePool ?: ref.prizePool, lang), color = expo.accentAmber, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(AppStrings.formatDateTime(liveMatch?.scheduledAtMillis ?: ref.scheduledAtMillis), style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                            if (!hasValidSecret) {
                                                TextButton(
                                                    onClick = { onFetchRoom(ref.matchId) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                ) {
                                                    Text(
                                                        text = AppStrings.tr(lang, "Get Room ID", "রুম আইডি"),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = expo.accentAmber,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        if (liveMatch != null) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onOpenMatch(liveMatch) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, expo.cardBorder),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                ) {
                                                    Icon(Icons.Filled.VpnKey, null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = AppStrings.tr(lang, "Room Details", "রুম ডিটেইলস"),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { prizePoolTarget = liveMatch },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.5f)),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                        .testTag("my_match_prize_pool_${ref.matchId}")
                                                ) {
                                                    Icon(Icons.Filled.EmojiEvents, null, tint = expo.accentAmber, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = AppStrings.tr(lang, "Prize Pool", "প্রাইজ পুল"),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        if (hasValidSecret && secret != null) {
                                            Surface(
                                                color = expo.inputBg,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, expo.cardBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = "ID: ${secret.roomId}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Pass: ${secret.roomPassword}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = expo.accentAmber
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        OutlinedButton(
                                                            onClick = { copyToClipboard(context, "Room ID", secret.roomId) },
                                                            shape = RoundedCornerShape(8.dp),
                                                            border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.8f)),
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(34.dp)
                                                        ) {
                                                            Icon(Icons.Filled.ContentCopy, null, tint = expo.accentAmber, modifier = Modifier.size(14.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(
                                                                text = AppStrings.tr(lang, "Copy ID", "কপি আইডি"),
                                                                color = expo.accentAmber,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                        Button(
                                                            onClick = { copyToClipboard(context, "Password", secret.roomPassword) },
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = expo.accentAmber,
                                                                contentColor = NavyDeep
                                                            ),
                                                            shape = RoundedCornerShape(8.dp),
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(34.dp)
                                                        ) {
                                                            Icon(Icons.Filled.ContentCopy, null, tint = NavyDeep, modifier = Modifier.size(14.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(
                                                                text = AppStrings.tr(lang, "Copy Pass", "কপি পাস"),
                                                                color = NavyDeep,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (liveMatch != null) {
                                        MatchCountdownBanner(match = liveMatch, nowMillis = nowMillis, lang = lang)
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

    prizePoolTarget?.let { target ->
        PrizePoolDialog(
            match = target,
            lang = lang,
            onDismiss = { prizePoolTarget = null }
        )
    }
}

@Composable
fun ResultsScreen(
    lang: AppLang,
    modes: List<GameMode>,
    games: List<Game> = emptyList(),
    matches: List<TournamentMatch> = emptyList(),
    resultsState: UiState<List<MatchResult>>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenResult: (MatchResult) -> Unit
) {
    val expo = LocalExpoColors.current
    var selectedModeId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = AppStrings.tr(lang, "Result", "রেজাল্ট"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
            AnimatedReloadButton(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                testTag = "results_reload_button",
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val allActive = selectedModeId == null
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (allActive) expo.accentAmber else expo.cardBorder.copy(alpha = 0.45f),
                modifier = Modifier
                    .clickable { selectedModeId = null }
                    .testTag("result_tab_all")
            ) {
                Text(
                    "ALL MATCHES",
                    color = if (allActive) NavyDeep else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            modes.filter { it.active }.forEach { mode ->
                val active = selectedModeId == mode.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) expo.accentAmber else expo.cardBorder.copy(alpha = 0.45f),
                    modifier = Modifier.clickable { selectedModeId = mode.id }
                ) {
                    Text(
                        mode.name,
                        color = if (active) NavyDeep else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
        when (resultsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = expo.accentAmber) }
            is UiState.Error -> EmptyStateView(
                icon = Icons.Filled.WifiOff,
                title = AppStrings.tr(lang, "Could not load results", "রেজাল্ট লোড করা যায়নি"),
                description = resultsState.message,
                actionButtonText = AppStrings.tr(lang, "Retry", "আবার চেষ্টা করুন"),
                onActionClick = onRefresh,
                modifier = Modifier.fillMaxSize()
            )
            is UiState.Success -> {
                val list = resultsState.data.filter { selectedModeId == null || it.modeId == selectedModeId }
                if (list.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.EmojiEvents,
                        title = AppStrings.tr(lang, "No results published yet", "এখনো কোনো রেজাল্ট প্রকাশ হয়নি"),
                        description = AppStrings.tr(lang, "Completed match results will appear here once published.", "ম্যাচ শেষে রেজাল্ট প্রকাশ করা হলে এখানে দেখা যাবে।"),
                        actionButtonText = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                        onActionClick = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(list, key = { it.matchId }) { res ->
                        ExpoCard(
                            onClick = { onOpenResult(res) },
                            modifier = Modifier.fillMaxWidth().testTag("result_card_${res.matchId}")
                        ) {
                            Box {
                                Surface(
                                    color = expo.success,
                                    shape = RoundedCornerShape(bottomStart = 12.dp, topEnd = 18.dp),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = res.matchNumber,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val (resUrl, resKey) = remember(res, games, modes, matches) {
                                            AppVersionUtil.resolveResultBanner(
                                                result = res,
                                                games = games,
                                                modes = modes,
                                                matches = matches,
                                                localFileChecker = AvatarStorage::isLocalFileReadable
                                            )
                                        }
                                        Surface(shape = RoundedCornerShape(10.dp), modifier = Modifier.size(54.dp)) {
                                            CategoryThumbnailImage(
                                                bannerUrl = resUrl,
                                                bannerKey = resKey,
                                                contentDescription = res.modeName,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.padding(end = 68.dp)) {
                                            Text(res.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(4.dp))
                                            Text(res.modeName, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFB923C))
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Surface(color = expo.inputBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("WIN PRIZE", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                                Text("${res.prizePool.toLong()} TK", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        Surface(color = expo.inputBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("PER KILL", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                                Text("${res.perKillReward.toLong()}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        Surface(color = expo.inputBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("ENTRY FEE", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                                Text("${res.entryFee.toLong()}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                        Text(res.matchType, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                        Text(res.mapName, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                                        Text(res.platform, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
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

@Composable
fun ResultDetailScreen(
    lang: AppLang,
    result: MatchResult,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit
) {
    val expo = LocalExpoColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBackHeader(
            title = AppStrings.tr(lang, "Match result", "ম্যাচ রেজাল্ট"),
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedReloadButton(
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                        testTag = "result_detail_reload_button"
                    )
                    Surface(color = expo.cardBg, shape = RoundedCornerShape(50), border = BorderStroke(1.dp, expo.cardBorder)) {
                        Text(result.matchNumber, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        )

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(expo.invoiceGradient)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(result.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("PRIZE POOL", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(0.75f))
                                    Text(formatTk(result.prizePool), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = expo.accentAmber)
                                }
                            }
                            Surface(color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("PER KILL", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(0.75f))
                                    Text(formatTk(result.perKillReward), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                            Surface(color = Color.White.copy(alpha = 0.08f), shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("ENTRY FEE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(0.75f))
                                    Text(formatTk(result.entryFee), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            if (result.podium.isNotEmpty()) {
                item {
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("TOP PLAYERS", style = MaterialTheme.typography.labelLarge, color = expo.mutedText)
                            Spacer(Modifier.height(14.dp))
                            val first = result.podium.getOrNull(0)
                            val second = result.podium.getOrNull(1)
                            val third = result.podium.getOrNull(2)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                second?.let { PodiumSlot(it, Color(0xFF9CA3AF), 52, Modifier.weight(1f)) }
                                first?.let { PodiumSlot(it, expo.accentAmber, 64, Modifier.weight(1f)) }
                                third?.let { PodiumSlot(it, Color(0xFFB45309), 48, Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.tr(lang, "All players", "সব প্লেয়ার"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${result.totalPlayers} players", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                }
            }

            items(result.entries) { e ->
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (e.rank == 1L) expo.accentAmber else expo.cardBorder,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "${e.rank}",
                                    color = if (e.rank == 1L) NavyDeep else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.inGameName.ifBlank { e.username }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${e.kills} kills", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                        }
                        if (e.isWinner) {
                            Surface(
                                color = expo.accentAmber.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.padding(end = 10.dp)
                            ) {
                                Text("WINNER", color = expo.accentAmber, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                        Text(formatTk(e.winnings), color = expo.success, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PodiumSlot(entry: ResultPlayerEntry, badgeColor: Color, sizeDp: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = badgeColor, modifier = Modifier.size(sizeDp.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text("${entry.rank}", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(entry.inGameName.ifBlank { entry.username }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${formatTk(entry.winnings)} • ${entry.kills} kills", style = MaterialTheme.typography.bodySmall, color = LocalExpoColors.current.mutedText)
    }
}
