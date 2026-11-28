package com.pikaa.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.pikaa.ai.ui.components.AccessibilityConfig
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.rememberSystemReducedMotion

// Signature Novexa Obsidian Liquid Glass Palette (WCAG AA/AAA Contrast Tuned)
val PikaaBackgroundDark = Color(0xFF090B14)
val PikaaSurfaceDark = Color(0xFF151A2B)
val PikaaSurfaceElevatedDark = Color(0xFF1C233A)
val PikaaPrimary = Color(0xFF8A91FF)
val PikaaSecondary = Color(0xFFB49BFF)
val PikaaAccent = Color(0xFF63D0FF)
val PikaaTextPrimaryDark = Color(0xFFF8FAFC)
val PikaaTextSecondaryDark = Color(0xFFB0BED3)
val PikaaErrorDark = Color(0xFFFF7A96)

// Companion Frosted Pearl Light Liquid Glass Palette (WCAG AA/AAA Contrast Tuned)
val PikaaBackgroundLight = Color(0xFFF2F5FC)
val PikaaSurfaceLight = Color(0xFFFFFFFF)
val PikaaSurfaceElevatedLight = Color(0xFFE9EFFB)
val PikaaPrimaryLight = Color(0xFF474FD9)
val PikaaSecondaryLight = Color(0xFF6B48E8)
val PikaaAccentLight = Color(0xFF0369A1)
val PikaaTextPrimaryLight = Color(0xFF0F172A)
val PikaaTextSecondaryLight = Color(0xFF3B495E)
val PikaaErrorLight = Color(0xFFC81E1E)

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
    orbPrimary = PikaaPrimary.copy(alpha = 0.22f),
    orbSecondary = PikaaSecondary.copy(alpha = 0.16f),
    orbAccent = PikaaAccent.copy(alpha = 0.14f),
    glassFillTop = PikaaSurfaceElevatedDark.copy(alpha = 0.72f),
    glassFillBottom = PikaaSurfaceDark.copy(alpha = 0.60f),
    glassStrongFillTop = PikaaSurfaceElevatedDark.copy(alpha = 0.90f),
    glassStrongFillBottom = PikaaSurfaceDark.copy(alpha = 0.84f),
    glassBorderTopLeft = PikaaTextPrimaryDark.copy(alpha = 0.26f),
    glassBorderBottomRight = PikaaPrimary.copy(alpha = 0.16f),
    userBubbleStart = Color(0xFF565EEB).copy(alpha = 0.96f),
    userBubbleEnd = Color(0xFF7B5BF2).copy(alpha = 0.92f),
    userBubbleText = Color(0xFFFFFFFF),
    codeSurface = Color(0xFF0B0F1D).copy(alpha = 0.92f),
    inlineCodeBackground = PikaaPrimary.copy(alpha = 0.22f),
    subtleText = PikaaTextSecondaryDark,
    accentCyan = PikaaAccent,
    navBarFill = PikaaSurfaceDark.copy(alpha = 0.88f),
    navActivePill = PikaaPrimary.copy(alpha = 0.26f),
    divider = PikaaTextPrimaryDark.copy(alpha = 0.12f),
    badgePendingBg = PikaaAccent.copy(alpha = 0.16f),
    badgePendingText = PikaaAccent
)

internal val HighContrastDarkGlassPalette = PikaaGlassPalette(
    isDark = true,
    backgroundBase = Color(0xFF04060D),
    orbPrimary = PikaaPrimary.copy(alpha = 0.12f),
    orbSecondary = PikaaSecondary.copy(alpha = 0.08f),
    orbAccent = PikaaAccent.copy(alpha = 0.08f),
    glassFillTop = Color(0xFF141B2E).copy(alpha = 0.95f),
    glassFillBottom = Color(0xFF0C1120).copy(alpha = 0.95f),
    glassStrongFillTop = Color(0xFF19223A).copy(alpha = 0.98f),
    glassStrongFillBottom = Color(0xFF101729).copy(alpha = 0.98f),
    glassBorderTopLeft = Color(0xFFFFFFFF).copy(alpha = 0.56f),
    glassBorderBottomRight = Color(0xFF7DE0FF).copy(alpha = 0.36f),
    userBubbleStart = Color(0xFF3E47D9),
    userBubbleEnd = Color(0xFF5D3FD3),
    userBubbleText = Color(0xFFFFFFFF),
    codeSurface = Color(0xFF060912),
    inlineCodeBackground = Color(0xFF2B356B),
    subtleText = Color(0xFFE2E8F0),
    accentCyan = Color(0xFF8BE2FF),
    navBarFill = Color(0xFF0E1426).copy(alpha = 0.98f),
    navActivePill = Color(0xFF8A91FF).copy(alpha = 0.34f),
    divider = Color(0xFFFFFFFF).copy(alpha = 0.28f),
    badgePendingBg = Color(0xFF0E3A52),
    badgePendingText = Color(0xFF9EE8FF)
)

private val LightGlassPalette = PikaaGlassPalette(
    isDark = false,
    backgroundBase = PikaaBackgroundLight,
    orbPrimary = PikaaPrimary.copy(alpha = 0.14f),
    orbSecondary = PikaaSecondary.copy(alpha = 0.12f),
    orbAccent = PikaaAccent.copy(alpha = 0.14f),
    glassFillTop = PikaaSurfaceLight.copy(alpha = 0.88f),
    glassFillBottom = PikaaSurfaceLight.copy(alpha = 0.72f),
    glassStrongFillTop = PikaaSurfaceLight.copy(alpha = 0.96f),
    glassStrongFillBottom = PikaaSurfaceElevatedLight.copy(alpha = 0.90f),
    glassBorderTopLeft = Color.White.copy(alpha = 0.95f),
    glassBorderBottomRight = PikaaPrimaryLight.copy(alpha = 0.26f),
    userBubbleStart = PikaaPrimaryLight,
    userBubbleEnd = PikaaSecondaryLight,
    userBubbleText = Color.White,
    codeSurface = Color(0xFFE6ECF8).copy(alpha = 0.94f),
    inlineCodeBackground = PikaaPrimaryLight.copy(alpha = 0.14f),
    subtleText = PikaaTextSecondaryLight,
    accentCyan = PikaaAccentLight,
    navBarFill = PikaaSurfaceLight.copy(alpha = 0.92f),
    navActivePill = PikaaPrimaryLight.copy(alpha = 0.16f),
    divider = PikaaTextPrimaryLight.copy(alpha = 0.14f),
    badgePendingBg = PikaaAccentLight.copy(alpha = 0.14f),
    badgePendingText = PikaaAccentLight
)

internal val HighContrastLightGlassPalette = PikaaGlassPalette(
    isDark = false,
    backgroundBase = Color(0xFFFFFFFF),
    orbPrimary = PikaaPrimaryLight.copy(alpha = 0.06f),
    orbSecondary = PikaaSecondaryLight.copy(alpha = 0.05f),
    orbAccent = PikaaAccentLight.copy(alpha = 0.05f),
    glassFillTop = Color(0xFFFFFFFF),
    glassFillBottom = Color(0xFFF5F7FC),
    glassStrongFillTop = Color(0xFFFFFFFF),
    glassStrongFillBottom = Color(0xFFEFF3FB),
    glassBorderTopLeft = Color(0xFF0F172A).copy(alpha = 0.45f),
    glassBorderBottomRight = Color(0xFF0F172A).copy(alpha = 0.35f),
    userBubbleStart = Color(0xFF2D34B8),
    userBubbleEnd = Color(0xFF4C2DC4),
    userBubbleText = Color.White,
    codeSurface = Color(0xFFEAF0FA),
    inlineCodeBackground = Color(0xFFD6DCFF),
    subtleText = Color(0xFF1E293B),
    accentCyan = Color(0xFF025482),
    navBarFill = Color(0xFFFFFFFF),
    navActivePill = Color(0xFF2D34B8).copy(alpha = 0.18f),
    divider = Color(0xFF0F172A).copy(alpha = 0.30f),
    badgePendingBg = Color(0xFFD6EEF9),
    badgePendingText = Color(0xFF024870)
)

val LocalPikaaGlass = staticCompositionLocalOf { DarkGlassPalette }

private val PikaaDarkColorScheme = darkColorScheme(
    primary = PikaaPrimary,
    onPrimary = Color(0xFF0C1026),
    primaryContainer = Color(0xFF282D5C),
    onPrimaryContainer = Color(0xFFECEEFF),
    secondary = PikaaSecondary,
    onSecondary = Color(0xFF140D26),
    secondaryContainer = Color(0xFF2E244D),
    onSecondaryContainer = Color(0xFFF3ECFF),
    tertiary = PikaaAccent,
    onTertiary = Color(0xFF041D29),
    tertiaryContainer = Color(0xFF103147),
    onTertiaryContainer = Color(0xFFDDF4FF),
    background = PikaaBackgroundDark,
    onBackground = PikaaTextPrimaryDark,
    surface = PikaaSurfaceDark,
    onSurface = PikaaTextPrimaryDark,
    surfaceVariant = PikaaSurfaceElevatedDark,
    onSurfaceVariant = PikaaTextSecondaryDark,
    outline = Color(0xFF47557A),
    outlineVariant = Color(0xFF2B3554),
    error = PikaaErrorDark,
    onError = Color(0xFF2B0712)
)

private val PikaaHighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA8AEFF),
    onPrimary = Color(0xFF050714),
    primaryContainer = Color(0xFF2B3375),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFCBB6FF),
    onSecondary = Color(0xFF0D061F),
    secondaryContainer = Color(0xFF39296B),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFF8BE2FF),
    onTertiary = Color(0xFF021620),
    tertiaryContainer = Color(0xFF0F3D57),
    onTertiaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF04060D),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0E1424),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1A2238),
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF64748B),
    error = Color(0xFFFF94AB),
    onError = Color(0xFF24030D)
)

private val PikaaLightColorScheme = lightColorScheme(
    primary = PikaaPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E3FF),
    onPrimaryContainer = Color(0xFF151A59),
    secondary = PikaaSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE6FF),
    onSecondaryContainer = Color(0xFF221359),
    tertiary = PikaaAccentLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9F2FF),
    onTertiaryContainer = Color(0xFF032538),
    background = PikaaBackgroundLight,
    onBackground = PikaaTextPrimaryLight,
    surface = PikaaSurfaceLight,
    onSurface = PikaaTextPrimaryLight,
    surfaceVariant = PikaaSurfaceElevatedLight,
    onSurfaceVariant = PikaaTextSecondaryLight,
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1),
    error = PikaaErrorLight,
    onError = Color.White
)

private val PikaaHighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF2D34B8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6DBFF),
    onPrimaryContainer = Color(0xFF0A0D3D),
    secondary = Color(0xFF4C2DC4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1D6FF),
    onSecondaryContainer = Color(0xFF150940),
    tertiary = Color(0xFF025482),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDEBFB),
    onTertiaryContainer = Color(0xFF012033),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF020617),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF020617),
    surfaceVariant = Color(0xFFEFF3FB),
    onSurfaceVariant = Color(0xFF1E293B),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF64748B),
    error = Color(0xFFA61414),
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
    textScaleFactor: Float = 1.0f,
    highContrast: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemReducedMotion = rememberSystemReducedMotion()
    val clampedScale = AccessibilityConfig.clampTextScale(textScaleFactor)
    val accessibilityConfig = remember(clampedScale, highContrast, reducedMotion, systemReducedMotion) {
        AccessibilityConfig(
            textScaleFactor = clampedScale,
            highContrast = highContrast,
            userReducedMotion = reducedMotion,
            systemReducedMotion = systemReducedMotion
        )
    }

    val colorScheme = when {
        darkTheme && highContrast -> PikaaHighContrastDarkColorScheme
        darkTheme -> PikaaDarkColorScheme
        highContrast -> PikaaHighContrastLightColorScheme
        else -> PikaaLightColorScheme
    }
    val glassPalette = when {
        darkTheme && highContrast -> HighContrastDarkGlassPalette
        darkTheme -> DarkGlassPalette
        highContrast -> HighContrastLightGlassPalette
        else -> LightGlassPalette
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, clampedScale) {
        Density(
            density = baseDensity.density,
            fontScale = (baseDensity.fontScale * clampedScale).coerceIn(0.75f, 2.40f)
        )
    }

    CompositionLocalProvider(
        LocalPikaaGlass provides glassPalette,
        LocalAccessibilityConfig provides accessibilityConfig,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PikaaTypography,
            shapes = PikaaShapes,
            content = content
        )
    }
}
