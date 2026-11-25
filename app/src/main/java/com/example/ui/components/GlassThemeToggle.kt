package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SecurePreferences
import com.example.ui.theme.LocalPikaaColors

@Composable
fun GlassThemeToggle(
    currentTheme: String,
    onThemeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLight = currentTheme == SecurePreferences.THEME_LIGHT
    val pikaaColors = LocalPikaaColors.current

    val targetIndex = if (isLight) 0f else 1f
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            dampingRatio = Spring.DampingRatioMediumBouncy
        ),
        label = "glass_theme_slide"
    )

    // Glass Capsule Container
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (pikaaColors.isDark) Color(0x25FFFFFF) else Color(0x15000000)
            )
            .border(
                1.dp,
                if (pikaaColors.isDark) Color(0x35FFFFFF) else Color(0x20000000),
                RoundedCornerShape(26.dp)
            )
            .padding(4.dp)
            .testTag("glass_theme_toggle_container")
    ) {
        val totalWidth = maxWidth
        val segmentWidth = totalWidth / 2f

        // Animated Glass Selection Pill Indicator
        val offsetX = (segmentWidth.value * animatedIndex).dp

        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(22.dp),
                    clip = false
                )
                .clip(RoundedCornerShape(22.dp))
                .background(
                    brush = if (pikaaColors.isDark) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0x60A855F7),
                                Color(0x707C3AED)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFF1F5F9)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = if (pikaaColors.isDark) {
                        Brush.horizontalGradient(
                            colors = listOf(Color(0x80C084FC), Color(0x40A855F7))
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1))
                        )
                    },
                    shape = RoundedCornerShape(22.dp)
                )
        )

        // Segment Options Row
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Option 1: Light Mode (☀️ Light)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onThemeSelected(SecurePreferences.THEME_LIGHT)
                    }
                    .testTag("theme_option_light"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LightMode,
                        contentDescription = "Light Theme",
                        tint = if (isLight) {
                            if (pikaaColors.isDark) Color.White else Color(0xFF0F172A)
                        } else {
                            if (pikaaColors.isDark) Color(0x99FFFFFF) else Color(0x990F172A)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Light",
                        color = if (isLight) {
                            if (pikaaColors.isDark) Color.White else Color(0xFF0F172A)
                        } else {
                            if (pikaaColors.isDark) Color(0x99FFFFFF) else Color(0x990F172A)
                        },
                        fontSize = 14.sp,
                        fontWeight = if (isLight) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            // Option 2: Dark Mode (🌙 Dark)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onThemeSelected(SecurePreferences.THEME_DARK)
                    }
                    .testTag("theme_option_dark"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = "Dark Theme",
                        tint = if (!isLight) {
                            if (pikaaColors.isDark) Color.White else Color(0xFF0F172A)
                        } else {
                            if (pikaaColors.isDark) Color(0x99FFFFFF) else Color(0x990F172A)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Dark",
                        color = if (!isLight) {
                            if (pikaaColors.isDark) Color.White else Color(0xFF0F172A)
                        } else {
                            if (pikaaColors.isDark) Color(0x99FFFFFF) else Color(0x990F172A)
                        },
                        fontSize = 14.sp,
                        fontWeight = if (!isLight) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
