package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.core.PlayerCredentialAccount
import com.example.data.AuthManager
import com.example.ui.theme.LocalExpoColors
import com.example.ui.theme.NavyDeep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthMode { SIGN_IN, SIGN_UP }

@Composable
fun AuthScreen(
    lang: AppLang,
    rememberMe: Boolean,
    lastUsername: String,
    savedAccounts: List<PlayerCredentialAccount>,
    splashActive: Boolean = false,
    onToggleLang: () -> Unit,
    onToggleRememberMe: (Boolean) -> Unit,
    onCreatePlayerAccount: suspend (PlayerCredentialAccount) -> Unit,
    onRememberUsername: suspend (String) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val expo = LocalExpoColors.current

    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }

    // Sign In fields
    var loginIdentifier by remember(lastUsername, rememberMe) {
        mutableStateOf(if (rememberMe) lastUsername else "")
    }
    var loginPassword by remember { mutableStateOf("") }
    var loginPassVisible by remember { mutableStateOf(false) }

    // Sign Up fields
    var signupUsername by remember { mutableStateOf("") }
    var signupEmail by remember { mutableStateOf("") }
    var signupMobile by remember { mutableStateOf("") }
    var signupPassword by remember { mutableStateOf("") }
    var signupPassVisible by remember { mutableStateOf(false) }
    var agreedTerms by remember { mutableStateOf(false) }

    LaunchedEffect(rememberMe, splashActive) {
        if (rememberMe && !splashActive) {
            AuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val headerReveal = remember { Animatable(if (splashActive) 0f else 1f) }
    val cardReveal = remember { Animatable(if (splashActive) 0f else 1f) }
    val footerReveal = remember { Animatable(if (splashActive) 0f else 1f) }

    LaunchedEffect(splashActive) {
        if (!splashActive) {
            launch { headerReveal.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
            launch {
                delay(70L)
                cardReveal.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
            launch {
                delay(150L)
                footerReveal.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "auth_cyber_halo")
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLoading) 1800 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_rotation"
    )
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )
    val haloSweepBrush = remember(expo.accentAmber) {
        Brush.sweepGradient(
            listOf(Color(0xFFE024FF), expo.accentAmber, Color(0xFF00D4FF), Color.Transparent, Color(0xFFE024FF))
        )
    }
    val crestBorderBrush = remember(expo.accentAmber) {
        Brush.linearGradient(listOf(Color(0xFFE024FF), expo.accentAmber, Color(0xFF00D4FF)))
    }
    val cardBorderColor by animateColorAsState(
        targetValue = if (isLoading) expo.accentAmber else expo.cardBorder,
        animationSpec = tween(260),
        label = "auth_card_border"
    )

    fun launchGoogleAuth() {
        isLoading = true
        errorMsg = null
        AuthManager.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMsg = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
                infoMsg = AppStrings.tr(
                    lang,
                    "Sign-in cancelled. Complete Google verification when ready to enter.",
                    "সাইন-ইন বাতিল হয়েছে। অ্যাকাউন্ট ভেরিফাই করতে আবার চেষ্টা করুন।"
                )
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (authMode == AuthMode.SIGN_UP) {
                    IconButton(
                        onClick = {
                            authMode = AuthMode.SIGN_IN
                            errorMsg = null
                            infoMsg = null
                        },
                        modifier = Modifier.testTag("signup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Sign In",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }

                FilterChip(
                    selected = lang == AppLang.BN,
                    onClick = onToggleLang,
                    label = { Text(if (lang == AppLang.BN) "বাংলা" else "EN") },
                    leadingIcon = { Icon(Icons.Filled.Language, null, Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("auth_language_toggle")
                )
            }

            Spacer(Modifier.height(8.dp))

            AnimatedContent(
                targetState = authMode,
                transitionSpec = {
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180)))
                },
                modifier = Modifier.graphicsLayer {
                    alpha = headerReveal.value
                    translationY = (1f - headerReveal.value) * -22f
                    val s = 0.94f + headerReveal.value * 0.06f
                    scaleX = s
                    scaleY = s
                },
                label = "auth_mode_header"
            ) { mode ->
                val logoBoxSize = if (mode == AuthMode.SIGN_IN) 122.dp else 96.dp
                val crestSize = if (mode == AuthMode.SIGN_IN) 98.dp else 76.dp
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(logoBoxSize)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = (size.minDimension / 2f - 4.dp.toPx()) * haloPulse
                            drawCircle(
                                color = Color(0xFFE024FF).copy(alpha = if (isLoading) 0.24f else 0.12f),
                                center = center,
                                radius = radius
                            )
                            val arcR = size.minDimension / 2f - 4.dp.toPx()
                            val arcTopLeft = Offset(center.x - arcR, center.y - arcR)
                            val arcSize = Size(arcR * 2f, arcR * 2f)
                            rotate(degrees = haloRotation, pivot = center) {
                                drawArc(
                                    brush = haloSweepBrush,
                                    startAngle = 0f,
                                    sweepAngle = 140f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = haloSweepBrush,
                                    startAngle = 180f,
                                    sweepAngle = 140f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(if (mode == AuthMode.SIGN_IN) 2.5.dp else 2.dp, crestBorderBrush),
                            color = Color(0xFF010000),
                            shadowElevation = 12.dp,
                            modifier = Modifier.size(crestSize)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_expo_gamer_logo),
                                contentDescription = "Expo Gamer Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(if (mode == AuthMode.SIGN_IN) 4.dp else 3.dp)
                            )
                        }
                    }

                    if (mode == AuthMode.SIGN_IN) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = AppStrings.tr(lang, "Welcome Back !", "স্বাগতম !"),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = AppStrings.tr(
                                lang,
                                "Expo Gamer • Bangladesh Esports & Custom Rooms",
                                "এক্সপো গেমার • বাংলাদেশের ই-স্পোর্টস টুর্নামেন্ট প্ল্যাটফর্ম"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = expo.mutedText,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = AppStrings.tr(lang, "Let's Start", "শুরু করা যাক"),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = AppStrings.tr(lang, "Create an account", "নতুন অ্যাকাউন্ট তৈরি করুন"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = expo.mutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = expo.cardBg,
                border = BorderStroke(if (isLoading) 1.6.dp else 1.dp, cardBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardReveal.value
                        translationY = (1f - cardReveal.value) * 32f
                    }
                    .animateContentSize(animationSpec = tween(260, easing = FastOutSlowInEasing))
            ) {
                AnimatedContent(
                    targetState = authMode,
                    transitionSpec = {
                        val toSignUp = targetState == AuthMode.SIGN_UP
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (toSignUp) it / 4 else -it / 4 } +
                            fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(200)) { if (toSignUp) -it / 6 else it / 6 } +
                                fadeOut(tween(180)))
                    },
                    label = "auth_form_switch"
                ) { activeMode ->
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeMode == AuthMode.SIGN_IN) {
                        Text(
                            text = AppStrings.tr(lang, "Sign In", "সাইন ইন"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )

                        OutlinedTextField(
                            value = loginIdentifier,
                            onValueChange = {
                                loginIdentifier = it.take(60)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "UserName or Email", "ইউজারনেম অথবা ইমেইল")) },
                            leadingIcon = { Icon(Icons.Filled.Person, null, tint = expo.accentAmber) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = {
                                loginPassword = it.take(64)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "Password", "পাসওয়ার্ড")) },
                            leadingIcon = { Icon(Icons.Filled.Lock, null, tint = expo.accentAmber) },
                            trailingIcon = {
                                IconButton(onClick = { loginPassVisible = !loginPassVisible }) {
                                    Icon(
                                        imageVector = if (loginPassVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            },
                            visualTransformation = if (loginPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleRememberMe(!rememberMe) }
                        ) {
                            Checkbox(
                                checked = rememberMe,
                                onCheckedChange = onToggleRememberMe,
                                colors = CheckboxDefaults.colors(checkedColor = expo.accentAmber, checkmarkColor = NavyDeep)
                            )
                            Text(
                                text = AppStrings.tr(lang, "Remember me on this device", "এই ডিভাইসে মনে রাখুন"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        StatusBanners(errorMsg = errorMsg, infoMsg = infoMsg)

                        Button(
                            onClick = {
                                val idClean = loginIdentifier.trim()
                                val pass = loginPassword
                                if (idClean.isBlank() || pass.isBlank()) {
                                    errorMsg = AppStrings.tr(
                                        lang,
                                        "Enter your username and password.",
                                        "আপনার ইউজারনেম ও পাসওয়ার্ড দিন।"
                                    )
                                    return@Button
                                }
                                val matched = savedAccounts.firstOrNull {
                                    it.username.equals(idClean, ignoreCase = true) ||
                                        (it.email.isNotBlank() && it.email.equals(idClean, ignoreCase = true))
                                }
                                if (matched == null) {
                                    errorMsg = AppStrings.tr(
                                        lang,
                                        "No account found for \"$idClean\". Tap Create Account below to register.",
                                        "\"$idClean\" নামে কোনো অ্যাকাউন্ট পাওয়া যায়নি। নিচে Create Account ট্যাপ করে অ্যাকাউন্ট তৈরি করুন।"
                                    )
                                    return@Button
                                }
                                if (!AuthManager.verifyPassword(pass, matched.passwordHash)) {
                                    errorMsg = AppStrings.tr(
                                        lang,
                                        "Incorrect password. Please try again.",
                                        "ভুল পাসওয়ার্ড। আবার চেষ্টা করুন।"
                                    )
                                    return@Button
                                }
                                scope.launch {
                                    if (rememberMe) onRememberUsername(matched.username)
                                }
                                errorMsg = null
                                infoMsg = null
                                isLoading = true
                                AuthManager.attemptAutoSignIn(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onUnauthenticated = {
                                        launchGoogleAuth()
                                    },
                                    scope = scope
                                )
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = expo.accentAmber,
                                contentColor = NavyDeep
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("username_sign_in_button")
                        ) {
                            if (isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = NavyDeep,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = AppStrings.tr(lang, "Entering Arena...", "অ্যারেনায় প্রবেশ করছে..."),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = AppStrings.tr(lang, "Sign In", "সাইন ইন করুন"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = AppStrings.tr(lang, "No account? ", "অ্যাকাউন্ট নেই? "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = expo.mutedText
                            )
                            TextButton(
                                onClick = {
                                    authMode = AuthMode.SIGN_UP
                                    errorMsg = null
                                    infoMsg = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("open_sign_up_button")
                            ) {
                                Text(
                                    text = AppStrings.tr(lang, "Create Account", "অ্যাকাউন্ট তৈরি করুন"),
                                    color = expo.accentAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = expo.cardBorder)
                            Text(
                                text = AppStrings.tr(lang, "OR", "অথবা"),
                                style = MaterialTheme.typography.labelSmall,
                                color = expo.mutedText
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = expo.cardBorder)
                        }

                        OutlinedButton(
                            onClick = { launchGoogleAuth() },
                            enabled = !isLoading,
                            border = BorderStroke(1.2.dp, expo.accentAmber.copy(alpha = 0.85f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = expo.accentAmber, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = AppStrings.tr(lang, "Sign in with Google", "গুগল দিয়ে সাইন ইন করুন"),
                                color = expo.accentAmber,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        // SIGN UP MODE (Matches Let's Start / Create an account screenshot)
                        Text(
                            text = AppStrings.tr(lang, "Sign Up", "সাইন আপ"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )

                        OutlinedTextField(
                            value = signupUsername,
                            onValueChange = {
                                signupUsername = it.take(20)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "UserName", "ইউজারনেম")) },
                            leadingIcon = { Icon(Icons.Filled.Person, null, tint = expo.accentAmber) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_username_input")
                        )

                        OutlinedTextField(
                            value = signupEmail,
                            onValueChange = {
                                signupEmail = it.take(80)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "Email Address", "ইমেইল অ্যাড্রেস")) },
                            leadingIcon = { Icon(Icons.Filled.Email, null, tint = expo.accentAmber) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_email_input")
                        )

                        OutlinedTextField(
                            value = signupMobile,
                            onValueChange = {
                                signupMobile = it.filter { ch -> ch.isDigit() }.take(11)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "Mobile Number", "মোবাইল নম্বর")) },
                            placeholder = { Text("01XXXXXXXXX") },
                            leadingIcon = { Icon(Icons.Filled.Phone, null, tint = expo.accentAmber) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_mobile_input")
                        )

                        OutlinedTextField(
                            value = signupPassword,
                            onValueChange = {
                                signupPassword = it.take(64)
                                errorMsg = null
                                infoMsg = null
                            },
                            label = { Text(AppStrings.tr(lang, "Password", "পাসওয়ার্ড")) },
                            leadingIcon = { Icon(Icons.Filled.Lock, null, tint = expo.accentAmber) },
                            trailingIcon = {
                                IconButton(onClick = { signupPassVisible = !signupPassVisible }) {
                                    Icon(
                                        imageVector = if (signupPassVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            },
                            visualTransformation = if (signupPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_password_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { agreedTerms = !agreedTerms }
                        ) {
                            Checkbox(
                                checked = agreedTerms,
                                onCheckedChange = { agreedTerms = it },
                                colors = CheckboxDefaults.colors(checkedColor = expo.accentAmber, checkmarkColor = NavyDeep),
                                modifier = Modifier.testTag("signup_terms_checkbox")
                            )
                            Text(
                                text = AppStrings.tr(
                                    lang,
                                    "I agree to the Terms and Conditions and Privacy Policy",
                                    "আমি শর্তাবলী ও গোপনীয়তা নীতিতে সম্মত (১৮+)"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = expo.mutedText
                            )
                        }

                        StatusBanners(errorMsg = errorMsg, infoMsg = infoMsg)

                        Button(
                            onClick = {
                                val uClean = signupUsername.trim()
                                val eClean = signupEmail.trim()
                                val mClean = signupMobile.trim()
                                val pClean = signupPassword

                                when {
                                    uClean.length !in 3..20 -> {
                                        errorMsg = AppStrings.tr(
                                            lang,
                                            "Username must be 3-20 characters.",
                                            "ইউজারনেম ৩ থেকে ২০ অক্ষরের হতে হবে।"
                                        )
                                        return@Button
                                    }
                                    !eClean.contains("@") || !eClean.contains(".") || eClean.length < 5 -> {
                                        errorMsg = AppStrings.tr(
                                            lang,
                                            "Please enter a valid email address.",
                                            "সঠিক ইমেইল অ্যাড্রেস দিন।"
                                        )
                                        return@Button
                                    }
                                    !AppStrings.isValidBdMobile(mClean) -> {
                                        errorMsg = AppStrings.tr(
                                            lang,
                                            "Enter a valid 11-digit BD mobile number (01XXXXXXXXX).",
                                            "সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন (01XXXXXXXXX)।"
                                        )
                                        return@Button
                                    }
                                    pClean.length < 6 -> {
                                        errorMsg = AppStrings.tr(
                                            lang,
                                            "Password must be at least 6 characters.",
                                            "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
                                        )
                                        return@Button
                                    }
                                    !agreedTerms -> {
                                        errorMsg = AppStrings.tr(
                                            lang,
                                            "Please agree to the Terms and Conditions and Privacy Policy.",
                                            "দয়া করে শর্তাবলী ও নীতিমালায় সম্মতি দিন।"
                                        )
                                        return@Button
                                    }
                                }

                                errorMsg = null
                                infoMsg = null
                                isLoading = true
                                scope.launch {
                                    val account = PlayerCredentialAccount(
                                        username = uClean,
                                        email = eClean,
                                        mobile = mClean,
                                        passwordHash = AuthManager.hashPassword(pClean),
                                    )
                                    onCreatePlayerAccount(account)
                                    loginIdentifier = uClean
                                    loginPassword = ""
                                    launchGoogleAuth()
                                }
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = expo.accentAmber,
                                contentColor = NavyDeep
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_account_button")
                        ) {
                            if (isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = NavyDeep,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = AppStrings.tr(lang, "Creating Account...", "অ্যাকাউন্ট তৈরি হচ্ছে..."),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = AppStrings.tr(lang, "Create Account", "অ্যাকাউন্ট তৈরি করুন"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = AppStrings.tr(lang, "Already have an account? ", "আগেই অ্যাকাউন্ট আছে? "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = expo.mutedText
                            )
                            TextButton(
                                onClick = {
                                    authMode = AuthMode.SIGN_IN
                                    errorMsg = null
                                    infoMsg = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("go_to_sign_in_button")
                            ) {
                                Text(
                                    text = AppStrings.tr(lang, "Sign In", "সাইন ইন"),
                                    color = expo.accentAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

            Spacer(Modifier.height(16.dp))

            Text(
                text = AppStrings.tr(
                    lang,
                    "Responsible Play: 18+ only. Skill-based esports tournaments. Duplicate accounts or emulator/hack usage results in permanent ban.",
                    "দায়িত্বশীল খেলা: শুধুমাত্র ১৮+ বয়সীদের জন্য। স্কিল-ভিত্তিক ই-স্পোর্টস টুর্নামেন্ট। হ্যাক বা ডুপ্লিকেট অ্যাকাউন্ট ব্যান করা হবে।"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = expo.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = footerReveal.value
                    translationY = (1f - footerReveal.value) * 16f
                }
            )
        }
    }
}

@Composable
private fun StatusBanners(errorMsg: String?, infoMsg: String?) {
    val expo = LocalExpoColors.current
    AnimatedVisibility(
        visible = !errorMsg.isNullOrBlank(),
        enter = fadeIn(tween(200)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
    ) {
        if (!errorMsg.isNullOrBlank()) {
            Surface(
                color = expo.danger.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, expo.danger.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg,
                    color = expo.danger,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
    AnimatedVisibility(
        visible = !infoMsg.isNullOrBlank(),
        enter = fadeIn(tween(200)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
    ) {
        if (!infoMsg.isNullOrBlank()) {
            Surface(
                color = expo.accentAmber.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, expo.accentAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = infoMsg,
                    color = expo.accentAmber,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
