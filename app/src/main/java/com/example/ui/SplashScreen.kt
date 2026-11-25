package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VdpaiHexLogo
import com.example.ui.components.VdpaiRobotMascotHero
import com.example.ui.theme.LocalPikaaColors
import com.example.ui.theme.VdpaiDisplayFont
import com.example.ui.theme.VdpaiRoyalBlue
import com.example.ui.theme.VdpaiRoyalBlueDeep

private data class WelcomeSlide(
    val subtitle: String,
    val description: String
)

/**
 * Premium VDPAI Welcome / Launch Screen
 * Matches the bright ice-white & royal-blue reference design with:
 * - Hexagonal VDPAI brand emblem & bold display wordmark
 * - Animated 3D robot mascot hero with orbital rings & floating feature badges
 * - 4-dot interactive slide indicators
 * - Vivid royal-blue rounded pill "Continue ->" button
 */
@Composable
fun SplashScreen(
    isLoggedIn: Boolean,
    onNavigateNext: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current
    var hasNavigated by remember { mutableStateOf(false) }
    var currentSlide by remember { mutableIntStateOf(0) }

    val slides = remember {
        listOf(
            WelcomeSlide(
                subtitle = "Smarter. Faster. More Helpful.",
                description = "Using this software, you can ask your questions and receive enterprise level artificial intelligence assistant."
            ),
            WelcomeSlide(
                subtitle = "Instant AI Tools & Workflows.",
                description = "Explain complex topics, write polished content, translate languages, and generate creative images in one tap."
            ),
            WelcomeSlide(
                subtitle = "Natural Voice & Visual Chat.",
                description = "Speak naturally, attach photos or documents, and listen to studio-quality audio replies whenever you choose."
            ),
            WelcomeSlide(
                subtitle = "Private. Synced. Always Ready.",
                description = "Your conversations, custom AI models, and personal assistant settings stay cleanly organized across sessions."
            )
        )
    }

    val proceedAction: () -> Unit = {
        if (!hasNavigated) {
            hasNavigated = true
            onNavigateNext(isLoggedIn)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.background, colors.backgroundSecondary)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 12.dp)
            ) {
                VdpaiHexLogo(size = 56.dp)

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "VDPAI",
                    color = colors.primaryText,
                    fontFamily = VdpaiDisplayFont,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Your Personal AI Assistant",
                    color = colors.primaryText.copy(alpha = 0.88f),
                    fontFamily = VdpaiDisplayFont,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                AnimatedContent(
                    targetState = slides[currentSlide].subtitle,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "welcome_subtitle"
                ) { subtitle ->
                    Text(
                        text = subtitle,
                        color = colors.secondaryText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Centerpiece 3D Mascot
            VdpaiRobotMascotHero(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .clickable {
                        currentSlide = (currentSlide + 1) % slides.size
                    }
            )

            // Bottom Description, 4-Dot Indicator & Primary Pill CTA
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = slides[currentSlide].description,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "welcome_desc"
                ) { desc ->
                    Text(
                        text = desc,
                        color = colors.secondaryText,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 4-Dot Pager Indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.indices.forEach { index ->
                        val isSelected = index == currentSlide
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 22.dp else 8.dp,
                            animationSpec = spring(),
                            label = "dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) VdpaiRoyalBlue
                                    else if (colors.isDark) Color(0xFF334155)
                                    else Color(0xFFCBD5E1)
                                )
                                .clickable { currentSlide = index }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Frosted Outer Halo Pill + Royal Blue Continue CTA
                val outerPillShape = RoundedCornerShape(32.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 14.dp,
                            shape = outerPillShape,
                            ambientColor = Color(0x360D6EFD),
                            spotColor = Color(0x360D6EFD)
                        )
                        .clip(outerPillShape)
                        .background(if (colors.isDark) Color(0xFF152240) else Color(0xFFFFFFFF))
                        .border(1.dp, colors.border, outerPillShape)
                        .padding(5.dp)
                ) {
                    Button(
                        onClick = proceedAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("welcome_continue_button"),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(VdpaiRoyalBlue, Color(0xFF1A7BFF), VdpaiRoyalBlueDeep)
                                    )
                                )
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Continue",
                                fontFamily = VdpaiDisplayFont,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Continue",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
