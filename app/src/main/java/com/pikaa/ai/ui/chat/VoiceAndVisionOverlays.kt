package com.pikaa.ai.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.pikaa.ai.data.vision.ImageVisionProcessor
import com.pikaa.ai.domain.model.StreamingSpeechProgress
import com.pikaa.ai.domain.model.SystemTtsVoiceOption
import com.pikaa.ai.domain.model.TtsVoicePreset
import com.pikaa.ai.domain.model.VadCapabilityStatus
import com.pikaa.ai.domain.model.VisionTaskPreset
import com.pikaa.ai.domain.model.VoiceAssistantPhase
import com.pikaa.ai.domain.model.VoiceInputLanguage
import com.pikaa.ai.ui.components.LiquidGlassCard
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import com.pikaa.ai.ui.theme.PikaaAccent
import com.pikaa.ai.ui.theme.PikaaBackgroundDark
import com.pikaa.ai.ui.theme.PikaaPrimary
import com.pikaa.ai.ui.theme.PikaaSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen dark Liquid Glass Hands-free Voice Conversation overlay with:
 * - Animated glowing orb & multi-bar acoustic waveform
 * - Multilingual language chips & installed system TTS voice picker
 * - Incremental streaming playback indicator
 * - Pause, Resume, Skip, Replay, live Speed control & tap/VAD barge-in interruption
 */
@Composable
fun HandsFreeVoiceConversationOverlay(
    phase: VoiceAssistantPhase,
    selectedLanguage: VoiceInputLanguage,
    selectedVoicePreset: TtsVoicePreset = TtsVoicePreset.NATURAL_DEFAULT,
    selectedSystemVoiceName: String = "",
    availableVoicesForLanguage: List<SystemTtsVoiceOption> = emptyList(),
    speechRate: Float = 1.0f,
    continuousConversation: Boolean = true,
    streamingPlaybackEnabled: Boolean = true,
    vadBargeInEnabled: Boolean = true,
    vadStatus: VadCapabilityStatus = VadCapabilityStatus(),
    speechProgress: StreamingSpeechProgress = StreamingSpeechProgress(),
    hasReplayableAudio: Boolean = false,
    audioLevel: Float,
    partialTranscript: String,
    latestAssistantText: String,
    errorMessage: String?,
    onSelectLanguage: (VoiceInputLanguage) -> Unit,
    onSelectVoicePreset: (TtsVoicePreset) -> Unit = {},
    onSelectSystemVoiceName: (String) -> Unit = {},
    onPreviewVoice: (VoiceInputLanguage, TtsVoicePreset, String) -> Unit = { _, _, _ -> },
    onChangeSpeechRate: (Float) -> Unit = {},
    onToggleContinuousConversation: (Boolean) -> Unit = {},
    onToggleStreamingPlayback: (Boolean) -> Unit = {},
    onToggleVadBargeIn: (Boolean) -> Unit = {},
    onOrbTapped: () -> Unit,
    onPauseSpeaking: () -> Unit = {},
    onResumeSpeaking: () -> Unit = {},
    onSkipChunk: () -> Unit = {},
    onReplayLast: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val reducedMotion = com.pikaa.ai.ui.components.LocalAccessibilityConfig.current.effectiveReducedMotion
    var showVoicePickerDialog by remember { mutableStateOf(false) }

    val breathingScale: Float
    val rotationAngle: Float
    val wavePhase: Float
    if (reducedMotion) {
        breathingScale = 1f
        rotationAngle = 0f
        wavePhase = 0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "voice_orb_transition")
        breathingScale = infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (phase) {
                        VoiceAssistantPhase.SPEAKING -> 680
                        VoiceAssistantPhase.THINKING -> 920
                        VoiceAssistantPhase.LISTENING -> 820
                        else -> 1600
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_breathing"
        ).value

        rotationAngle = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_rotation"
        ).value

        wavePhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveform_phase"
        ).value
    }

    val activeVoiceSummary = remember(
        selectedSystemVoiceName,
        availableVoicesForLanguage,
        selectedVoicePreset
    ) {
        availableVoicesForLanguage
            .firstOrNull { it.voiceName == selectedSystemVoiceName }
            ?.displayLabel
            ?: selectedVoicePreset.displayName
    }

    val isVadBargeInLive = vadStatus.hardwareAecAvailable && vadBargeInEnabled
    val speedOptions = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        PikaaBackgroundDark.copy(alpha = 0.96f),
                        Color(0xFF101528).copy(alpha = 0.98f),
                        PikaaBackgroundDark.copy(alpha = 0.97f)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("hands_free_voice_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Title + Engine Badge + Voice Picker + Close button
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = PikaaAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.voice_overlay_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isVadBargeInLive) {
                                        PikaaAccent.copy(alpha = 0.16f)
                                    } else {
                                        Color(0xFF1E293B).copy(alpha = 0.72f)
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        0.75.dp,
                                        if (isVadBargeInLive) PikaaAccent.copy(alpha = 0.55f) else glass.divider
                                    ),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isVadBargeInLive) {
                                    stringResource(R.string.voice_engine_vad_aec)
                                } else {
                                    stringResource(R.string.voice_engine_stt_fallback)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isVadBargeInLive) PikaaAccent else Color(0xFFCBD5E1)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = { showVoicePickerDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_overlay_picker_button")
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.RecordVoiceOver,
                                    contentDescription = stringResource(R.string.cd_voice_picker),
                                    tint = PikaaAccent
                                )
                            }
                        }

                        LiquidGlassCard(
                            shape = CircleShape,
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("voice_overlay_close_button")
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Multilingual language pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoiceInputLanguage.entries.forEach { lang ->
                        val isSelected = lang == selectedLanguage
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) {
                                        PikaaPrimary.copy(alpha = 0.28f)
                                    } else {
                                        Color(0xFF151A2B).copy(alpha = 0.75f)
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (isSelected) PikaaAccent else glass.divider
                                    ),
                                    RoundedCornerShape(50)
                                )
                                .clickable { onSelectLanguage(lang) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("voice_lang_chip_${lang.name.lowercase()}")
                        ) {
                            Text(
                                text = "${lang.displayName} · ${lang.nativeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) PikaaAccent else Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                // Selected TTS Voice pill (opens Multilingual Voice & Engine Picker)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF151A2B).copy(alpha = 0.8f))
                        .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(50))
                        .clickable { showVoicePickerDialog = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("voice_active_profile_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RecordVoiceOver,
                        contentDescription = null,
                        tint = PikaaAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "$activeVoiceSummary · ${String.format(Locale.US, "%.2gx", speechRate)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Center: Animated Glowing Liquid Glass Voice Orb + Live Waveform + Phase Label
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(216.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOrbTapped)
                        .testTag("voice_glowing_orb"),
                    contentAlignment = Alignment.Center
                ) {
                    val dynamicBoost = when (phase) {
                        VoiceAssistantPhase.LISTENING -> 1f + (audioLevel * 0.38f)
                        VoiceAssistantPhase.SPEAKING -> breathingScale * 1.06f
                        VoiceAssistantPhase.THINKING -> breathingScale
                        VoiceAssistantPhase.PAUSED -> 0.94f
                        else -> breathingScale * 0.94f
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val baseRadius = size.minDimension * 0.30f * dynamicBoost

                        // Outer ambient aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    PikaaAccent.copy(alpha = 0.32f),
                                    PikaaPrimary.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = baseRadius * 1.85f
                            ),
                            radius = baseRadius * 1.85f,
                            center = center
                        )

                        // Orbiting energy ring
                        val angleRad = Math.toRadians(rotationAngle.toDouble())
                        val orbitOffset = Offset(
                            x = center.x + (cos(angleRad) * baseRadius * 0.22f).toFloat(),
                            y = center.y + (sin(angleRad) * baseRadius * 0.22f).toFloat()
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    PikaaSecondary.copy(alpha = 0.45f),
                                    PikaaPrimary.copy(alpha = 0.20f),
                                    Color.Transparent
                                ),
                                center = orbitOffset,
                                radius = baseRadius * 1.35f
                            ),
                            radius = baseRadius * 1.35f,
                            center = orbitOffset
                        )

                        // Core Liquid Glass sphere
                        drawCircle(
                            brush = Brush.linearGradient(
                                colors = when (phase) {
                                    VoiceAssistantPhase.SPEAKING -> listOf(PikaaAccent, PikaaPrimary, PikaaSecondary)
                                    VoiceAssistantPhase.LISTENING -> listOf(PikaaPrimary, PikaaAccent)
                                    VoiceAssistantPhase.THINKING -> listOf(PikaaSecondary, PikaaPrimary)
                                    VoiceAssistantPhase.PAUSED -> listOf(Color(0xFF475569), PikaaPrimary.copy(alpha = 0.65f))
                                    VoiceAssistantPhase.ERROR -> listOf(Color(0xFFEF4444), PikaaPrimary)
                                    VoiceAssistantPhase.IDLE -> listOf(Color(0xFF1E2642), PikaaPrimary.copy(alpha = 0.75f))
                                },
                                start = Offset(center.x - baseRadius, center.y - baseRadius),
                                end = Offset(center.x + baseRadius, center.y + baseRadius)
                            ),
                            radius = baseRadius,
                            center = center
                        )

                        // Specular glass rim
                        drawCircle(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    PikaaAccent.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            ),
                            radius = baseRadius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }

                    Icon(
                        imageVector = when (phase) {
                            VoiceAssistantPhase.LISTENING -> Icons.Rounded.GraphicEq
                            VoiceAssistantPhase.SPEAKING -> Icons.Rounded.VolumeUp
                            VoiceAssistantPhase.THINKING -> Icons.Outlined.AutoAwesome
                            VoiceAssistantPhase.PAUSED -> Icons.Rounded.Pause
                            VoiceAssistantPhase.ERROR -> Icons.Rounded.MicOff
                            VoiceAssistantPhase.IDLE -> Icons.Rounded.Mic
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }

                // Multi-bar responsive Live Acoustic Waveform
                VoiceAcousticWaveform(
                    phase = phase,
                    audioLevel = audioLevel,
                    wavePhase = wavePhase
                )

                // Status headline & contextual hint
                AnimatedContent(targetState = phase, label = "voice_phase_label") { currentPhase ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val statusTitle = when (currentPhase) {
                            VoiceAssistantPhase.LISTENING -> stringResource(R.string.voice_status_listening)
                            VoiceAssistantPhase.THINKING -> stringResource(R.string.voice_status_thinking)
                            VoiceAssistantPhase.SPEAKING -> stringResource(R.string.voice_status_speaking)
                            VoiceAssistantPhase.PAUSED -> stringResource(R.string.voice_status_paused)
                            VoiceAssistantPhase.ERROR -> errorMessage ?: stringResource(R.string.voice_status_idle)
                            VoiceAssistantPhase.IDLE -> stringResource(R.string.voice_status_idle)
                        }
                        val statusHint = when (currentPhase) {
                            VoiceAssistantPhase.SPEAKING -> if (isVadBargeInLive) {
                                stringResource(R.string.voice_hint_interrupt_barge_in)
                            } else {
                                stringResource(R.string.voice_hint_interrupt)
                            }
                            VoiceAssistantPhase.LISTENING -> stringResource(R.string.voice_hint_listening)
                            VoiceAssistantPhase.THINKING -> stringResource(R.string.voice_hint_thinking)
                            VoiceAssistantPhase.PAUSED -> stringResource(R.string.voice_hint_paused)
                            else -> stringResource(R.string.voice_hint_idle)
                        }
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = statusHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = PikaaAccent,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom Glass Transcript, Speaking Controls & Conversation Mode Card
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                accentBorder = phase == VoiceAssistantPhase.LISTENING || phase == VoiceAssistantPhase.SPEAKING,
                contentPadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (speechProgress.totalQueuedChunks > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PikaaAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.voice_streaming_badge,
                                    (speechProgress.currentChunkIndex + 1).coerceAtMost(speechProgress.totalQueuedChunks),
                                    speechProgress.totalQueuedChunks
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = PikaaAccent
                            )
                        }
                    }

                    val displayTranscript = when {
                        partialTranscript.isNotBlank() -> "“$partialTranscript”"
                        speechProgress.activeSpokenSentence.isNotBlank() &&
                            (phase == VoiceAssistantPhase.SPEAKING || phase == VoiceAssistantPhase.PAUSED) ->
                            speechProgress.activeSpokenSentence
                        latestAssistantText.isNotBlank() -> latestAssistantText
                        else -> stringResource(R.string.voice_transcript_placeholder)
                    }

                    Text(
                        text = displayTranscript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFF8FAFC),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    // Speaking Controls Row (Pause/Resume, Skip, Replay, Speed, Primary Interrupt/Speak)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Speed cycler pill
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1E293B).copy(alpha = 0.85f))
                                .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(50))
                                .clickable {
                                    val nextIdx = (speedOptions.indexOfFirst { abs(it - speechRate) < 0.08f } + 1) % speedOptions.size
                                    onChangeSpeechRate(speedOptions[nextIdx])
                                }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("voice_overlay_speed_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = PikaaAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2gx", speechRate)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }

                        if (phase == VoiceAssistantPhase.SPEAKING) {
                            IconButton(
                                onClick = onPauseSpeaking,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E293B).copy(alpha = 0.85f))
                                    .testTag("voice_overlay_pause_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = stringResource(R.string.cd_voice_pause),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = onSkipChunk,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E293B).copy(alpha = 0.85f))
                                    .testTag("voice_overlay_skip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.cd_voice_skip),
                                    tint = Color.White
                                )
                            }
                        } else if (phase == VoiceAssistantPhase.PAUSED) {
                            IconButton(
                                onClick = onResumeSpeaking,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(PikaaAccent.copy(alpha = 0.25f))
                                    .testTag("voice_overlay_resume_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_voice_resume),
                                    tint = PikaaAccent
                                )
                            }
                        } else if (hasReplayableAudio && phase != VoiceAssistantPhase.THINKING && phase != VoiceAssistantPhase.LISTENING) {
                            IconButton(
                                onClick = onReplayLast,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color(0xFF1E293B).copy(alpha = 0.85f))
                                    .testTag("voice_overlay_replay_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = stringResource(R.string.cd_voice_replay),
                                    tint = PikaaAccent
                                )
                            }
                        }

                        Button(
                            onClick = onOrbTapped,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when (phase) {
                                    VoiceAssistantPhase.SPEAKING -> MaterialTheme.colorScheme.error
                                    VoiceAssistantPhase.LISTENING -> PikaaAccent
                                    else -> PikaaPrimary
                                },
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_overlay_primary_action")
                        ) {
                            Icon(
                                imageVector = when (phase) {
                                    VoiceAssistantPhase.SPEAKING -> Icons.Rounded.VolumeOff
                                    VoiceAssistantPhase.LISTENING -> Icons.Rounded.Stop
                                    else -> Icons.Rounded.Mic
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (phase) {
                                    VoiceAssistantPhase.SPEAKING -> stringResource(R.string.voice_action_interrupt)
                                    VoiceAssistantPhase.LISTENING -> stringResource(R.string.voice_action_done_speaking)
                                    VoiceAssistantPhase.THINKING -> stringResource(R.string.chat_action_stop)
                                    else -> stringResource(R.string.voice_action_tap_to_talk)
                                },
                                maxLines = 1
                            )
                        }
                    }

                    // Natural conversation behavior toggles
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        VoiceQuickToggleChip(
                            label = stringResource(R.string.voice_toggle_auto_continue),
                            selected = continuousConversation,
                            onClick = { onToggleContinuousConversation(!continuousConversation) },
                            tag = "voice_toggle_auto_continue"
                        )
                        VoiceQuickToggleChip(
                            label = stringResource(R.string.voice_toggle_streaming_tts),
                            selected = streamingPlaybackEnabled,
                            onClick = { onToggleStreamingPlayback(!streamingPlaybackEnabled) },
                            tag = "voice_toggle_streaming_tts"
                        )
                        VoiceQuickToggleChip(
                            label = stringResource(R.string.voice_toggle_barge_in),
                            selected = vadBargeInEnabled && vadStatus.hardwareAecAvailable,
                            enabled = vadStatus.hardwareAecAvailable,
                            onClick = { onToggleVadBargeIn(!vadBargeInEnabled) },
                            tag = "voice_toggle_barge_in"
                        )
                    }

                    if (!vadStatus.hardwareAecAvailable) {
                        Text(
                            text = stringResource(R.string.voice_barge_in_unavailable_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    if (showVoicePickerDialog) {
        MultilingualVoicePickerDialog(
            selectedLanguage = selectedLanguage,
            selectedVoicePreset = selectedVoicePreset,
            selectedSystemVoiceName = selectedSystemVoiceName,
            availableVoices = availableVoicesForLanguage,
            onSelectPreset = onSelectVoicePreset,
            onSelectSystemVoice = onSelectSystemVoiceName,
            onPreviewVoice = { preset, sysVoice ->
                onPreviewVoice(selectedLanguage, preset, sysVoice)
            },
            onDismiss = { showVoicePickerDialog = false }
        )
    }
}

@Composable
private fun VoiceAcousticWaveform(
    phase: VoiceAssistantPhase,
    audioLevel: Float,
    wavePhase: Float
) {
    val barCount = 13
    Row(
        modifier = Modifier.height(34.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val centerFactor = 1f - (abs(i - (barCount / 2)) / 7f)
            val targetFraction = when (phase) {
                VoiceAssistantPhase.LISTENING -> {
                    val ripple = (sin(wavePhase + i * 0.65f) + 1f) * 0.12f
                    (0.18f + (audioLevel * 0.85f * centerFactor) + ripple).coerceIn(0.15f, 1f)
                }
                VoiceAssistantPhase.SPEAKING -> {
                    val pulse = (sin(wavePhase * 1.6f + i * 0.72f) + 1f) * 0.5f
                    (0.24f + pulse * 0.68f * centerFactor).coerceIn(0.2f, 1f)
                }
                VoiceAssistantPhase.THINKING -> {
                    val wave = (sin(wavePhase + i * 0.5f) + 1f) * 0.5f
                    (0.18f + wave * 0.34f).coerceIn(0.16f, 0.65f)
                }
                else -> 0.14f + (centerFactor * 0.08f)
            }
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = tween(durationMillis = 120),
                label = "wave_bar_$i"
            )
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((32f * animatedFraction).dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        when (phase) {
                            VoiceAssistantPhase.SPEAKING -> PikaaAccent
                            VoiceAssistantPhase.LISTENING -> PikaaPrimary
                            VoiceAssistantPhase.THINKING -> PikaaSecondary
                            else -> Color(0xFF475569)
                        }
                    )
            )
        }
    }
}

@Composable
private fun VoiceQuickToggleChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    tag: String
) {
    val glass = LocalPikaaGlass.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    !enabled -> Color(0xFF0F172A).copy(alpha = 0.55f)
                    selected -> PikaaAccent.copy(alpha = 0.22f)
                    else -> Color(0xFF1E293B).copy(alpha = 0.72f)
                }
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected && enabled) PikaaAccent else glass.divider
                ),
                RoundedCornerShape(50)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                !enabled -> Color(0xFF64748B)
                selected -> PikaaAccent
                else -> Color(0xFFCBD5E1)
            }
        )
    }
}

@Composable
fun MultilingualVoicePickerDialog(
    selectedLanguage: VoiceInputLanguage,
    selectedVoicePreset: TtsVoicePreset,
    selectedSystemVoiceName: String,
    availableVoices: List<SystemTtsVoiceOption>,
    onSelectPreset: (TtsVoicePreset) -> Unit,
    onSelectSystemVoice: (String) -> Unit,
    onPreviewVoice: (TtsVoicePreset, String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPikaaGlass.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.voice_picker_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${selectedLanguage.displayName} (${selectedLanguage.nativeLabel}) · ${selectedLanguage.localeTag}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.accentCyan
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.voice_picker_presets_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                TtsVoicePreset.entries.forEach { preset ->
                    val isSelected = selectedSystemVoiceName.isBlank() && preset == selectedVoicePreset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectSystemVoice("")
                                onSelectPreset(preset)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("voice_picker_preset_${preset.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                onSelectSystemVoice("")
                                onSelectPreset(preset)
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.subtleText
                            )
                        }
                    }
                }

                HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = stringResource(R.string.voice_picker_system_voices_header, availableVoices.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentCyan
                )
                if (availableVoices.isEmpty()) {
                    Text(
                        text = stringResource(R.string.voice_picker_no_system_voices, selectedLanguage.displayName),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                } else {
                    availableVoices.take(16).forEach { voice ->
                        val isSelected = selectedSystemVoiceName == voice.voiceName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectSystemVoice(voice.voiceName) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectSystemVoice(voice.voiceName) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.displayLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = voice.localeTag,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.subtleText
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onPreviewVoice(selectedVoicePreset, selectedSystemVoiceName) },
                modifier = Modifier.testTag("voice_picker_preview_button")
            ) {
                Text(stringResource(R.string.voice_preview_action))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

/**
 * Preview strip shown above the chat composer when an image is attached via Photo Picker or Camera.
 * Includes quick actions for Vision analysis, on-device ML Kit OCR, and AI Image Editing.
 */
@Composable
fun AttachedImagePreviewBar(
    imageBase64: String,
    isExtractingOcr: Boolean,
    onRemove: () -> Unit,
    onExtractOcr: () -> Unit,
    onApplyVisionPreset: (VisionTaskPreset) -> Unit,
    onOpenImageEditStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val decodedImageBitmap by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
        imageBase64 = imageBase64,
        maxDimension = 256
    )

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        accentBorder = true,
        contentPadding = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_attached_image_bar")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(glass.glassStrongFillBottom)
                        .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.5f)), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val previewImg = decodedImageBitmap
                    if (previewImg != null) {
                        Image(
                            bitmap = previewImg,
                            contentDescription = stringResource(R.string.cd_attached_image),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = glass.accentCyan
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vision_attached_ready_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.vision_attached_ready_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_remove_attached_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_image),
                        tint = glass.subtleText
                    )
                }
            }

            // Quick Vision & On-Device ML Kit OCR Action Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // On-device Google ML Kit OCR chip
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.accentCyan.copy(alpha = 0.18f))
                        .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.6f)), RoundedCornerShape(50))
                        .clickable(enabled = !isExtractingOcr, onClick = onExtractOcr)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("vision_ocr_extract_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isExtractingOcr) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = glass.accentCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.vision_action_extract_ocr),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                VisionTaskPreset.entries.forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(glass.glassFillBottom)
                            .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(50))
                            .clickable { onApplyVisionPreset(preset) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("vision_preset_chip_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PikaaPrimary.copy(alpha = 0.18f))
                        .border(BorderStroke(1.dp, PikaaPrimary.copy(alpha = 0.55f)), RoundedCornerShape(50))
                        .clickable(onClick = onOpenImageEditStudio)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("vision_edit_image_chip")
                ) {
                    Text(
                        text = stringResource(R.string.vision_action_remix_image),
                        style = MaterialTheme.typography.labelMedium,
                        color = PikaaSecondary
                    )
                }
            }
        }
    }
}

/**
 * Renders a Base64-encoded image inside a User or Assistant chat bubble with tap-to-zoom dialog.
 */
@Composable
fun Base64MessageImageCard(
    imageBase64: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val imageBitmap by com.pikaa.ai.ui.components.rememberDecodedImageBitmap(
        imageBase64 = imageBase64,
        maxDimension = 960
    )
    var showFullscreen by remember { mutableStateOf(false) }

    val resolvedBitmap = imageBitmap
    if (resolvedBitmap != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 260.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(glass.glassStrongFillBottom)
                .border(BorderStroke(1.dp, glass.glassBorderTopLeft), RoundedCornerShape(16.dp))
                .clickable { showFullscreen = true }
                .testTag("message_attached_image")
        ) {
            Image(
                bitmap = resolvedBitmap,
                contentDescription = stringResource(R.string.cd_attached_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showFullscreen) {
            LiquidGlassImageViewerDialog(
                imageBase64 = imageBase64,
                onDismiss = { showFullscreen = false }
            )
        }
    }
}

/**
 * Bottom sheet content for the Vision & Image Studio menu:
 * - Upload from Photo Picker
 * - Capture with Camera
 * - AI Image Generation / Editing prompt UI hook
 */
@Composable
fun VisionAndImageStudioSheetContent(
    hasAttachedImage: Boolean,
    onPickPhoto: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onSubmitImageGeneration: (prompt: String, editAttached: Boolean) -> Unit,
    onOpenFullImageStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    var promptInput by remember { mutableStateOf("") }
    var editAttachedMode by remember(hasAttachedImage) { mutableStateOf(hasAttachedImage) }
    val styleChips = remember {
        listOf(
            "Liquid Glass 3D",
            "Photorealistic",
            "Cyberpunk Neon",
            "Minimal Vector Art",
            "Cinematic Studio"
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
            .testTag("vision_image_studio_sheet"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.vision_studio_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.vision_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.subtleText
                )
            }
        }

        // Photo Picker & Camera Capture Action Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                accentBorder = true,
                onClick = onPickPhoto,
                contentPadding = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("vision_pick_photo_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = glass.accentCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(R.string.vision_pick_photo_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.vision_pick_photo_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }

            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                accentBorder = true,
                onClick = onTakeCameraPhoto,
                contentPadding = 14.dp,
                modifier = Modifier
                    .weight(1f)
                    .testTag("vision_take_camera_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = PikaaSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(R.string.vision_camera_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.vision_camera_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.subtleText
                    )
                }
            }
        }

        // AI Image Generation / Editing Prompt Hook
        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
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
                        text = stringResource(
                            if (editAttachedMode && hasAttachedImage) {
                                R.string.vision_image_edit_header
                            } else {
                                R.string.vision_image_gen_header
                            }
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (hasAttachedImage) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(false to "Generate", true to "Edit Photo").forEach { (isEdit, label) ->
                                val selected = editAttachedMode == isEdit
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (selected) glass.accentCyan.copy(alpha = 0.22f) else glass.glassFillBottom
                                        )
                                        .clickable { editAttachedMode = isEdit }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) glass.accentCyan else glass.subtleText
                                    )
                                }
                            }
                        }
                    }
                }

                // Style chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    styleChips.forEach { style ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(glass.glassFillBottom)
                                .border(BorderStroke(1.dp, glass.divider), RoundedCornerShape(50))
                                .clickable {
                                    promptInput = if (promptInput.isBlank()) {
                                        "$style style: "
                                    } else {
                                        "${promptInput.trimEnd()}, $style style"
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "+ $style",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentCyan
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(
                                if (editAttachedMode && hasAttachedImage) {
                                    R.string.vision_image_edit_placeholder
                                } else {
                                    R.string.vision_image_gen_placeholder
                                }
                            ),
                            color = glass.subtleText
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_image_gen_prompt_input")
                )

                Button(
                    onClick = {
                        onSubmitImageGeneration(promptInput.trim(), editAttachedMode && hasAttachedImage)
                    },
                    enabled = promptInput.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("vision_image_gen_submit_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (editAttachedMode && hasAttachedImage) {
                                R.string.vision_image_edit_submit
                            } else {
                                R.string.vision_image_gen_submit
                            }
                        )
                    )
                }

                if (onOpenFullImageStudio != null) {
                    OutlinedButton(
                        onClick = onOpenFullImageStudio,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("vision_open_full_image_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = glass.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.image_studio_open_full_action),
                            color = glass.accentCyan
                        )
                    }
                }
            }
        }
    }
}
