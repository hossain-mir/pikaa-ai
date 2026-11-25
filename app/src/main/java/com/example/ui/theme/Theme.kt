package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.SecurePreferences

data class PikaaCustomColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val card: Color,
    val bubbleUser: Color,
    val bubblePikaa: Color,
    val border: Color,
    val borderCyan: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDim: Color,
    val cyan: Color,
    val blue: Color,
    val mint: Color,
    val pillBg: Color,
    val pillText: Color,
    val onlineGreen: Color,
    val waterDropHighlight: Color,
    val waterDropCaustic: Color,
    // Semantic Theme Colors (Theme-Aware)
    val primaryText: Color,
    val secondaryText: Color,
    val hintText: Color,
    val iconColor: Color,
    val inputText: Color,
    val inputHint: Color,
    val cardText: Color,
    val buttonText: Color,
    val insetSurface: Color,
    val accentText: Color
)

/**
 * VDPAI Midnight Dark Palette (Optional Dark Mode Toggle)
 */
val DarkPikaaColors = PikaaCustomColors(
    isDark = true,
    background = Color(0xFF0B1020),          // Deep Midnight Navy
    backgroundSecondary = Color(0xFF0F172A), // Subtle Indigo Depth
    surface = Color(0xFF131B31),             // Elevated Navy Surface
    card = Color(0xFF151E36),                // Elevated Card Surface
    bubbleUser = Color(0xFF146EF5),          // Vivid Royal Blue User Bubble
    bubblePikaa = Color(0xFF1A243D),         // Soft Slate Navy AI Bubble
    border = Color(0xFF223052),              // Refined Blue-Slate Border
    borderCyan = Color(0xFF3B82F6),          // Luminous Royal Blue Accent
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFCBD5E1),
    textDim = Color(0xFF94A3B8),
    cyan = Color(0xFF38BDF8),
    blue = Color(0xFF146EF5),
    mint = Color(0xFF38BDF8),
    pillBg = Color(0xFF1E2D4D),
    pillText = Color(0xFF93C5FD),
    onlineGreen = Color(0xFF22C55E),
    waterDropHighlight = Color(0x26FFFFFF),
    waterDropCaustic = Color(0x1F146EF5),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFCBD5E1),
    hintText = Color(0xFF94A3B8),
    iconColor = Color(0xFFE2E8F0),
    inputText = Color(0xFFFFFFFF),
    inputHint = Color(0xFF94A3B8),
    cardText = Color(0xFFFFFFFF),
    buttonText = Color(0xFFFFFFFF),
    insetSurface = Color(0xFF1A2540),        // Elevated Inner Control Surface (Dark)
    accentText = Color(0xFF60A5FA)           // High-Contrast Luminous Blue Accent (Dark)
)

/**
 * VDPAI Premium Ice-White & Royal Blue Palette (Default)
 */
val LightPikaaColors = PikaaCustomColors(
    isDark = false,
    background = Color(0xFFF6F9FF),          // Luminous Ice-White Canvas
    backgroundSecondary = Color(0xFFEEF4FF), // Cool Sky Mist Gradient End
    surface = Color(0xFFFFFFFF),             // Pure Frosted White Surface
    card = Color(0xFFFFFFFF),                // Elevated Ice-White Card
    bubbleUser = Color(0xFF0D6EFD),          // Vivid Royal Blue User Bubble
    bubblePikaa = Color(0xFFEEF1F7),         // Soft Cool-Gray AI Bubble
    border = Color(0xFFE4ECF7),              // Hairline Cool-Blue Border
    borderCyan = Color(0xFF0D6EFD),          // Vivid Royal Blue Highlight
    textPrimary = Color(0xFF0F1B3D),         // Deep Midnight Navy Primary Text
    textSecondary = Color(0xFF475569),       // Slate Secondary Text
    textDim = Color(0xFF64748B),             // Muted Cool Slate
    cyan = Color(0xFF00A8FF),                // Crisp Sky Cyan Accent
    blue = Color(0xFF0D6EFD),                // Signature Royal Blue Primary
    mint = Color(0xFF0EA5E9),                // Bright Azure Accent
    pillBg = Color(0xFFDCE8FF),              // Pale Sky Follow-up Pill
    pillText = Color(0xFF0F2B66),            // Deep Cobalt Pill Label
    onlineGreen = Color(0xFF16A34A),         // Crisp Emerald Online Indicator
    waterDropHighlight = Color(0x80FFFFFF),
    waterDropCaustic = Color(0x140D6EFD),
    primaryText = Color(0xFF0F1B3D),
    secondaryText = Color(0xFF475569),
    hintText = Color(0xFF64748B),
    iconColor = Color(0xFF0F1B3D),
    inputText = Color(0xFF0F1B3D),
    inputHint = Color(0xFF64748B),
    cardText = Color(0xFF0F1B3D),
    buttonText = Color(0xFFFFFFFF),
    insetSurface = Color(0xFFF1F6FF),        // Soft Ice-Tinted Inner Control Surface (Light)
    accentText = Color(0xFF0A58CA)           // Deep High-Contrast Royal Blue Accent (Light)
)

val LocalPikaaColors = staticCompositionLocalOf { LightPikaaColors }

object PikaaTheme {
    val colors: PikaaCustomColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current

    val primaryText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.primaryText

    val secondaryText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.secondaryText

    val hintText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.hintText

    val iconColor: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.iconColor

    val inputText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.inputText

    val inputHint: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.inputHint

    val cardText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.cardText

    val buttonText: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.buttonText

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalPikaaColors.current.isDark
}

typealias HumeiraTheme = PikaaTheme

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0B1020),
    secondaryContainer = Color(0xFF1A243D),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF0B1020),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF131B31),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1A243D),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF223052),
    outlineVariant = Color(0xFF1E2A45)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0D6EFD),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBF2FF),
    onPrimaryContainer = Color(0xFF0F2B66),
    secondary = Color(0xFF0F1B3D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEF1F7),
    onSecondaryContainer = Color(0xFF0F1B3D),
    tertiary = Color(0xFF00A8FF),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F9FF),
    onBackground = Color(0xFF0F1B3D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F1B3D),
    surfaceVariant = Color(0xFFEEF1F7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE4ECF7),
    outlineVariant = Color(0xFFEBF1FA)
)

@Composable
fun MyApplicationTheme(
    themeMode: String = SecurePreferences.THEME_LIGHT,
    darkTheme: Boolean = (themeMode == SecurePreferences.THEME_DARK),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val customColors = if (darkTheme) DarkPikaaColors else LightPikaaColors

    CompositionLocalProvider(LocalPikaaColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
