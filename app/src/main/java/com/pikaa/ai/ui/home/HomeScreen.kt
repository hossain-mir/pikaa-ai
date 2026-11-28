package com.pikaa.ai.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.AiToolId
import com.pikaa.ai.domain.model.Conversation
import com.pikaa.ai.domain.model.ProductivityTab
import com.pikaa.ai.domain.model.StudyHubTab
import com.pikaa.ai.domain.model.SuggestedPrompt
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenChat: (conversationId: String, autoCheck: Boolean) -> Unit,
    onOpenToolsHub: (AiToolId?) -> Unit = {},
    onOpenMultiModelCompare: () -> Unit = {},
    onOpenPromptStudio: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    onOpenStudyHub: (StudyHubTab) -> Unit,
    onOpenProductivity: (ProductivityTab) -> Unit,
    onOpenImageStudio: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomNavOverlayPadding: Dp,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val greetingRes = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = bottomNavOverlayPadding + 92.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Branding Header with Settings Access
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PikaaPrismEmblem(size = 38.dp)
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.splash_phase_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onOpenNotifications,
                            accentBorder = uiState.unreadNotificationCount > 0,
                            modifier = Modifier
                                .testTag("home_notifications_button")
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = stringResource(R.string.cd_open_notifications),
                                    tint = if (uiState.unreadNotificationCount > 0) glass.accentCyan else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (uiState.unreadNotificationCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 10.dp, end = 10.dp)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(glass.accentCyan)
                                    )
                                }
                            }
                        }

                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onOpenProfile,
                            modifier = Modifier
                                .testTag("home_profile_button")
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonOutline,
                                    contentDescription = stringResource(R.string.cd_open_profile),
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .testTag("home_settings_button")
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Greeting Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(greetingRes),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = glass.subtleText
                    )
                }
            }

            // Phase 30: Liquid Glass Global Search Trigger Bar
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    accentBorder = true,
                    onClick = onOpenGlobalSearch,
                    contentPadding = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("home_global_search_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.cd_open_global_search),
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_global_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(glass.badgePendingBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.search_badge_all_local),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                }
            }

            // Hero New Chat CTA Card
            item {
                NewChatHeroCard(
                    onClick = {
                        viewModel.startNewBlankChat { id ->
                            onOpenChat(id, false)
                        }
                    }
                )
            }

            // Phase 25: Unified AI Tools Hub Card (10 Tools + Prompts + History)
            item {
                AiToolsHubEntryCard(
                    onOpenToolsHub = onOpenToolsHub
                )
            }

            // Phase 26: Multi-Model Chat Comparison Arena Card
            item {
                MultiModelCompareEntryCard(
                    onOpenCompare = onOpenMultiModelCompare
                )
            }

            // Phase 27: Prompt Studio Entry Card
            item {
                PromptStudioEntryCard(
                    onOpenPromptStudio = onOpenPromptStudio
                )
            }

            // Phase 23: Liquid Glass AI Workspace Card (Documents, Notes, Code, Drafts, Summaries & Folders)
            item {
                AiWorkspaceEntryCard(
                    onOpenWorkspace = onOpenWorkspace
                )
            }

            // Liquid Glass Study & Code Hub + PDF Workspace Card
            item {
                StudyCodeHubEntryCard(
                    onOpenHub = onOpenStudyHub
                )
            }

            // Phase 6: Liquid Glass Productivity Suite Card
            item {
                ProductivitySuiteEntryCard(
                    onOpenProductivity = onOpenProductivity
                )
            }

            // Phase 8: Liquid Glass AI Image Generation & Editing Studio Card
            item {
                ImageStudioEntryCard(
                    onOpenImageStudio = onOpenImageStudio
                )
            }

            // Suggested Prompts Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_suggested_prompts),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.accessibleHeading()
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(uiState.suggestedPrompts, key = { it.id }) { prompt ->
                            SuggestedPromptCard(
                                prompt = prompt,
                                onClick = {
                                    viewModel.startChatWithPrompt(prompt.promptText) { id ->
                                        onOpenChat(id, true)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Recent Conversations Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_conversations),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    if (uiState.recentConversations.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("home_see_all_history_button")
                        ) {
                            Text(
                                text = stringResource(R.string.home_see_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.accentCyan
                            )
                        }
                    }
                }
            }

            // Recent Conversations List or Empty State
            if (uiState.recentConversations.isEmpty()) {
                item {
                    LiquidGlassCard(
                        contentPadding = 20.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.badgePendingBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = glass.accentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.home_empty_recent_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.home_empty_recent_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.recentConversations, key = { it.id }) { conversation ->
                    RecentConversationCard(
                        conversation = conversation,
                        onClick = { onOpenChat(conversation.id, false) }
                    )
                }
            }
        }

        // Floating Quick Message Input Bar above Bottom Navigation
        HomeFloatingComposer(
            value = uiState.composerInput,
            onValueChange = viewModel::onComposerInputChanged,
            onSend = {
                viewModel.startChatWithPrompt(uiState.composerInput) { id ->
                    onOpenChat(id, true)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = bottomNavOverlayPadding + 10.dp
                )
        )
    }
}

@Composable
private fun NewChatHeroCard(
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = onClick,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_new_chat_button")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(listOf(primary, secondary))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        tint = glass.userBubbleText,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.home_new_chat),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.home_new_chat_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AiToolsHubEntryCard(
    onOpenToolsHub: (AiToolId?) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = { onOpenToolsHub(null) },
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_ai_tools_hub_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(glass.accentCyan, primary, secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = stringResource(R.string.cd_open_tools_hub),
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_tools_hub_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_tools_hub_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.home_tools_hub_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    HubShortcutChip(
                        label = "Translator",
                        icon = Icons.Rounded.Translate,
                        onClick = { onOpenToolsHub(AiToolId.TRANSLATOR) },
                        testTag = "home_tool_chip_translator"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Summarizer",
                        icon = Icons.Rounded.Summarize,
                        onClick = { onOpenToolsHub(AiToolId.SUMMARIZER) },
                        testTag = "home_tool_chip_summarizer"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Grammar",
                        icon = Icons.Rounded.Spellcheck,
                        onClick = { onOpenToolsHub(AiToolId.GRAMMAR_CHECKER) },
                        testTag = "home_tool_chip_grammar"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Math Solver",
                        icon = Icons.Rounded.Calculate,
                        onClick = { onOpenToolsHub(AiToolId.MATH_SOLVER) },
                        testTag = "home_tool_chip_math"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Research",
                        icon = Icons.Rounded.TravelExplore,
                        onClick = { onOpenToolsHub(AiToolId.RESEARCH_ASSISTANT) },
                        testTag = "home_tool_chip_research"
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiModelCompareEntryCard(
    onOpenCompare: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = onOpenCompare,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_multi_model_compare_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(secondary, primary, glass.accentCyan)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = stringResource(R.string.cd_open_multi_model_compare),
                        tint = glass.userBubbleText,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_compare_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(glass.badgePendingBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_compare_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.home_compare_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PromptStudioEntryCard(
    onOpenPromptStudio: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = onOpenPromptStudio,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_prompt_studio_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(glass.accentCyan, secondary, primary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_open_prompt_studio),
                        tint = glass.userBubbleText,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_prompt_studio_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(glass.badgePendingBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_prompt_studio_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.home_prompt_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AiWorkspaceEntryCard(
    onOpenWorkspace: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = onOpenWorkspace,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_ai_workspace_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(primary, glass.accentCyan, secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = stringResource(R.string.cd_open_workspace),
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_workspace_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_workspace_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.home_workspace_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    HubShortcutChip(
                        label = "Documents",
                        icon = Icons.Outlined.Description,
                        onClick = onOpenWorkspace,
                        testTag = "home_workspace_shortcut_docs"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Notes",
                        icon = Icons.Outlined.EditNote,
                        onClick = onOpenWorkspace,
                        testTag = "home_workspace_shortcut_notes"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Code Files",
                        icon = Icons.Rounded.Code,
                        onClick = onOpenWorkspace,
                        testTag = "home_workspace_shortcut_code"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Drafts & Summaries",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = onOpenWorkspace,
                        testTag = "home_workspace_shortcut_drafts"
                    )
                }
            }
        }
    }
}

@Composable
private fun StudyCodeHubEntryCard(
    onOpenHub: (StudyHubTab) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = { onOpenHub(StudyHubTab.STUDY) },
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_study_hub_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(glass.accentCyan, primary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = stringResource(R.string.cd_open_study_hub),
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_study_hub_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_study_hub_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.home_study_hub_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    HubShortcutChip(
                        label = "Math & Tutors",
                        icon = Icons.Outlined.School,
                        onClick = { onOpenHub(StudyHubTab.STUDY) },
                        testTag = "home_hub_shortcut_study"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Code Studio",
                        icon = Icons.Rounded.Code,
                        onClick = { onOpenHub(StudyHubTab.CODE) },
                        testTag = "home_hub_shortcut_code"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "MCQ Quiz",
                        icon = Icons.Outlined.Quiz,
                        onClick = { onOpenHub(StudyHubTab.QUIZ) },
                        testTag = "home_hub_shortcut_quiz"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "PDF & Files",
                        icon = Icons.Outlined.Description,
                        onClick = { onOpenHub(StudyHubTab.FILES) },
                        testTag = "home_hub_shortcut_files"
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductivitySuiteEntryCard(
    onOpenProductivity: (ProductivityTab) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(26.dp)

    LiquidGlassCard(
        shape = shape,
        elevated = true,
        accentBorder = true,
        onClick = { onOpenProductivity(ProductivityTab.NOTES) },
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_productivity_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(secondary, primary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = stringResource(R.string.cd_open_productivity),
                            tint = glass.userBubbleText,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_productivity_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.home_productivity_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentCyan
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.home_productivity_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    HubShortcutChip(
                        label = "Notes",
                        icon = Icons.Outlined.EditNote,
                        onClick = { onOpenProductivity(ProductivityTab.NOTES) },
                        testTag = "home_prod_shortcut_notes"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "To-Do",
                        icon = Icons.Outlined.CheckBox,
                        onClick = { onOpenProductivity(ProductivityTab.TODOS) },
                        testTag = "home_prod_shortcut_todo"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Planner",
                        icon = Icons.Outlined.CalendarMonth,
                        onClick = { onOpenProductivity(ProductivityTab.PLANNER) },
                        testTag = "home_prod_shortcut_planner"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Reminders",
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = { onOpenProductivity(ProductivityTab.REMINDERS) },
                        testTag = "home_prod_shortcut_reminders"
                    )
                }
                item {
                    HubShortcutChip(
                        label = "Templates",
                        icon = Icons.Outlined.Email,
                        onClick = { onOpenProductivity(ProductivityTab.TEMPLATES) },
                        testTag = "home_prod_shortcut_templates"
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageStudioEntryCard(
    onOpenImageStudio: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    LiquidGlassCard(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        accentBorder = true,
        onClick = onOpenImageStudio,
        contentPadding = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_image_studio_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(glass.accentCyan, secondary, primary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = stringResource(R.string.cd_open_image_studio),
                        tint = glass.userBubbleText,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_image_studio_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(glass.badgePendingBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.home_image_studio_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.home_image_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HubShortcutChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPikaaGlass.current
    val chipShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .accessibleFocusRing(chipShape)
            .clip(chipShape)
            .background(glass.codeSurface)
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), chipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = glass.accentCyan,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SuggestedPromptCard(
    prompt: SuggestedPrompt,
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .width(216.dp)
            .testTag("suggested_prompt_${prompt.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(glass.badgePendingBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = prompt.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }
            Text(
                text = prompt.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = prompt.promptText.replace("**", "").replace("`", ""),
                style = MaterialTheme.typography.bodySmall,
                color = glass.subtleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentConversationCard(
    conversation: Conversation,
    onClick: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val formattedTime = remember(conversation.updatedAt) {
        com.pikaa.ai.ui.components.FastDateFormatter.format("MMM d · HH:mm", conversation.updatedAt)
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_conversation_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText
                    )
                }
                Text(
                    text = conversation.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeFloatingComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val pillShape = RoundedCornerShape(28.dp)
    val canSend = value.isNotBlank()

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    listOf(glass.glassStrongFillTop, glass.glassStrongFillBottom)
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            glass.accentCyan.copy(alpha = 0.42f),
                            glass.glassBorderTopLeft,
                            glass.glassBorderBottomRight
                        )
                    )
                ),
                pillShape
            )
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_composer_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                    color = glass.subtleText
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(glass.accentCyan),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_composer_input")
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier
                .testTag("home_composer_send_button")
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (canSend) {
                        Brush.linearGradient(listOf(primary, glass.accentCyan))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                primary.copy(alpha = 0.22f),
                                primary.copy(alpha = 0.22f)
                            )
                        )
                    }
                )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.cd_send_message),
                tint = if (canSend) glass.userBubbleText else glass.subtleText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
