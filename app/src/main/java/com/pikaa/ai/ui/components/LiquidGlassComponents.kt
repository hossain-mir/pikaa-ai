package com.pikaa.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    animateAura: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPikaaGlass.current
    val accessibility = LocalAccessibilityConfig.current
    val effectiveAnimate = animateAura && !accessibility.effectiveReducedMotion
    val phaseState = if (effectiveAnimate) {
        val transition = rememberInfiniteTransition(label = "pikaa_aura_drift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aura_phase"
        )
    } else {
        null
    }

    val orbPrimaryColors = remember(glass.orbPrimary) { listOf(glass.orbPrimary, Color.Transparent) }
    val orbSecondaryColors = remember(glass.orbSecondary) { listOf(glass.orbSecondary, Color.Transparent) }
    val orbAccentColors = remember(glass.orbAccent) { listOf(glass.orbAccent, Color.Transparent) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundBase)
            .drawBehind {
                // Reading phaseState.value strictly inside drawBehind avoids recomposing
                // the root container or any child screens during the continuous aura animation.
                val drift = phaseState?.value ?: 0f
                val w = size.width
                val h = size.height
                val dx = cos(drift) * w * 0.06f
                val dy = sin(drift) * h * 0.04f

                val c1 = Offset(w * 0.16f + dx, h * 0.12f + dy)
                val r1 = w * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(colors = orbPrimaryColors, center = c1, radius = r1),
                    center = c1,
                    radius = r1
                )

                val c2 = Offset(w * 0.88f - dx, h * 0.42f + dy * 0.7f)
                val r2 = w * 0.68f
                drawCircle(
                    brush = Brush.radialGradient(colors = orbSecondaryColors, center = c2, radius = r2),
                    center = c2,
                    radius = r2
                )

                val c3 = Offset(w * 0.25f + dx * 0.5f, h * 0.86f - dy)
                val r3 = w * 0.65f
                drawCircle(
                    brush = Brush.radialGradient(colors = orbAccentColors, center = c3, radius = r3),
                    center = c3,
                    radius = r3
                )
            },
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val accent = glass.accentCyan

    val fillBrush = remember(
        elevated,
        glass.glassStrongFillTop,
        glass.glassStrongFillBottom,
        glass.glassFillTop,
        glass.glassFillBottom
    ) {
        Brush.verticalGradient(
            colors = if (elevated) {
                listOf(glass.glassStrongFillTop, glass.glassStrongFillBottom)
            } else {
                listOf(glass.glassFillTop, glass.glassFillBottom)
            }
        )
    }

    val borderBrush = remember(
        accentBorder,
        accent,
        primary,
        glass.glassBorderTopLeft,
        glass.glassBorderBottomRight
    ) {
        if (accentBorder) {
            Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.58f),
                    primary.copy(alpha = 0.45f),
                    glass.glassBorderBottomRight
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    glass.glassBorderTopLeft,
                    glass.glassBorderBottomRight
                )
            )
        }
    }

    val accessibility = LocalAccessibilityConfig.current
    val borderWidth = if (accessibility.highContrast) 1.5.dp else 1.dp

    val clickableModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .accessibleFocusRing(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(BorderStroke(borderWidth, borderBrush), shape)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun PikaaPrismEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val iconShape = RoundedCornerShape(percent = 24)
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.novexa_app_icon),
        contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.cd_pikaa_emblem),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(iconShape)
    )
}
