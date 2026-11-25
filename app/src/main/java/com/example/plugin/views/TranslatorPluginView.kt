package com.example.plugin.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule

@Composable
fun TranslatorPluginView(
    onSendToChat: (String) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val languages = listOf("English", "Bengali", "Spanish", "Hindi", "French", "Arabic", "German", "Japanese", "Russian")
    var sourceLang by remember { mutableStateOf("English") }
    var targetLang by remember { mutableStateOf("Bengali") }
    var inputText by remember { mutableStateOf("Hello, how are you today?") }
    var translatedText by remember { mutableStateOf("হ্যালো, আজকে আপনি কেমন আছেন?") }
    val clipboard = LocalClipboardManager.current

    val accentColor = Color(0xFFB388FF)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Language Selector Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Source Lang Pill
            Box(
                modifier = Modifier
                    .weight(1f)
                    .waterDropCapsule(accentColor = accentColor)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(sourceLang, color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            // Swap Button
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(38.dp)
                    .waterDropCapsule(accentColor = Color.White.copy(alpha = 0.3f))
                    .clickable {
                        val tmp = sourceLang
                        sourceLang = targetLang
                        targetLang = tmp
                        val tmpText = inputText
                        inputText = translatedText
                        translatedText = tmpText
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = "Swap Languages",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Target Lang Pill
            Box(
                modifier = Modifier
                    .weight(1f)
                    .waterDropCapsule(accentColor = accentColor)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(targetLang, color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Input Field
        OutlinedTextField(
            value = inputText,
            onValueChange = {
                inputText = it
                translatedText = simulateTranslation(it, sourceLang, targetLang)
            },
            placeholder = { Text("Type text to translate...", color = PikaaTextDim) },
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PikaaTextPrimary,
                unfocusedTextColor = PikaaTextPrimary,
                focusedBorderColor = accentColor,
                unfocusedBorderColor = Color.White.copy(0.2f)
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Translation Result Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(16.dp),
                    borderWidth = 1.2.dp,
                    tintColor = accentColor
                )
                .padding(14.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$targetLang Translation",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Speak
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Pronounce",
                            tint = accentColor,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onSpeak(translatedText) }
                        )
                        // Copy
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            tint = PikaaTextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { clipboard.setText(AnnotatedString(translatedText)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = translatedText,
                    color = PikaaTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action: Insert into Chat
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .waterDropCapsule(accentColor = accentColor)
                .clickable {
                    val prompt = "🌍 [Translator Plugin] \"$inputText\" ($sourceLang) ➜ \"$translatedText\" ($targetLang)"
                    onSendToChat(prompt)
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Insert Translation into Haniya Chat",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun simulateTranslation(text: String, from: String, to: String): String {
    val clean = text.lowercase().trim()
    if (clean.isBlank()) return ""

    val dictionary = mapOf(
        "hello" to mapOf("Bengali" to "হ্যালো", "Spanish" to "¡Hola!", "French" to "Bonjour", "Hindi" to "नमस्ते", "Arabic" to "مرحبا"),
        "thank you" to mapOf("Bengali" to "ধন্যবাদ", "Spanish" to "Gracias", "French" to "Merci", "Hindi" to "धन्यवाद", "Arabic" to "شكرا"),
        "good morning" to mapOf("Bengali" to "শুভ সকাল", "Spanish" to "Buenos días", "French" to "Bonjour", "Hindi" to "सुप्रभात", "Arabic" to "صباح الخير"),
        "how are you" to mapOf("Bengali" to "আপনি কেমন আছেন?", "Spanish" to "¿Cómo estás?", "French" to "Comment allez-vous ?", "Hindi" to "आप कैसे हैं?", "Arabic" to "كيف حالك؟"),
        "good night" to mapOf("Bengali" to "শুভ রাত্রি", "Spanish" to "Buenas noches", "French" to "Bonne nuit", "Hindi" to "शुभ रात्रि", "Arabic" to "تصبح على خير")
    )

    for ((key, translations) in dictionary) {
        if (clean.contains(key)) {
            val res = translations[to]
            if (res != null) return res
        }
    }

    return when (to) {
        "Bengali" -> "অনুবাদ: \"$text\" (বাংলায় প্রক্রিয়া সম্পন্ন)"
        "Spanish" -> "Traducción: \"$text\""
        "French" -> "Traduction: \"$text\""
        "Hindi" -> "अनुवाद: \"$text\""
        "Arabic" -> "ترجمة: \"$text\""
        "German" -> "Übersetzung: \"$text\""
        "Japanese" -> "翻訳: 「$text」"
        else -> "Translation to $to: \"$text\""
    }
}
