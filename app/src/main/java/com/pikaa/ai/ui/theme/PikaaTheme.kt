package com.pikaa.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.R

// Signature Pikaa AI Obsidian Liquid Glass Palette
val PikaaBackgroundDark = Color(0xFF090B14)
val PikaaSurfaceDark = Color(0xFF151A2B)
val PikaaSurfaceElevatedDark = Color(0xFF1C233A)
val PikaaPrimary = Color(0xFF7C83FF)
val PikaaSecondary = Color(0xFFA78BFA)
val PikaaAccent = Color(0xFF56C8FF)
val PikaaTextPrimaryDark = Color(0xFFF8FAFC)
val PikaaTextSecondaryDark = Color(0xFF94A3B8)
val PikaaErrorDark = Color(0xFFFF6B8A)

// Companion Frosted Pearl Light Liquid Glass Palette
val PikaaBackgroundLight = Color(0xFFF2F5FC)
val PikaaSurfaceLight = Color(0xFFFFFFFF)
val PikaaSurfaceElevatedLight = Color(0xFFE9EFFB)
val PikaaPrimaryLight = Color(0xFF565EEB)
val PikaaSecondaryLight = Color(0xFF7C5DFA)
val PikaaAccentLight = Color(0xFF0284C7)
val PikaaTextPrimaryLight = Color(0xFF0F172A)
val PikaaTextSecondaryLight = Color(0xFF475569)
val PikaaErrorLight = Color(0xFFDC2626)

@Immutable
data class PikaaGlassPalette(
    val isDark: Boolean,
    val backgroundBase: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbAccent: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassStrongFillTop: Color,
    val glassStrongFillBottom: Color,
    val glassBorderTopLeft: Color,
    val glassBorderBottomRight: Color,
    val userBubbleStart: Color,
    val userBubbleEnd: Color,
    val userBubbleText: Color,
    val codeSurface: Color,
    val inlineCodeBackground: Color,
    val subtleText: Color,
    val accentCyan: Color,
    val navBarFill: Color,
    val navActivePill: Color,
    val divider: Color,
    val badgePendingBg: Color,
    val badgePendingText: Color
)

private val DarkGlassPalette = PikaaGlassPalette(
    isDark = true,
    backgroundBase = PikaaBackgroundDark,
    orbPrimary = PikaaPrimary.copy(alpha = 0.24f),
    orbSecondary = PikaaSecondary.copy(alpha = 0.18f),
    orbAccent = PikaaAccent.copy(alpha = 0.16f),
    glassFillTop = PikaaSurfaceElevatedDark.copy(alpha = 0.64f),
    glassFillBottom = PikaaSurfaceDark.copy(alpha = 0.50f),
    glassStrongFillTop = PikaaSurfaceElevatedDark.copy(alpha = 0.86f),
    glassStrongFillBottom = PikaaSurfaceDark.copy(alpha = 0.78f),
    glassBorderTopLeft = PikaaTextPrimaryDark.copy(alpha = 0.22f),
    glassBorderBottomRight = PikaaPrimary.copy(alpha = 0.10f),
    userBubbleStart = PikaaPrimary.copy(alpha = 0.92f),
    userBubbleEnd = PikaaSecondary.copy(alpha = 0.85f),
    userBubbleText = PikaaTextPrimaryDark,
    codeSurface = Color(0xFF0B0F1D).copy(alpha = 0.90f),
    inlineCodeBackground = PikaaPrimary.copy(alpha = 0.18f),
    subtleText = PikaaTextSecondaryDark,
    accentCyan = PikaaAccent,
    navBarFill = PikaaSurfaceDark.copy(alpha = 0.82f),
    navActivePill = PikaaPrimary.copy(alpha = 0.22f),
    divider = PikaaTextPrimaryDark.copy(alpha = 0.08f),
    badgePendingBg = PikaaAccent.copy(alpha = 0.14f),
    badgePendingText = PikaaAccent
)

private val LightGlassPalette = PikaaGlassPalette(
    isDark = false,
    backgroundBase = PikaaBackgroundLight,
    orbPrimary = PikaaPrimary.copy(alpha = 0.16f),
    orbSecondary = PikaaSecondary.copy(alpha = 0.14f),
    orbAccent = PikaaAccent.copy(alpha = 0.16f),
    glassFillTop = PikaaSurfaceLight.copy(alpha = 0.82f),
    glassFillBottom = PikaaSurfaceLight.copy(alpha = 0.62f),
    glassStrongFillTop = PikaaSurfaceLight.copy(alpha = 0.94f),
    glassStrongFillBottom = PikaaSurfaceElevatedLight.copy(alpha = 0.86f),
    glassBorderTopLeft = Color.White.copy(alpha = 0.95f),
    glassBorderBottomRight = PikaaPrimaryLight.copy(alpha = 0.18f),
    userBubbleStart = PikaaPrimaryLight,
    userBubbleEnd = PikaaSecondaryLight,
    userBubbleText = Color.White,
    codeSurface = Color(0xFFE6ECF8).copy(alpha = 0.90f),
    inlineCodeBackground = PikaaPrimaryLight.copy(alpha = 0.12f),
    subtleText = PikaaTextSecondaryLight,
    accentCyan = PikaaAccentLight,
    navBarFill = PikaaSurfaceLight.copy(alpha = 0.88f),
    navActivePill = PikaaPrimaryLight.copy(alpha = 0.14f),
    divider = PikaaTextPrimaryLight.copy(alpha = 0.08f),
    badgePendingBg = PikaaAccentLight.copy(alpha = 0.12f),
    badgePendingText = PikaaAccentLight
)

val LocalPikaaGlass = staticCompositionLocalOf { DarkGlassPalette }

private val PikaaDarkColorScheme = darkColorScheme(
    primary = PikaaPrimary,
    onPrimary = PikaaTextPrimaryDark,
    primaryContainer = Color(0xFF282D5C),
    onPrimaryContainer = Color(0xFFE3E5FF),
    secondary = PikaaSecondary,
    onSecondary = Color(0xFF140D26),
    secondaryContainer = Color(0xFF2E244D),
    onSecondaryContainer = Color(0xFFEDE4FF),
    tertiary = PikaaAccent,
    onTertiary = Color(0xFF041D29),
    tertiaryContainer = Color(0xFF103147),
    onTertiaryContainer = Color(0xFFD2F1FF),
    background = PikaaBackgroundDark,
    onBackground = PikaaTextPrimaryDark,
    surface = PikaaSurfaceDark,
    onSurface = PikaaTextPrimaryDark,
    surfaceVariant = PikaaSurfaceElevatedDark,
    onSurfaceVariant = PikaaTextSecondaryDark,
    outline = Color(0xFF333C5C),
    outlineVariant = Color(0xFF222942),
    error = PikaaErrorDark,
    onError = Color(0xFF2B0712)
)

private val PikaaLightColorScheme = lightColorScheme(
    primary = PikaaPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E3FF),
    onPrimaryContainer = Color(0xFF1A1F66),
    secondary = PikaaSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE6FF),
    onSecondaryContainer = Color(0xFF281966),
    tertiary = PikaaAccentLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9F2FF),
    onTertiaryContainer = Color(0xFF042D42),
    background = PikaaBackgroundLight,
    onBackground = PikaaTextPrimaryLight,
    surface = PikaaSurfaceLight,
    onSurface = PikaaTextPrimaryLight,
    surfaceVariant = PikaaSurfaceElevatedLight,
    onSurfaceVariant = PikaaTextSecondaryLight,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = PikaaErrorLight,
    onError = Color.White
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val PikaaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

val PikaaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PikaaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PikaaDarkColorScheme else PikaaLightColorScheme
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalPikaaGlass provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PikaaTypography,
            shapes = PikaaShapes,
            content = content
        )
    }
}
