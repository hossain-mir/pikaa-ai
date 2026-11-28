package com.pikaa.ai.ui.image

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.pikaa.ai.data.vision.ImageMediaStoreHelper
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.GeneratedImageItem
import com.pikaa.ai.domain.model.ImageAspectRatio
import androidx.compose.ui.semantics.Role
import com.pikaa.ai.ui.chat.LiquidGlassImageViewerDialog
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.components.accessibleFocusRing
import com.pikaa.ai.ui.components.accessibleHeading
import com.pikaa.ai.ui.components.accessibleSelectable
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.launch

@Composable
fun ImageStudioScreen(
    viewModel: ImageStudioViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val savedGalleryMsg = stringResource(R.string.image_saved_to_gallery)
    val saveFailMsg = stringResource(R.string.image_save_failed)
    val shareFailMsg = stringResource(R.string.image_share_failed)

    var viewerItem by remember { mutableStateOf<GeneratedImageItem?>(null) }

    // Zero-permission Android Photo Picker for Image Editing
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = ImageVisionProcessor.uriToBase64Jpeg(context, uri)
                if (!base64.isNullOrBlank()) {
                    viewModel.setSourceImageBase64(base64)
                }
            }
        }
    }

    val stylePresets = remember {
        listOf(
            "Liquid Glass 3D",
            "Photorealistic",
            "Cyberpunk Neon",
            "Anime Studio",
            "Minimal Vector",
            "Cinematic"
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("image_studio_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
        ) {
            // Top Liquid Glass Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassCard(
                    shape = CircleShape,
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("image_studio_back_button")
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.image_studio_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.accessibleHeading()
                    )
                    Text(
                        text = stringResource(R.string.image_studio_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Mode Switcher: Text-to-Image vs Image Editing
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(glass.codeSurface)
                            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(18.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            ImageStudioMode.GENERATE to stringResource(R.string.image_studio_tab_generate),
                            ImageStudioMode.EDIT to stringResource(R.string.image_studio_tab_edit)
                        ).forEach { (mode, label) ->
                            val selected = uiState.mode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .accessibleSelectable(
                                        selected = selected,
                                        label = label,
                                        itemRole = Role.Tab
                                    )
                                    .accessibleFocusRing(RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) {
                                            Brush.horizontalGradient(listOf(primary, glass.accentCyan))
                                        } else {
                                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .clickable(role = Role.Tab) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setMode(mode)
                                    }
                                    .padding(vertical = 11.dp)
                                    .testTag("image_studio_mode_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.userBubbleText else glass.subtleText
                                )
                            }
                        }
                    }
                }

                // Edit Mode Source Image Picker Card
                if (uiState.mode == ImageStudioMode.EDIT) {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            accentBorder = true,
                            contentPadding = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.image_studio_source_photo_header),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!uiState.sourceImageBase64.isNullOrBlank()) {
                                        IconButton(
                                            onClick = { viewModel.setSourceImageBase64(null) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                tint = glass.subtleText
                                            )
                                        }
                                    }
                                }

                                val sourceB64 = uiState.sourceImageBase64
                                val sourceImageBitmap by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
                                    imageBase64 = sourceB64,
                                    maxDimension = 768
                                )
                                sourceImageBitmap?.let { decoded ->
                                    Image(
                                        bitmap = decoded,
                                        contentDescription = stringResource(R.string.cd_attached_image),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(16.dp))
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pickPhotoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("image_studio_pick_edit_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (sourceImageBitmap != null || !sourceB64.isNullOrBlank()) {
                                            stringResource(R.string.image_studio_change_photo)
                                        } else {
                                            stringResource(R.string.image_studio_pick_photo)
                                        },
                                        color = glass.accentCyan
                                    )
                                }
                            }
                        }
                    }
                }

                // Prompt Composer & Settings Card
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        contentPadding = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = uiState.prompt,
                                onValueChange = viewModel::onPromptChanged,
                                label = {
                                    Text(
                                        text = if (uiState.mode == ImageStudioMode.EDIT) {
                                            stringResource(R.string.image_studio_edit_prompt_label)
                                        } else {
                                            stringResource(R.string.image_studio_gen_prompt_label)
                                        }
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = if (uiState.mode == ImageStudioMode.EDIT) {
                                            stringResource(R.string.vision_image_edit_placeholder)
                                        } else {
                                            stringResource(R.string.vision_image_gen_placeholder)
                                        },
                                        color = glass.subtleText
                                    )
                                },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("image_studio_prompt_input")
                            )

                            // Style Preset Chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(stylePresets, key = { it }) { preset ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(glass.codeSurface)
                                            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(50))
                                            .clickable { viewModel.appendStylePreset(preset) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "+ $preset",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.accentCyan
                                        )
                                    }
                                }
                            }

                            // Aspect Ratio Selector (Text-to-Image)
                            if (uiState.mode == ImageStudioMode.GENERATE) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.image_studio_aspect_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.subtleText
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ImageAspectRatio.entries, key = { it.name }) { ratio ->
                                            val selected = uiState.selectedAspectRatio == ratio
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        if (selected) primary.copy(alpha = 0.28f) else glass.codeSurface
                                                    )
                                                    .border(
                                                        BorderStroke(
                                                            1.dp,
                                                            if (selected) glass.accentCyan else glass.glassBorderTopLeft
                                                        ),
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable { viewModel.selectAspectRatio(ratio) }
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = ratio.displayLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) glass.accentCyan else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Prompt Enhancement Switch
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(glass.codeSurface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoFixHigh,
                                        contentDescription = null,
                                        tint = glass.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.image_studio_enhance_title),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.image_studio_enhance_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glass.subtleText
                                        )
                                    }
                                }
                                Switch(
                                    checked = uiState.enhancePromptEnabled,
                                    onCheckedChange = viewModel::toggleEnhancePrompt,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = primary
                                    ),
                                    modifier = Modifier.testTag("image_studio_enhance_switch")
                                )
                            }

                            // Generate / Edit CTA + Stop Button while generating
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.submitGeneration()
                                    },
                                    enabled = !uiState.isGenerating && uiState.prompt.isNotBlank() &&
                                        (uiState.mode == ImageStudioMode.GENERATE || !uiState.sourceImageBase64.isNullOrBlank()),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(vertical = 14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primary,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("image_studio_generate_button")
                                ) {
                                    if (uiState.isGenerating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(stringResource(R.string.image_studio_generating_status))
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (uiState.mode == ImageStudioMode.EDIT) {
                                                stringResource(R.string.vision_image_edit_submit)
                                            } else {
                                                stringResource(R.string.vision_image_gen_submit)
                                            }
                                        )
                                    }
                                }

                                if (uiState.isGenerating) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.cancelGeneration()
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("image_studio_stop_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_stop_generation),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.chat_action_stop),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Error Banner
                item {
                    AnimatedVisibility(visible = uiState.errorMessage != null) {
                        uiState.errorMessage?.let { err ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .border(
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.48f)),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::dismissError) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = glass.subtleText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Generated / Edited Result Preview Card
                uiState.latestResult?.let { result ->
                    item {
                        GeneratedImageResultCard(
                            item = result,
                            onOpenFullscreen = { viewerItem = result },
                            onSaveToGallery = {
                                scope.launch {
                                    val res = ImageMediaStoreHelper.saveBase64ImageToGallery(
                                        context = context,
                                        imageBase64 = result.imageBase64
                                    )
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        if (res.isSuccess) savedGalleryMsg else saveFailMsg
                                    )
                                }
                            },
                            onShare = {
                                scope.launch {
                                    val res = ImageMediaStoreHelper.shareBase64Image(
                                        context = context,
                                        imageBase64 = result.imageBase64,
                                        caption = result.caption
                                    )
                                    if (res.isFailure) {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(shareFailMsg)
                                    }
                                }
                            },
                            onUseForEdit = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.useGeneratedImageForEdit(result)
                            }
                        )
                    }
                }

                // Session Creations Strip
                if (uiState.recentResults.size > 1) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.image_studio_recent_header),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(uiState.recentResults, key = { it.id }) { item ->
                                    val thumbBitmap by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
                                        imageBase64 = item.imageBase64,
                                        maxDimension = 256
                                    )
                                    val resolvedThumb = thumbBitmap
                                    if (resolvedThumb != null) {
                                        val selected = uiState.latestResult?.id == item.id
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(
                                                    BorderStroke(
                                                        if (selected) 2.dp else 1.dp,
                                                        if (selected) glass.accentCyan else glass.glassBorderTopLeft
                                                    ),
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .clickable { viewModel.selectHistoryItem(item) }
                                        ) {
                                            Image(
                                                bitmap = resolvedThumb,
                                                contentDescription = item.originalPrompt,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    viewerItem?.let { item ->
        LiquidGlassImageViewerDialog(
            imageBase64 = item.imageBase64,
            title = item.providerLabel,
            subtitle = item.enhancedPrompt ?: item.originalPrompt,
            onDismiss = { viewerItem = null }
        )
    }
}

@Composable
private fun GeneratedImageResultCard(
    item: GeneratedImageItem,
    onOpenFullscreen: () -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onUseForEdit: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val decodedImage by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
        imageBase64 = item.imageBase64,
        maxDimension = 1024
    )

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        accentBorder = true,
        contentPadding = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("image_studio_result_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = item.providerLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.badgePendingBg)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (item.isEdit) "EDITED" else item.aspectRatio.apiValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                }
            }

            val resultImg = decodedImage
            if (resultImg != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 380.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.codeSurface)
                        .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenFullscreen)
                ) {
                    Image(
                        bitmap = resultImg,
                        contentDescription = item.originalPrompt,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = stringResource(R.string.image_viewer_title),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!item.enhancedPrompt.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(glass.codeSurface)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.image_studio_enhanced_prompt_badge).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentCyan
                    )
                    Text(
                        text = item.enhancedPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveToGallery,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("image_studio_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.image_action_save_short))
                }

                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("image_studio_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.image_action_share), color = glass.accentCyan)
                }

                OutlinedButton(
                    onClick = onUseForEdit,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, glass.glassBorderTopLeft),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("image_studio_edit_output_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoFixHigh,
                        contentDescription = stringResource(R.string.image_studio_tab_edit),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
