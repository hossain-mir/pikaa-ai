package com.example.plugin.views

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.imagegen.GeneratedImageItem
import com.example.imagegen.ImageGeneratorEngine
import com.example.imagegen.ImageStylePresets
import com.example.ui.theme.PikaaBorderDark
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaListeningPulse
import com.example.ui.theme.PikaaOnlineGreen
import com.example.ui.theme.PikaaSurfaceDark
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.glowHalo
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule
import com.example.ui.theme.waterGlassButton
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageGeneratorPluginView(
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val engine = remember { ImageGeneratorEngine(context) }

    var promptInput by remember { mutableStateOf("A magnificent futuristic glass water palace floating on bioluminescent clouds at sunset") }
    var selectedStyle by remember { mutableStateOf("photorealistic") }
    var selectedRatio by remember { mutableStateOf("1:1") }
    var isGenerating by remember { mutableStateOf(false) }
    var currentResult by remember { mutableStateOf<GeneratedImageItem?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val quickInspirations = listOf(
        "Futuristic cybernetic cyber female with glowing cyan neon tiara",
        "A cute robotic cat playing in autumn leaves, 3D animated",
        "Majestic golden galaxy nebula swirling inside a crystal drop",
        "Cozy rainy cafe street in Tokyo at midnight, neon reflections",
        "Ancient temple floating in waterfalls, lush green vegetation"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Plugin Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.2.dp,
                    tintColor = Color(0xFFE040FB),
                    includeDropSheen = true
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFFE040FB), Color(0xFF00E5FF))))
                        .padding(1.dp)
                        .clip(CircleShape)
                        .background(PikaaSurfaceDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "HANIYA AI Studio",
                        tint = Color(0xFFE040FB),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "HANIYA AI Image Studio",
                            color = PikaaTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .waterDropCapsule(accentColor = Color(0xFFE040FB))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Flux & SD",
                                color = Color(0xFFE040FB),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "Turn natural language thoughts into photorealistic & artistic imagery",
                        color = PikaaTextDim,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Prompt Input Field
        Column {
            Text(
                text = "IMAGE PROMPT",
                color = PikaaCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_prompt_input"),
                placeholder = {
                    Text(
                        text = "Describe anything: objects, scenes, lighting, mood...",
                        color = PikaaTextDim,
                        fontSize = 13.sp
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = PikaaTextPrimary,
                    unfocusedTextColor = PikaaTextPrimary,
                    focusedBorderColor = PikaaCyan,
                    unfocusedBorderColor = PikaaBorderDark,
                    focusedContainerColor = Color(0x330B1322),
                    unfocusedContainerColor = Color(0x220B1322),
                    cursorColor = PikaaCyan
                )
            )
        }

        // Quick Inspiration Prompts
        Column {
            Text(
                text = "CREATIVE INSPIRATIONS",
                color = PikaaTextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickInspirations) { ins ->
                    Box(
                        modifier = Modifier
                            .waterDropCapsule(accentColor = PikaaCyan.copy(alpha = 0.5f), isGlowing = false)
                            .clickable { promptInput = ins }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = ins.take(30) + "...",
                            color = PikaaTextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Style Selector
        Column {
            Text(
                text = "ARTISTIC STYLE",
                color = PikaaCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ImageStylePresets.PRESETS) { preset ->
                    val isSelected = preset.id == selectedStyle
                    Box(
                        modifier = Modifier
                            .waterGlassButton(
                                shape = RoundedCornerShape(12.dp),
                                accentColor = if (isSelected) Color(0xFFE040FB) else PikaaCyan,
                                isSelected = isSelected
                            )
                            .clickable { selectedStyle = preset.id }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = preset.iconEmoji, fontSize = 13.sp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = preset.label,
                                color = if (isSelected) Color(0xFFE040FB) else PikaaTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Aspect Ratio Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ASPECT RATIO",
                color = PikaaCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("1:1" to "Square", "16:9" to "Landscape", "9:16" to "Portrait").forEach { (ratio, label) ->
                    val isSelected = selectedRatio == ratio
                    Box(
                        modifier = Modifier
                            .waterGlassButton(
                                shape = RoundedCornerShape(10.dp),
                                accentColor = PikaaCyan,
                                isSelected = isSelected
                            )
                            .clickable { selectedRatio = ratio }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$ratio ($label)",
                            color = if (isSelected) PikaaCyan else PikaaTextDim,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Generate Action Button
        Button(
            onClick = {
                if (promptInput.isNotBlank() && !isGenerating) {
                    isGenerating = true
                    errorMessage = null
                    coroutineScope.launch {
                        val result = engine.generateImage(promptInput, selectedStyle, selectedRatio)
                        isGenerating = false
                        if (result.isSuccess) {
                            currentResult = result.getOrNull()
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Generation failed"
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("generate_image_button"),
            shape = RoundedCornerShape(14.dp),
            enabled = !isGenerating && promptInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = com.example.ui.theme.VdpaiRoyalBlue,
                contentColor = Color.White,
                disabledContainerColor = com.example.ui.theme.VdpaiRoyalBlue.copy(alpha = 0.4f),
                disabledContentColor = Color.White.copy(alpha = 0.85f)
            )
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "VDPAI is generating...",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate Artwork with VDPAI",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Error message if any
        if (errorMessage != null) {
            Text(
                text = "⚠️ $errorMessage",
                color = PikaaListeningPulse,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Result Showcase Card
        currentResult?.let { res ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(18.dp),
                        borderWidth = 1.2.dp,
                        tintColor = Color(0xFF00E5FF),
                        includeDropSheen = true
                    )
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = PikaaOnlineGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Generated Masterpiece",
                                color = PikaaOnlineGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Seed: ${res.seed}",
                            color = PikaaTextDim,
                            fontSize = 10.sp
                        )
                    }

                    // Display Generated Image using Coil AsyncImage
                    val imageSource = res.localUri ?: res.imageUrl
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(
                                when (selectedRatio) {
                                    "16:9" -> 16f / 9f
                                    "9:16" -> 9f / 16f
                                    else -> 1f
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF090E17))
                            .border(1.dp, PikaaCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(imageSource)
                                .crossfade(true)
                                .build(),
                            contentDescription = res.prompt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Text(
                        text = "\"${res.prompt}\"",
                        color = PikaaTextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium
                    )

                    // Action buttons: Send to Chat, Copy URL, Share
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .waterGlassButton(
                                    shape = RoundedCornerShape(10.dp),
                                    accentColor = PikaaCyan,
                                    isSelected = true
                                )
                                .clickable {
                                    val chatMsg = "🎨 [HANIYA AI Image Studio]\nGenerated: \"${res.prompt}\"\nStyle: ${res.style}\nImage: ${res.imageUrl ?: res.localUri}"
                                    onSendToChat(chatMsg)
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "Send to Chat",
                                    tint = PikaaCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Send to Chat",
                                    color = PikaaCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .waterGlassButton(
                                    shape = RoundedCornerShape(10.dp),
                                    accentColor = Color(0xFFE040FB),
                                    isSelected = false
                                )
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Image Link", res.imageUrl ?: res.prompt))
                                    Toast.makeText(context, "Image link copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy Link",
                                    tint = Color(0xFFE040FB),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Copy Link",
                                    color = Color(0xFFE040FB),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
