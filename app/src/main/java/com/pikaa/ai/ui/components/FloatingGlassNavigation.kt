package com.pikaa.ai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.R
import com.pikaa.ai.navigation.PikaaRoute
import com.pikaa.ai.ui.theme.LocalPikaaGlass

enum class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = PikaaRoute.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    TOOLS(
        route = PikaaRoute.TOOLS_HUB,
        labelRes = R.string.nav_tools,
        selectedIcon = Icons.Filled.Widgets,
        unselectedIcon = Icons.Outlined.Widgets,
        testTag = "nav_tab_tools"
    ),
    HISTORY(
        route = PikaaRoute.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    ),
    SETTINGS(
        route = PikaaRoute.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
}

@Composable
fun FloatingGlassNavBar(
    currentRoute: String?,
    onSelectTab: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val pillShape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            glass.navBarFill,
                            glass.glassStrongFillBottom
                        )
                    )
                )
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                glass.glassBorderTopLeft,
                                glass.glassBorderBottomRight
                            )
                        )
                    ),
                    pillShape
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                GlassNavItem(
                    tab = tab,
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun GlassNavRail(
    currentRoute: String?,
    onSelectTab: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val railShape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, top = 16.dp, bottom = 16.dp)
            .fillMaxHeight()
            .width(88.dp)
            .clip(railShape)
            .background(
                Brush.verticalGradient(
                    listOf(glass.navBarFill, glass.glassStrongFillBottom)
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(glass.glassBorderTopLeft, glass.glassBorderBottomRight)
                    )
                ),
                railShape
            )
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PikaaPrismEmblem(size = 38.dp)
        Spacer(modifier = Modifier.height(16.dp))
        TopLevelTab.entries.forEach { tab ->
            val selected = currentRoute == tab.route
            GlassNavItem(
                tab = tab,
                selected = selected,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GlassNavItem(
    tab: TopLevelTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val accessibility = LocalAccessibilityConfig.current
    val targetBg = if (selected) glass.navActivePill else Color.Transparent
    val targetContentColor = if (selected) MaterialTheme.colorScheme.primary else glass.subtleText
    val activePillBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (accessibility.effectiveReducedMotion) {
            androidx.compose.animation.core.snap()
        } else {
            spring(stiffness = Spring.StiffnessMediumLow)
        },
        label = "nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = if (accessibility.effectiveReducedMotion) {
            androidx.compose.animation.core.snap()
        } else {
            spring(stiffness = Spring.StiffnessMediumLow)
        },
        label = "nav_item_color"
    )
    val itemShape = RoundedCornerShape(22.dp)
    val label = stringResource(tab.labelRes)

    Column(
        modifier = modifier
            .testTag(tab.testTag)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                this.contentDescription = "$label tab"
                this.stateDescription = if (selected) "Selected" else "Not selected"
            }
            .minimumInteractiveComponentSize()
            .clip(itemShape)
            .background(activePillBg)
            .accessibleFocusRing(shape = itemShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1
        )
    }
}
