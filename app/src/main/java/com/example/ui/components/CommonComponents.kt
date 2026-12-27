package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.AvatarStorage
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.PurpleGlow
import com.example.ui.theme.TagPink
import kotlin.math.roundToInt

private object BannerBitmapCache {
    private val cache = object : android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: androidx.compose.ui.graphics.ImageBitmap): Int {
            return (value.width * value.height * 4).coerceAtLeast(1)
        }
    }

    fun get(key: String): androidx.compose.ui.graphics.ImageBitmap? {
        if (key.isBlank()) return null
        return cache.get(key)
    }

    fun put(key: String, bitmap: androidx.compose.ui.graphics.ImageBitmap) {
        if (key.isNotBlank()) {
            cache.put(key, bitmap)
        }
    }
}

fun drawableResForKey(key: String): Int = when (key.lowercase()) {
    "banner_telegram" -> R.drawable.img_banner_telegram
    "game_freefire", "free_fire", "ff" -> R.drawable.img_game_freefire
    "game_pubg", "pubg_mobile", "pubg" -> R.drawable.img_game_pubg
    "game_efootball", "efootball", "pes" -> R.drawable.img_game_efootball
    "ic_expo_gamer_logo", "expo_logo", "logo", "expo" -> R.drawable.ic_expo_gamer_logo
    else -> R.drawable.ic_expo_gamer_logo
}

@Composable
fun MatchThumbnailImage(
    match: com.example.model.TournamentMatch?,
    games: List<com.example.model.Game>,
    modes: List<com.example.model.GameMode>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)
) {
    val (resolvedUrl, resolvedKey) = remember(match, games, modes) {
        com.example.core.AppVersionUtil.resolveMatchBanner(
            match = match,
            games = games,
            modes = modes,
            localFileChecker = AvatarStorage::isLocalFileReadable
        )
    }
    CategoryThumbnailImage(
        bannerUrl = resolvedUrl,
        bannerKey = resolvedKey,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        shape = shape
    )
}

@Composable
fun CategoryThumbnailImage(
    bannerUrl: String?,
    bannerKey: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(0.dp)
) {
    val url = bannerUrl?.trim().orEmpty()
    val fallbackRes = drawableResForKey(bannerKey.orEmpty().ifBlank { "game_freefire" })
    val darkPlaceholder = remember { ColorPainter(Color(0xFF0E1629)) }

    val isDataUri = url.startsWith("data:image", ignoreCase = true) && url.contains(",")
    val isReadableLocal = url.startsWith("file://", ignoreCase = true) && AvatarStorage.isLocalFileReadable(url)
    val isRemoteHttp = url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    val cachedBitmap = remember(url) { if (isDataUri) BannerBitmapCache.get(url) else null }
    val decodedBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = cachedBitmap, key1 = url) {
        if (isDataUri) {
            val hit = BannerBitmapCache.get(url)
            if (hit != null) {
                value = hit
            } else {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val b64 = url.substringAfter(",")
                        val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                }
                if (decoded != null) {
                    BannerBitmapCache.put(url, decoded)
                }
                value = decoded
            }
        } else {
            value = null
        }
    }
    var remoteFailed by remember(url) { mutableStateOf(false) }

    val localBitmap = decodedBitmap
    Box(modifier = modifier.clip(shape)) {
        when {
            localBitmap != null -> {
                Image(
                    bitmap = localBitmap,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            (isRemoteHttp || isReadableLocal) && !remoteFailed -> {
                AsyncImage(
                    model = if (isReadableLocal) Uri.parse(url) else url,
                    contentDescription = contentDescription,
                    placeholder = darkPlaceholder,
                    onError = { remoteFailed = true },
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                AsyncImage(
                    model = fallbackRes,
                    contentDescription = contentDescription,
                    placeholder = darkPlaceholder,
                    error = darkPlaceholder,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun ExpoAvatarImage(
    avatarUrl: String?,
    localAvatarPath: String?,
    contentDescription: String,
    size: Dp,
    borderColor: Color,
    borderWidth: Dp = 1.5.dp,
    modifier: Modifier = Modifier
) {
    val expo = LocalExpoColors.current
    val resolvedModel: Any? = remember(avatarUrl, localAvatarPath) {
        when {
            AvatarStorage.isLocalFileReadable(localAvatarPath) -> Uri.parse(localAvatarPath)
            !avatarUrl.isNullOrBlank() && avatarUrl.startsWith("file://") -> {
                if (AvatarStorage.isLocalFileReadable(avatarUrl)) Uri.parse(avatarUrl) else null
            }
            !avatarUrl.isNullOrBlank() && (avatarUrl.startsWith("http://") || avatarUrl.startsWith("https://")) -> avatarUrl
            else -> null
        }
    }
    var remoteFailed by remember(resolvedModel) { mutableStateOf(false) }
    val darkPlaceholder = remember { ColorPainter(Color(0xFF010000)) }

    Surface(
        shape = CircleShape,
        border = BorderStroke(borderWidth, borderColor),
        color = if (resolvedModel == null || remoteFailed) Color(0xFF010000) else expo.cardBg,
        modifier = modifier.size(size)
    ) {
        AsyncImage(
            model = if (resolvedModel != null && !remoteFailed) resolvedModel else R.drawable.ic_expo_gamer_logo,
            contentDescription = contentDescription,
            placeholder = darkPlaceholder,
            onError = {
                if (resolvedModel != null && !remoteFailed) remoteFailed = true
            },
            contentScale = if (resolvedModel != null && !remoteFailed) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (resolvedModel != null && !remoteFailed) 0.dp else 2.dp)
        )
    }
}

@Composable
fun ProofScreenshotImage(
    uriString: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val darkPlaceholder = remember { ColorPainter(Color(0xFF0E1629)) }
    val isDataUri = uriString.startsWith("data:image", ignoreCase = true) && uriString.contains(",")
    val cachedBitmap = remember(uriString) { if (isDataUri) BannerBitmapCache.get(uriString) else null }
    val decodedBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = cachedBitmap, key1 = uriString) {
        if (isDataUri) {
            val hit = BannerBitmapCache.get(uriString)
            if (hit != null) {
                value = hit
            } else {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val b64 = uriString.substringAfter(",")
                        val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                }
                if (decoded != null) {
                    BannerBitmapCache.put(uriString, decoded)
                }
                value = decoded
            }
        } else {
            value = null
        }
    }
    val localBitmap = decodedBitmap
    if (localBitmap != null) {
        Image(
            bitmap = localBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        AsyncImage(
            model = if (uriString.startsWith("file://")) Uri.parse(uriString) else uriString,
            contentDescription = contentDescription,
            placeholder = darkPlaceholder,
            error = darkPlaceholder,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

fun copyToClipboard(context: Context, label: String, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label Copied!", Toast.LENGTH_SHORT).show()
}

fun normalizeExternalUrl(raw: String, isWhatsApp: Boolean = false, isTelegram: Boolean = false): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        return trimmed
    }
    if (lower.startsWith("tel:")) {
        val digits = trimmed.substringAfter(':').filter { it.isDigit() || it == '+' }
        return if (digits.length >= 3) "tel:$digits" else ""
    }
    val hasOtherScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(trimmed)
    if (hasOtherScheme) return ""
    if (isWhatsApp) {
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length >= 8) {
            val normalized = if (digits.startsWith("01") && digits.length == 11) "88$digits" else digits
            return "https://wa.me/$normalized"
        }
    }
    if (isTelegram) {
        val handle = trimmed.removePrefix("@")
        return "https://t.me/$handle"
    }
    return "https://$trimmed"
}

fun openExternalUrl(context: Context, url: String) {
    val normalized = normalizeExternalUrl(url)
    if (normalized.isBlank()) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
    }
}

fun openPhoneDialer(context: Context, phone: String) {
    val cleaned = phone.trim().filter { it.isDigit() || it == '+' }
    if (cleaned.isBlank()) return
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        context.startActivity(intent)
    } catch (_: Exception) {
        copyToClipboard(context, "Phone", phone.trim())
    }
}

object ClickGuard {
    private var lastClickTime = 0L
    fun canClick(debounceMs: Long = 800L): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastClickTime >= debounceMs) {
            lastClickTime = now
            return true
        }
        return false
    }
}

fun Modifier.bounceClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bounce"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(enabled = enabled) {
            if (ClickGuard.canClick()) {
                onClick()
            }
        }
}

fun formatTk(amount: Double, lang: AppLang = AppLang.EN): String =
    AppStrings.formatTk(amount, lang)

@Composable
fun ExpoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val expo = LocalExpoColors.current
    val base = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(expo.cardBg)
        .border(1.dp, expo.cardBorder, RoundedCornerShape(16.dp))
        .let {
            if (onClick != null) {
                it.clickable {
                    if (ClickGuard.canClick()) {
                        onClick()
                    }
                }
            } else it
        }
    Column(modifier = base, content = content)
}

@Composable
fun GradientCtaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    disabledReason: String? = null,
    testTag: String = "gradient_cta_button"
) {
    val context = LocalContext.current
    val expo = LocalExpoColors.current
    val isActuallyEnabled = enabled && !isLoading

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                brush = expo.ctaGradient,
                alpha = if (isActuallyEnabled) 1f else 0.45f
            )
            .clickable {
                if (isActuallyEnabled) {
                    if (ClickGuard.canClick()) {
                        onClick()
                    }
                } else if (!disabledReason.isNullOrBlank()) {
                    Toast.makeText(context, disabledReason, Toast.LENGTH_SHORT).show()
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = NavyDeep,
                strokeWidth = 2.5.dp
            )
        } else {
            Text(
                text = text,
                color = NavyDeep,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ModeTagPill(tag: String, modifier: Modifier = Modifier) {
    val cleanTag = tag.trim().uppercase()
    val (pillColor, textColor) = when {
        cleanTag == "FREE" -> Color(0xFF00C853) to Color.White
        cleanTag.contains("SPECIAL") -> Color(0xFFE91E63) to Color.White
        cleanTag == "CS" -> Color(0xFFD81B60) to Color.White
        cleanTag == "BR" -> Color(0xFFE91E63) to Color.White
        cleanTag == "LW" || cleanTag == "LTW" -> Color(0xFFAB47BC) to Color.White
        cleanTag == "TPP" || cleanTag == "FPP" -> Color(0xFFFF9800) to Color(0xFF0A0E1A)
        cleanTag == "TDM" -> Color(0xFFFF5722) to Color.White
        cleanTag == "SQUAD" -> Color(0xFF3F51B5) to Color.White
        cleanTag == "1V1" || cleanTag == "2V2" -> Color(0xFF00B0FF) to Color(0xFF0A0E1A)
        cleanTag == "CUP" || cleanTag == "TOURNAMENT" -> Color(0xFFFFD700) to Color(0xFF0A0E1A)
        else -> TagPink to Color.White
    }
    Surface(
        modifier = modifier,
        color = pillColor,
        shape = RoundedCornerShape(50),
        shadowElevation = 2.dp
    ) {
        Text(
            text = cleanTag,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TopBackHeader(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (ClickGuard.canClick(300L)) {
                    onBack()
                }
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun AnimatedReloadButton(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Refresh",
    testTag: String = "reload_button"
) {
    val expo = LocalExpoColors.current
    val rotation = remember { Animatable(0f) }
    var spinCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(isRefreshing, spinCount) {
        if (isRefreshing) {
            while (true) {
                val nextTarget = ((rotation.value / 360f).toInt() + 1) * 360f
                rotation.animateTo(
                    targetValue = nextTarget,
                    animationSpec = tween(durationMillis = 650, easing = LinearEasing)
                )
            }
        } else if (spinCount > 0) {
            val nextTarget = ((rotation.value / 360f).toInt() + 1) * 360f
            rotation.animateTo(
                targetValue = nextTarget,
                animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
            )
            rotation.snapTo(0f)
        } else {
            rotation.snapTo(0f)
        }
    }

    IconButton(
        onClick = {
            if (ClickGuard.canClick(350L)) {
                spinCount++
                onRefresh()
            }
        },
        modifier = modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isRefreshing) expo.accentAmber.copy(alpha = 0.16f) else expo.cardBg,
            border = BorderStroke(1.5.dp, expo.accentAmber),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = contentDescription,
                    tint = expo.accentAmber,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = rotation.value }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpoPullToRefreshContainer(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val expo = LocalExpoColors.current
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                containerColor = expo.cardBg,
                color = expo.accentAmber,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        content = content
    )
}

@Composable
fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.SportsEsports,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionButtonText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val expo = LocalExpoColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = expo.accentAmber.copy(alpha = 0.15f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = expo.accentAmber,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionButtonText != null && onActionClick != null) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onActionClick,
                    colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionButtonText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expo = LocalExpoColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = expo.danger,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = expo.accentAmber, contentColor = NavyDeep),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry", fontWeight = FontWeight.Bold)
            }
        }
    }
}

enum class MainTab { PLAY, MY_MATCHES, TOPUP, RESULTS, PROFILE }

@Composable
fun ExpoBottomBar(
    selectedTab: MainTab,
    lang: AppLang,
    onSelectTab: (MainTab) -> Unit
) {
    val expo = LocalExpoColors.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Base bar: fixed 64dp height
        Surface(
            color = expo.cardBg,
            border = BorderStroke(1.dp, expo.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = AppStrings.navPlay(lang),
                    selected = selectedTab == MainTab.PLAY,
                    icon = Icons.Filled.SportsEsports,
                    testTag = "nav_play",
                    onClick = { onSelectTab(MainTab.PLAY) }
                )
                BottomNavItem(
                    label = AppStrings.navMyMatches(lang),
                    selected = selectedTab == MainTab.MY_MATCHES,
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    testTag = "nav_my_matches",
                    onClick = { onSelectTab(MainTab.MY_MATCHES) }
                )
                // Spacer for the center 64px floating Topup button
                Spacer(modifier = Modifier.width(64.dp))
                BottomNavItem(
                    label = AppStrings.navResults(lang),
                    selected = selectedTab == MainTab.RESULTS,
                    icon = Icons.Filled.Leaderboard,
                    testTag = "nav_results",
                    onClick = { onSelectTab(MainTab.RESULTS) }
                )
                BottomNavItem(
                    label = AppStrings.navProfile(lang),
                    selected = selectedTab == MainTab.PROFILE,
                    icon = Icons.Filled.AccountCircle,
                    testTag = "nav_profile",
                    onClick = { onSelectTab(MainTab.PROFILE) }
                )
            }
        }

        // Center floating circular Topup button (64px, sits above the nav bar)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(y = (-16).dp)
                .clickable { onSelectTab(MainTab.TOPUP) }
                .testTag("nav_topup")
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF010000),
                border = BorderStroke(
                    2.5.dp,
                    Brush.linearGradient(
                        listOf(Color(0xFFE024FF), expo.accentAmber, Color(0xFF00D4FF))
                    )
                ),
                shadowElevation = 10.dp,
                modifier = Modifier.size(62.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_expo_gamer_logo),
                    contentDescription = "Topup",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(3.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = AppStrings.navTopup(lang),
                style = MaterialTheme.typography.labelSmall,
                color = if (selectedTab == MainTab.TOPUP) expo.accentAmber else expo.mutedText,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val expo = LocalExpoColors.current
    val tint = if (selected) expo.accentAmber else expo.mutedText
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DraggableSupportFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    // Clamp inside mobile viewport so it never exits the screen or overlaps bottom bar
                    offsetX = (offsetX + dragAmount.x).coerceIn(-300f, 10f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-540f, 10f)
                }
            }
            .shadow(10.dp, RoundedCornerShape(18.dp))
            .size(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PurpleGlow)
            .border(1.5.dp, LocalExpoColors.current.accentAmber, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("floating_support_fab"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.HeadsetMic,
            contentDescription = "24/7 Support",
            tint = LocalExpoColors.current.accentAmber,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
fun FloatingLanguageToggle(
    lang: AppLang,
    onChangeLanguage: (AppLang) -> Unit,
    modifier: Modifier = Modifier
) {
    val expo = LocalExpoColors.current
    val nextLang = if (lang == AppLang.BN) AppLang.EN else AppLang.BN
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = expo.cardBg,
        border = BorderStroke(1.5.dp, expo.accentAmber),
        shadowElevation = 10.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onChangeLanguage(nextLang) }
            .testTag("home_language_toggle")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Translate,
                contentDescription = AppStrings.tr(lang, "Switch to বাংলা", "Switch to English"),
                tint = expo.accentAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (lang == AppLang.BN) "বাংলা" else "EN",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun ShimmerCard(
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 110.dp
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_trans"
    )
    val expo = LocalExpoColors.current
    val brush = Brush.linearGradient(
        colors = listOf(
            expo.cardBg,
            expo.cardBorder.copy(alpha = 0.5f),
            expo.cardBg,
        ),
        start = Offset(translateAnim - 200f, translateAnim - 200f),
        end = Offset(translateAnim, translateAnim)
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .border(1.dp, expo.cardBorder, RoundedCornerShape(16.dp))
    )
}
