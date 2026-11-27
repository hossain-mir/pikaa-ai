package com.pikaa.ai.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.domain.model.DailyUsageSnapshot
import com.pikaa.ai.domain.model.LegalDocumentType
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.PikaaPrismEmblem
import com.pikaa.ai.ui.theme.LocalPikaaGlass

@Composable
fun LegalAndFairUsageScreen(
    settingsViewModel: SettingsViewModel,
    initialDocument: LegalDocumentType,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dailyUsage by settingsViewModel.dailyUsage.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    var selectedDoc by rememberSaveable { mutableStateOf(initialDocument) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("legal_fair_usage_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassCard(
                        shape = CircleShape,
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("legal_back_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Column {
                        Text(
                            text = selectedDoc.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.legal_hub_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }

            // Segmented Legal Document Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.codeSurface)
                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(18.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LegalDocumentType.entries.forEach { doc ->
                        val active = doc == selectedDoc
                        val shortTitle = when (doc) {
                            LegalDocumentType.PRIVACY_POLICY -> stringResource(R.string.legal_tab_privacy)
                            LegalDocumentType.TERMS_CONDITIONS -> stringResource(R.string.legal_tab_terms)
                            LegalDocumentType.FAIR_USAGE -> stringResource(R.string.legal_tab_fair_usage)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .clickable { selectedDoc = doc }
                                .testTag("legal_tab_${doc.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = shortTitle,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) Color.White else glass.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            when (selectedDoc) {
                LegalDocumentType.FAIR_USAGE -> {
                    item {
                        DailyUsageMeterCard(
                            usage = dailyUsage,
                            onClick = null
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Speed,
                            title = stringResource(R.string.fair_usage_quotas_title),
                            body = stringResource(R.string.fair_usage_quotas_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Balance,
                            title = stringResource(R.string.fair_usage_tiers_title),
                            body = stringResource(R.string.fair_usage_tiers_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.fair_usage_abuse_title),
                            body = stringResource(R.string.fair_usage_abuse_body)
                        )
                    }
                }

                LegalDocumentType.PRIVACY_POLICY -> {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(24.dp),
                            elevated = true,
                            accentBorder = true,
                            contentPadding = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                PikaaPrismEmblem(size = 44.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.privacy_about_intro),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.subtleText
                                    )
                                }
                            }
                        }
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.privacy_section_keystore_title),
                            body = stringResource(R.string.privacy_section_keystore_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.PersonOutline,
                            title = stringResource(R.string.privacy_section_memory_title),
                            body = stringResource(R.string.privacy_section_memory_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.privacy_section_permissions_title),
                            body = stringResource(R.string.privacy_section_permissions_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.privacy_section_ai_web_title),
                            body = stringResource(R.string.privacy_section_ai_web_body)
                        )
                    }
                }

                LegalDocumentType.TERMS_CONDITIONS -> {
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Gavel,
                            title = stringResource(R.string.terms_acceptance_title),
                            body = stringResource(R.string.terms_acceptance_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Description,
                            title = stringResource(R.string.terms_ai_accuracy_title),
                            body = stringResource(R.string.terms_ai_accuracy_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.PersonOutline,
                            title = stringResource(R.string.terms_ownership_title),
                            body = stringResource(R.string.terms_ownership_body)
                        )
                    }
                    item {
                        LegalSectionCard(
                            icon = Icons.Outlined.Balance,
                            title = stringResource(R.string.terms_acceptable_use_title),
                            body = stringResource(R.string.terms_acceptable_use_body)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyUsageMeterCard(
    usage: DailyUsageSnapshot,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val animatedProgress by animateFloatAsState(
        targetValue = usage.progressFraction,
        animationSpec = tween(durationMillis = 550),
        label = "daily_usage_progress"
    )
    val barBrush = when {
        usage.progressFraction >= 0.9f -> Brush.horizontalGradient(
            listOf(Color(0xFFF59E0B), MaterialTheme.colorScheme.error)
        )
        else -> Brush.horizontalGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, glass.accentCyan)
        )
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = true,
        onClick = onClick,
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_usage_meter_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.fair_usage_meter_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (usage.isGuestTier) {
                                stringResource(R.string.fair_usage_tier_guest)
                            } else {
                                stringResource(R.string.fair_usage_tier_signed_in)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                    }
                }

                Text(
                    text = "${usage.messagesUsedToday} / ${usage.dailyLimit}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Liquid Glass Gradient Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(glass.codeSurface)
                    .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(if (usage.messagesUsedToday > 0) 0.04f else 0f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(barBrush)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.fair_usage_remaining_fmt, usage.remainingToday),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (usage.isSoftLimitReached) MaterialTheme.colorScheme.error else glass.subtleText
                )
                Text(
                    text = stringResource(R.string.fair_usage_all_time_fmt, usage.totalMessagesAllTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val glass = LocalPikaaGlass.current
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        contentPadding = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.subtleText
            )
        }
    }
}
