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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.plugin.CityWeather
import com.example.plugin.PluginDataManager
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule

@Composable
fun WeatherPluginView(
    pluginDataManager: PluginDataManager,
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCity by remember { mutableStateOf("Dhaka") }
    var searchQuery by remember { mutableStateOf("") }

    val weather: CityWeather = remember(selectedCity) {
        pluginDataManager.getWeatherForCity(selectedCity)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        // Quick City Pills
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(pluginDataManager.sampleCitiesWeather) { item ->
                val isSel = item.city == selectedCity
                Box(
                    modifier = Modifier
                        .waterDropCapsule(accentColor = if (isSel) Color(0xFFFFB300) else PikaaCyan)
                        .clickable { selectedCity = item.city }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = item.city,
                        color = if (isSel) Color(0xFFFFB300) else PikaaTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Custom City Search Box
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search city (e.g. Rome, Berlin)", color = PikaaTextDim, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFFB300),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedTextColor = PikaaTextPrimary,
                    unfocusedTextColor = PikaaTextPrimary
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .waterDropCapsule(accentColor = Color(0xFFFFB300))
                    .clickable {
                        if (searchQuery.isNotBlank()) {
                            selectedCity = searchQuery.trim()
                            searchQuery = ""
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text("Search", color = Color(0xFFFFB300), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Hero Weather Radar Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    borderWidth = 1.2.dp,
                    tintColor = Color(0xFFFFB300)
                )
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${weather.city}, ${weather.country}",
                                color = PikaaTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = weather.condition,
                            color = Color(0xFFFFB300),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = "Weather condition",
                        tint = Color(0xFFFFB300),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${weather.tempC}°C",
                        color = PikaaTextPrimary,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "High: ${weather.highC}°C • Low: ${weather.lowC}°C",
                            color = PikaaTextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Feels like ${weather.tempC + 1}°C",
                            color = PikaaTextDim,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Detail Metrics Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricPill(
                        icon = Icons.Default.WaterDrop,
                        label = "Humidity",
                        value = "${weather.humidity}%",
                        color = PikaaCyan
                    )
                    MetricPill(
                        icon = Icons.Default.Air,
                        label = "Wind",
                        value = "${weather.windKmh} km/h",
                        color = Color(0xFF00E676)
                    )
                    MetricPill(
                        icon = Icons.Default.Thermostat,
                        label = "AQI Index",
                        value = "${weather.aqi} AQI",
                        color = if (weather.aqi > 100) Color(0xFFFF5252) else Color(0xFF00E676)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5-Day Forecast Strip
        Text("5-Day Outlook Radar", color = PikaaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))

        val days = listOf("Today", "Tomorrow", "Wed", "Thu", "Fri")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEachIndexed { idx, day ->
                val dayTemp = weather.tempC + (idx % 3) - 1
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(shape = RoundedCornerShape(10.dp), tintColor = Color(0xFFFFB300))
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day, color = PikaaTextDim, fontSize = 10.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("$dayTemp°", color = PikaaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action: Send to Chat
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .waterDropCapsule(accentColor = Color(0xFFFFB300))
                .clickable {
                    val brief = "🌦️ [Weather Radar Plugin] ${weather.city}: ${weather.tempC}°C, ${weather.condition} (High ${weather.highC}°C / Low ${weather.lowC}°C), Humidity: ${weather.humidity}%, Wind: ${weather.windKmh}km/h."
                    onSendToChat(brief)
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = Color(0xFFFFB300),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Insert Weather Brief into Haniya Chat",
                    color = Color(0xFFFFB300),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(label, color = PikaaTextDim, fontSize = 10.sp)
            Text(value, color = PikaaTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
