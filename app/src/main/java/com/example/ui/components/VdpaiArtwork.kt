package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.VdpaiRoyalBlueDeep
import com.example.ui.theme.VdpaiSkyCyan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Geometric Hexagonal VDPAI Brand Emblem
 */
@Composable
fun VdpaiHexLogo(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = w * 0.44f

        val hexPath = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = cx + radius * cos(angle).toFloat()
                val y = cy + radius * sin(angle).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

        // Soft inner glow fill
        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x1E00B4FF),
                    Color(0x160D6EFD)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Crisp gradient hexagonal ring
        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                colors = listOf(VdpaiSkyCyan, VdpaiRoyalBlue, VdpaiRoyalBlueDeep),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            style = Stroke(
                width = w * 0.095f,
                join = StrokeJoin.Round,
                cap = StrokeCap.Round
            )
        )

        // Stylized bold geometric V mark inside hexagon
        val vPath = Path().apply {
            moveTo(cx - w * 0.16f, cy - h * 0.14f)
            lineTo(cx, cy + h * 0.17f)
            lineTo(cx + w * 0.16f, cy - h * 0.14f)
        }
        drawPath(
            path = vPath,
            brush = Brush.linearGradient(
                colors = listOf(VdpaiRoyalBlue, VdpaiSkyCyan),
                start = Offset(cx - w * 0.16f, cy - h * 0.14f),
                end = Offset(cx + w * 0.16f, cy + h * 0.17f)
            ),
            style = Stroke(
                width = w * 0.095f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Compact 3D-Shaded Friendly VDPAI Robot Avatar
 * Used in top headers and beside AI chat bubbles.
 */
@Composable
fun VdpaiRobotAvatar(
    size: Dp = 38.dp,
    showCircleBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPikaaColors.current.isDark
    val bgTint = if (isDark) Color(0xFF1A2847) else Color(0xFFEBF2FF)
    val borderTint = if (isDark) Color(0xFF2B4275) else Color(0xFFD6E6FF)

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showCircleBackground) {
                    Modifier
                        .clip(CircleShape)
                        .background(bgTint)
                        .border(1.dp, borderTint, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRobotHead(
                cx = this.size.width * 0.5f,
                cy = this.size.height * 0.54f,
                headWidth = this.size.width * 0.64f,
                headHeight = this.size.height * 0.52f
            )
        }
    }
}

/**
 * Full 3D-Styled Floating VDPAI Robot Mascot Centerpiece
 * Matches the bright luminous welcome screen with orbital blue rings and floating feature badges.
 */
@Composable
fun VdpaiRobotMascotHero(
    modifier: Modifier = Modifier
) {
    val isDark = LocalPikaaColors.current.isDark
    val infiniteTransition = rememberInfiniteTransition(label = "vdpai_mascot_float")

    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mascot_bob"
    )

    val badgeFloat by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_bob"
    )

    Box(
        modifier = modifier.size(270.dp),
        contentAlignment = Alignment.Center
    ) {
        // Ambient sky halo + orbital rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.48f
            val cy = h * 0.52f

            // Soft radial blue aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDark) {
                        listOf(
                            Color(0x400D6EFD),
                            Color(0x1800A8FF),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            Color(0x364DA3FF),
                            Color(0x1A7CC4FF),
                            Color.Transparent
                        )
                    },
                    center = Offset(cx, cy),
                    radius = w * 0.49f
                ),
                radius = w * 0.49f,
                center = Offset(cx, cy)
            )

            // Outer translucent orbital rings
            drawCircle(
                color = if (isDark) Color(0x3038BDF8) else Color(0x380D6EFD),
                radius = w * 0.43f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx())
            )
            rotate(degrees = -16f, pivot = Offset(cx, cy)) {
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x100D6EFD),
                            Color(0x5500A8FF),
                            Color(0x180D6EFD)
                        )
                    ),
                    topLeft = Offset(cx - w * 0.46f, cy - h * 0.25f),
                    size = Size(w * 0.92f, h * 0.50f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            // Subtle floating sparkle dots on orbit
            drawCircle(
                color = VdpaiSkyCyan.copy(alpha = 0.7f),
                radius = 3.dp.toPx(),
                center = Offset(cx - w * 0.36f, cy - h * 0.22f)
            )
            drawCircle(
                color = VdpaiRoyalBlue.copy(alpha = 0.55f),
                radius = 2.5.dp.toPx(),
                center = Offset(cx + w * 0.28f, cy + h * 0.32f)
            )

            // Ground shadow under floating mascot
            val shadowScale = 1f - ((floatOffset + 6f) / 12f) * 0.12f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0x55000000) else Color(0x280D6EFD),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.87f),
                    radius = w * 0.26f * shadowScale
                ),
                topLeft = Offset(cx - w * 0.24f * shadowScale, h * 0.83f),
                size = Size(w * 0.48f * shadowScale, h * 0.08f)
            )
        }

        // Main glossy 3D robot body (floating)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = floatOffset.dp)
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.47f

            // Left & Right Robot Arms
            // Left arm angled slightly down-out
            rotate(degrees = 24f, pivot = Offset(cx - w * 0.16f, h * 0.62f)) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1E7BFF), Color(0xFF0A4CC2))
                    ),
                    topLeft = Offset(cx - w * 0.27f, h * 0.59f),
                    size = Size(w * 0.11f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                )
                // White glossy cuff highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCE8FF))
                    ),
                    topLeft = Offset(cx - w * 0.265f, h * 0.59f),
                    size = Size(w * 0.10f, h * 0.07f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                )
            }

            // Right arm welcoming / presenting upward
            rotate(degrees = -34f, pivot = Offset(cx + w * 0.16f, h * 0.62f)) {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF2E8BFF), Color(0xFF0B52CC))
                    ),
                    topLeft = Offset(cx + w * 0.16f, h * 0.57f),
                    size = Size(w * 0.11f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCE8FF))
                    ),
                    topLeft = Offset(cx + w * 0.165f, h * 0.57f),
                    size = Size(w * 0.10f, h * 0.07f),
                    cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
                )
            }

            // Neck joint
            drawRoundRect(
                color = Color(0xFF1E3A8A),
                topLeft = Offset(cx - w * 0.07f, h * 0.52f),
                size = Size(w * 0.14f, h * 0.06f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )

            // Glossy Ceramic White Torso
            val torsoWidth = w * 0.34f
            val torsoHeight = h * 0.26f
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF0F6FF),
                        Color(0xFFC8DCFA)
                    ),
                    center = Offset(cx - torsoWidth * 0.2f, h * 0.61f),
                    radius = torsoWidth * 0.9f
                ),
                topLeft = Offset(cx - torsoWidth / 2f, h * 0.55f),
                size = Size(torsoWidth, torsoHeight),
                cornerRadius = CornerRadius(torsoWidth * 0.45f, torsoWidth * 0.45f)
            )
            // Torso crisp edge rim
            drawRoundRect(
                color = Color(0x66FFFFFF),
                topLeft = Offset(cx - torsoWidth / 2f, h * 0.55f),
                size = Size(torsoWidth, torsoHeight),
                cornerRadius = CornerRadius(torsoWidth * 0.45f, torsoWidth * 0.45f),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Royal Blue Chest Badge with 'V' Emblem
            val badgeRadius = w * 0.068f
            val badgeCenter = Offset(cx, h * 0.665f)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(VdpaiSkyCyan, VdpaiRoyalBlue, VdpaiRoyalBlueDeep),
                    start = Offset(badgeCenter.x - badgeRadius, badgeCenter.y - badgeRadius),
                    end = Offset(badgeCenter.x + badgeRadius, badgeCenter.y + badgeRadius)
                ),
                radius = badgeRadius,
                center = badgeCenter
            )
            val vMark = Path().apply {
                moveTo(badgeCenter.x - badgeRadius * 0.42f, badgeCenter.y - badgeRadius * 0.30f)
                lineTo(badgeCenter.x, badgeCenter.y + badgeRadius * 0.42f)
                lineTo(badgeCenter.x + badgeRadius * 0.42f, badgeCenter.y - badgeRadius * 0.30f)
            }
            drawPath(
                path = vMark,
                color = Color.White,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Main Glossy 3D Head
            drawRobotHead(
                cx = cx,
                cy = h * 0.37f,
                headWidth = w * 0.46f,
                headHeight = h * 0.34f
            )
        }

        // Floating Circular Feature Badges (Matching reference right orbit)
        FloatingOrbitBadge(
            icon = Icons.Rounded.ChatBubble,
            size = 42.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-42).dp, y = (16 + badgeFloat).dp)
        )
        FloatingOrbitBadge(
            icon = Icons.Rounded.Settings,
            size = 50.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-6).dp, y = (-26 - badgeFloat).dp)
        )
        FloatingOrbitBadge(
            icon = Icons.Rounded.Language,
            size = 46.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-12).dp, y = (42 + badgeFloat).dp)
        )
    }
}

@Composable
private fun FloatingOrbitBadge(
    icon: ImageVector,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalPikaaColors.current.isDark
    val containerBg = if (isDark) Color(0xFF172544) else Color(0xFFEAF3FF)
    val borderCol = if (isDark) Color(0xFF2B4B85) else Color(0xFFFFFFFF)

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                ambientColor = Color(0x330D6EFD),
                spotColor = Color(0x330D6EFD)
            )
            .clip(CircleShape)
            .background(containerBg)
            .border(1.5.dp, borderCol, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VdpaiRoyalBlue,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

/**
 * Shared Canvas renderer for glossy 3D white-and-royal-blue robot head.
 */
private fun DrawScope.drawRobotHead(
    cx: Float,
    cy: Float,
    headWidth: Float,
    headHeight: Float
) {
    val left = cx - headWidth / 2f
    val top = cy - headHeight / 2f

    // Twin cute antennas
    val antTopY = top - headHeight * 0.22f
    val antLeftX = cx - headWidth * 0.22f
    val antRightX = cx + headWidth * 0.22f

    drawLine(
        color = VdpaiRoyalBlue,
        start = Offset(cx - headWidth * 0.16f, top + headHeight * 0.08f),
        end = Offset(antLeftX, antTopY),
        strokeWidth = headWidth * 0.055f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = VdpaiRoyalBlue,
        start = Offset(cx + headWidth * 0.16f, top + headHeight * 0.08f),
        end = Offset(antRightX, antTopY),
        strokeWidth = headWidth * 0.055f,
        cap = StrokeCap.Round
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7CE8FF), VdpaiRoyalBlue),
            center = Offset(antLeftX, antTopY),
            radius = headWidth * 0.07f
        ),
        radius = headWidth * 0.065f,
        center = Offset(antLeftX, antTopY)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7CE8FF), VdpaiRoyalBlue),
            center = Offset(antRightX, antTopY),
            radius = headWidth * 0.07f
        ),
        radius = headWidth * 0.065f,
        center = Offset(antRightX, antTopY)
    )

    // Side royal-blue ear cups / headphones
    val earWidth = headWidth * 0.14f
    val earHeight = headHeight * 0.44f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF2D8BFF), VdpaiRoyalBlueDeep)
        ),
        topLeft = Offset(left - earWidth * 0.55f, cy - earHeight / 2f),
        size = Size(earWidth, earHeight),
        cornerRadius = CornerRadius(earWidth * 0.5f, earWidth * 0.5f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF2D8BFF), VdpaiRoyalBlueDeep)
        ),
        topLeft = Offset(left + headWidth - earWidth * 0.45f, cy - earHeight / 2f),
        size = Size(earWidth, earHeight),
        cornerRadius = CornerRadius(earWidth * 0.5f, earWidth * 0.5f)
    )

    // Outer Glossy Ceramic White Helmet
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF1F7FF),
                Color(0xFFC9DDFC)
            ),
            center = Offset(cx - headWidth * 0.18f, top + headHeight * 0.18f),
            radius = headWidth * 0.95f
        ),
        topLeft = Offset(left, top),
        size = Size(headWidth, headHeight),
        cornerRadius = CornerRadius(headHeight * 0.46f, headHeight * 0.46f)
    )

    // Subtle crisp blue-white rim
    drawRoundRect(
        color = Color(0x802E8BFF),
        topLeft = Offset(left, top),
        size = Size(headWidth, headHeight),
        cornerRadius = CornerRadius(headHeight * 0.46f, headHeight * 0.46f),
        style = Stroke(width = headWidth * 0.025f)
    )

    // Dark Obsidian Glossy Visor Faceplate
    val visorW = headWidth * 0.78f
    val visorH = headHeight * 0.66f
    val visorLeft = cx - visorW / 2f
    val visorTop = cy - visorH * 0.44f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF0B1C3D),
                Color(0xFF061026),
                Color(0xFF0D2352)
            ),
            start = Offset(visorLeft, visorTop),
            end = Offset(visorLeft + visorW, visorTop + visorH)
        ),
        topLeft = Offset(visorLeft, visorTop),
        size = Size(visorW, visorH),
        cornerRadius = CornerRadius(visorH * 0.42f, visorH * 0.42f)
    )

    // Top specular glass reflection on visor
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0x3DFFFFFF), Color.Transparent)
        ),
        topLeft = Offset(visorLeft + visorW * 0.1f, visorTop + visorH * 0.08f),
        size = Size(visorW * 0.8f, visorH * 0.28f),
        cornerRadius = CornerRadius(visorH * 0.2f, visorH * 0.2f)
    )

    // Glowing Cyan-Blue Digital Eyes
    val eyeY = visorTop + visorH * 0.46f
    val eyeSpacing = visorW * 0.22f
    val eyeW = visorW * 0.15f
    val eyeH = visorH * 0.26f

    listOf(cx - eyeSpacing, cx + eyeSpacing).forEach { ex ->
        // Soft eye halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x8800D4FF), Color.Transparent),
                center = Offset(ex, eyeY),
                radius = eyeW * 1.4f
            ),
            radius = eyeW * 1.4f,
            center = Offset(ex, eyeY)
        )
        // Bright glowing eye capsule
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF9AF3FF), Color(0xFF00B8FF))
            ),
            topLeft = Offset(ex - eyeW / 2f, eyeY - eyeH / 2f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(eyeW * 0.5f, eyeW * 0.5f)
        )
    }

    // Friendly glowing cyan smile arc
    val smilePath = Path().apply {
        val sw = visorW * 0.16f
        val sy = visorTop + visorH * 0.72f
        moveTo(cx - sw, sy)
        quadraticBezierTo(cx, sy + visorH * 0.13f, cx + sw, sy)
    }
    drawPath(
        path = smilePath,
        color = Color(0xFF5CE1FF),
        style = Stroke(width = headWidth * 0.032f, cap = StrokeCap.Round)
    )
}
