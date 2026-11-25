package com.example.plugin.views

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule

@Composable
fun WebSearchPluginView(
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedEngineIdx by remember { mutableIntStateOf(0) }

    val engines = listOf(
        Pair("Google", "https://www.google.com/search?q="),
        Pair("Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search="),
        Pair("GitHub", "https://github.com/search?q="),
        Pair("DuckDuckGo", "https://duckduckgo.com/?q="),
        Pair("WolframAlpha", "https://www.wolframalpha.com/input/?i=")
    )

    val quickTopics = listOf("Latest AI News", "Jetpack Compose M3", "Quantum Computing", "Bangla NLP", "Space Exploration")
    val accentColor = Color(0xFF448AFF)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Engine Selector Pills
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(engines.indices.toList()) { idx ->
                val (name, _) = engines[idx]
                val isSel = idx == selectedEngineIdx
                Box(
                    modifier = Modifier
                        .waterDropCapsule(accentColor = if (isSel) accentColor else Color.White.copy(0.2f))
                        .clickable { selectedEngineIdx = idx }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = name,
                        color = if (isSel) accentColor else PikaaTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Search Input Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search query on ${engines[selectedEngineIdx].first}...", color = PikaaTextDim) },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = accentColor)
            },
            singleLine = true,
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

        // Quick Topic Chips
        Text("Popular Inquiries", color = PikaaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quickTopics) { topic ->
                Box(
                    modifier = Modifier
                        .waterDropCapsule(accentColor = PikaaCyan)
                        .clickable { searchQuery = topic }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(topic, color = PikaaTextSecondary, fontSize = 11.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Action Buttons: Open in Browser & Ask HANIYA AI
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Open in external browser
            Box(
                modifier = Modifier
                    .weight(1f)
                    .waterDropCapsule(accentColor = Color.White.copy(0.3f))
                    .clickable {
                        if (searchQuery.isNotBlank()) {
                            val url = engines[selectedEngineIdx].second + Uri.encode(searchQuery.trim())
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.OpenInBrowser, contentDescription = null, tint = PikaaTextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Web Browser", color = PikaaTextPrimary, fontSize = 11.sp)
                }
            }

            // Ask HANIYA AI with Search Context
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .waterDropCapsule(accentColor = accentColor)
                    .clickable {
                        if (searchQuery.isNotBlank()) {
                            val prompt = "🌐 [Deep Web Search Plugin] Find and summarize details about \"${searchQuery.trim()}\" from ${engines[selectedEngineIdx].first}."
                            onSendToChat(prompt)
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Deep Search AI", color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
