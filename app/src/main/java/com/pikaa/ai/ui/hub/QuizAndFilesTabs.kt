package com.pikaa.ai.ui.hub

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import com.example.R
import com.pikaa.ai.domain.model.QuizDifficulty
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleLiveStatus
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.domain.model.QuizQuestion
import com.pikaa.ai.domain.model.SavedFileDocument
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.MarkdownMessageContent
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import java.util.Locale

private val QuizCorrectGreen = Color(0xFF22C55E)
private val QuizWrongRed = Color(0xFFFF6B8A)

@Composable
internal fun InteractiveQuizTabContent(
    uiState: StudyCodeHubUiState,
    onTopicChanged: (String) -> Unit,
    onSelectDifficulty: (QuizDifficulty) -> Unit,
    onSelectQuestionCount: (Int) -> Unit,
    onSelectSourceFile: (String?) -> Unit,
    onGenerateQuiz: () -> Unit,
    onSelectOption: (questionId: Int, optionIndex: Int) -> Unit,
    onRetakeQuiz: () -> Unit,
    onResetQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val quiz = uiState.generatedQuiz
    val totalQuestions = quiz?.questions?.size ?: 0
    val answeredCount = uiState.quizAnsweredCount
    val correctCount = uiState.quizCorrectCount
    val isCompleted = totalQuestions > 0 && answeredCount == totalQuestions

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("hub_quiz_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quiz Config Card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Quiz,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.hub_quiz_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HubGlassInputField(
                        value = uiState.quizTopic,
                        onValueChange = onTopicChanged,
                        placeholder = stringResource(R.string.hub_quiz_topic_hint),
                        monospace = false,
                        minLines = 2,
                        testTag = "quiz_topic_input"
                    )

                    // Optional saved PDF/TXT source picker
                    if (uiState.savedFiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.hub_quiz_source_file_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.subtleText
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    HubChoicePill(
                                        label = stringResource(R.string.hub_quiz_source_topic_only),
                                        selected = uiState.quizSourceFileId == null,
                                        onClick = { onSelectSourceFile(null) },
                                        testTag = "quiz_source_none"
                                    )
                                }
                                items(uiState.savedFiles, key = { it.id }) { file ->
                                    HubChoicePill(
                                        label = file.fileName.take(24),
                                        selected = uiState.quizSourceFileId == file.id,
                                        icon = if (file.isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                                        onClick = { onSelectSourceFile(file.id) },
                                        testTag = "quiz_source_file_${file.id}"
                                    )
                                }
                            }
                        }
                    }

                    // Difficulty + Question count
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.hub_quiz_difficulty_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.subtleText
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QuizDifficulty.entries, key = { it.name }) { diff ->
                                    HubChoicePill(
                                        label = diff.label,
                                        selected = uiState.quizDifficulty == diff,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectDifficulty(diff)
                                        },
                                        testTag = "quiz_difficulty_${diff.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.hub_quiz_count_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.subtleText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 7).forEach { count ->
                                HubChoicePill(
                                    label = "$count MCQs",
                                    selected = uiState.quizQuestionCount == count,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectQuestionCount(count)
                                    },
                                    testTag = "quiz_count_$count"
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onGenerateQuiz()
                        },
                        enabled = !uiState.isGeneratingQuiz &&
                            (uiState.quizTopic.isNotBlank() || uiState.quizSourceFile != null),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = glass.userBubbleText
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("quiz_generate_button")
                    ) {
                        if (uiState.isGeneratingQuiz) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = glass.userBubbleText
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.hub_quiz_generating))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.hub_quiz_generate_action))
                        }
                    }

                    AnimatedVisibility(visible = uiState.quizError != null) {
                        uiState.quizError?.let { err ->
                            HubErrorBanner(message = err)
                        }
                    }
                }
            }
        }

        // Live Score & Progress Banner
        if (quiz != null) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    accentBorder = isCompleted,
                    contentPadding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_score_banner")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = quiz.topic,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.hub_quiz_progress_label,
                                        answeredCount,
                                        totalQuestions
                                    ) + " · ${quiz.difficulty.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.badgePendingBg)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.hub_quiz_score_label,
                                        correctCount,
                                        totalQuestions
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.accentCyan
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = {
                                if (totalQuestions == 0) 0f else answeredCount.toFloat() / totalQuestions.toFloat()
                            },
                            color = glass.accentCyan,
                            trackColor = glass.divider,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )

                        if (isCompleted) {
                            val percent = ((correctCount * 100f) / totalQuestions.coerceAtLeast(1)).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.hub_quiz_complete_title, percent),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (percent >= 70) QuizCorrectGreen else glass.accentCyan
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRetakeQuiz()
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("quiz_retake_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = glass.accentCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.hub_quiz_retake),
                                            color = glass.accentCyan
                                        )
                                    }
                                    TextButton(
                                        onClick = onResetQuiz,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("quiz_new_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.hub_quiz_new),
                                            color = glass.subtleText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive MCQ Cards
            items(quiz.questions, key = { it.id }) { question ->
                QuizQuestionCard(
                    question = question,
                    selectedOptionIndex = uiState.selectedAnswers[question.id],
                    onSelectOption = { optIndex ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectOption(question.id, optIndex)
                    }
                )
            }
        }
    }
}

@Composable
private fun QuizQuestionCard(
    question: QuizQuestion,
    selectedOptionIndex: Int?,
    onSelectOption: (Int) -> Unit
) {
    val glass = LocalPikaaGlass.current
    val answered = selectedOptionIndex != null
    val optionLabels = listOf("A", "B", "C", "D")

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        accentBorder = answered && selectedOptionIndex == question.correctIndex,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_question_card_${question.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${question.id}",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.accentCyan
                    )
                }
                Text(
                    text = question.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                question.options.forEachIndexed { idx, optionText ->
                    val isSelected = selectedOptionIndex == idx
                    val isCorrect = idx == question.correctIndex

                    val bgColor = when {
                        !answered -> glass.codeSurface
                        isCorrect -> QuizCorrectGreen.copy(alpha = 0.18f)
                        isSelected && !isCorrect -> QuizWrongRed.copy(alpha = 0.18f)
                        else -> glass.codeSurface.copy(alpha = 0.6f)
                    }
                    val borderColor = when {
                        !answered -> glass.glassBorderTopLeft
                        isCorrect -> QuizCorrectGreen.copy(alpha = 0.72f)
                        isSelected && !isCorrect -> QuizWrongRed.copy(alpha = 0.72f)
                        else -> glass.divider
                    }

                    val optionShape = RoundedCornerShape(14.dp)
                    val optionLetter = optionLabels.getOrElse(idx) { "${idx + 1}" }
                    val optionStatus = when {
                        !answered -> ""
                        isCorrect -> ", Correct answer"
                        isSelected && !isCorrect -> ", Incorrect answer"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .accessibleSelectable(
                                selected = isSelected,
                                label = "Option $optionLetter: $optionText$optionStatus",
                                itemRole = Role.RadioButton
                            )
                            .accessibleFocusRing(optionShape)
                            .clip(optionShape)
                            .background(bgColor)
                            .border(BorderStroke(1.dp, borderColor), optionShape)
                            .clickable(enabled = !answered, role = Role.RadioButton) { onSelectOption(idx) }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("quiz_q${question.id}_opt_$idx"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        answered && isCorrect -> QuizCorrectGreen
                                        answered && isSelected && !isCorrect -> QuizWrongRed
                                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = optionLabels.getOrElse(idx) { "${idx + 1}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (answered && (isCorrect || isSelected)) Color.White else glass.accentCyan
                            )
                        }

                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )

                        if (answered && isCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = QuizCorrectGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (answered && isSelected && !isCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = QuizWrongRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = answered && question.explanation.isNotBlank()) {
                val expShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .accessibleLiveStatus()
                        .clip(expShape)
                        .background(glass.inlineCodeBackground.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hub_quiz_explanation_label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                    Text(
                        text = question.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun FilesAndPdfTabContent(
    uiState: StudyCodeHubUiState,
    onUploadClick: () -> Unit,
    onSelectFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onQuestionChanged: (String) -> Unit,
    onSummarizeFile: () -> Unit,
    onAskQuestion: () -> Unit,
    onStopAi: () -> Unit,
    onGenerateQuizFromFile: () -> Unit,
    onOpenInChat: () -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val selectedFile = uiState.selectedFile
    var showExtractedPreview by remember(selectedFile?.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("hub_files_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Upload PDF / TXT Card (SAF)
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                accentBorder = true,
                onClick = if (uiState.isImportingFile) null else {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUploadClick()
                    }
                },
                contentPadding = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("files_upload_document_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary, glass.accentCyan)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.isImportingFile) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.2.dp,
                                color = glass.userBubbleText
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = stringResource(R.string.cd_upload_document),
                                tint = glass.userBubbleText,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (uiState.isImportingFile) {
                                stringResource(R.string.hub_files_uploading)
                            } else {
                                stringResource(R.string.hub_files_upload_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.hub_files_upload_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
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

        // File error if any
        if (uiState.fileError != null) {
            item {
                HubErrorBanner(message = uiState.fileError)
            }
        }

        // Saved Files Header & List (Room persisted)
        item {
            Text(
                text = stringResource(R.string.hub_files_saved_header, uiState.savedFiles.size),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (uiState.savedFiles.isEmpty()) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = 20.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.hub_files_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.hub_files_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
        } else {
            items(uiState.savedFiles, key = { it.id }) { file ->
                SavedFileListItemCard(
                    file = file,
                    selected = file.id == selectedFile?.id,
                    onSelect = { onSelectFile(file.id) },
                    onDelete = { onDeleteFile(file.id) }
                )
            }
        }

        // Active Document Workspace (Summarize, PDF Q&A, Quiz from File, Extracted Preview)
        if (selectedFile != null) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    accentBorder = true,
                    contentPadding = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_workspace_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedFile.isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                                contentDescription = null,
                                tint = glass.accentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedFile.fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatFileMetadata(selectedFile),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }

                        // Action Row: Summarize · Quiz from File · Open in Chat
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSummarizeFile()
                                    },
                                    enabled = !uiState.isFileAiStreaming,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = glass.userBubbleText
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("files_summarize_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.hub_files_summarize))
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onGenerateQuizFromFile()
                                    },
                                    border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("files_generate_quiz_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Quiz,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.hub_files_generate_quiz),
                                        color = glass.accentCyan
                                    )
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenInChat()
                                    },
                                    border = BorderStroke(1.dp, glass.glassBorderTopLeft),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("files_open_in_chat_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.hub_files_open_chat),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = glass.divider)

                        // PDF / File Q&A Input
                        HubGlassInputField(
                            value = uiState.fileQuestionInput,
                            onValueChange = onQuestionChanged,
                            placeholder = stringResource(R.string.hub_files_qa_placeholder),
                            monospace = false,
                            minLines = 2,
                            testTag = "files_qa_input"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isFileAiStreaming) {
                                Button(
                                    onClick = onStopAi,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("files_stop_ai_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = stringResource(R.string.cd_stop_generation),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.chat_action_stop))
                                }
                            } else {
                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAskQuestion()
                                    },
                                    enabled = uiState.fileQuestionInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = glass.userBubbleText
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("files_ask_question_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.hub_files_ask_action))
                                }
                            }
                        }

                        // Expandable extracted text preview
                        TextButton(
                            onClick = { showExtractedPreview = !showExtractedPreview },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("files_toggle_preview_button")
                        ) {
                            Text(
                                text = stringResource(
                                    if (showExtractedPreview) {
                                        R.string.hub_files_extracted_preview_hide
                                    } else {
                                        R.string.hub_files_extracted_preview_show
                                    }
                                ),
                                color = glass.subtleText,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showExtractedPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = glass.subtleText,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = showExtractedPreview) {
                            val previewShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(previewShape)
                                    .background(glass.codeSurface)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = selectedFile.extractedText.take(1_600) +
                                        if (selectedFile.extractedText.length > 1_600) "\n…" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            }

            // Live Stream Output OR Persisted Room Summary
            val liveOutput = uiState.fileQaOutput
            val savedSummary = selectedFile.summary
            if (liveOutput.isNotBlank() || uiState.isFileAiStreaming) {
                item {
                    HubStreamingMarkdownCard(
                        title = uiState.fileQaModeLabel.ifBlank { selectedFile.fileName },
                        content = liveOutput,
                        isStreaming = uiState.isFileAiStreaming,
                        onCopyFull = { onCopyText(liveOutput) },
                        onCopyCode = onCopyText,
                        testTag = "files_ai_output_card"
                    )
                }
            } else if (!savedSummary.isNullOrBlank()) {
                item {
                    HubStreamingMarkdownCard(
                        title = "${stringResource(R.string.hub_files_saved_summary_label)} · ${selectedFile.fileName}",
                        content = savedSummary,
                        isStreaming = false,
                        onCopyFull = { onCopyText(savedSummary) },
                        onCopyCode = onCopyText,
                        testTag = "files_saved_summary_card"
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedFileListItemCard(
    file: SavedFileDocument,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        elevated = selected,
        accentBorder = selected,
        onClick = onSelect,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_file_card_${file.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (selected) {
                            Brush.linearGradient(listOf(primary, glass.accentCyan))
                        } else {
                            Brush.linearGradient(
                                listOf(primary.copy(alpha = 0.16f), primary.copy(alpha = 0.16f))
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (file.isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = if (selected) glass.userBubbleText else glass.accentCyan,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = file.fileName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatFileMetadata(file),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_saved_file_${file.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.cd_delete_saved_file),
                    tint = glass.subtleText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatFileMetadata(file: SavedFileDocument): String {
    val typeLabel = if (file.isPdf) "PDF" else "TXT"
    val pagesPart = if (file.isPdf && file.pageCount > 0) "${file.pageCount} pg · " else ""
    val sizeKb = (file.fileSizeBytes / 1024.0).coerceAtLeast(0.1)
    val sizeStr = if (sizeKb >= 1024.0) {
        String.format(Locale.US, "%.1f MB", sizeKb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f KB", sizeKb)
    }
    return "$typeLabel · $pagesPart${file.wordCount} words · $sizeStr"
}
