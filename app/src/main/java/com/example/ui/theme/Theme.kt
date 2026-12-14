package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NoorStudyPalette(
    val bgPrimary: Color,
    val bgCard: Color,
    val bgInput: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentHover: Color,
    val success: Color,
    val danger: Color,
    val border: Color,
    val onAccent: Color = PureWhite
)

private val DarkPalette = NoorStudyPalette(
    bgPrimary = DarkBgPrimary,
    bgCard = DarkBgCard,
    bgInput = DarkBgInput,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    accent = DarkAccent,
    accentHover = DarkAccentHover,
    success = DarkSuccess,
    danger = DarkDanger,
    border = DarkBorder
)

private val LightPalette = NoorStudyPalette(
    bgPrimary = LightBgPrimary,
    bgCard = LightBgCard,
    bgInput = LightBgInput,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    accent = LightAccent,
    accentHover = LightAccentHover,
    success = LightSuccess,
    danger = LightDanger,
    border = LightBorder
)

val LocalNoorStudyColors = staticCompositionLocalOf { DarkPalette }

object NoorStudyThemeTokens {
    val colors: NoorStudyPalette
        @Composable get() = LocalNoorStudyColors.current
}

@Composable
fun NoorStudyTheme(
    lightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val target = if (lightMode) LightPalette else DarkPalette
    val animSpec = tween<Color>(durationMillis = 300)

    val animatedPalette = NoorStudyPalette(
        bgPrimary = animateColorAsState(target.bgPrimary, animSpec, label = "bgPrimary").value,
        bgCard = animateColorAsState(target.bgCard, animSpec, label = "bgCard").value,
        bgInput = animateColorAsState(target.bgInput, animSpec, label = "bgInput").value,
        textPrimary = animateColorAsState(target.textPrimary, animSpec, label = "textPrimary").value,
        textSecondary = animateColorAsState(target.textSecondary, animSpec, label = "textSecondary").value,
        accent = animateColorAsState(target.accent, animSpec, label = "accent").value,
        accentHover = animateColorAsState(target.accentHover, animSpec, label = "accentHover").value,
        success = animateColorAsState(target.success, animSpec, label = "success").value,
        danger = animateColorAsState(target.danger, animSpec, label = "danger").value,
        border = animateColorAsState(target.border, animSpec, label = "border").value,
        onAccent = PureWhite
    )

    val colorScheme = if (lightMode) {
        lightColorScheme(
            primary = animatedPalette.accent,
            onPrimary = PureWhite,
            secondary = animatedPalette.success,
            onSecondary = PureWhite,
            background = animatedPalette.bgPrimary,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.bgCard,
            onSurface = animatedPalette.textPrimary,
            surfaceVariant = animatedPalette.bgInput,
            onSurfaceVariant = animatedPalette.textSecondary,
            outline = animatedPalette.border,
            error = animatedPalette.danger,
            onError = PureWhite
        )
    } else {
        darkColorScheme(
            primary = animatedPalette.accent,
            onPrimary = PureWhite,
            secondary = animatedPalette.success,
            onSecondary = PureWhite,
            background = animatedPalette.bgPrimary,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.bgCard,
            onSurface = animatedPalette.textPrimary,
            surfaceVariant = animatedPalette.bgInput,
            onSurfaceVariant = animatedPalette.textSecondary,
            outline = animatedPalette.border,
            error = animatedPalette.danger,
            onError = PureWhite
        )
    }

    CompositionLocalProvider(LocalNoorStudyColors provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NoorStudyTypography,
            content = content
        )
    }
}
