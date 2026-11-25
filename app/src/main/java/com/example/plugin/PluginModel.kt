package com.example.plugin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class PluginCategory(val displayName: String, val icon: ImageVector) {
    ALL("All Plugins", Icons.Default.Apps),
    AI_STUDIO("AI & Media", Icons.Default.AutoAwesome),
    PRODUCTIVITY("Productivity", Icons.Default.CheckCircle),
    UTILITIES("Utilities", Icons.Default.Build),
    KNOWLEDGE("Knowledge", Icons.Default.Public),
    SYSTEM("System & Tools", Icons.Default.Build)
}

data class PluginApp(
    val id: String,
    val title: String,
    val description: String,
    val category: PluginCategory,
    val icon: ImageVector,
    val accentColor: Color,
    val badge: String? = null,
    val keywords: List<String> = emptyList()
)

object PluginRegistry {
    const val ID_AI_PDF = "ai_pdf"
    const val ID_CODE_COPILOT = "code_copilot"
    const val ID_CREATIVE_WRITER = "creative_writer"
    const val ID_IMAGE_GEN = "image_gen"
    const val ID_CALCULATOR = "calculator"
    const val ID_WEATHER = "weather"
    const val ID_NOTES = "notes"
    const val ID_TIMER = "timer"
    const val ID_TRANSLATOR = "translator"
    const val ID_QR_STUDIO = "qr_studio"
    const val ID_DEVICE_TOOLS = "device_tools"
    const val ID_HABITS = "habits"
    const val ID_WEB_SEARCH = "web_search"

    val ALL_PLUGINS = listOf(
        PluginApp(
            id = ID_AI_PDF,
            title = "AI PDF",
            description = "High-precision document analyzer, smart PDF query engine, key takeaways extraction & paper summaries.",
            category = PluginCategory.AI_STUDIO,
            icon = Icons.Default.StickyNote2,
            accentColor = Color(0xFF00E5FF),
            badge = "Essential AI",
            keywords = listOf("pdf", "document", "file", "analyze", "summary", "paper", "research")
        ),
        PluginApp(
            id = ID_CODE_COPILOT,
            title = "Code Copilot",
            description = "Intelligent multi-language programming partner, architecture refactoring, bug fixing & code generation.",
            category = PluginCategory.AI_STUDIO,
            icon = Icons.Default.Build,
            accentColor = Color(0xFF38BDF8),
            badge = "Pro Dev",
            keywords = listOf("code", "programming", "kotlin", "python", "developer", "copilot", "debug")
        ),
        PluginApp(
            id = ID_CREATIVE_WRITER,
            title = "Creative Writer",
            description = "High-impact storytelling, professional copywriting, executive email composer, essays & marketing pitches.",
            category = PluginCategory.AI_STUDIO,
            icon = Icons.Default.AutoAwesome,
            accentColor = Color(0xFF0EA5E9),
            badge = "Writer",
            keywords = listOf("write", "writer", "story", "copywriting", "email", "essay", "creative")
        ),
        PluginApp(
            id = ID_IMAGE_GEN,
            title = "AI Image Studio",
            description = "High-fidelity text-to-image synthesis, photorealistic rendering, anime & digital artwork generation.",
            category = PluginCategory.AI_STUDIO,
            icon = Icons.Default.AutoAwesome,
            accentColor = Color(0xFFE040FB),
            badge = "New AI",
            keywords = listOf("image", "generate", "photo", "picture", "art", "drawing", "ai image", "chobi")
        ),
        PluginApp(
            id = ID_CALCULATOR,
            title = "Smart Calculator",
            description = "Scientific math evaluator, percentage calculator and currency/unit conversions.",
            category = PluginCategory.PRODUCTIVITY,
            icon = Icons.Default.Calculate,
            accentColor = Color(0xFF00E5FF),
            badge = "Essential",
            keywords = listOf("calc", "calculate", "math", "converter", "unit", "hisab")
        ),
        PluginApp(
            id = ID_WEATHER,
            title = "Weather Radar",
            description = "Current climate radar, 5-day forecasts, atmospheric humidity, wind speed & UV index.",
            category = PluginCategory.UTILITIES,
            icon = Icons.Default.WbSunny,
            accentColor = Color(0xFFFFB300),
            badge = "Live Radar",
            keywords = listOf("weather", "forecast", "climate", "abohawa", "temperature", "rain")
        ),
        PluginApp(
            id = ID_NOTES,
            title = "Quick Memos & Notes",
            description = "Color-coded sticky notes, priority tags, instant export and AI summarization.",
            category = PluginCategory.PRODUCTIVITY,
            icon = Icons.Default.StickyNote2,
            accentColor = Color(0xFF00E676),
            badge = "Offline Vault",
            keywords = listOf("note", "memo", "notepad", "jot", "sticky")
        ),
        PluginApp(
            id = ID_TIMER,
            title = "Focus Pomodoro & Timer",
            description = "Structured 25/5 min Pomodoro productivity intervals, lap stopwatch and countdowns.",
            category = PluginCategory.PRODUCTIVITY,
            icon = Icons.Default.Timer,
            accentColor = Color(0xFFFF5252),
            badge = "Focus Booster",
            keywords = listOf("timer", "pomodoro", "stopwatch", "clock", "countdown")
        ),
        PluginApp(
            id = ID_TRANSLATOR,
            title = "Live Multi-Translator",
            description = "Bilingual instant translator across 15+ world languages with speech pronunciations.",
            category = PluginCategory.KNOWLEDGE,
            icon = Icons.Default.Translate,
            accentColor = Color(0xFFB388FF),
            badge = "15+ Languages",
            keywords = listOf("translate", "translation", "anubad", "dictionary", "meaning")
        ),
        PluginApp(
            id = ID_QR_STUDIO,
            title = "QR Studio & Generator",
            description = "High-precision vector QR code generation for websites, Wi-Fi credentials, contacts & texts.",
            category = PluginCategory.UTILITIES,
            icon = Icons.Default.QrCode2,
            accentColor = Color(0xFF00B0FF),
            badge = "Vector QR",
            keywords = listOf("qr", "qrcode", "barcode", "generator")
        ),
        PluginApp(
            id = ID_DEVICE_TOOLS,
            title = "Device System Tools",
            description = "Hardware battery diagnostics, network latency ping, LED flashlight torch & quick shortcuts.",
            category = PluginCategory.SYSTEM,
            icon = Icons.Default.Build,
            accentColor = Color(0xFF26A69A),
            badge = "Hardware",
            keywords = listOf("torch", "flashlight", "battery", "hardware", "diagnostics", "tools")
        ),
        PluginApp(
            id = ID_HABITS,
            title = "Daily Tasks & Habits",
            description = "Fast checklist with priority flags, satisfaction checks, and streak progression metrics.",
            category = PluginCategory.PRODUCTIVITY,
            icon = Icons.Default.CheckCircle,
            accentColor = Color(0xFFFF4081),
            badge = "Checklist",
            keywords = listOf("todo", "task", "habit", "checklist", "daily")
        ),
        PluginApp(
            id = ID_WEB_SEARCH,
            title = "Deep Web Search",
            description = "Multi-engine knowledge launcher across Google, Wikipedia, GitHub, DuckDuckGo & WolframAlpha.",
            category = PluginCategory.KNOWLEDGE,
            icon = Icons.Default.Public,
            accentColor = Color(0xFF448AFF),
            badge = "Engines",
            keywords = listOf("search", "google", "wiki", "github", "lookup", "find")
        )
    )

    fun getPluginById(id: String): PluginApp? {
        return ALL_PLUGINS.find { it.id.equals(id, ignoreCase = true) }
    }
}
