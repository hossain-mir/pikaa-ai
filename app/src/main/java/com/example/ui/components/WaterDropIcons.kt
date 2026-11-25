package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextPrimary
import kotlinx.coroutines.launch

/**
 * Organic Water Droplet Shape:
 * Modeled after a real liquid teardrop resting on a surface or hanging down.
 */
class WaterDropletShape(
    private val inverted: Boolean = false
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val w = size.width
        val h = size.height

        if (!inverted) {
            // Teardrop pointing UP
            path.moveTo(w * 0.5f, 0f)
            path.cubicTo(
                w * 0.72f, h * 0.28f,
                w, h * 0.55f,
                w, h * 0.72f
            )
            path.cubicTo(
                w, h * 0.88f,
                w * 0.78f, h,
                w * 0.5f, h
            )
            path.cubicTo(
                w * 0.22f, h,
                0f, h * 0.88f,
                0f, h * 0.72f
            )
            path.cubicTo(
                0f, h * 0.55f,
                w * 0.28f, h * 0.28f,
                w * 0.5f, 0f
            )
        } else {
            // Teardrop pointing DOWN
            path.moveTo(w * 0.5f, h)
            path.cubicTo(
                w * 0.72f, h * 0.72f,
                w, h * 0.45f,
                w, h * 0.28f
            )
            path.cubicTo(
                w, h * 0.12f,
                w * 0.78f, 0f,
                w * 0.5f, 0f
            )
            path.cubicTo(
                w * 0.22f, 0f,
                0f, h * 0.12f,
                0f, h * 0.28f
            )
            path.cubicTo(
                0f, h * 0.45f,
                w * 0.28f, h * 0.72f,
                w * 0.5f, h
            )
        }
        path.close()
        return Outline.Generic(path)
    }
}

enum class WaterDropStyle {
    Circular,  // Perfect spherical dew bead
    Teardrop,  // Organic pointed teardrop
    PillDrop   // Oval elongated water droplet
}

/**
 * Modifier to render an authentic 3D transparent liquid water drop surface:
 * - Clear refraction core
 * - High-intensity curved specular meniscus reflection
 * - Secondary pinpoint light glint
 * - Bottom caustic optical refraction
 * - Crisp surface tension boundary
 */
fun Modifier.transparentWaterDrop(
    shape: Shape = CircleShape,
    accentColor: Color = PikaaCyan,
    isSelected: Boolean = false,
    borderWidth: Dp = 1.2.dp,
    showHighlights: Boolean = true
): Modifier = this
    .clip(shape)
    .background(
        Brush.radialGradient(
            colors = listOf(
                if (isSelected) accentColor.copy(alpha = 0.28f) else Color(0x35221345),
                Color(0x20140B2D),
                Color(0x140C061C)
            ),
            center = Offset.Unspecified
        )
    )
    .drawBehind {
        if (showHighlights) {
            val w = size.width
            val h = size.height

            // 1. Bottom caustic glow: Light refracted and focused through the water droplet
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isSelected) 0.55f else 0.38f),
                        Color(0x20FFFFFF),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.90f),
                    radius = w * 0.45f
                ),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.12f, h * 0.48f),
                size = Size(w * 0.76f, h * 0.48f),
                style = Fill
            )

            // 2. Primary Top-Left Specular Glint: Shiny crescent highlight reflecting key light
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xAAFFFFFF), // Bright white glare
                        Color(0x40FFFFFF),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.32f, h * 0.22f),
                    radius = w * 0.26f
                ),
                topLeft = Offset(w * 0.18f, h * 0.10f),
                size = Size(w * 0.42f, h * 0.26f)
            )

            // 3. Pinpoint Specular Dot: Gives the instant optical illusion of liquid surface tension
            val dotRadius = (w * 0.045f).coerceIn(1.8f, 3.8f)
            drawCircle(
                color = Color(0xEEFFFFFF),
                radius = dotRadius,
                center = Offset(w * 0.29f, h * 0.20f)
            )

            // 4. Secondary micro reflection on opposite bottom-right rim
            drawCircle(
                color = Color(0x35FFFFFF),
                radius = (w * 0.025f).coerceIn(1.0f, 2.0f),
                center = Offset(w * 0.74f, h * 0.76f)
            )
        }
    }
    .border(
        width = borderWidth,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0x95FFFFFF), // Crisp top light reflection on droplet rim
                Color(0x3AFFFFFF), // Semi-translucent glass sides
                accentColor.copy(alpha = if (isSelected) 0.75f else 0.42f) // Caustic rim at bottom
            )
        ),
        shape = shape
    )

/**
 * Reusable Interactive Water Drop Icon Button:
 * Renders any icon inside a crystal-clear, transparent liquid water drop with tactile ripple response.
 */
@Composable
fun WaterDropIconButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    accentColor: Color = PikaaCyan,
    iconTint: Color = PikaaTextPrimary,
    isSelected: Boolean = false,
    style: WaterDropStyle = WaterDropStyle.Circular,
    testTag: String? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }

    val dropShape = when (style) {
        WaterDropStyle.Circular -> CircleShape
        WaterDropStyle.Teardrop -> WaterDropletShape(inverted = false)
        WaterDropStyle.PillDrop -> RoundedCornerShape(20.dp)
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(scale.value)
            .transparentWaterDrop(
                shape = dropShape,
                accentColor = accentColor,
                isSelected = isSelected
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        coroutineScope.launch {
                            scale.animateTo(0.90f, animationSpec = tween(70, easing = LinearEasing))
                        }
                        tryAwaitRelease()
                        coroutineScope.launch {
                            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 400f))
                        }
                        onClick()
                    }
                )
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = if (isSelected) accentColor else iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Water Drop Icon Box for static/badge display (e.g. section headers, statistics, profile badges):
 */
@Composable
fun WaterDropIconBox(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 18.dp,
    accentColor: Color = PikaaCyan,
    iconTint: Color = PikaaCyan,
    isSelected: Boolean = false,
    style: WaterDropStyle = WaterDropStyle.Circular
) {
    val dropShape = when (style) {
        WaterDropStyle.Circular -> CircleShape
        WaterDropStyle.Teardrop -> WaterDropletShape(inverted = false)
        WaterDropStyle.PillDrop -> RoundedCornerShape(14.dp)
    }

    Box(
        modifier = modifier
            .size(size)
            .transparentWaterDrop(
                shape = dropShape,
                accentColor = accentColor,
                isSelected = isSelected
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Water Drop Floating Microphone Button:
 * Glistening liquid water bead with subtle liquid surface tension ripple when voice is active.
 */
@Composable
fun WaterDropMicButton(
    isListening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 56.dp,
    activeColor: Color = Color(0xFFFF5252),
    idleColor: Color = PikaaCyan,
    testTag: String = "mic_button"
) {
    val transition = rememberInfiniteTransition(label = "water_ripple")
    val liquidPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_radius"
    )

    val currentAccent = if (isListening) activeColor else idleColor

    Box(
        modifier = modifier
            .size(buttonSize)
            .drawBehind {
                if (isListening) {
                    // Soft liquid surface ripple expanding outward from water bead
                    val maxRipple = this.size.width * 0.35f
                    val currentRadius = this.size.width * 0.5f + (liquidPulse * maxRipple)
                    val alpha = (1f - liquidPulse) * 0.45f
                    drawCircle(
                        color = activeColor.copy(alpha = alpha),
                        radius = currentRadius,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
            .transparentWaterDrop(
                shape = CircleShape,
                accentColor = currentAccent,
                isSelected = isListening,
                borderWidth = 1.5.dp
            )
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // Icon inside liquid bead
        Icon(
            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = if (isListening) "Stop Listening" else "Start Voice Command",
            tint = if (isListening) activeColor else idleColor,
            modifier = Modifier.size(24.dp)
        )
    }
}
