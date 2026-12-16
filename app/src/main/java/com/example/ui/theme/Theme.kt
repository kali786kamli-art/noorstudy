package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class NoorStudyPalette(
    val canvasTop: Color = WorkspaceCanvasTop,
    val canvasBottom: Color = WorkspaceCanvasBottom,
    val barSurface: Color = WorkspaceBarSurface,
    val barDivider: Color = WorkspaceBarDivider,
    val heroTop: Color = WorkspaceHeroTop,
    val heroBottom: Color = WorkspaceHeroBottom,
    val heroBorder: Color = WorkspaceHeroBorder,
    val cardSurface: Color = WorkspaceCardSurface,
    val cardBorder: Color = WorkspaceCardBorder,
    val deepInset: Color = WorkspaceDeepInset,
    val insetBorder: Color = WorkspaceInsetBorder,
    val navActivePill: Color = WorkspaceNavActivePill,
    val buttonSurface: Color = WorkspaceButtonSurface,
    val buttonBorder: Color = WorkspaceButtonBorder,
    val checkFill: Color = WorkspaceCheckFill,
    // Primary brand accent tokens (#2563EB)
    val gold: Color = BrandIndigo,
    val goldBright: Color = BrandIndigoDark,
    val goldBadgeFill: Color = BrandIndigoSoft,
    val goldBadgeBorder: Color = BrandIndigoBorder,
    val brandDeep: Color = BrandIndigoDeep,
    // Warm Amber streak & goal tokens
    val amber: Color = AccentAmber,
    val amberBright: Color = AccentAmberBright,
    val amberSurface: Color = AccentAmberSoft,
    val amberBorder: Color = AccentAmberBorder,
    // Teal, Purple, Sky, Rose, and Dark Slate Hero accents
    val emerald: Color = SuccessEmerald,
    val bellGreen: Color = BellGreen,
    val purple: Color = AccentPurple,
    val purpleSoft: Color = AccentPurpleSoft,
    val sky: Color = AccentSky,
    val skySoft: Color = AccentSkySoft,
    val danger: Color = DangerRed,
    val dangerSoft: Color = DangerRoseSoft,
    val darkHeroStart: Color = DarkHeroStart,
    val darkHeroEnd: Color = DarkHeroEnd,
    val textPrimary: Color = InkPrimary,
    val textBody: Color = InkBody,
    val textSecondary: Color = InkSecondary,
    val textMuted: Color = InkMuted,
    val textOnGold: Color = TextOnBrand
)

private val CleanWorkspaceLightPalette = NoorStudyPalette()

private val CleanWorkspaceColorScheme = lightColorScheme(
    primary = BrandIndigo,
    onPrimary = TextOnBrand,
    primaryContainer = BrandIndigoSoft,
    onPrimaryContainer = BrandIndigoDeep,
    secondary = SuccessEmerald,
    onSecondary = TextOnBrand,
    secondaryContainer = WorkspaceCheckFill,
    onSecondaryContainer = SuccessEmerald,
    tertiary = AccentAmber,
    onTertiary = TextOnBrand,
    tertiaryContainer = AccentAmberSoft,
    onTertiaryContainer = AccentAmber,
    background = WorkspaceCanvasBottom,
    onBackground = InkPrimary,
    surface = WorkspaceCardSurface,
    onSurface = InkPrimary,
    surfaceVariant = WorkspaceButtonSurface,
    onSurfaceVariant = InkSecondary,
    outline = WorkspaceCardBorder,
    error = DangerRed,
    onError = TextOnBrand
)

val LocalNoorStudyColors = staticCompositionLocalOf { CleanWorkspaceLightPalette }

object NoorStudyThemeTokens {
    val colors: NoorStudyPalette
        @Composable get() = LocalNoorStudyColors.current
}

@Composable
fun NoorStudyTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalNoorStudyColors provides CleanWorkspaceLightPalette) {
        MaterialTheme(
            colorScheme = CleanWorkspaceColorScheme,
            typography = NoorStudyTypography,
            content = content
        )
    }
}
