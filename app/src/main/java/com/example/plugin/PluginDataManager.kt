package com.example.plugin

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PluginNote(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val content: String,
    val colorHex: Long = 0xFF00E5FF,
    val timestamp: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
) {
    val formattedDate: String
        get() {
            val sdf = SimpleDateFormat("MMM dd, hh:mm a", Locale.US)
            return sdf.format(Date(timestamp))
        }
}

data class PluginTask(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val isCompleted: Boolean = false,
    val priority: String = "Medium", // High, Medium, Low
    val timestamp: Long = System.currentTimeMillis()
)

data class CityWeather(
    val city: String,
    val country: String,
    val tempC: Int,
    val condition: String,
    val highC: Int,
    val lowC: Int,
    val humidity: Int,
    val windKmh: Int,
    val uvIndex: Int,
    val aqi: Int
)

class PluginDataManager(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "pikaa_plugin_storage",
        Context.MODE_PRIVATE
    )

    // Plugin Enabled States
    fun isPluginEnabled(pluginId: String): Boolean {
        return prefs.getBoolean("plugin_enabled_$pluginId", true)
    }

    fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        prefs.edit().putBoolean("plugin_enabled_$pluginId", enabled).apply()
    }

    // Notes Management
    private val _notesFlow = MutableStateFlow<List<PluginNote>>(emptyList())
    val notesFlow: StateFlow<List<PluginNote>> = _notesFlow.asStateFlow()

    // Tasks Management
    private val _tasksFlow = MutableStateFlow<List<PluginTask>>(emptyList())
    val tasksFlow: StateFlow<List<PluginTask>> = _tasksFlow.asStateFlow()

    init {
        loadNotes()
        loadTasks()
    }

    private fun loadNotes() {
        val raw = prefs.getString("saved_notes_json", null)
        val list = mutableListOf<PluginNote>()
        if (raw != null) {
            try {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(
                        PluginNote(
                            id = obj.getLong("id"),
                            title = obj.getString("title"),
                            content = obj.getString("content"),
                            colorHex = obj.optLong("colorHex", 0xFF00E5FF),
                            timestamp = obj.getLong("timestamp"),
                            isPinned = obj.optBoolean("isPinned", false)
                        )
                    )
                }
            } catch (_: Exception) {}
        }
        if (list.isEmpty()) {
            // Seed initial helpful note
            val seed = PluginNote(
                id = 1L,
                title = "Welcome to Haniya Notes 📝",
                content = "You can create sticky memos, color-code ideas, or ask HANIYA AI to review and summarize notes directly in chat!",
                colorHex = 0xFF00E5FF,
                timestamp = System.currentTimeMillis(),
                isPinned = true
            )
            list.add(seed)
            saveNotesInternal(list)
        }
        _notesFlow.value = list.sortedWith(compareByDescending<PluginNote> { it.isPinned }.thenByDescending { it.timestamp })
    }

    private fun saveNotesInternal(notes: List<PluginNote>) {
        val array = JSONArray()
        for (n in notes) {
            val obj = JSONObject()
            obj.put("id", n.id)
            obj.put("title", n.title)
            obj.put("content", n.content)
            obj.put("colorHex", n.colorHex)
            obj.put("timestamp", n.timestamp)
            obj.put("isPinned", n.isPinned)
            array.put(obj)
        }
        prefs.edit().putString("saved_notes_json", array.toString()).apply()
        _notesFlow.value = notes.sortedWith(compareByDescending<PluginNote> { it.isPinned }.thenByDescending { it.timestamp })
    }

    fun addOrUpdateNote(title: String, content: String, colorHex: Long = 0xFF00E5FF, isPinned: Boolean = false, noteId: Long? = null) {
        val current = _notesFlow.value.toMutableList()
        if (noteId != null) {
            val idx = current.indexOfFirst { it.id == noteId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    title = title,
                    content = content,
                    colorHex = colorHex,
                    isPinned = isPinned,
                    timestamp = System.currentTimeMillis()
                )
            }
        } else {
            val newNote = PluginNote(
                title = title.ifBlank { "Untitled Memo" },
                content = content,
                colorHex = colorHex,
                isPinned = isPinned
            )
            current.add(0, newNote)
        }
        saveNotesInternal(current)
    }

    fun deleteNote(id: Long) {
        val updated = _notesFlow.value.filter { it.id != id }
        saveNotesInternal(updated)
    }

    fun togglePinNote(id: Long) {
        val updated = _notesFlow.value.map {
            if (it.id == id) it.copy(isPinned = !it.isPinned) else it
        }
        saveNotesInternal(updated)
    }

    // Tasks Management
    private fun loadTasks() {
        val raw = prefs.getString("saved_tasks_json", null)
        val list = mutableListOf<PluginTask>()
        if (raw != null) {
            try {
                val array = JSONArray(raw)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(
                        PluginTask(
                            id = obj.getLong("id"),
                            title = obj.getString("title"),
                            isCompleted = obj.getBoolean("isCompleted"),
                            priority = obj.optString("priority", "Medium"),
                            timestamp = obj.getLong("timestamp")
                        )
                    )
                }
            } catch (_: Exception) {}
        }
        if (list.isEmpty()) {
            list.add(PluginTask(id = 1L, title = "Check HANIYA AI Settings and Plugins", isCompleted = true, priority = "Normal"))
            list.add(PluginTask(id = 2L, title = "Configure voice preferences & API Key", isCompleted = false, priority = "High"))
            list.add(PluginTask(id = 3L, title = "Try smart calculator math voice command", isCompleted = false, priority = "Normal"))
            saveTasksInternal(list)
        }
        _tasksFlow.value = list
    }

    private fun saveTasksInternal(tasks: List<PluginTask>) {
        val array = JSONArray()
        for (t in tasks) {
            val obj = JSONObject()
            obj.put("id", t.id)
            obj.put("title", t.title)
            obj.put("isCompleted", t.isCompleted)
            obj.put("priority", t.priority)
            obj.put("timestamp", t.timestamp)
            array.put(obj)
        }
        prefs.edit().putString("saved_tasks_json", array.toString()).apply()
        _tasksFlow.value = tasks
    }

    fun addTask(title: String, priority: String = "Medium") {
        if (title.isBlank()) return
        val current = _tasksFlow.value.toMutableList()
        current.add(0, PluginTask(title = title.trim(), priority = priority))
        saveTasksInternal(current)
    }

    fun toggleTask(id: Long) {
        val updated = _tasksFlow.value.map {
            if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it
        }
        saveTasksInternal(updated)
    }

    fun deleteTask(id: Long) {
        val updated = _tasksFlow.value.filter { it.id != id }
        saveTasksInternal(updated)
    }

    fun clearCompletedTasks() {
        val updated = _tasksFlow.value.filter { !it.isCompleted }
        saveTasksInternal(updated)
    }

    // Weather Cities Data
    val sampleCitiesWeather = listOf(
        CityWeather("Dhaka", "Bangladesh", 31, "Sunny & Warm", 33, 26, 68, 12, 8, 124),
        CityWeather("Chittagong", "Bangladesh", 29, "Partly Cloudy", 31, 25, 74, 16, 7, 98),
        CityWeather("Sylhet", "Bangladesh", 27, "Scattered Showers", 29, 23, 85, 10, 5, 45),
        CityWeather("New York", "USA", 22, "Clear Skies", 24, 17, 52, 14, 6, 38),
        CityWeather("London", "UK", 18, "Mild & Overcast", 20, 13, 65, 18, 4, 30),
        CityWeather("Tokyo", "Japan", 24, "Fair & Pleasant", 26, 19, 58, 9, 6, 28),
        CityWeather("Dubai", "UAE", 37, "Sunny & Dry", 40, 30, 42, 15, 10, 85),
        CityWeather("Singapore", "Singapore", 30, "Tropical Rain", 32, 26, 82, 11, 7, 42),
        CityWeather("Paris", "France", 21, "Breezy & Sunny", 23, 15, 48, 13, 5, 32),
        CityWeather("Sydney", "Australia", 19, "Crisp & Sunny", 22, 14, 55, 17, 5, 25)
    )

    fun getWeatherForCity(cityName: String): CityWeather {
        val clean = cityName.lowercase().trim()
        val found = sampleCitiesWeather.find { it.city.lowercase() == clean }
        if (found != null) return found

        // Synthetic weather estimation for any unlisted city
        val hash = Math.abs(cityName.hashCode())
        val temp = 18 + (hash % 16)
        val condition = when (hash % 4) {
            0 -> "Sunny & Bright"
            1 -> "Partly Cloudy"
            2 -> "Scattered Clouds"
            else -> "Breezy"
        }
        return CityWeather(
            city = cityName.replaceFirstChar { it.uppercase() },
            country = "Global",
            tempC = temp,
            condition = condition,
            highC = temp + 3,
            lowC = temp - 4,
            humidity = 50 + (hash % 35),
            windKmh = 10 + (hash % 15),
            uvIndex = 3 + (hash % 6),
            aqi = 30 + (hash % 70)
        )
    }

    // Companion Single-Instance
    companion object {
        @Volatile
        private var instance: PluginDataManager? = null

        fun getInstance(context: Context): PluginDataManager {
            return instance ?: synchronized(this) {
                instance ?: PluginDataManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
