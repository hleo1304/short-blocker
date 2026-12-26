package com.shortblocker.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shortblocker.app.data.AppThemeMode

@Immutable
data class ShortBlockerThemeTokens(
    val cardCornerRadius: Dp,
    val controlCornerRadius: Dp,
    val cardBorderWidth: Dp,
    val cardEmphasisBorderWidth: Dp,
    val cardBorderColor: Color,
    val accentMuted: Color,
    val chartBarColor: Color,
    val chartBarSecondaryColor: Color,
    val chartTrackColor: Color,
    val switchUncheckedTrack: Color,
    val switchUncheckedBorder: Color,
    val switchUncheckedThumb: Color,
    val numberFontFamily: FontFamily
)

val LocalShortBlockerThemeTokens = staticCompositionLocalOf {
    themeTokensFor(AppThemeMode.PURE_LIGHT)
}

private val PureLightColorScheme = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF111111),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF2B2B2B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECECE8),
    onSecondaryContainer = Color(0xFF111111),
    background = Color(0xFFF5F5F3),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFECECE8),
    onSurfaceVariant = Color(0xFF555550),
    outline = Color(0xFF222222),
    outlineVariant = Color(0xFFDCDCD6)
)

private val PureLightTokens = ShortBlockerThemeTokens(
    cardCornerRadius = 14.dp,
    controlCornerRadius = 10.dp,
    cardBorderWidth = 1.dp,
    cardEmphasisBorderWidth = 1.5.dp,
    cardBorderColor = Color(0xFFD4D4CE),
    accentMuted = Color(0xFFE6E6E0),
    chartBarColor = Color(0xFF111111),
    chartBarSecondaryColor = Color(0xFF555550),
    chartTrackColor = Color(0xFFDCDCD6),
    switchUncheckedTrack = Color(0xFFE4E4DE),
    switchUncheckedBorder = Color(0xFF8A8A84),
    switchUncheckedThumb = Color(0xFF111111),
    numberFontFamily = FontFamily.Default
)

private val EInkPaperColorScheme = lightColorScheme(
    primary = Color(0xFF8C3B2B),
    onPrimary = Color(0xFFFAF7F0),
    primaryContainer = Color(0xFF8C3B2B),
    onPrimaryContainer = Color(0xFFFAF7F0),
    secondary = Color(0xFF4A3F35),
    onSecondary = Color(0xFFFAF7F0),
    secondaryContainer = Color(0xFFE7DFCE),
    onSecondaryContainer = Color(0xFF1E1B18),
    background = Color(0xFFEFE9DD),
    onBackground = Color(0xFF1E1B18),
    surface = Color(0xFFFAF7F0),
    onSurface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFFE7DFCE),
    onSurfaceVariant = Color(0xFF5C5347),
    outline = Color(0xFF8A7D6B),
    outlineVariant = Color(0xFFD8CEBC)
)

private val EInkPaperTokens = ShortBlockerThemeTokens(
    cardCornerRadius = 12.dp,
    controlCornerRadius = 8.dp,
    cardBorderWidth = 1.dp,
    cardEmphasisBorderWidth = 1.5.dp,
    cardBorderColor = Color(0xFFD4C9B5),
    accentMuted = Color(0xFFEAD9D2),
    chartBarColor = Color(0xFF8C3B2B),
    chartBarSecondaryColor = Color(0xFF5C5347),
    chartTrackColor = Color(0xFFD8CEBC),
    switchUncheckedTrack = Color(0xFFE3DAC9),
    switchUncheckedBorder = Color(0xFF8A7D6B),
    switchUncheckedThumb = Color(0xFF1E1B18),
    numberFontFamily = FontFamily.Monospace
)

private val OledDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF4F4F6),
    onPrimary = Color(0xFF0A0A0C),
    primaryContainer = Color(0xFFF4F4F6),
    onPrimaryContainer = Color(0xFF0A0A0C),
    secondary = Color(0xFFD4D4DC),
    onSecondary = Color(0xFF0A0A0C),
    secondaryContainer = Color(0xFF1C1C20),
    onSecondaryContainer = Color(0xFFF2F2F5),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF121214),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF1C1C20),
    onSurfaceVariant = Color(0xFF9D9DA6),
    outline = Color(0xFF44444C),
    outlineVariant = Color(0xFF26262A)
)

private val OledDarkTokens = ShortBlockerThemeTokens(
    cardCornerRadius = 15.dp,
    controlCornerRadius = 10.dp,
    cardBorderWidth = 1.dp,
    cardEmphasisBorderWidth = 1.25.dp,
    cardBorderColor = Color(0xFF26262A),
    accentMuted = Color(0xFF222228),
    chartBarColor = Color(0xFFF4F4F6),
    chartBarSecondaryColor = Color(0xFF9D9DA6),
    chartTrackColor = Color(0xFF26262A),
    switchUncheckedTrack = Color(0xFF1E1E22),
    switchUncheckedBorder = Color(0xFF484852),
    switchUncheckedThumb = Color(0xFFD6D6DE),
    numberFontFamily = FontFamily.Monospace
)

private val MinimalSlateColorScheme = darkColorScheme(
    primary = Color(0xFF8FB8DE),
    onPrimary = Color(0xFF0C141D),
    primaryContainer = Color(0xFF8FB8DE),
    onPrimaryContainer = Color(0xFF0C141D),
    secondary = Color(0xFFB8C8D8),
    onSecondary = Color(0xFF0C141D),
    secondaryContainer = Color(0xFF222E3D),
    onSecondaryContainer = Color(0xFFEBF0F6),
    background = Color(0xFF10161E),
    onBackground = Color(0xFFEBF0F6),
    surface = Color(0xFF19222E),
    onSurface = Color(0xFFEBF0F6),
    surfaceVariant = Color(0xFF222E3D),
    onSurfaceVariant = Color(0xFF9AA9BC),
    outline = Color(0xFF3D4E63),
    outlineVariant = Color(0xFF283546)
)

private val MinimalSlateTokens = ShortBlockerThemeTokens(
    cardCornerRadius = 15.dp,
    controlCornerRadius = 10.dp,
    cardBorderWidth = 1.dp,
    cardEmphasisBorderWidth = 1.25.dp,
    cardBorderColor = Color(0xFF2B394B),
    accentMuted = Color(0xFF213244),
    chartBarColor = Color(0xFF8FB8DE),
    chartBarSecondaryColor = Color(0xFF6B89A8),
    chartTrackColor = Color(0xFF283546),
    switchUncheckedTrack = Color(0xFF202B38),
    switchUncheckedBorder = Color(0xFF475B73),
    switchUncheckedThumb = Color(0xFFC5D2E0),
    numberFontFamily = FontFamily.Default
)

private val DeepForestColorScheme = darkColorScheme(
    primary = Color(0xFF8BB89C),
    onPrimary = Color(0xFF0B130F),
    primaryContainer = Color(0xFF8BB89C),
    onPrimaryContainer = Color(0xFF0B130F),
    secondary = Color(0xFFB5C9BC),
    onSecondary = Color(0xFF0B130F),
    secondaryContainer = Color(0xFF1F2B25),
    onSecondaryContainer = Color(0xFFECF1ED),
    background = Color(0xFF0E1411),
    onBackground = Color(0xFFECF1ED),
    surface = Color(0xFF161F1B),
    onSurface = Color(0xFFECF1ED),
    surfaceVariant = Color(0xFF1F2B25),
    onSurfaceVariant = Color(0xFF9AB0A2),
    outline = Color(0xFF394D41),
    outlineVariant = Color(0xFF25342C)
)

private val DeepForestTokens = ShortBlockerThemeTokens(
    cardCornerRadius = 16.dp,
    controlCornerRadius = 10.dp,
    cardBorderWidth = 1.dp,
    cardEmphasisBorderWidth = 1.25.dp,
    cardBorderColor = Color(0xFF27372E),
    accentMuted = Color(0xFF1F3328),
    chartBarColor = Color(0xFF8BB89C),
    chartBarSecondaryColor = Color(0xFF668A74),
    chartTrackColor = Color(0xFF25342C),
    switchUncheckedTrack = Color(0xFF1D2822),
    switchUncheckedBorder = Color(0xFF42594B),
    switchUncheckedThumb = Color(0xFFC2D3C8),
    numberFontFamily = FontFamily.Default
)

fun colorSchemeFor(themeMode: AppThemeMode): ColorScheme = when (themeMode) {
    AppThemeMode.PURE_LIGHT -> PureLightColorScheme
    AppThemeMode.E_INK_PAPER -> EInkPaperColorScheme
    AppThemeMode.OLED_DARK -> OledDarkColorScheme
    AppThemeMode.MINIMAL_SLATE -> MinimalSlateColorScheme
    AppThemeMode.DEEP_FOREST -> DeepForestColorScheme
}

fun themeTokensFor(themeMode: AppThemeMode): ShortBlockerThemeTokens = when (themeMode) {
    AppThemeMode.PURE_LIGHT -> PureLightTokens
    AppThemeMode.E_INK_PAPER -> EInkPaperTokens
    AppThemeMode.OLED_DARK -> OledDarkTokens
    AppThemeMode.MINIMAL_SLATE -> MinimalSlateTokens
    AppThemeMode.DEEP_FOREST -> DeepForestTokens
}

@Composable
fun ShortBlockerTheme(
    themeMode: AppThemeMode = AppThemeMode.PURE_LIGHT,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalShortBlockerThemeTokens provides themeTokensFor(themeMode)) {
        MaterialTheme(
            colorScheme = colorSchemeFor(themeMode),
            content = content
        )
    }
}
