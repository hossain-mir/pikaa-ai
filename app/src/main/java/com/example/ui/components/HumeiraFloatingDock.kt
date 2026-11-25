package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalPikaaColors

/**
 * Premium VDPAI 5-Tab Bottom Navigation Bar:
 * [ Home ] [ Chat ] [ Tasks ] [ Control ] [ Profile ]
 * - Elevated frosted white surface in Light Mode, midnight slate in Dark Mode
 * - Active royal-blue icon & label inside a soft tinted highlight pill
 * - Full WindowInsets.navigationBars safety via navigationBarsPadding()
 */
@Composable
fun HumeiraFloatingDock(
    activeTab: String,
    onDashboardClick: () -> Unit,
    onChatClick: () -> Unit,
    onToolsClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit = onSettingsClick,
    onPlusClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeIndex = when (activeTab.lowercase().trim()) {
        "dashboard", "home" -> 0
        "chat" -> 1
        "tasks", "history", "tools", "plugins" -> 2
        "control", "settings" -> 3
        "profile" -> 4
        else -> 0
    }

    val colors = LocalPikaaColors.current
    val navSurface = colors.surface
    val shadowCol = if (colors.isDark) Color(0x44000000) else Color(0x1E0D6EFD)
    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 8.dp else 14.dp,
                shape = topShape,
                ambientColor = shadowCol,
                spotColor = shadowCol
            )
            .clip(topShape)
            .background(navSurface)
            .border(width = 1.dp, color = colors.border, shape = topShape)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("humeira_floating_dock")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            VdpaiNavItem(
                label = "Home",
                activeIcon = Icons.Rounded.Home,
                inactiveIcon = Icons.Outlined.Home,
                isActive = activeIndex == 0,
                onClick = onDashboardClick,
                testTag = "dock_nav_home",
                modifier = Modifier.weight(1f)
            )

            VdpaiNavItem(
                label = "Chat",
                activeIcon = Icons.Rounded.ChatBubble,
                inactiveIcon = Icons.Outlined.ChatBubbleOutline,
                isActive = activeIndex == 1,
                onClick = onChatClick,
                testTag = "dock_nav_chat",
                modifier = Modifier.weight(1f)
            )

            VdpaiNavItem(
                label = "Tasks",
                activeIcon = Icons.Rounded.GridView,
                inactiveIcon = Icons.Outlined.GridView,
                isActive = activeIndex == 2,
                onClick = onHistoryClick,
                testTag = "dock_nav_tasks",
                modifier = Modifier.weight(1f)
            )

            VdpaiNavItem(
                label = "Control",
                activeIcon = Icons.Rounded.Settings,
                inactiveIcon = Icons.Outlined.Settings,
                isActive = activeIndex == 3,
                onClick = onSettingsClick,
                testTag = "dock_nav_control",
                modifier = Modifier.weight(1f)
            )

            VdpaiNavItem(
                label = "Profile",
                activeIcon = Icons.Rounded.Person,
                inactiveIcon = Icons.Outlined.PersonOutline,
                isActive = activeIndex == 4,
                onClick = onProfileClick,
                testTag = "dock_nav_profile",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VdpaiNavItem(
    label: String,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalPikaaColors.current
    val activeColor = colors.blue
    val inactiveColor = colors.secondaryText
    val activePillBg = if (colors.isDark) Color(0xFF1E2D4D) else Color(0xFFEFF5FF)

    Column(
        modifier = modifier
            .height(54.dp)
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isActive) activePillBg else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = activeColor.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isActive) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = if (isActive) activeColor else inactiveColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (isActive) activeColor else inactiveColor,
            fontSize = 11.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun PikaaFloatingDock(
    activeTab: String,
    onDashboardClick: () -> Unit,
    onChatClick: () -> Unit,
    onToolsClick: () -> Unit = {},
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onProfileClick: () -> Unit = onSettingsClick,
    onPlusClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    HumeiraFloatingDock(
        activeTab = activeTab,
        onDashboardClick = onDashboardClick,
        onChatClick = onChatClick,
        onToolsClick = onToolsClick,
        onHistoryClick = onHistoryClick,
        onSettingsClick = onSettingsClick,
        onProfileClick = onProfileClick,
        onPlusClick = onPlusClick,
        modifier = modifier
    )
}
