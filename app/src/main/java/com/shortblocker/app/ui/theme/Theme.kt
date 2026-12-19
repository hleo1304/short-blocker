package com.shortblocker.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.shortblocker.app.data.AppThemeMode

val PureWhite = Color(0xFFFFFFFF)
val PureBlack = Color(0xFF000000)

private val PureLightColorScheme = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF000000),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF4F4F4),
    onSecondaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFF404040),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFFD9D9D9)
)

private val OledDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFFFFFFFF),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF141414),
    onSecondaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFFFFFFFF),
    outlineVariant = Color(0xFF303030)
)

private val EInkPaperColorScheme = lightColorScheme(
    primary = Color(0xFF1F1D1A),
    onPrimary = Color(0xFFF4F1EA),
    primaryContainer = Color(0xFF1F1D1A),
    onPrimaryContainer = Color(0xFFF4F1EA),
    secondary = Color(0xFF1F1D1A),
    onSecondary = Color(0xFFF4F1EA),
    secondaryContainer = Color(0xFFEAE5DA),
    onSecondaryContainer = Color(0xFF1F1D1A),
    background = Color(0xFFF4F1EA),
    onBackground = Color(0xFF1F1D1A),
    surface = Color(0xFFF4F1EA),
    onSurface = Color(0xFF1F1D1A),
    surfaceVariant = Color(0xFFEAE5DA),
    onSurfaceVariant = Color(0xFF57524A),
    outline = Color(0xFF1F1D1A),
    outlineVariant = Color(0xFFCEC7B8)
)

private val MinimalSlateColorScheme = darkColorScheme(
    primary = Color(0xFFE6EAF0),
    onPrimary = Color(0xFF1B1F24),
    primaryContainer = Color(0xFFE6EAF0),
    onPrimaryContainer = Color(0xFF1B1F24),
    secondary = Color(0xFFE6EAF0),
    onSecondary = Color(0xFF1B1F24),
    secondaryContainer = Color(0xFF252B33),
    onSecondaryContainer = Color(0xFFE6EAF0),
    background = Color(0xFF1B1F24),
    onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF1B1F24),
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF252B33),
    onSurfaceVariant = Color(0xFFA7B1BF),
    outline = Color(0xFFC5CDD8),
    outlineVariant = Color(0xFF3B434E)
)

fun colorSchemeFor(themeMode: AppThemeMode): ColorScheme = when (themeMode) {
    AppThemeMode.PURE_LIGHT -> PureLightColorScheme
    AppThemeMode.OLED_DARK -> OledDarkColorScheme
    AppThemeMode.E_INK_PAPER -> EInkPaperColorScheme
    AppThemeMode.MINIMAL_SLATE -> MinimalSlateColorScheme
}

fun themePreviewColors(themeMode: AppThemeMode): Pair<Color, Color> {
    val scheme = colorSchemeFor(themeMode)
    return scheme.background to scheme.onBackground
}

@Composable
fun ShortBlockerTheme(
    themeMode: AppThemeMode = AppThemeMode.PURE_LIGHT,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(themeMode),
        content = content
    )
}
