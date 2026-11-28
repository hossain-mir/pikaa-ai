package com.pikaa.ai.ui.chat

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.pikaa.ai.data.vision.ImageMediaStoreHelper
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.DeepResearchProgress
import com.pikaa.ai.domain.model.ResearchStepStatus
import com.pikaa.ai.ui.components.accessibleExpandable
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch

/**
 * Collapsible Liquid Glass "Researching..." / "Deep Research Complete" progress card
 * rendered above the synthesized assistant response during and after Deep Research Mode.
 */
@Composable
fun DeepResearchProgressCard(
    progress: DeepResearchProgress,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(18.dp)
    val hasFailure = progress.steps.any { it.status == ResearchStepStatus.FAILED }
    val accent = when {
        progress.isComplete && hasFailure -> MaterialTheme.colorScheme.error
        progress.isComplete -> Color(0xFF34D399)
        else -> glass.accentCyan
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(glass.glassStrongFillTop.copy(alpha = 0.85f), glass.codeSurface)
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.55f), primary.copy(alpha = 0.3f))
                    )
                ),
                shape
            )
            .accessibleLiveStatus(assertive = hasFailure)
            .testTag("deep_research_progress_card")
    ) {
        // Collapsible Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .accessibleFocusRing(shape = shape)
                .accessibleExpandable(progress.isExpanded)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onToggleExpanded)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    !progress.isComplete -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentCyan
                        )
                    }
                    hasFailure -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Outlined.TravelExplore,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = when {
                            progress.isComplete && hasFailure -> "Research Stopped"
                            progress.isComplete -> stringResource(R.string.deep_research_done_header, progress.sourcesFoundCount)
                            else -> stringResource(R.string.deep_research_active_header)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = progress.query,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = if (progress.isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(R.string.cd_toggle_research_card),
                tint = glass.subtleText,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = progress.isExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                progress.steps.forEach { step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (step.status) {
                            ResearchStepStatus.IN_PROGRESS -> {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = glass.accentCyan
                                )
                            }
                            ResearchStepStatus.COMPLETED -> {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF34D399),
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp)
                                )
                            }
                            ResearchStepStatus.FAILED -> {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp)
                                )
                            }
                            ResearchStepStatus.PENDING -> {
                                Icon(
                                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = glass.subtleText.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Step ${step.stepNumber}: ${step.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (step.status == ResearchStepStatus.PENDING) {
                                    glass.subtleText
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (step.detail.isNotBlank()) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }

                if (progress.subQuestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.glassFillBottom.copy(alpha = 0.65f))
                            .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deep_research_subquestions_label).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentCyan
                        )
                        progress.subQuestions.forEachIndexed { idx, sq ->
                            Text(
                                text = "${idx + 1}. $sq",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smart Follow-up Question chips displayed below the latest completed assistant bubble.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FollowUpQuestionChipsSection(
    suggestions: List<String>,
    enabled: Boolean,
    onSelectSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (suggestions.isEmpty()) return
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("followup_chips_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.chat_follow_ups_label).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = glass.accentCyan
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.forEachIndexed { idx, question ->
                val chipShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(chipShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    primary.copy(alpha = 0.16f),
                                    glass.accentCyan.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .border(
                            BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.42f)),
                            chipShape
                        )
                        .clickable(enabled = enabled) { onSelectSuggestion(question) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("followup_chip_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = question,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.cd_send_follow_up),
                        tint = glass.accentCyan,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Liquid Glass Image Viewer Dialog with one-tap Save to Gallery (MediaStore) and Share (FileProvider).
 */
@Composable
fun LiquidGlassImageViewerDialog(
    imageBase64: String,
    title: String? = null,
    subtitle: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalPikaaGlass.current
    val scope = rememberCoroutineScope()
    val decodedImageBitmap by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
        imageBase64 = imageBase64,
        maxDimension = 1600
    )
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    val savedMsg = stringResource(R.string.image_saved_to_gallery)
    val saveFailMsg = stringResource(R.string.image_save_failed)
    val shareFailMsg = stringResource(R.string.image_share_failed)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060810).copy(alpha = 0.94f))
                .padding(horizontal = 18.dp, vertical = 28.dp)
                .testTag("liquid_glass_image_viewer_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title ?: stringResource(R.string.image_viewer_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("image_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White
                        )
                    }
                }

                // Centered Image in Frosted Frame
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(glass.glassFillBottom.copy(alpha = 0.35f))
                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val resolvedImg = decodedImageBitmap
                    if (resolvedImg != null) {
                        Image(
                            bitmap = resolvedImg,
                            contentDescription = title ?: stringResource(R.string.cd_attached_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }
                }

                // Bottom Save & Share Liquid Glass Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            scope.launch {
                                val res = ImageMediaStoreHelper.saveBase64ImageToGallery(
                                    context = context,
                                    imageBase64 = imageBase64
                                )
                                isSaving = false
                                Toast.makeText(
                                    context,
                                    if (res.isSuccess) savedMsg else saveFailMsg,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("image_viewer_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.image_action_save_gallery))
                    }

                    OutlinedButton(
                        onClick = {
                            if (isSharing) return@OutlinedButton
                            isSharing = true
                            scope.launch {
                                val res = ImageMediaStoreHelper.shareBase64Image(
                                    context = context,
                                    imageBase64 = imageBase64,
                                    caption = subtitle ?: "Created with Novexa"
                                )
                                isSharing = false
                                if (res.isFailure) {
                                    Toast.makeText(context, shareFailMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !isSharing,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("image_viewer_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.image_action_share),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
