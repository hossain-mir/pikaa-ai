package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * VDPAI Luminous Canvas Background:
 * - Light: Cool Ice-White subtle vertical gradient (#F7FAFF -> #EFF5FF)
 * - Dark: Deep Midnight Navy subtle vertical gradient (#0B1020 -> #0F172A)
 */
fun Modifier.ambientGlassBackground(): Modifier = composed {
    val colors = LocalPikaaColors.current
    this.background(
        Brush.verticalGradient(
            colors = listOf(
                colors.background,
                colors.backgroundSecondary
            )
        )
    )
}

/**
 * VDPAI Elevated Frosted Card Modifier:
 * - Soft blue-tinted elevation shadow in Light Mode
 * - Crisp hairline border & clean rounded geometry
 */
fun Modifier.futuristicPurpleGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    borderWidth: Dp = 1.dp,
    glowAccent: Color = Color(0xFFE4ECF7),
    backgroundAlpha: Float = 1.0f
): Modifier = composed {
    val colors = LocalPikaaColors.current
    val shadowColor = if (colors.isDark) Color(0x33000000) else Color(0x1A0D6EFD)

    this
        .shadow(
            elevation = if (colors.isDark) 4.dp else 8.dp,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
        .clip(shape)
        .background(colors.card.copy(alpha = backgroundAlpha))
        .border(width = borderWidth, color = colors.border, shape = shape)
}

fun Modifier.premiumGlassCard(
    shape: Shape = RoundedCornerShape(20.dp),
    borderWidth: Dp = 1.dp,
    glowAccent: Color = Color(0xFFE4ECF7)
): Modifier = futuristicPurpleGlass(
    shape = shape,
    borderWidth = borderWidth,
    glowAccent = glowAccent
)

fun Modifier.glassButton(
    isSelected: Boolean = false,
    shape: Shape = RoundedCornerShape(14.dp),
    borderWidth: Dp = 1.dp,
    tintColor: Color = Color(0xFF0D6EFD)
): Modifier = composed {
    val colors = LocalPikaaColors.current
    val bg = if (isSelected) {
        if (colors.isDark) Color(0xFF1E2D4D) else Color(0xFFEBF2FF)
    } else {
        colors.surface
    }
    val borderCol = if (isSelected) tintColor else colors.border

    this
        .clip(shape)
        .background(bg)
        .border(width = borderWidth, color = borderCol, shape = shape)
}

fun Modifier.glassOrbContainer(
    shape: Shape = CircleShape,
    borderWidth: Dp = 1.dp,
    haloColor: Color = Color(0xFF0D6EFD)
): Modifier = composed {
    val colors = LocalPikaaColors.current
    val bg = if (colors.isDark) Color(0xFF1A243D) else Color(0xFFEBF2FF)
    this
        .clip(shape)
        .background(bg)
        .border(width = borderWidth, color = colors.border, shape = shape)
}

fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(18.dp),
    borderWidth: Dp = 1.dp,
    tintColor: Color? = null,
    backgroundAlpha: Float = 1.0f,
    includeDropSheen: Boolean = false
): Modifier = futuristicPurpleGlass(
    shape = shape,
    borderWidth = borderWidth,
    backgroundAlpha = backgroundAlpha
)

fun Modifier.waterDropCapsule(
    accentColor: Color? = null,
    isGlowing: Boolean = false
): Modifier = composed {
    val colors = LocalPikaaColors.current
    this
        .clip(RoundedCornerShape(24.dp))
        .background(if (colors.isDark) Color(0xFF1A243D) else Color(0xFFEEF4FF))
        .border(width = 1.dp, color = colors.border, shape = RoundedCornerShape(24.dp))
}

fun Modifier.waterDropIcon(
    shape: Shape = CircleShape,
    borderWidth: Dp = 1.dp,
    accentColor: Color? = null,
    isSelected: Boolean = false
): Modifier = composed {
    val colors = LocalPikaaColors.current
    val bg = if (isSelected) {
        if (colors.isDark) Color(0xFF1E2D4D) else Color(0xFFDCE8FF)
    } else {
        if (colors.isDark) Color(0xFF1A243D) else Color(0xFFEBF2FF)
    }
    val borderCol = if (isSelected) (accentColor ?: colors.blue) else colors.border

    this
        .clip(shape)
        .background(bg)
        .border(width = borderWidth, color = borderCol, shape = shape)
}

fun Modifier.waterGlassIcon(
    shape: Shape = CircleShape,
    borderWidth: Dp = 1.dp,
    accentColor: Color? = null,
    isSelected: Boolean = false
): Modifier = this.waterDropIcon(
    shape = shape,
    borderWidth = borderWidth,
    accentColor = accentColor,
    isSelected = isSelected
)

fun Modifier.waterGlassButton(
    shape: Shape = RoundedCornerShape(14.dp),
    borderWidth: Dp = 1.dp,
    accentColor: Color? = null,
    isSelected: Boolean = false
): Modifier = this.glassButton(
    isSelected = isSelected,
    shape = shape,
    borderWidth = borderWidth,
    tintColor = accentColor ?: Color(0xFF0D6EFD)
)

fun Modifier.glowTransactionBorder(
    primaryColor: Color? = null,
    secondaryColor: Color? = null,
    borderWidth: Dp = 1.dp,
    shape: Shape = RoundedCornerShape(14.dp),
    speedMillis: Int = 0,
    isActive: Boolean = true
): Modifier = composed {
    val colors = LocalPikaaColors.current
    this.border(width = borderWidth, color = colors.border, shape = shape)
}

fun Modifier.glowHalo(
    glowColor: Color = Color(0xFF0D6EFD),
    glowRadius: Dp = 0.dp,
    minAlpha: Float = 0f,
    maxAlpha: Float = 0f,
    pulseSpeedMillis: Int = 0
): Modifier = this

fun Modifier.glowTransactionShimmer(
    color: Color = Color(0xFF0D6EFD),
    durationMillis: Int = 0,
    isActive: Boolean = false
): Modifier = this
