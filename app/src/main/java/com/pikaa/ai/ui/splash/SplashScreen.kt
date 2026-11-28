package com.pikaa.ai.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.pikaa.ai.ui.components.LocalAccessibilityConfig
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val reducedMotion = LocalAccessibilityConfig.current.effectiveReducedMotion
    val primary = MaterialTheme.colorScheme.primary
    val emblemScale = remember { Animatable(if (reducedMotion) 1f else 0.75f) }
    val contentAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    val emblemFillBrush = remember(glass.glassStrongFillTop, glass.glassFillBottom) {
        Brush.verticalGradient(listOf(glass.glassStrongFillTop, glass.glassFillBottom))
    }
    val emblemBorderBrush = remember(glass.accentCyan, primary, glass.glassBorderBottomRight) {
        Brush.linearGradient(
            listOf(
                glass.accentCyan.copy(alpha = 0.65f),
                primary.copy(alpha = 0.55f),
                glass.glassBorderBottomRight
            )
        )
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            emblemScale.snapTo(1f)
            contentAlpha.snapTo(1f)
            delay(180L)
            onFinished()
        } else {
            launch {
                emblemScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                contentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360)
                )
            }
            // Crisp cold-start handoff (~550ms) so time-to-interactive is fast while keeping the glass entrance smooth.
            delay(550L)
            onFinished()
        }
    }

    // Root PikaaApp already renders LiquidGlassBackdrop — avoid redundant nested full-screen overdraw.
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "Loading Novexa" }
            .testTag("splash_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val s = emblemScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .size(120.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(emblemFillBrush)
                    .border(BorderStroke(1.2.dp, emblemBorderBrush), RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                PikaaPrismEmblem(size = 104.dp)
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier.graphicsLayer { alpha = contentAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.accessibleHeading()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.subtleText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.badgePendingBg)
                        .border(
                            BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.35f)),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.splash_phase_badge),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = glass.badgePendingText
                    )
                }
            }
        }
    }
}
