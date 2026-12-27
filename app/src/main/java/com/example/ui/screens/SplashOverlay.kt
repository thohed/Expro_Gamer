package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.AppLang
import com.example.core.AppStrings
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NavyDeep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ObsidianBlack = Color(0xFF010000)
private val NeonMagenta = Color(0xFFE024FF)
private val CyberCyan = Color(0xFF00D4FF)

@Composable
fun AnimatedSplashOverlay(
    visible: Boolean,
    lang: AppLang,
    onSplashFinished: () -> Unit
) {
    var dismissed by remember { mutableStateOf(!visible) }
    if (dismissed) return

    val scope = rememberCoroutineScope()
    var isFinishing by remember { mutableStateOf(false) }

    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.35f) }
    val logoRotZ = remember { Animatable(-12f) }
    val ringSpin = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val hexExpand = remember { Animatable(0f) }
    val glintSweep = remember { Animatable(-0.5f) }
    val scanLineY = remember { Animatable(0f) }
    val badgeReveal = remember { Animatable(0f) }
    val doorOpen = remember { Animatable(if (visible) 0f else 1f) }

    // Pre-allocated Brushes & Paths to prevent per-frame GC / shader recompilation stalls
    val topDoorBrush = remember {
        Brush.verticalGradient(colors = listOf(ObsidianBlack, Color(0xFF070A16), NavyDeep))
    }
    val bottomDoorBrush = remember {
        Brush.verticalGradient(colors = listOf(NavyDeep, Color(0xFF070A16), ObsidianBlack))
    }
    val outerArcBrush1 = remember {
        Brush.sweepGradient(listOf(NeonMagenta, AmberGold, Color.Transparent, NeonMagenta))
    }
    val outerArcBrush2 = remember {
        Brush.sweepGradient(listOf(CyberCyan, Color.Transparent, CyberCyan))
    }
    val hexStrokeBrush = remember {
        Brush.linearGradient(
            listOf(
                NeonMagenta.copy(alpha = 0.70f),
                AmberGold.copy(alpha = 0.55f),
                CyberCyan.copy(alpha = 0.70f)
            )
        )
    }
    val crestBorderBrush = remember {
        Brush.linearGradient(listOf(NeonMagenta, AmberGold, CyberCyan))
    }
    val dividerBrush = remember {
        Brush.horizontalGradient(
            listOf(Color.Transparent, NeonMagenta, AmberGold, CyberCyan, Color.Transparent)
        )
    }
    val badgeBorderBrush = remember {
        Brush.horizontalGradient(listOf(NeonMagenta.copy(alpha = 0.7f), AmberGold, CyberCyan.copy(alpha = 0.7f)))
    }
    val hexPath = remember { Path() }
    val shardPath = remember { Path() }

    fun triggerDismiss(speedy: Boolean = false) {
        if (isFinishing) return
        isFinishing = true
        scope.launch {
            onSplashFinished()
            doorOpen.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (speedy) 340 else 460,
                    easing = FastOutSlowInEasing
                )
            )
            dismissed = true
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        launch { scanLineY.animateTo(1f, tween(850, easing = LinearEasing)) }
        launch { logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            logoRotZ.animateTo(0f, tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            ringSpin.animateTo(1080f, tween(2600, easing = FastOutSlowInEasing))
        }
        launch {
            delay(160L)
            shockwave.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        }
        launch {
            delay(120L)
            hexExpand.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
        launch {
            delay(480L)
            glintSweep.animateTo(1.5f, tween(720, easing = FastOutSlowInEasing))
        }
        launch {
            delay(380L)
            badgeReveal.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }

        // Full display hold duration (2.25 seconds) so the user clearly sees and appreciates the visual animation
        delay(2250L)
        triggerDismiss(speedy = false)
    }

    val openProgress = doorOpen.value
    val centerFade = (1f - openProgress * 1.4f).coerceIn(0f, 1f)
    val centerZoom = 1f + openProgress * 0.22f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // If user taps the screen during splash, smoothly expedite entry
                triggerDismiss(speedy = true)
            }
            .testTag("app_splash_screen")
    ) {
        // Split Twin Blast Doors + High-Speed Vertical Arena Laser Scan
        Canvas(modifier = Modifier.fillMaxSize()) {
            val halfH = size.height / 2f
            val doorShift = halfH * openProgress

            drawRect(
                brush = topDoorBrush,
                topLeft = Offset(0f, -doorShift),
                size = Size(size.width, halfH + 2f)
            )
            drawRect(
                brush = bottomDoorBrush,
                topLeft = Offset(0f, halfH + doorShift),
                size = Size(size.width, halfH + 2f)
            )

            val edgeAlpha = (0.35f + openProgress * 0.65f) * (1f - openProgress * 0.45f)
            drawLine(
                color = AmberGold.copy(alpha = edgeAlpha),
                start = Offset(0f, halfH - doorShift),
                end = Offset(size.width, halfH - doorShift),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = CyberCyan.copy(alpha = edgeAlpha),
                start = Offset(0f, halfH + doorShift),
                end = Offset(size.width, halfH + doorShift),
                strokeWidth = 2.dp.toPx()
            )

            val scanProgress = scanLineY.value
            if (centerFade > 0.01f && scanProgress in 0.02f..0.98f) {
                val ly = size.height * scanProgress
                drawLine(
                    color = AmberGold.copy(alpha = 0.85f * centerFade),
                    start = Offset(0f, ly),
                    end = Offset(size.width, ly),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Foreground Animated Expo Gamer Crest + Synchronized Cyber Effects
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    alpha = centerFade
                    scaleX = centerZoom
                    scaleY = centerZoom
                },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(284.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val sw = shockwave.value
                    val hx = hexExpand.value

                    // Ambient dual-aura glow
                    drawCircle(
                        color = NeonMagenta.copy(alpha = 0.14f * logoAlpha.value),
                        center = center,
                        radius = size.minDimension * 0.46f
                    )

                    // Expanding shockwave pulse ring
                    if (sw in 0.02f..0.98f) {
                        val pulseRadius = 78.dp.toPx() + sw * 58.dp.toPx()
                        val pulseAlpha = (1f - sw) * 0.78f
                        drawCircle(
                            color = AmberGold.copy(alpha = pulseAlpha),
                            center = center,
                            radius = pulseRadius,
                            style = Stroke(width = (3.2f - sw * 2.0f).dp.toPx())
                        )
                    }

                    // Rotating Cyber Hexagonal Shield Frame (reusing pre-allocated Path)
                    val hexRadius = 86.dp.toPx() + hx * 46.dp.toPx()
                    hexPath.reset()
                    for (i in 0 until 6) {
                        val angle = (PI / 3.0 * i) - PI / 6.0
                        val px = center.x + (hexRadius * cos(angle)).toFloat()
                        val py = center.y + (hexRadius * sin(angle)).toFloat()
                        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                    }
                    hexPath.close()
                    rotate(degrees = (1f - hx) * 48f, pivot = center) {
                        drawPath(
                            path = hexPath,
                            brush = hexStrokeBrush,
                            alpha = logoAlpha.value,
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Snapping Corner HUD Target Brackets
                    val bracketInset = 12.dp.toPx() + (1f - hx) * 26.dp.toPx()
                    val bracketLen = 18.dp.toPx()
                    val bracketStroke = 2.dp.toPx()
                    val bracketAlpha = (hx * logoAlpha.value).coerceIn(0f, 1f)
                    if (bracketAlpha > 0.02f) {
                        val left = bracketInset
                        val right = size.width - bracketInset
                        val top = bracketInset
                        val bottom = size.height - bracketInset
                        val cGold = AmberGold.copy(alpha = 0.85f * bracketAlpha)
                        val cCyan = CyberCyan.copy(alpha = 0.85f * bracketAlpha)
                        // Top-left
                        drawLine(cCyan, Offset(left, top), Offset(left + bracketLen, top), bracketStroke, StrokeCap.Round)
                        drawLine(cCyan, Offset(left, top), Offset(left, top + bracketLen), bracketStroke, StrokeCap.Round)
                        // Top-right
                        drawLine(cGold, Offset(right - bracketLen, top), Offset(right, top), bracketStroke, StrokeCap.Round)
                        drawLine(cGold, Offset(right, top), Offset(right, top + bracketLen), bracketStroke, StrokeCap.Round)
                        // Bottom-left
                        drawLine(cGold, Offset(left, bottom - bracketLen), Offset(left, bottom), bracketStroke, StrokeCap.Round)
                        drawLine(cGold, Offset(left, bottom), Offset(left + bracketLen, bottom), bracketStroke, StrokeCap.Round)
                        // Bottom-right
                        drawLine(cCyan, Offset(right - bracketLen, bottom), Offset(right, bottom), bracketStroke, StrokeCap.Round)
                        drawLine(cCyan, Offset(right, bottom - bracketLen), Offset(right, bottom), bracketStroke, StrokeCap.Round)
                    }

                    // Outer Counter-Rotating Neon Energy Arcs hugging the logo portal
                    val outerR = 112.dp.toPx() * logoScale.value
                    val outerSize = Size(outerR * 2f, outerR * 2f)
                    val outerTopLeft = Offset(center.x - outerR, center.y - outerR)
                    rotate(degrees = ringSpin.value, pivot = center) {
                        drawArc(
                            brush = outerArcBrush1,
                            startAngle = 0f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = outerArcBrush2,
                            startAngle = 180f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Inner Fast Counter-Spinning Cyber Ring
                    val innerR = 104.dp.toPx() * logoScale.value
                    val innerSize = Size(innerR * 2f, innerR * 2f)
                    val innerTopLeft = Offset(center.x - innerR, center.y - innerR)
                    rotate(degrees = -ringSpin.value * 1.25f, pivot = center) {
                        drawArc(
                            color = AmberGold.copy(alpha = 0.85f * logoAlpha.value),
                            startAngle = 45f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = CyberCyan.copy(alpha = 0.85f * logoAlpha.value),
                            startAngle = 225f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // 10 Radial Energy Shards Burst (reusing single Path)
                    val shardDist = 106.dp.toPx() + sw * 32.dp.toPx()
                    val shardAlpha = ((1f - sw * 0.4f) * logoAlpha.value).coerceIn(0f, 1f)
                    val r = (4.0f - sw * 1.3f).dp.toPx()
                    for (i in 0 until 10) {
                        val deg = i * 36f + sw * 18f
                        val rad = deg * (PI / 180.0)
                        val sx = center.x + (shardDist * cos(rad)).toFloat()
                        val sy = center.y + (shardDist * sin(rad)).toFloat()
                        shardPath.reset()
                        shardPath.moveTo(sx, sy - r)
                        shardPath.lineTo(sx + r, sy)
                        shardPath.lineTo(sx, sy + r)
                        shardPath.lineTo(sx - r, sy)
                        shardPath.close()
                        val color = when (i % 3) {
                            0 -> NeonMagenta
                            1 -> CyberCyan
                            else -> AmberGold
                        }
                        drawPath(path = shardPath, color = color.copy(alpha = shardAlpha))
                    }
                }

                // Hero Expo Gamer Crest with hardware-accelerated scale + rotationZ + Specular Glint
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(198.dp)
                        .graphicsLayer {
                            alpha = logoAlpha.value
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            rotationZ = logoRotZ.value
                        }
                        .clip(CircleShape)
                        .background(ObsidianBlack)
                        .border(
                            width = 2.5.dp,
                            brush = crestBorderBrush,
                            shape = CircleShape
                        )
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_expo_gamer_logo),
                        contentDescription = "Expo Gamer Crest",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )

                    val glintPos = glintSweep.value
                    if (glintPos in -0.45f..1.45f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val startX = size.width * glintPos
                            drawLine(
                                color = Color.White.copy(alpha = 0.25f),
                                start = Offset(startX - size.width * 0.22f, 0f),
                                end = Offset(startX + size.width * 0.22f, size.height),
                                strokeWidth = 28.dp.toPx()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "EXPO GAMER",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (4.5f - badgeReveal.value * 1.5f).sp
                ),
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    val s = 0.88f + badgeReveal.value * 0.12f
                    scaleX = s
                    scaleY = s
                    alpha = badgeReveal.value
                    translationY = (1f - badgeReveal.value) * 14f
                }
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(dividerBrush)
                    .graphicsLayer {
                        scaleX = badgeReveal.value.coerceAtLeast(0.1f)
                        alpha = badgeReveal.value
                    }
            )

            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = ObsidianBlack.copy(alpha = 0.72f),
                border = BorderStroke(1.2.dp, badgeBorderBrush),
                modifier = Modifier.alpha(badgeReveal.value)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(CyberCyan)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AppStrings.tr(lang, "BATTLE • WIN • WITHDRAW", "খেলুন • জিতুন • উইথড্র"),
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = AmberGold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Live arena pulsing loading indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = (badgeReveal.value * 0.75f).coerceIn(0f, 1f)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(AmberGold)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = AppStrings.tr(lang, "LOADING ARENA...", "লোড হচ্ছে..."),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.7f)
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(CyberCyan)
                )
            }
        }
    }
}

