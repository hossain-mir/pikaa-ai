package com.pikaa.ai.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pikaa.ai.ui.theme.LocalPikaaGlass

/**
 * App-wide accessibility configuration propagated via [LocalAccessibilityConfig].
 * Combines explicit user settings with Android OS accessibility preferences.
 */
@Immutable
data class AccessibilityConfig(
    val textScaleFactor: Float = 1.0f,
    val highContrast: Boolean = false,
    val userReducedMotion: Boolean = false,
    val systemReducedMotion: Boolean = false
) {
    val effectiveReducedMotion: Boolean
        get() = userReducedMotion || systemReducedMotion

    companion object {
        const val MIN_TEXT_SCALE = 0.85f
        const val MAX_TEXT_SCALE = 1.50f
        val TEXT_SCALE_PRESETS = listOf(0.85f, 1.0f, 1.15f, 1.30f, 1.50f)

        fun clampTextScale(scale: Float): Float =
            scale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)
    }
}

val LocalAccessibilityConfig = staticCompositionLocalOf { AccessibilityConfig() }

/**
 * Reads Android's system "Remove animations" / animator duration scale safely.
 */
fun isSystemReducedMotionEnabled(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1.0f
    )
    scale == 0f
}.getOrDefault(false)

@Composable
fun rememberSystemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isSystemReducedMotionEnabled(context) }
}

/**
 * Adds visible high-contrast keyboard / D-pad / Switch Access focus indication
 * while preserving the Dark Liquid Glass aesthetic when unfocused.
 */
fun Modifier.accessibleFocusRing(
    shape: Shape = RoundedCornerShape(16.dp),
    width: Dp = 2.dp
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val glass = LocalPikaaGlass.current
    val accessibility = LocalAccessibilityConfig.current
    val focusColor = if (accessibility.highContrast) {
        MaterialTheme.colorScheme.onSurface
    } else {
        glass.accentCyan
    }
    val strokeWidth = if (accessibility.highContrast) width + 0.75.dp else width

    this
        .onFocusChanged { state -> isFocused = state.isFocused || state.hasFocus }
        .then(
            if (isFocused) {
                Modifier.border(strokeWidth, focusColor, shape)
            } else {
                Modifier
            }
        )
        .focusable()
}

/**
 * Marks a screen title or section header as an accessibility heading for TalkBack navigation.
 */
fun Modifier.accessibleHeading(): Modifier = semantics {
    heading()
}

/**
 * Marks dynamic status banners, streaming responses, and error alerts as live regions
 * so screen readers announce updates automatically without stealing focus.
 */
fun Modifier.accessibleLiveStatus(assertive: Boolean = false): Modifier = semantics {
    liveRegion = if (assertive) LiveRegionMode.Assertive else LiveRegionMode.Polite
}

/**
 * Guarantees a minimum 48dp x 48dp touch target for WCAG / Material 3 compliance.
 */
fun Modifier.accessibleTouchTarget(): Modifier = minimumInteractiveComponentSize()

/**
 * Organizes logical focus and screen-reader traversal order across screen regions.
 */
fun Modifier.accessibleTraversalGroup(index: Float? = null): Modifier = semantics {
    isTraversalGroup = true
    if (index != null) {
        traversalIndex = index
    }
}

/**
 * Applies clear screen-reader selection state and minimum touch target to filter chips & tabs.
 */
fun Modifier.accessibleSelectable(
    selected: Boolean,
    label: String? = null,
    itemRole: Role = Role.Tab
): Modifier = this
    .minimumInteractiveComponentSize()
    .semantics {
        this.selected = selected
        this.role = itemRole
        this.stateDescription = if (selected) "Selected" else "Not selected"
        if (!label.isNullOrBlank()) {
            this.contentDescription = label
        }
    }

/**
 * Announces expanded/collapsed state on collapsible cards, dropdowns, and panels.
 */
fun Modifier.accessibleExpandable(expanded: Boolean): Modifier = semantics {
    stateDescription = if (expanded) "Expanded" else "Collapsed"
}

/**
 * Hardware keyboard shortcut handler for desktop/tablet/Chromebook/external keyboard users:
 * - Ctrl+1..4 or Alt+1..4: Switch top-level tabs (Home, Tools, History, Settings)
 * - Ctrl+N: Open New Chat
 * - Ctrl+K: Open Global Search
 * - Escape: Navigate back on secondary screens
 */
fun Modifier.appKeyboardShortcuts(
    canNavigateBack: Boolean,
    onSelectTab: (TopLevelTab) -> Unit,
    onNewChat: () -> Unit,
    onOpenSearch: () -> Unit,
    onNavigateBack: () -> Unit
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    val modifierPressed = event.isCtrlPressed || event.isAltPressed
    when {
        modifierPressed && event.key == Key.One -> {
            onSelectTab(TopLevelTab.HOME)
            true
        }
        modifierPressed && event.key == Key.Two -> {
            onSelectTab(TopLevelTab.TOOLS)
            true
        }
        modifierPressed && event.key == Key.Three -> {
            onSelectTab(TopLevelTab.HISTORY)
            true
        }
        modifierPressed && event.key == Key.Four -> {
            onSelectTab(TopLevelTab.SETTINGS)
            true
        }
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.N -> {
            onNewChat()
            true
        }
        event.isCtrlPressed && !event.isShiftPressed && event.key == Key.K -> {
            onOpenSearch()
            true
        }
        event.key == Key.Escape && canNavigateBack -> {
            onNavigateBack()
            true
        }
        else -> false
    }
}

/**
 * Hardware keyboard submit support for multi-line chat composers:
 * - Enter (without Shift) sends when [sendOnEnter] is enabled.
 * - Ctrl+Enter always sends regardless of [sendOnEnter].
 */
fun Modifier.composerKeyboardShortcuts(
    sendOnEnter: Boolean,
    canSend: Boolean,
    isGenerating: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when {
        event.key == Key.Escape && isGenerating -> {
            onStop()
            true
        }
        (event.key == Key.Enter || event.key == Key.NumPadEnter) && event.isCtrlPressed && canSend -> {
            onSend()
            true
        }
        (event.key == Key.Enter || event.key == Key.NumPadEnter) && sendOnEnter && !event.isShiftPressed && canSend -> {
            onSend()
            true
        }
        else -> false
    }
}
