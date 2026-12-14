package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NoorStudyPalette(
    val canvasTop: Color = EmeraldCanvasTop,
    val canvasBottom: Color = EmeraldCanvasBottom,
    val barSurface: Color = EmeraldBarSurface,
    val barDivider: Color = EmeraldBarDivider,
    val heroTop: Color = EmeraldHeroTop,
    val heroBottom: Color = EmeraldHeroBottom,
    val heroBorder: Color = EmeraldHeroBorder,
    val cardSurface: Color = EmeraldCardSurface,
    val cardBorder: Color = EmeraldCardBorder,
    val deepInset: Color = EmeraldDeepInset,
    val insetBorder: Color = EmeraldInsetBorder,
    val navActivePill: Color = EmeraldNavActivePill,
    val buttonSurface: Color = EmeraldButtonSurface,
    val buttonBorder: Color = EmeraldButtonBorder,
    val checkFill: Color = EmeraldCheckFill,
    val gold: Color = GoldAccent,
    val goldBright: Color = GoldBright,
    val goldBadgeFill: Color = GoldBadgeFill,
    val goldBadgeBorder: Color = GoldBadgeBorder,
    val emerald: Color = MintEmeraldAccent,
    val danger: Color = DangerRed,
    val textPrimary: Color = TextWhite,
    val textBody: Color = TextBodySoft,
    val textSecondary: Color = TextSage,
    val textMuted: Color = TextSageMuted,
    val textOnGold: Color = TextOnGold
)

private val EmeraldDarkPalette = NoorStudyPalette()

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = TextOnGold,
    secondary = MintEmeraldAccent,
    onSecondary = TextOnGold,
    background = EmeraldCanvasBottom,
    onBackground = TextWhite,
    surface = EmeraldCardSurface,
    onSurface = TextWhite,
    surfaceVariant = EmeraldDeepInset,
    onSurfaceVariant = TextSage,
    outline = EmeraldCardBorder,
    error = DangerRed,
    onError = TextWhite
)

val LocalNoorStudyColors = staticCompositionLocalOf { EmeraldDarkPalette }

object NoorStudyThemeTokens {
    val colors: NoorStudyPalette
        @Composable get() = LocalNoorStudyColors.current
}

@Composable
fun NoorStudyTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalNoorStudyColors provides EmeraldDarkPalette) {
        MaterialTheme(
            colorScheme = EmeraldDarkColorScheme,
            typography = NoorStudyTypography,
            content = content
        )
    }
}
