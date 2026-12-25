package com.blocked.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.blocked.app.data.local.prefs.ThemeMode

@Immutable
data class BlockedSemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
)

private val LightSemanticColors = BlockedSemanticColors(
    success = Color(0xFF1F7A6D),
    successContainer = Color(0xFFD8F0EB),
    onSuccessContainer = Color(0xFF0A3831),
    warning = Color(0xFFB36B14),
    warningContainer = Color(0xFFFFEBD1),
    onWarningContainer = Color(0xFF472700),
    info = Color(0xFF3E5C8A),
    infoContainer = Color(0xFFDCE7F7),
    onInfoContainer = Color(0xFF11294D),
    cardBorder = Color(0xFFDDE3E9),
    subtleSurface = Color(0xFFF0F4F7),
)

private val DarkSemanticColors = BlockedSemanticColors(
    success = Color(0xFF6BC4B8),
    successContainer = Color(0xFF143C36),
    onSuccessContainer = Color(0xFFA7EAE0),
    warning = Color(0xFFF0B45B),
    warningContainer = Color(0xFF442F0D),
    onWarningContainer = Color(0xFFFFDCAA),
    info = Color(0xFF9AB9EB),
    infoContainer = Color(0xFF1E3250),
    onInfoContainer = Color(0xFFD0E2FF),
    cardBorder = Color(0xFF283440),
    subtleSurface = Color(0xFF162029),
)

val LocalBlockedColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F7A6D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEEE8),
    onPrimaryContainer = Color(0xFF062C26),
    secondary = Color(0xFF4A6073),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7E2EC),
    onSecondaryContainer = Color(0xFF142433),
    tertiary = Color(0xFF3E5C8A),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7F9FB),
    onBackground = Color(0xFF131B22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF131B22),
    surfaceVariant = Color(0xFFE9EFF4),
    onSurfaceVariant = Color(0xFF4D5D6B),
    outline = Color(0xFF7B8B99),
    outlineVariant = Color(0xFFD8E0E7),
    error = Color(0xFFB33A3A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADBD9),
    onErrorContainer = Color(0xFF4A0D0D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6BC4B8),
    onPrimary = Color(0xFF042621),
    primaryContainer = Color(0xFF174A43),
    onPrimaryContainer = Color(0xFFA7EAE0),
    secondary = Color(0xFF9FB4C7),
    onSecondary = Color(0xFF10202E),
    secondaryContainer = Color(0xFF243442),
    onSecondaryContainer = Color(0xFFD4E2EE),
    tertiary = Color(0xFF9AB9EB),
    onTertiary = Color(0xFF0F2442),
    background = Color(0xFF0D141A),
    onBackground = Color(0xFFE7EEF4),
    surface = Color(0xFF141D25),
    onSurface = Color(0xFFE7EEF4),
    surfaceVariant = Color(0xFF1E2933),
    onSurfaceVariant = Color(0xFFA2B1BE),
    outline = Color(0xFF5D6D7A),
    outlineVariant = Color(0xFF283440),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF4B0C0C),
    errorContainer = Color(0xFF5E1919),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val BlockedTypography = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun BlockedTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (isDark) DarkColors else LightColors
    val semantic = if (isDark) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalBlockedColors provides semantic) {
        MaterialTheme(
            colorScheme = colors,
            typography = BlockedTypography,
            content = content,
        )
    }
}
