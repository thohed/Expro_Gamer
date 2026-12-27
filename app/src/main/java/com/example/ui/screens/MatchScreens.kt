package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AvatarStorage
import com.example.core.GameIdentity
import com.example.core.MatchCardPhase
import com.example.core.MatchCardStateResolver
import com.example.core.ServerClock
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MatchListScreen(
    lang: AppLang,
    game: Game?,
    mode: GameMode?,
    games: List<Game> = emptyList(),
    modes: List<GameMode> = emptyList(),
    matches: List<TournamentMatch>,
    joinedMatchIds: Set<String>,
    uploadedScreenshotMatchIds: Set<String> = emptySet(),
    publishedResultMatchIds: Set<String> = emptySet(),
    isBusy: Boolean = false,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit,
    onOpenMatchDetail: (TournamentMatch) -> Unit,
    onViewResult: (TournamentMatch) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onUploadScreenshot: (matchId: String, screenshotUri: String, onComplete: (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) }
) {
    val expo = LocalExpoColors.current
    var statusFilter by remember { mutableStateOf("ALL") }
    var feeFilter by remember { mutableStateOf("ALL") }
    var typeFilter by remember { mutableStateOf("ALL") }
    var prizePoolTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var screenshotTarget by remember { mutableStateOf<TournamentMatch?>(null) }
    var nowMillis by remember { mutableLongStateOf(ServerClock.nowMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = ServerClock.nowMillis()
        }
    }

    val filtered = remember(matches, mode, statusFilter, feeFilter, typeFilter) {
        matches.filter { m ->
            val modeOk = mode == null || m.modeId == mode.id
            val isEnded = m.status == "COMPLETED" || m.eventBannerMode == "ENDED"
            val statusOk = when (statusFilter) {
                "ACTIVE" -> m.status in listOf("UPCOMING", "LIVE") && !isEnded
                "ENDED" -> isEnded
                else -> m.status in listOf("UPCOMING", "LIVE", "COMPLETED")
            }
            val feeOk = when (feeFilter) {
                "FREE" -> m.entryFee == 0.0
                "PAID" -> m.entryFee > 0.0
                else -> true
            }
            val typeOk = typeFilter == "ALL" ||
                m.matchType.contains(typeFilter, ignoreCase = true) ||
                m.modeName.contains(typeFilter, ignoreCase = true)
            modeOk && statusOk && feeOk && typeOk
        }.sortedWith(
            compareBy<TournamentMatch> { m ->
                val isEnded = m.status == "COMPLETED" || m.eventBannerMode == "ENDED"
                when {
                    m.status == "LIVE" && !isEnded -> 0
                    m.status == "UPCOMING" && !isEnded -> 1
                    isEnded -> 2
                    else -> 3
                }
            }.thenBy { it.scheduledAtMillis }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBackHeader(
            title = if (lang == AppLang.BN) (mode?.nameBn ?: game?.nameBn ?: "ম্যাচ তালিকা")
            else (mode?.name ?: game?.name ?: "Matches"),
            onBack = onBack,
            trailing = {
                AnimatedReloadButton(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        nowMillis = ServerClock.nowMillis()
                        onRefresh()
                    },
                    contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    testTag = "match_list_reload_button"
                )
            }
        )

        if (mode != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = expo.cardBg,
                border = BorderStroke(1.dp, expo.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(68.dp, 48.dp)
                    ) {
                        CategoryThumbnailImage(
                            bannerUrl = mode.bannerUrl,
                            bannerKey = mode.bannerKey,
                            contentDescription = mode.name,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (lang == AppLang.BN) mode.nameBn else mode.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ModeTagPill(tag = mode.tag)
                        }
                        Text(
                            text = "${mode.defaultType} • ${game?.name ?: "Game"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = expo.mutedText
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to AppStrings.tr(lang, "All", "সব"),
                "ACTIVE" to AppStrings.tr(lang, "Open / Live", "ওপেন / লাইভ"),
                "ENDED" to AppStrings.tr(lang, "Ended", "শেষ")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("filter_status_$key")
                )
            }
            listOf("FREE" to "Free", "PAID" to "Paid").forEach { (key, label) ->
                FilterChip(
                    selected = feeFilter == key,
                    onClick = { feeFilter = if (feeFilter == key) "ALL" else key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("filter_fee_$key")
                )
            }
            listOf(
                "ALL" to "Any Type",
                "Solo" to "Solo",
                "Duo" to "Duo",
                "Squad" to "Squad",
                "Custom" to "Custom",
                "Tournament" to "Tournament",
                "Solo vs Solo" to "Solo vs Solo",
                "Duo vs Duo" to "Duo vs Duo"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = typeFilter == key,
                    onClick = { typeFilter = key },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("filter_type_$key")
                )
            }
        }

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = {
                nowMillis = ServerClock.nowMillis()
                onRefresh()
            },
            modifier = Modifier.weight(1f)
        ) {
            if (isLoading && matches.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = expo.accentAmber)
                }
            } else if (errorMessage != null && matches.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.WifiOff,
                    title = AppStrings.tr(lang, "Could not load matches", "ম্যাচ লোড করা যায়নি"),
                    description = errorMessage,
                    actionButtonText = AppStrings.tr(lang, "Retry", "আবার চেষ্টা করুন"),
                    onActionClick = {
                        nowMillis = ServerClock.nowMillis()
                        onRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.SportsEsports,
                    title = AppStrings.tr(lang, "No matches found", "কোনো ম্যাচ পাওয়া যায়নি"),
                    description = AppStrings.tr(lang, "Check back soon or try selecting another mode/filter.", "অন্য কোনো মোড অথবা ফিল্টার চেষ্টা করে দেখুন।"),
                    actionButtonText = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    onActionClick = {
                        nowMillis = ServerClock.nowMillis()
                        onRefresh()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(filtered, key = { it.id }) { match ->
                        val isJoinedMatch = match.id in joinedMatchIds
                        val hasScreenshot = match.id in uploadedScreenshotMatchIds
                        MatchCard(
                            match = match,
                            games = games.ifEmpty { listOfNotNull(game) },
                            modes = modes.ifEmpty { listOfNotNull(mode) },
                            lang = lang,
                            nowMillis = nowMillis,
                            isJoined = isJoinedMatch,
                            hasUploadedScreenshot = hasScreenshot,
                            onOpenPrizePool = { prizePoolTarget = match },
                            onLockedRoomClick = {
                                onShowMessage(
                                    AppStrings.tr(lang, "Please join the match first", "আগে ম্যাচে জয়েন করুন")
                                )
                            },
                            onOpenScreenshotUpload = { screenshotTarget = match },
                            onViewResult = {
                                if (match.id in publishedResultMatchIds) {
                                    onViewResult(match)
                                } else {
                                    onShowMessage(
                                        AppStrings.tr(lang, "Result has not been published yet", "রেজাল্ট এখনো প্রকাশ হয়নি")
                                    )
                                }
                            },
                            onClick = { onOpenMatchDetail(match) }
                        )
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

    screenshotTarget?.let { target ->
        MatchScreenshotUploadDialog(
            match = target,
            lang = lang,
            isUploading = isBusy,
            onDismiss = { screenshotTarget = null },
            onSubmit = { encodedUri, onDone ->
                onUploadScreenshot(target.id, encodedUri) { success ->
                    onDone(success)
                    if (success) {
                        screenshotTarget = null
                    }
                }
            }
        )
    }
}

@Composable
private fun MatchCard(
    match: TournamentMatch,
    games: List<Game> = emptyList(),
    modes: List<GameMode> = emptyList(),
    lang: AppLang,
    nowMillis: Long,
    isJoined: Boolean,
    hasUploadedScreenshot: Boolean = false,
    onOpenPrizePool: () -> Unit,
    onLockedRoomClick: () -> Unit = {},
    onOpenScreenshotUpload: () -> Unit = {},
    onViewResult: () -> Unit = {},
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    val progress = (match.joinedCount.toFloat() / match.maxPlayers.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val spotsLeft = (match.maxPlayers - match.joinedCount).coerceAtLeast(0L)
    val cardState = MatchCardStateResolver.resolve(
        match = match,
        serverNowMillis = nowMillis,
        isJoined = isJoined,
        hasUploadedScreenshot = hasUploadedScreenshot
    )
    val isRoomFull = cardState.isRoomFull
    val isEnded = cardState.phase == MatchCardPhase.FINISHED
    val isRunning = cardState.phase == MatchCardPhase.RUNNING
    val isCancelled = cardState.phase == MatchCardPhase.CANCELLED

    val cardClickAction: () -> Unit = {
        when {
            isEnded && isJoined && !hasUploadedScreenshot -> onOpenScreenshotUpload()
            isEnded -> onViewResult()
            isRunning && !isJoined -> onLockedRoomClick()
            isCancelled -> {}
            else -> onClick()
        }
    }

    ExpoCard(
        onClick = cardClickAction,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("match_card_${match.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(50.dp)
                    ) {
                        MatchThumbnailImage(
                            match = match,
                            games = games,
                            modes = modes,
                            contentDescription = match.gameName,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (lang == AppLang.BN && match.titleBn.isNotBlank()) match.titleBn else match.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = AppStrings.formatDateTime(match.scheduledAtMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.accentAmber
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = when {
                                isEnded -> Color(0xFF059669)
                                match.status == "LIVE" -> expo.accentAmber
                                else -> expo.success
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = match.matchNumber,
                                color = if (match.status == "LIVE" && !isEnded) NavyDeep else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (isRoomFull && !isEnded && !isCancelled) {
                            Surface(
                                color = expo.danger.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = AppStrings.tr(lang, "ROOM FULL", "রুম ফুল"),
                                    color = expo.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatChip("WIN PRIZE", formatTk(match.prizePool, lang), expo.accentAmber, Modifier.weight(1f))
                    StatChip(
                        if (match.eFootball) "PER GOAL" else "PER KILL",
                        formatTk(match.perKillReward, lang),
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                    StatChip(
                        "ENTRY FEE",
                        if (match.entryFee == 0.0) "FREE" else formatTk(match.entryFee, lang),
                        if (match.entryFee == 0.0) expo.success else MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = match.matchType,
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = match.mapName,
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = match.platform.uppercase(),
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = if (isRoomFull && !isJoined) expo.danger else expo.accentAmber,
                                trackColor = expo.cardBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val spotsText = when {
                                    isRoomFull -> AppStrings.tr(
                                        lang,
                                        "ROOM FULL • All ${match.maxPlayers} spots filled",
                                        "রুম ফুল • সব ${AppStrings.toBengaliDigits(match.maxPlayers.toString())}টি সিট পূর্ণ"
                                    )
                                    lang == AppLang.BN -> "আর মাত্র ${AppStrings.toBengaliDigits(spotsLeft.toString())} টি সিট বাকি"
                                    else -> "Only $spotsLeft spots are left"
                                }
                                Text(
                                    text = spotsText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isRoomFull) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isRoomFull) expo.danger else expo.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (lang == AppLang.BN) {
                                        "${AppStrings.toBengaliDigits(match.joinedCount.toString())}/${AppStrings.toBengaliDigits(match.maxPlayers.toString())}"
                                    } else {
                                        "${match.joinedCount}/${match.maxPlayers}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRoomFull) expo.danger else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        val ctaEnabled = cardState.canJoin
                        val ctaLabel = when {
                            isCancelled -> AppStrings.tr(lang, "Cancelled", "বাতিল")
                            cardState.showJoinedDisabledBadge -> AppStrings.tr(lang, "Joined", "জয়েন হয়েছে")
                            isEnded -> AppStrings.tr(lang, "Ended", "শেষ")
                            isRunning -> AppStrings.tr(lang, "Running", "ম্যাচ চলছে")
                            isRoomFull -> AppStrings.tr(lang, "Room Full", "রুম ফুল")
                            else -> AppStrings.tr(lang, "Join", "জয়েন")
                        }
                        val disabledBg = when {
                            cardState.showJoinedDisabledBadge -> expo.success
                            isRunning -> Color(0xFFF97316).copy(alpha = 0.22f)
                            isRoomFull -> expo.danger.copy(alpha = 0.2f)
                            else -> expo.cardBorder
                        }
                        val disabledFg = when {
                            cardState.showJoinedDisabledBadge -> Color.White
                            isRunning -> Color(0xFFF97316)
                            isRoomFull -> expo.danger
                            else -> expo.mutedText
                        }
                        Button(
                            onClick = onClick,
                            enabled = ctaEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isJoined) expo.success else expo.accentAmber,
                                contentColor = if (isJoined) Color.White else NavyDeep,
                                disabledContainerColor = disabledBg,
                                disabledContentColor = disabledFg
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("match_card_join_${match.id}")
                        ) {
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                when {
                    // STATE 4: Match Finished
                    isEnded -> {
                        if (cardState.canUploadScreenshot) {
                            // Joined user, screenshot NOT yet uploaded
                            Button(
                                onClick = onOpenScreenshotUpload,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = expo.accentAmber,
                                    contentColor = NavyDeep
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("match_card_upload_screenshot_${match.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "আপনার স্ক্রিনশট জমা দিন",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            // Not joined OR joined & screenshot successfully uploaded -> View Result only
                            OutlinedButton(
                                onClick = onViewResult,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("match_card_view_result_${match.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = expo.accentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "View Result",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // STATES 1, 2, 3: Upcoming / Running
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val roomUnlocked = cardState.canOpenRoomDetails
                            OutlinedButton(
                                onClick = {
                                    if (roomUnlocked) onClick() else onLockedRoomClick()
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (roomUnlocked) expo.cardBorder else expo.cardBorder.copy(alpha = 0.6f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("match_card_room_details_${match.id}")
                            ) {
                                Icon(
                                    imageVector = if (roomUnlocked) Icons.Filled.VpnKey else Icons.Filled.Lock,
                                    contentDescription = if (roomUnlocked) {
                                        AppStrings.tr(lang, "Room Details", "রুম ডিটেইলস")
                                    } else {
                                        AppStrings.tr(lang, "Locked", "লক করা")
                                    },
                                    tint = if (roomUnlocked) Color(0xFF38BDF8) else expo.mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = AppStrings.tr(lang, "Room Details", "রুম ডিটেইলস"),
                                    color = if (roomUnlocked) MaterialTheme.colorScheme.onSurface else expo.mutedText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenPrizePool,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("match_card_prize_pool_${match.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = AppStrings.tr(lang, "Prize Pool", "প্রাইজ পুল"),
                                    color = MaterialTheme.colorScheme.onSurface,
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

            MatchCountdownBanner(match = match, nowMillis = nowMillis, lang = lang)
        }
    }
}

@Composable
fun MatchCountdownBanner(
    match: TournamentMatch,
    nowMillis: Long,
    lang: AppLang,
    modifier: Modifier = Modifier
) {
    val isEnded = match.status == "COMPLETED" || match.eventBannerMode == "ENDED"
    val isCancelled = match.status == "CANCELLED"
    val isPastStart = match.scheduledAtMillis > 0L && nowMillis >= match.scheduledAtMillis
    val isRunning = !isEnded && !isCancelled && (match.status == "LIVE" || match.eventBannerMode == "LIVE" || isPastStart)
    val hasDelayedCountdown = match.countdownStartAtMillis > 0L && nowMillis < match.countdownStartAtMillis

    val (brush, text) = when {
        isCancelled -> {
            Brush.horizontalGradient(listOf(Color(0xFF6B7280), Color(0xFF4B5563))) to
                AppStrings.tr(lang, "MATCH CANCELLED", "ম্যাচ বাতিল")
        }
        isEnded -> {
            Brush.horizontalGradient(listOf(Color(0xFF6B7280), Color(0xFF4B5563))) to
                AppStrings.tr(lang, "ম্যাচ শেষ", "ম্যাচ শেষ")
        }
        isRunning -> {
            Brush.horizontalGradient(listOf(Color(0xFFF97316), Color(0xFFEA580C))) to
                AppStrings.tr(lang, "ম্যাচ চলছে", "ম্যাচ চলছে")
        }
        hasDelayedCountdown -> {
            val formatted = AppStrings.formatMatchBannerCountdown(match.countdownStartAtMillis, nowMillis, lang)
            Brush.horizontalGradient(listOf(Color(0xFFE11D48), Color(0xFFEF4444))) to
                AppStrings.tr(lang, "STARTS IN  $formatted", "শুরু হবে  $formatted")
        }
        match.scheduledAtMillis > nowMillis -> {
            val formatted = AppStrings.formatMatchBannerCountdown(match.scheduledAtMillis, nowMillis, lang)
            Brush.horizontalGradient(listOf(Color(0xFFE11D48), Color(0xFFEF4444))) to
                AppStrings.tr(lang, "STARTS IN  $formatted", "শুরু হবে  $formatted")
        }
        else -> {
            Brush.horizontalGradient(listOf(Color(0xFFF97316), Color(0xFFEA580C))) to
                AppStrings.tr(lang, "ম্যাচ চলছে", "ম্যাচ চলছে")
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(brush)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PrizePoolDialog(
    match: TournamentMatch,
    lang: AppLang,
    onDismiss: () -> Unit
) {
    val tiers = remember(match.prizeBreakdown, match.prizePool) {
        if (match.prizeBreakdown.isNotEmpty()) {
            match.prizeBreakdown.sortedBy { it.rank }
        } else {
            listOf(
                PrizeTier(1L, "1st Place", (match.prizePool * 0.5).toInt().toDouble()),
                PrizeTier(2L, "2nd Place", (match.prizePool * 0.3).toInt().toDouble()),
                PrizeTier(3L, "3rd Place", (match.prizePool * 0.2).toInt().toDouble()),
            )
        }
    }

    fun formatAmountLabel(amount: Double): String {
        val raw = if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)
        return if (lang == AppLang.BN) "${AppStrings.toBengaliDigits(raw)} টাকা" else "$raw Taka"
    }

    fun rankDisplay(rank: Long, fallback: String): Pair<String, String> = when (rank) {
        1L -> "👑" to AppStrings.tr(lang, "Winner", "বিজয়ী (১ম স্থান)")
        2L -> "🥈" to AppStrings.tr(lang, "2nd Position", "২য় স্থান")
        3L -> "🥉" to AppStrings.tr(lang, "3rd Position", "৩য় স্থান")
        4L -> "🏅" to AppStrings.tr(lang, "4th Position", "৪র্থ স্থান")
        5L -> "🏅" to AppStrings.tr(lang, "5th Position", "৫ম স্থান")
        else -> "🏅" to (fallback.ifBlank { "#$rank" })
    }

    val perKillStr = run {
        val v = match.perKillReward
        val raw = if (v % 1.0 == 0.0) String.format(Locale.US, "%02d", v.toLong()) else String.format(Locale.US, "%.2f", v)
        if (lang == AppLang.BN) "${AppStrings.toBengaliDigits(raw)} টাকা" else "$raw Taka"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 400.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFFFFFFF),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
                    .testTag("prize_pool_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Gold/Amber Header Banner
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFDE047), Color(0xFFFACC15))
                                )
                            )
                            .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = AppStrings.tr(lang, "TOTAL WINPRIZE", "মোট প্রাইজ পুল"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF111827),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (lang == AppLang.BN && match.titleBn.isNotBlank()) match.titleBn else match.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1F2937),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Breakdown Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        tiers.forEach { tier ->
                            val (emoji, label) = rankDisplay(tier.rank, tier.label)
                            Text(
                                text = "$emoji $label - ${formatAmountLabel(tier.amount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF374151),
                                textAlign = TextAlign.Center
                            )
                        }

                        if (match.perKillReward > 0.0) {
                            val unitLabel = if (match.eFootball) {
                                AppStrings.tr(lang, "Per Goal", "প্রতি গোল")
                            } else {
                                AppStrings.tr(lang, "Per Kill", "প্রতি কিল")
                            }
                            Text(
                                text = "🔥 $unitLabel : $perKillStr",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF374151),
                                textAlign = TextAlign.Center
                            )
                        }

                        HorizontalDivider(
                            color = Color(0xFFE5E7EB),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Text(
                            text = AppStrings.tr(
                                lang,
                                "🏆 Total Prize Pool: ${formatAmountLabel(match.prizePool)}",
                                "🏆 সর্বমোট প্রাইজ পুল: ${formatAmountLabel(match.prizePool)}"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Floating Circular X Close Button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("prize_pool_close_button")
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFFFFF),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = AppStrings.tr(lang, "Close", "বন্ধ করুন"),
                            tint = Color(0xFF111827),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val expo = LocalExpoColors.current
    Surface(
        modifier = modifier,
        color = expo.inputBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, expo.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun MatchDetailScreen(
    lang: AppLang,
    match: TournamentMatch,
    games: List<Game> = emptyList(),
    modes: List<GameMode> = emptyList(),
    user: UserProfile?,
    wallet: Wallet,
    participants: List<MatchParticipant>,
    mySubmission: EFootballSubmission?,
    roomSecretResult: Result<RoomSecrets>?,
    savedGameIdentity: GameIdentity?,
    isBusy: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onBack: () -> Unit,
    onFetchRoomCredentials: () -> Unit,
    onJoinMatch: (ign: String, uid: String, members: List<String>, teamName: String, idType: String, partnerName: String, partnerUid: String) -> Unit,
    onSubmitResult: (teamName: String, roomCode: String, score: String, screenshotUri: String, disputeReason: String, claimedKills: Long, claimedRank: Long) -> Unit,
    onOpenAddMoney: () -> Unit
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    val isJoined = participants.any { it.userId == user?.userId }
    val isRoomFull = match.maxPlayers > 0L && match.joinedCount >= match.maxPlayers
    var showJoinSheet by remember { mutableStateOf(false) }
    var showPrizePoolDialog by remember { mutableStateOf(false) }

    val computedEndAtMillis = remember(match.id, match.scheduledAtMillis, match.durationMinutes, match.endAtMillis) {
        when {
            match.endAtMillis > 0L -> match.endAtMillis
            match.scheduledAtMillis > 0L -> match.scheduledAtMillis + (match.durationMinutes.coerceAtLeast(5L) * 60_000L)
            else -> 0L
        }
    }

    val unlockAtMillis = remember(match.id, match.scheduledAtMillis, match.roomUnlockAtMillis, match.roomReleaseMinutesBefore) {
        if (match.roomUnlockAtMillis > 0L) {
            match.roomUnlockAtMillis
        } else {
            match.scheduledAtMillis - (match.roomReleaseMinutesBefore * 60_000L)
        }
    }
    var nowMillis by remember { mutableLongStateOf(ServerClock.nowMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = ServerClock.nowMillis()
        }
    }
    val canAttemptRoomFetch = isJoined && (match.roomReleased || (unlockAtMillis > 0L && nowMillis >= unlockAtMillis))
    LaunchedEffect(canAttemptRoomFetch, match.roomReleased, match.updatedAt) {
        if (canAttemptRoomFetch) {
            onFetchRoomCredentials()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBackHeader(
            title = "${match.matchNumber} • ${match.modeName}",
            onBack = onBack,
            trailing = {
                AnimatedReloadButton(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        nowMillis = ServerClock.nowMillis()
                        onRefresh()
                    },
                    contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                    testTag = "match_detail_reload_button"
                )
            }
        )

        ExpoPullToRefreshContainer(
            isRefreshing = isRefreshing,
            onRefresh = {
                nowMillis = ServerClock.nowMillis()
                onRefresh()
            },
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        ) {
                            MatchThumbnailImage(
                                match = match,
                                games = games,
                                modes = modes,
                                contentDescription = match.title,
                                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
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
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "${match.gameName} • ${match.matchNumber}",
                                    color = expo.accentAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ModeTagPill(match.modeTag)
                                    Text(match.status, color = expo.accentAmber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    if (isRoomFull) {
                                        Surface(
                                            color = expo.danger.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = AppStrings.tr(lang, "ROOM FULL", "রুম ফুল"),
                                                color = expo.danger,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showPrizePoolDialog = true },
                                    border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("match_detail_prize_pool_button")
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, null, tint = expo.accentAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = AppStrings.tr(lang, "Prize Pool", "প্রাইজ পুল"),
                                        color = expo.accentAmber,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = if (lang == AppLang.BN && match.titleBn.isNotBlank()) match.titleBn else match.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${AppStrings.formatDateTime(match.scheduledAtMillis)} • ${match.mapName} • ${match.platform}",
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText
                            )
                            val matchEnded = match.status == "COMPLETED" || match.eventBannerMode == "ENDED"
                            val matchLive = !matchEnded && (match.status == "LIVE" || match.eventBannerMode == "LIVE")
                            val delayedCountdown = !matchEnded && match.countdownStartAtMillis > 0L && nowMillis < match.countdownStartAtMillis
                            val endBadgeText = when {
                                match.status == "CANCELLED" -> AppStrings.tr(lang, "Match Cancelled", "ম্যাচ বাতিল")
                                matchEnded -> AppStrings.tr(lang, "Match Ended • Submit Score & Screenshot", "ম্যাচ শেষ • স্কোর ও স্ক্রিনশট জমা দিন")
                                match.eventBannerMode == "COMING_SOON" -> AppStrings.tr(lang, "Coming Soon • Scheduled Match", "কামিং সুন • ম্যাচ শীঘ্রই শুরু হবে")
                                delayedCountdown -> AppStrings.tr(
                                    lang,
                                    "Coming Soon • Countdown starts in ${AppStrings.formatCountdown(match.countdownStartAtMillis, nowMillis, lang)}",
                                    "কামিং সুন • কাউন্টডাউন শুরু ${AppStrings.formatCountdown(match.countdownStartAtMillis, nowMillis, lang)}"
                                )
                                matchLive && computedEndAtMillis > nowMillis -> AppStrings.tr(
                                    lang,
                                    "Live Now • Ends in ${AppStrings.formatCountdown(computedEndAtMillis, nowMillis, lang)} • ${match.durationMinutes}m",
                                    "লাইভ চলছে • শেষ হতে বাকি ${AppStrings.formatCountdown(computedEndAtMillis, nowMillis, lang)} • ${AppStrings.toBengaliDigits(match.durationMinutes.toString())}মি."
                                )
                                matchLive -> AppStrings.tr(lang, "Live Now • Match in Progress", "লাইভ চলছে • ম্যাচ শুরু হয়েছে")
                                match.scheduledAtMillis > nowMillis -> AppStrings.tr(
                                    lang,
                                    "Coming Soon • Duration: ${match.durationMinutes} min",
                                    "কামিং সুন • সময়সীমা: ${AppStrings.toBengaliDigits(match.durationMinutes.toString())} মিনিট"
                                )
                                else -> AppStrings.tr(
                                    lang,
                                    "Coming Soon • Waiting to Start (${match.durationMinutes} min)",
                                    "কামিং সুন • শীঘ্রই শুরু হবে (${AppStrings.toBengaliDigits(match.durationMinutes.toString())} মিনিট)"
                                )
                            }
                            Surface(
                                color = if (matchEnded) expo.success.copy(alpha = 0.14f) else expo.accentAmber.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = endBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (matchEnded) expo.success else expo.accentAmber,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                StatChip("PRIZE POOL", formatTk(match.prizePool, lang), expo.accentAmber, Modifier.weight(1f))
                                StatChip(if (match.eFootball) "PER GOAL" else "PER KILL", formatTk(match.perKillReward, lang), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                StatChip("ENTRY FEE", if (match.entryFee == 0.0) "FREE" else formatTk(match.entryFee, lang), expo.success, Modifier.weight(1f))
                            }
                        }
                        MatchCountdownBanner(match = match, nowMillis = nowMillis, lang = lang)
                    }
                }
            }

            // Room ID & Password Vault
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Key, null, tint = expo.accentAmber)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = AppStrings.tr(lang, "Room ID & Password", "রুম আইডি ও পাসওয়ার্ড"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isJoined && canAttemptRoomFetch) {
                                IconButton(
                                    onClick = onFetchRoomCredentials,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = AppStrings.tr(lang, "Refresh", "রিফ্রেশ"),
                                        tint = expo.accentAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        if (!isJoined) {
                            val infoText = if (unlockAtMillis > match.scheduledAtMillis) {
                                val afterMins = ((unlockAtMillis - match.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                                AppStrings.tr(
                                    lang,
                                    "Join this match to unlock Room ID $afterMins min after start & get automatic 5–10 min match alerts.",
                                    "ম্যাচে জয়েন করলে ম্যাচ শুরুর ${AppStrings.toBengaliDigits("$afterMins")} মিনিট পর রুম আইডি ও ৫–১০ মিনিটের অটো নোটিফিকেশন পাবেন।"
                                )
                            } else {
                                AppStrings.tr(
                                    lang,
                                    "Join this match to unlock Room ID 5 min before start & get automatic 5–10 min match alerts.",
                                    "ম্যাচে জয়েন করলে শুরুর ৫ মিনিট আগে রুম আইডি ও ৫–১০ মিনিটের অটো নোটিফিকেশন পাবেন।"
                                )
                            }
                            Text(
                                infoText,
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText
                            )
                        } else if (!canAttemptRoomFetch) {
                            val scheduleHint = if (unlockAtMillis > match.scheduledAtMillis) {
                                val afterMins = ((unlockAtMillis - match.scheduledAtMillis) / 60_000L).coerceAtLeast(1L)
                                AppStrings.tr(
                                    lang,
                                    "Unlocks in ${AppStrings.formatCountdown(unlockAtMillis, nowMillis, lang)} ($afterMins min after start)",
                                    "আনলক হবে: ${AppStrings.formatCountdown(unlockAtMillis, nowMillis, lang)} (শুরুর ${AppStrings.toBengaliDigits("$afterMins")} মিনিট পর)"
                                )
                            } else {
                                AppStrings.tr(
                                    lang,
                                    "Unlocks in ${AppStrings.formatCountdown(unlockAtMillis, nowMillis, lang)} (5 min prior)",
                                    "আনলক হবে: ${AppStrings.formatCountdown(unlockAtMillis, nowMillis, lang)}"
                                )
                            }
                            Text(
                                scheduleHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = expo.accentAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            val secret = roomSecretResult?.getOrNull()
                            val hasValidSecret = secret != null && secret.roomId.isNotBlank() && secret.roomId != "TBD"
                            if (hasValidSecret && (secret.released || match.roomReleased || (unlockAtMillis > 0L && nowMillis >= unlockAtMillis))) {
                                Surface(
                                    color = expo.inputBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, expo.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = AppStrings.tr(lang, "Room ID", "রুম আইডি"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = expo.mutedText
                                                )
                                                Text(
                                                    text = secret.roomId,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { copyToClipboard(context, "Room ID", secret.roomId) },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.8f)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .width(122.dp)
                                                    .height(38.dp)
                                                    .testTag("copy_room_id_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = null,
                                                    tint = expo.accentAmber,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = AppStrings.tr(lang, "Copy ID", "কপি আইডি"),
                                                    color = expo.accentAmber,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = expo.cardBorder.copy(alpha = 0.6f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = AppStrings.tr(lang, "Password", "পাসওয়ার্ড"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = expo.mutedText
                                                )
                                                Text(
                                                    text = secret.roomPassword,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = expo.accentAmber
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = { copyToClipboard(context, "Password", secret.roomPassword) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = expo.accentAmber,
                                                    contentColor = NavyDeep
                                                ),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .width(122.dp)
                                                    .height(38.dp)
                                                    .testTag("copy_room_pass_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentCopy,
                                                    contentDescription = null,
                                                    tint = NavyDeep,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(5.dp))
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
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = AppStrings.tr(
                                            lang,
                                            "Waiting for admin to release Room ID & Password...",
                                            "অ্যাডমিন রুম আইডি ও পাসওয়ার্ড দেওয়ার জন্য অপেক্ষা করা হচ্ছে..."
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = expo.mutedText
                                    )
                                    OutlinedButton(
                                        onClick = onFetchRoomCredentials,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.8f)),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, null, tint = expo.accentAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = AppStrings.tr(lang, "Check / Refresh Room ID", "রুম আইডি রিফ্রেশ করুন"),
                                            color = expo.accentAmber,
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
            }

            // Post-Match Score, Kills & Screenshot Proof Submission (Joined users only, own screenshot only)
            if (isJoined && (match.status == "COMPLETED" || match.eventBannerMode == "ENDED")) {
                item {
                    MatchResultProofPanel(
                        lang = lang,
                        match = match,
                        currentUserId = user?.userId ?: "",
                        hasEnded = true,
                        submissions = listOfNotNull(mySubmission),
                        isBusy = isBusy,
                        onSubmit = onSubmitResult
                    )
                }
            }

            // Prize Breakdown
            if (match.prizeBreakdown.isNotEmpty()) {
                item {
                    ExpoCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                AppStrings.tr(lang, "Winner Prize Breakdown", "পুরস্কারের বিবরণ"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            match.prizeBreakdown.forEach { tier ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("#${tier.rank} ${tier.label}", style = MaterialTheme.typography.bodyMedium)
                                    Text(formatTk(tier.amount, lang), style = MaterialTheme.typography.bodyMedium, color = expo.accentAmber, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Rules
            item {
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(AppStrings.tr(lang, "Match Rules", "ম্যাচের নিয়মাবলী"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(match.rulesSummary.ifBlank { "Fair play enforced. No hacks/emulators." }, style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                        if (match.rulesLink.isNotBlank()) {
                            TextButton(onClick = { openExternalUrl(context, match.rulesLink) }) {
                                Text(AppStrings.tr(lang, "Open Full Rules Link", "সম্পূর্ণ নিয়ম দেখুন"))
                            }
                        }
                    }
                }
            }

            // Joined Players
            item {
                Text(
                    text = AppStrings.tr(lang, "Joined Players (${participants.size}/${match.maxPlayers})", "জয়েনকৃত প্লেয়ার (${participants.size}/${match.maxPlayers})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(participants, key = { it.userId }) { p ->
                ExpoCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Person, null, tint = expo.accentAmber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = p.inGameName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@${p.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ID/UID: ${p.inGameUid.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = expo.accentAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (p.partnerName.isNotBlank() || p.partnerUid.isNotBlank()) {
                                Text(
                                    text = AppStrings.tr(
                                        lang,
                                        "Partner: ${p.partnerName.ifBlank { "-" }} • UID: ${p.partnerUid.ifBlank { "-" }}",
                                        "পার্টনার: ${p.partnerName.ifBlank { "-" }} • UID: ${p.partnerUid.ifBlank { "-" }}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (p.teamName.isNotBlank() || p.teamMembers.isNotEmpty()) {
                                val extra = buildList {
                                    if (p.teamName.isNotBlank()) add("Team: ${p.teamName}")
                                    val filteredMembers = if (p.partnerName.isNotBlank() || p.partnerUid.isNotBlank()) {
                                        p.teamMembers.drop(1)
                                    } else {
                                        p.teamMembers
                                    }
                                    if (filteredMembers.isNotEmpty()) add("Squad: ${filteredMembers.joinToString(", ")}")
                                }.joinToString(" • ")
                                if (extra.isNotBlank()) {
                                    Text(extra, style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                                }
                            }
                        }
                        if (p.userId == user?.userId) {
                            Surface(color = expo.success.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text("YOU", color = expo.success, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }
        }
        }

        // Bottom Join Bar
        Surface(
            color = expo.cardBg,
            border = BorderStroke(1.dp, expo.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(AppStrings.tr(lang, "Wallet Balance", "ওয়ালেট ব্যালেন্স"), style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                    Text(formatTk(wallet.totalBalance, lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = expo.accentAmber)
                }
                val isEnded = match.status == "COMPLETED" || match.eventBannerMode == "ENDED"
                val isPastStart = match.scheduledAtMillis > 0L && nowMillis >= match.scheduledAtMillis
                val isRunningNow = !isEnded && match.status != "CANCELLED" && (match.status == "LIVE" || isPastStart)
                Button(
                    onClick = {
                        if (wallet.totalBalance < match.entryFee && !isJoined) {
                            onOpenAddMoney()
                        } else {
                            showJoinSheet = true
                        }
                    },
                    enabled = !isJoined && !isBusy && match.status == "UPCOMING" && !isEnded && !isRunningNow && !isRoomFull,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expo.accentAmber,
                        contentColor = NavyDeep,
                        disabledContainerColor = when {
                            isJoined -> expo.success
                            isRoomFull -> expo.danger.copy(alpha = 0.2f)
                            else -> expo.cardBorder
                        },
                        disabledContentColor = when {
                            isJoined -> Color.White
                            isRoomFull -> expo.danger
                            else -> expo.mutedText
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("match_detail_join_button")
                ) {
                    val label = when {
                        isJoined -> AppStrings.tr(lang, "Joined", "জয়েন হয়েছে")
                        match.status == "CANCELLED" -> AppStrings.tr(lang, "Cancelled", "বাতিল")
                        isEnded -> AppStrings.tr(lang, "Match Finished", "ম্যাচ শেষ")
                        isRunningNow -> AppStrings.tr(lang, "Match Running", "ম্যাচ চলছে")
                        isRoomFull -> AppStrings.tr(lang, "Room Full", "রুম ফুল")
                        wallet.totalBalance < match.entryFee -> AppStrings.tr(lang, "Add Money", "অ্যাড মানি")
                        else -> AppStrings.tr(lang, "Join Match (${formatTk(match.entryFee, lang)})", "জয়েন (${formatTk(match.entryFee, lang)})")
                    }
                    Text(label, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showJoinSheet) {
        JoinMatchBottomSheet(
            lang = lang,
            match = match,
            userWallet = wallet,
            savedGameIdentity = savedGameIdentity,
            profileIgnHint = user?.inGameName?.takeIf { it.isNotBlank() } ?: (user?.username ?: ""),
            isBusy = isBusy,
            onDismiss = { showJoinSheet = false },
            onConfirm = { ign, uid, members, teamName, idType, partnerName, partnerUid ->
                showJoinSheet = false
                onJoinMatch(ign, uid, members, teamName, idType, partnerName, partnerUid)
            }
        )
    }

    if (showPrizePoolDialog) {
        PrizePoolDialog(
            match = match,
            lang = lang,
            onDismiss = { showPrizePoolDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinMatchBottomSheet(
    lang: AppLang,
    match: TournamentMatch,
    userWallet: Wallet,
    savedGameIdentity: GameIdentity?,
    profileIgnHint: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, List<String>, String, String, String, String) -> Unit
) {
    val expo = LocalExpoColors.current
    val gameDisplayName = match.gameName.ifBlank { "Game" }
    val defaultIdType = savedGameIdentity?.idType?.takeIf { it == "UID" || it == "GAME_ID" }
        ?: if (match.eFootball || match.gameId.contains("other", true)) "GAME_ID" else "UID"

    var idType by remember(match.id) { mutableStateOf(defaultIdType) }
    var ign by remember(match.id) { mutableStateOf(savedGameIdentity?.inGameName ?: "") }
    var uid by remember(match.id) { mutableStateOf(savedGameIdentity?.inGameUid ?: "") }
    var partnerName by remember(match.id) { mutableStateOf("") }
    var partnerUid by remember(match.id) { mutableStateOf("") }
    var partner by remember { mutableStateOf("") }
    var teamName by remember { mutableStateOf("") }
    var ignErr by remember { mutableStateOf<String?>(null) }
    var uidErr by remember { mutableStateOf<String?>(null) }
    var partnerNameErr by remember { mutableStateOf<String?>(null) }
    var partnerUidErr by remember { mutableStateOf<String?>(null) }

    val isDuoMatch = match.matchType.contains("Duo", true) ||
        match.modeName.contains("Duo", true) ||
        match.matchType.contains("2v2", true)
    val isSquadMatch = match.matchType.contains("Squad", true) ||
        match.modeName.contains("Squad", true) ||
        match.matchType.contains("4v4", true)
    val needsTeammates = isDuoMatch || isSquadMatch

    val idTypeLabel = if (idType == "UID") {
        "$gameDisplayName UID"
    } else {
        "$gameDisplayName Game ID / Player ID"
    }
    val idPlaceholder = when {
        match.gameId.contains("free_fire", true) && idType == "UID" -> "e.g. 2145987612"
        match.gameId.contains("pubg", true) && idType == "UID" -> "e.g. 5123456789"
        match.eFootball -> "e.g. ASDF-123-456 or Konami ID"
        idType == "UID" -> "Enter your $gameDisplayName numeric UID"
        else -> "Enter your $gameDisplayName Game ID"
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = AppStrings.tr(lang, "Confirm Match Entry", "ম্যাচ এন্ট্রি নিশ্চিত করুন"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = expo.accentAmber
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = expo.accentAmber.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = gameDisplayName,
                        color = expo.accentAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = expo.inputBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, expo.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(match.matchNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${match.gameName} • ${match.modeName}", style = MaterialTheme.typography.bodySmall, color = expo.mutedText)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Entry Fee", style = MaterialTheme.typography.labelSmall, color = expo.mutedText)
                        Text(formatTk(match.entryFee, lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = expo.accentAmber)
                    }
                }
            }

            // Saved Game ID quick helper (per-game) or quick clear
            if (savedGameIdentity != null && savedGameIdentity.inGameUid.isNotBlank()) {
                Surface(
                    color = expo.success.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, expo.success.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                AppStrings.tr(lang, "Saved $gameDisplayName ID", "$gameDisplayName সেভ করা আইডি"),
                                style = MaterialTheme.typography.labelSmall,
                                color = expo.success,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${savedGameIdentity.inGameName} • ${savedGameIdentity.inGameUid}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (ign == savedGameIdentity.inGameName && uid == savedGameIdentity.inGameUid) {
                            TextButton(
                                onClick = { ign = ""; uid = "" },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("New ID", color = expo.accentAmber, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    ign = savedGameIdentity.inGameName
                                    uid = savedGameIdentity.inGameUid
                                    idType = savedGameIdentity.idType
                                    ignErr = null
                                    uidErr = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Use Saved", color = expo.success, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (ign.isBlank() && profileIgnHint.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        AppStrings.tr(
                            lang,
                            "Enter your $gameDisplayName IGN & Game ID/UID",
                            "আপনার $gameDisplayName এর গেম নাম ও UID/Game ID দিন"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = expo.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            ign = profileIgnHint.take(30)
                            ignErr = null
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Use '$profileIgnHint'", style = MaterialTheme.typography.labelSmall, color = expo.accentAmber)
                    }
                }
            }

            // ID Type Selector: Game UID vs Game ID
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    AppStrings.tr(lang, "Select ID Option for $gameDisplayName", "$gameDisplayName আইডি অপশন বেছে নিন"),
                    style = MaterialTheme.typography.labelMedium,
                    color = expo.mutedText,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = idType == "UID",
                        onClick = { idType = "UID" },
                        leadingIcon = if (idType == "UID") {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                AppStrings.tr(lang, "Game UID", "গেম UID"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("join_option_uid")
                    )
                    FilterChip(
                        selected = idType == "GAME_ID",
                        onClick = { idType = "GAME_ID" },
                        leadingIcon = if (idType == "GAME_ID") {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = {
                            Text(
                                AppStrings.tr(lang, "Game ID / Player ID", "গেম আইডি"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("join_option_game_id")
                    )
                }
            }

            Column {
                OutlinedTextField(
                    value = ign,
                    onValueChange = {
                        ign = it.take(30)
                        ignErr = if (it.trim().isNotBlank()) null else "Enter $gameDisplayName In-Game Name"
                    },
                    label = { Text("$gameDisplayName In-Game Name (IGN)") },
                    placeholder = { Text("Enter your $gameDisplayName name") },
                    singleLine = true,
                    isError = ignErr != null,
                    modifier = Modifier.fillMaxWidth().testTag("join_ign_input")
                )
                if (ignErr != null) {
                    Text(ignErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                }
            }

            Column {
                OutlinedTextField(
                    value = uid,
                    onValueChange = {
                        uid = it.take(40)
                        uidErr = if (it.trim().isNotBlank()) null else "Enter $idTypeLabel"
                    },
                    label = { Text(idTypeLabel) },
                    placeholder = { Text(idPlaceholder) },
                    trailingIcon = {
                        if (uid.isNotEmpty()) {
                            IconButton(onClick = { uid = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear ID", tint = expo.mutedText)
                            }
                        }
                    },
                    singleLine = true,
                    isError = uidErr != null,
                    modifier = Modifier.fillMaxWidth().testTag("join_uid_input")
                )
                if (uidErr != null) {
                    Text(uidErr!!, color = expo.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                }
            }

            if (match.eFootball) {
                OutlinedTextField(
                    value = teamName,
                    onValueChange = { teamName = it.take(30) },
                    label = { Text("eFootball Club / Team Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (needsTeammates) {
                Surface(
                    color = expo.inputBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, expo.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isDuoMatch) {
                                AppStrings.tr(lang, "Duo Partner Details (Required)", "ডুও পার্টনারের তথ্য (আবশ্যিক)")
                            } else {
                                AppStrings.tr(lang, "Partner / Teammate Details", "পার্টনার / টিমমেট তথ্য")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Column {
                            OutlinedTextField(
                                value = partnerName,
                                onValueChange = {
                                    partnerName = it.take(30)
                                    if (isDuoMatch) {
                                        partnerNameErr = if (it.trim().isNotBlank()) null else AppStrings.tr(
                                            lang,
                                            "Enter Partner In-Game Name",
                                            "পার্টনারের গেম নাম দিন"
                                        )
                                    }
                                },
                                label = { Text(AppStrings.tr(lang, "Partner In-Game Name (IGN)", "পার্টনারের গেম নাম (IGN)")) },
                                placeholder = { Text(AppStrings.tr(lang, "Enter partner name", "পার্টনারের নাম লিখুন")) },
                                singleLine = true,
                                isError = partnerNameErr != null,
                                modifier = Modifier.fillMaxWidth().testTag("join_partner_name_input")
                            )
                            if (partnerNameErr != null) {
                                Text(
                                    partnerNameErr!!,
                                    color = expo.danger,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                )
                            }
                        }
                        Column {
                            OutlinedTextField(
                                value = partnerUid,
                                onValueChange = {
                                    partnerUid = it.take(40)
                                    if (isDuoMatch) {
                                        partnerUidErr = if (it.trim().isNotBlank()) null else AppStrings.tr(
                                            lang,
                                            "Enter Partner UID / Game ID",
                                            "পার্টনারের UID / গেম আইডি দিন"
                                        )
                                    }
                                },
                                label = { Text(AppStrings.tr(lang, "Partner UID / Game ID", "পার্টনারের UID / গেম আইডি")) },
                                placeholder = { Text(AppStrings.tr(lang, "Enter partner numeric UID or Game ID", "পার্টনারের UID বা গেম আইডি লিখুন")) },
                                singleLine = true,
                                isError = partnerUidErr != null,
                                modifier = Modifier.fillMaxWidth().testTag("join_partner_uid_input")
                            )
                            if (partnerUidErr != null) {
                                Text(
                                    partnerUidErr!!,
                                    color = expo.danger,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                )
                            }
                        }
                        if (isSquadMatch) {
                            OutlinedTextField(
                                value = partner,
                                onValueChange = { partner = it },
                                label = { Text(AppStrings.tr(lang, "Other Squad IGN(s) / UID(s) (comma-separated)", "বাকি স্কোয়াড প্লেয়ারদের নাম/UID (কমা দিয়ে)")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            GradientCtaButton(
                text = if (isBusy) "Joining..." else AppStrings.tr(lang, "Pay & Join (${formatTk(match.entryFee, lang)})", "ফি দিয়ে জয়েন করুন (${formatTk(match.entryFee, lang)})"),
                enabled = !isBusy,
                isLoading = isBusy,
                onClick = {
                    if (ign.trim().isBlank()) {
                        ignErr = "Enter $gameDisplayName In-Game Name"
                        return@GradientCtaButton
                    }
                    if (uid.trim().isBlank()) {
                        uidErr = "Enter $idTypeLabel"
                        return@GradientCtaButton
                    }
                    if (isDuoMatch && partnerName.trim().isBlank()) {
                        partnerNameErr = AppStrings.tr(lang, "Enter Partner In-Game Name", "পার্টনারের গেম নাম দিন")
                        return@GradientCtaButton
                    }
                    if (isDuoMatch && partnerUid.trim().isBlank()) {
                        partnerUidErr = AppStrings.tr(lang, "Enter Partner UID / Game ID", "পার্টনারের UID / গেম আইডি দিন")
                        return@GradientCtaButton
                    }
                    onConfirm(
                        ign.trim(),
                        uid.trim(),
                        partner.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        teamName.trim(),
                        idType,
                        partnerName.trim(),
                        partnerUid.trim()
                    )
                },
                testTag = "join_confirm_button"
            )

            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun submissionStatusLabelBn(status: String): String = when (status.uppercase(Locale.US)) {
    "APPROVED", "VERIFIED" -> "অনুমোদিত"
    "REJECTED" -> "বাতিল"
    else -> "যাচাই চলছে"
}

@Composable
private fun MatchResultProofPanel(
    lang: AppLang,
    match: TournamentMatch,
    currentUserId: String,
    hasEnded: Boolean,
    submissions: List<EFootballSubmission>,
    isBusy: Boolean,
    onSubmit: (teamName: String, roomCode: String, score: String, screenshotUri: String, disputeReason: String, claimedKills: Long, claimedRank: Long) -> Unit
) {
    val expo = LocalExpoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mySubmission = remember(submissions, currentUserId) {
        submissions.firstOrNull { it.userId == currentUserId }
    }

    var teamName by remember(match.id) { mutableStateOf(mySubmission?.teamName ?: "") }
    var roomCode by remember(match.id) { mutableStateOf(mySubmission?.roomCode ?: "") }
    var claimedRankText by remember(match.id) {
        mutableStateOf(if ((mySubmission?.claimedRank ?: 0L) > 0L) mySubmission!!.claimedRank.toString() else "1")
    }
    var claimedKillsText by remember(match.id) {
        mutableStateOf(if ((mySubmission?.claimedKills ?: 0L) > 0L) mySubmission!!.claimedKills.toString() else "")
    }
    var score by remember(match.id) { mutableStateOf(mySubmission?.claimedScore ?: "") }
    var screenshotUri by remember(match.id) { mutableStateOf(mySubmission?.screenshotUri ?: "") }
    var disputeReason by remember(match.id) { mutableStateOf(mySubmission?.disputeReason ?: "") }
    var isEncodingImage by remember { mutableStateOf(false) }
    var previewImageUri by remember { mutableStateOf<String?>(null) }
    var initializedFromExisting by remember(match.id) { mutableStateOf(mySubmission != null) }

    LaunchedEffect(mySubmission?.id, mySubmission?.updatedAt) {
        if (!initializedFromExisting && mySubmission != null) {
            teamName = mySubmission.teamName
            roomCode = mySubmission.roomCode
            if (mySubmission.claimedRank > 0L) claimedRankText = mySubmission.claimedRank.toString()
            if (mySubmission.claimedKills > 0L) claimedKillsText = mySubmission.claimedKills.toString()
            if (mySubmission.claimedScore.isNotBlank()) score = mySubmission.claimedScore
            if (mySubmission.screenshotUri.isNotBlank()) screenshotUri = mySubmission.screenshotUri
            if (mySubmission.disputeReason.isNotBlank()) disputeReason = mySubmission.disputeReason
            initializedFromExisting = true
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    isEncodingImage = true
                    val encoded = withContext(Dispatchers.IO) {
                        AvatarStorage.encodePickedProofAsDataUri(context.applicationContext, uri)
                    }
                    if (!encoded.isNullOrBlank()) {
                        screenshotUri = encoded
                    }
                    isEncodingImage = false
                }
            }
        }
    )

    ExpoCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (match.eFootball) Icons.Filled.SportsSoccer else Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        tint = expo.success
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (match.eFootball) {
                            AppStrings.tr(lang, "eFootball Score & Proof", "ই-ফুটবল স্কোর ও প্রমাণ")
                        } else {
                            AppStrings.tr(lang, "Post-Match Score & Proof", "ম্যাচ শেষের স্কোর ও স্ক্রিনশট")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when {
                        mySubmission != null -> when (mySubmission.status.uppercase()) {
                            "APPROVED", "VERIFIED" -> expo.success.copy(alpha = 0.16f)
                            "REJECTED" -> expo.danger.copy(alpha = 0.16f)
                            else -> expo.accentAmber.copy(alpha = 0.18f)
                        }
                        hasEnded -> expo.accentAmber.copy(alpha = 0.20f)
                        else -> expo.inputBg
                    }
                ) {
                    Text(
                        text = when {
                            mySubmission != null -> submissionStatusLabelBn(mySubmission.status)
                            hasEnded -> AppStrings.tr(lang, "Room Ended", "রুম শেষ")
                            else -> AppStrings.tr(lang, "Proof", "প্রমাণ")
                        },
                        color = when {
                            mySubmission != null -> when (mySubmission.status.uppercase()) {
                                "APPROVED", "VERIFIED" -> expo.success
                                "REJECTED" -> expo.danger
                                else -> expo.accentAmber
                            }
                            else -> expo.accentAmber
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = AppStrings.tr(
                    lang,
                    "After the match ends, submit your Rank, Kills, Score and Screenshot proof so Admin can verify and credit your prize.",
                    "ম্যাচ শেষ হলে আপনার র‍্যাংক, কিল, স্কোর ও স্ক্রিনশট প্রমাণ জমা দিন যাতে অ্যাডমিন যাচাই করে পুরস্কার পাঠাতে পারেন।"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText
            )

            if (submissions.isNotEmpty()) {
                submissions.forEach { s ->
                    Surface(
                        color = expo.inputBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, expo.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = buildString {
                                        append("@${s.username}")
                                        if (s.teamName.isNotBlank()) append(" (${s.teamName})")
                                        if (s.roomCode.isNotBlank()) append(" • Room: ${s.roomCode}")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        if (s.claimedRank > 0L) append("Rank #${s.claimedRank} • ")
                                        if (s.claimedKills > 0L || !match.eFootball) append("${s.claimedKills} Kills • ")
                                        append(s.claimedScore.ifBlank { "Score Submitted" })
                                        append(" • ${submissionStatusLabelBn(s.status)}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = expo.accentAmber
                                )
                                if (s.disputeReason.isNotBlank()) {
                                    Text(
                                        "Note/Dispute: ${s.disputeReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = expo.danger
                                    )
                                }
                            }
                            if (s.screenshotUri.isNotBlank()) {
                                ProofScreenshotImage(
                                    uriString = s.screenshotUri,
                                    contentDescription = "Submitted screenshot",
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { previewImageUri = s.screenshotUri }
                                )
                            }
                        }
                    }
                }
            }

            if (match.eFootball) {
                OutlinedTextField(
                    value = teamName,
                    onValueChange = { teamName = it.take(40) },
                    label = { Text(AppStrings.tr(lang, "Your Team / Club Name", "আপনার টিমের নাম")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it.take(30) },
                    label = { Text(AppStrings.tr(lang, "eFootball Room Code", "ই-ফুটবল রুম কোড")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = claimedRankText,
                    onValueChange = { claimedRankText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text(AppStrings.tr(lang, "Your Rank (#)", "র‍্যাংক (#)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("proof_rank_input")
                )
                if (!match.eFootball) {
                    OutlinedTextField(
                        value = claimedKillsText,
                        onValueChange = { claimedKillsText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text(AppStrings.tr(lang, "Total Kills", "মোট কিল")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("proof_kills_input")
                    )
                }
            }

            OutlinedTextField(
                value = score,
                onValueChange = { score = it.take(60) },
                label = {
                    Text(
                        if (match.eFootball) AppStrings.tr(lang, "Final Score (e.g. 3-1)", "ফাইনাল স্কোর (যেমন: 3-1)")
                        else AppStrings.tr(lang, "Score / Result Note (e.g. Booyah 6 Kills)", "স্কোর / ফলাফল নোট")
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("proof_score_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isEncodingImage && !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_proof_screenshot_button")
                ) {
                    if (isEncodingImage) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(AppStrings.tr(lang, "Preparing...", "প্রস্তুত হচ্ছে..."))
                    } else {
                        Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (screenshotUri.isBlank()) AppStrings.tr(lang, "Upload Result Screenshot", "স্ক্রিনশট আপলোড করুন")
                            else AppStrings.tr(lang, "Change Screenshot", "স্ক্রিনশট পরিবর্তন করুন"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (screenshotUri.isNotBlank()) {
                    ProofScreenshotImage(
                        uriString = screenshotUri,
                        contentDescription = "Selected proof screenshot",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { previewImageUri = screenshotUri }
                    )
                }
            }

            OutlinedTextField(
                value = disputeReason,
                onValueChange = { disputeReason = it.take(200) },
                label = { Text(AppStrings.tr(lang, "Dispute / Extra Note (Optional)", "অভিযোগ / অতিরিক্ত নোট (ঐচ্ছিক)")) },
                modifier = Modifier.fillMaxWidth()
            )

            val killsVal = claimedKillsText.toLongOrNull() ?: 0L
            val rankVal = claimedRankText.toLongOrNull() ?: 0L
            val canSubmit = !isBusy && !isEncodingImage &&
                (screenshotUri.isNotBlank() || score.isNotBlank() || claimedKillsText.isNotBlank() || rankVal > 0L) &&
                (!match.eFootball || teamName.isNotBlank())

            Button(
                onClick = {
                    if (ClickGuard.canClick()) {
                        val effectiveScore = score.trim().ifBlank {
                            buildString {
                                if (rankVal > 0L) append("Rank #$rankVal")
                                if (!match.eFootball) {
                                    if (isNotEmpty()) append(" • ")
                                    append("$killsVal Kills")
                                }
                            }.ifBlank { "Proof Submitted" }
                        }
                        onSubmit(
                            teamName.trim(),
                            roomCode.trim(),
                            effectiveScore,
                            screenshotUri,
                            disputeReason.trim(),
                            killsVal,
                            rankVal
                        )
                    }
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_match_proof_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = NavyDeep,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = when {
                            disputeReason.isNotBlank() -> AppStrings.tr(lang, "Submit Proof & Escalate Dispute", "প্রমাণ ও অভিযোগ জমা দিন")
                            mySubmission != null -> AppStrings.tr(lang, "Update Score & Screenshot", "স্কোর ও স্ক্রিনশট আপডেট করুন")
                            else -> AppStrings.tr(lang, "Submit Score & Screenshot", "স্কোর ও স্ক্রিনশট জমা দিন")
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    previewImageUri?.let { imgUri ->
        Dialog(onDismissRequest = { previewImageUri = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = expo.cardBg,
                border = BorderStroke(1.dp, expo.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProofScreenshotImage(
                        uriString = imgUri,
                        contentDescription = "Full screenshot proof",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Button(
                        onClick = { previewImageUri = null },
                        colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(AppStrings.tr(lang, "Close Preview", "বন্ধ করুন"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchScreenshotUploadDialog(
    match: TournamentMatch,
    lang: AppLang,
    isUploading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (encodedUri: String, onDone: (Boolean) -> Unit) -> Unit
) {
    val expo = LocalExpoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var encodedUri by remember(match.id) { mutableStateOf("") }
    var isPreparing by remember(match.id) { mutableStateOf(false) }
    var isSubmittingLocal by remember(match.id) { mutableStateOf(false) }
    var errorMsg by remember(match.id) { mutableStateOf("") }

    val busy = isPreparing || isSubmittingLocal || isUploading

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    isPreparing = true
                    errorMsg = ""
                    val encoded = withContext(Dispatchers.IO) {
                        AvatarStorage.encodePickedProofAsDataUri(context.applicationContext, uri)
                    }
                    if (!encoded.isNullOrBlank()) {
                        encodedUri = encoded
                    } else {
                        errorMsg = AppStrings.tr(lang, "Unable to read selected image.", "ছবিটি পড়া যায়নি।")
                    }
                    isPreparing = false
                }
            }
        }
    )

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = expo.cardBg,
            border = BorderStroke(1.dp, expo.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("match_screenshot_upload_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = match.matchNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = expo.accentAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "আপনার স্ক্রিনশট জমা দিন",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { if (!busy) onDismiss() },
                        enabled = !busy
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = AppStrings.tr(lang, "Close", "বন্ধ করুন")
                        )
                    }
                }

                // Image Preview before submitting
                if (encodedUri.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(expo.inputBg)
                    ) {
                        ProofScreenshotImage(
                            uriString = encodedUri,
                            contentDescription = "Screenshot preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Surface(
                        color = expo.inputBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, expo.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clickable(enabled = !busy) {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (isPreparing) {
                                CircularProgressIndicator(color = expo.accentAmber, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = AppStrings.tr(lang, "Preparing image...", "ছবি প্রস্তুত হচ্ছে..."),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = expo.mutedText
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = expo.accentAmber,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = AppStrings.tr(lang, "Tap to select screenshot", "স্ক্রিনশট বেছে নিতে ট্যাপ করুন"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                if (errorMsg.isNotBlank()) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = expo.danger
                    )
                }

                if (encodedUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.tr(lang, "Change Image", "অন্য ছবি নিন"))
                    }
                }

                Button(
                    onClick = {
                        if (encodedUri.isNotBlank() && !busy) {
                            isSubmittingLocal = true
                            errorMsg = ""
                            onSubmit(encodedUri) { success ->
                                isSubmittingLocal = false
                                if (!success) {
                                    errorMsg = AppStrings.tr(
                                        lang,
                                        "Upload failed. Please try again.",
                                        "আপলোড ব্যর্থ হয়েছে। আবার চেষ্টা করুন।"
                                    )
                                }
                            }
                        }
                    },
                    enabled = encodedUri.isNotBlank() && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = expo.accentAmber,
                        contentColor = NavyDeep
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("match_screenshot_submit_button")
                ) {
                    if (isSubmittingLocal || isUploading) {
                        CircularProgressIndicator(
                            color = NavyDeep,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = AppStrings.tr(lang, "Uploading...", "আপলোড হচ্ছে..."),
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "আপনার স্ক্রিনশট জমা দিন",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

