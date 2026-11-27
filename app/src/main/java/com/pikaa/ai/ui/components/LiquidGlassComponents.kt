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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val transition = rememberInfiniteTransition(label = "pikaa_aura_drift")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_phase"
    )
    val drift = if (animateAura) phase else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundBase)
            .drawBehind {
                val w = size.width
                val h = size.height
                val dx = cos(drift) * w * 0.06f
                val dy = sin(drift) * h * 0.04f

                // Top-left luminous periwinkle orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbPrimary, Color.Transparent),
                        center = Offset(w * 0.16f + dx, h * 0.12f + dy),
                        radius = w * 0.72f
                    ),
                    center = Offset(w * 0.16f + dx, h * 0.12f + dy),
                    radius = w * 0.72f
                )
                // Mid-right orchid violet orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbSecondary, Color.Transparent),
                        center = Offset(w * 0.88f - dx, h * 0.42f + dy * 0.7f),
                        radius = w * 0.68f
                    ),
                    center = Offset(w * 0.88f - dx, h * 0.42f + dy * 0.7f),
                    radius = w * 0.68f
                )
                // Bottom-left liquid cyan refraction orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbAccent, Color.Transparent),
                        center = Offset(w * 0.25f + dx * 0.5f, h * 0.86f - dy),
                        radius = w * 0.65f
                    ),
                    center = Offset(w * 0.25f + dx * 0.5f, h * 0.86f - dy),
                    radius = w * 0.65f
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

    val fillBrush = Brush.verticalGradient(
        colors = if (elevated) {
            listOf(glass.glassStrongFillTop, glass.glassStrongFillBottom)
        } else {
            listOf(glass.glassFillTop, glass.glassFillBottom)
        }
    )

    val borderBrush = if (accentBorder) {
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

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(BorderStroke(1.dp, borderBrush), shape)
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
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val accent = LocalPikaaGlass.current.accentCyan

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rx = this.size.width * 0.44f
        val ry = this.size.height * 0.46f

        // Soft outer glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.40f),
                    accent.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = this.size.minDimension * 0.55f
            ),
            radius = this.size.minDimension * 0.55f,
            center = Offset(cx, cy)
        )

        // Sculpted 4-point rounded crystal prism
        val prismPath = Path().apply {
            moveTo(cx, cy - ry)
            quadraticTo(cx + rx * 0.28f, cy - ry * 0.28f, cx + rx, cy)
            quadraticTo(cx + rx * 0.28f, cy + ry * 0.28f, cx, cy + ry)
            quadraticTo(cx - rx * 0.28f, cy + ry * 0.28f, cx - rx, cy)
            quadraticTo(cx - rx * 0.28f, cy - ry * 0.28f, cx, cy - ry)
            close()
        }

        drawPath(
            path = prismPath,
            brush = Brush.linearGradient(
                colors = listOf(accent, primary, secondary),
                start = Offset(cx - rx, cy - ry),
                end = Offset(cx + rx, cy + ry)
            )
        )

        // Inner specular glass highlight facet
        val innerPath = Path().apply {
            val irx = rx * 0.48f
            val iry = ry * 0.48f
            moveTo(cx, cy - iry)
            quadraticTo(cx + irx * 0.35f, cy - iry * 0.35f, cx + irx, cy)
            quadraticTo(cx + irx * 0.35f, cy + iry * 0.35f, cx, cy + iry)
            quadraticTo(cx - irx * 0.35f, cy + iry * 0.35f, cx - irx, cy)
            quadraticTo(cx - irx * 0.35f, cy - iry * 0.35f, cx, cy - iry)
            close()
        }

        drawPath(
            path = innerPath,
            color = Color.White.copy(alpha = 0.42f)
        )

        drawPath(
            path = prismPath,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.78f), Color.Transparent),
                start = Offset(cx - rx * 0.6f, cy - ry),
                end = Offset(cx + rx * 0.6f, cy + ry)
            ),
            style = Stroke(width = this.size.minDimension * 0.032f)
        )
    }
}
