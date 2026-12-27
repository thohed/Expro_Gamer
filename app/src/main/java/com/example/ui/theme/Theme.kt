package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = NavyDeep,
    primaryContainer = Color(0xFF2D2510),
    onPrimaryContainer = AmberGold,
    secondary = GradientTeal,
    onSecondary = NavyDeep,
    secondaryContainer = TealCardStart,
    onSecondaryContainer = TextWhite,
    tertiary = PurpleGlow,
    onTertiary = TextWhite,
    background = NavyDeep,
    onBackground = TextWhite,
    surface = NavySurface,
    onSurface = TextWhite,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = TextMuted,
    outline = NavyCardBorder,
    error = ErrorRed,
    onError = TextWhite,
)

private val LightColorScheme = lightColorScheme(
    primary = AmberGoldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = PurpleGlow,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightCardBorder,
    error = ErrorRed,
    onError = Color.White,
)

private val ExpoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ExpoExtendedColors(
    val isDark: Boolean,
    val cardBg: Color,
    val cardBorder: Color,
    val inputBg: Color,
    val accentAmber: Color,
    val success: Color,
    val danger: Color,
    val tagPink: Color,
    val mutedText: Color,
    val ctaGradient: Brush,
    val leaderboardTabGradient: Brush,
    val invoiceGradient: Brush,
    val withdrawLimitGradient: Brush,
)

val LocalExpoColors = staticCompositionLocalOf {
    ExpoExtendedColors(
        isDark = true,
        cardBg = NavySurface,
        cardBorder = NavyCardBorder,
        inputBg = NavyInputBg,
        accentAmber = AmberGold,
        success = SuccessGreen,
        danger = ErrorRed,
        tagPink = TagPink,
        mutedText = TextMuted,
        ctaGradient = Brush.horizontalGradient(listOf(GradientYellow, GradientTeal, GradientBlue)),
        leaderboardTabGradient = Brush.horizontalGradient(listOf(GradientBlue, PurpleGlow)),
        invoiceGradient = Brush.linearGradient(listOf(Color(0xFF132238), Color(0xFF084B6E))),
        withdrawLimitGradient = Brush.linearGradient(listOf(Color(0xFF0B2239), Color(0xFF135D5B))),
    )
}

@Composable
fun ExpoGamerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) {
        ExpoExtendedColors(
            isDark = true,
            cardBg = NavySurface,
            cardBorder = NavyCardBorder,
            inputBg = NavyInputBg,
            accentAmber = AmberGold,
            success = SuccessGreen,
            danger = ErrorRed,
            tagPink = TagPink,
            mutedText = TextMuted,
            ctaGradient = Brush.horizontalGradient(listOf(GradientYellow, GradientTeal, GradientBlue)),
            leaderboardTabGradient = Brush.horizontalGradient(listOf(GradientBlue, PurpleGlow)),
            invoiceGradient = Brush.linearGradient(listOf(Color(0xFF132238), Color(0xFF084B6E))),
            withdrawLimitGradient = Brush.linearGradient(listOf(Color(0xFF0B2239), Color(0xFF135D5B))),
        )
    } else {
        ExpoExtendedColors(
            isDark = false,
            cardBg = LightSurface,
            cardBorder = LightCardBorder,
            inputBg = LightElevated,
            accentAmber = AmberGoldDark,
            success = SuccessGreenDark,
            danger = ErrorRed,
            tagPink = TagPink,
            mutedText = LightTextSecondary,
            ctaGradient = Brush.horizontalGradient(listOf(GradientYellow, GradientTeal, GradientBlue)),
            leaderboardTabGradient = Brush.horizontalGradient(listOf(GradientBlue, PurpleGlow)),
            invoiceGradient = Brush.linearGradient(listOf(Color(0xFF0F294A), Color(0xFF0E6BA8))),
            withdrawLimitGradient = Brush.linearGradient(listOf(Color(0xFF0F3D4C), Color(0xFF0D9488))),
        )
    }

    CompositionLocalProvider(LocalExpoColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ExpoTypography,
            shapes = ExpoShapes,
            content = content
        )
    }
}
