package com.example.plugin.views

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PikaaButtonText
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule
import com.example.ui.theme.waterGlassButton

@Composable
fun CalculatorPluginView(
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Keypad, 1 = Unit Converter
    var displayExpr by remember { mutableStateOf("0") }
    var evalResult by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Tab Header: Calculator vs Converter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .waterDropCapsule(accentColor = PikaaCyan)
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (activeTab == 0) PikaaCyan.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { activeTab = 0 }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Calculate,
                        contentDescription = null,
                        tint = if (activeTab == 0) PikaaCyan else PikaaTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Scientific Math",
                        color = if (activeTab == 0) PikaaCyan else PikaaTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (activeTab == 1) PikaaCyan.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { activeTab = 1 }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CompareArrows,
                        contentDescription = null,
                        tint = if (activeTab == 1) PikaaCyan else PikaaTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Unit & Currency",
                        color = if (activeTab == 1) PikaaCyan else PikaaTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(targetState = activeTab, label = "calc_tab") { tab ->
            if (tab == 0) {
                // Interactive Math Calculator
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Result Display Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 1.2.dp,
                                tintColor = PikaaCyan
                            )
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = displayExpr,
                                color = PikaaTextSecondary,
                                fontSize = if (displayExpr.length > 14) 18.sp else 24.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                textAlign = TextAlign.End
                            )
                            if (evalResult.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "= $evalResult",
                                    color = PikaaCyan,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Keypad Grid
                    val rows = listOf(
                        listOf("C", "(", ")", "÷"),
                        listOf("7", "8", "9", "×"),
                        listOf("4", "5", "6", "-"),
                        listOf("1", "2", "3", "+"),
                        listOf("0", ".", "⌫", "=")
                    )

                    rows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                val isOp = key in listOf("÷", "×", "-", "+", "=")
                                val isClear = key in listOf("C", "⌫")
                                val btnAccent = when {
                                    key == "=" -> PikaaCyan
                                    isOp -> Color(0xFF00B0FF)
                                    isClear -> Color(0xFFFF5252)
                                    else -> Color.White.copy(alpha = 0.2f)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .waterGlassButton(
                                            shape = RoundedCornerShape(14.dp),
                                            accentColor = btnAccent,
                                            isSelected = key == "="
                                        )
                                        .clickable {
                                            when (key) {
                                                "C" -> {
                                                    displayExpr = "0"
                                                    evalResult = ""
                                                }
                                                "⌫" -> {
                                                    if (displayExpr.length > 1) {
                                                        displayExpr = displayExpr.dropLast(1)
                                                    } else {
                                                        displayExpr = "0"
                                                    }
                                                }
                                                "=" -> {
                                                    evalResult = evaluateSimpleMath(displayExpr)
                                                }
                                                else -> {
                                                    if (displayExpr == "0" && key !in listOf("+", "-", "×", "÷", ".")) {
                                                        displayExpr = key
                                                    } else {
                                                        displayExpr += key
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (key == "⌫") {
                                        Icon(
                                            imageVector = Icons.Default.Backspace,
                                            contentDescription = "Backspace",
                                            tint = Color(0xFFFF5252),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = key,
                                            color = when {
                                                key == "=" -> PikaaButtonText
                                                isOp -> PikaaCyan
                                                isClear -> Color(0xFFFF5252)
                                                else -> PikaaTextPrimary
                                            },
                                            fontSize = 20.sp,
                                            fontWeight = if (isOp || key == "=") FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Action: Send to Chat / Copy
                    if (evalResult.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .waterDropCapsule(accentColor = PikaaCyan)
                                    .clickable {
                                        val answer = "🧮 [Smart Calculator] $displayExpr = $evalResult"
                                        onSendToChat(answer)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = PikaaCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Insert into Haniya Chat",
                                        color = PikaaCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .waterDropCapsule(accentColor = PikaaTextSecondary)
                                    .clickable {
                                        clipboard.setText(AnnotatedString(evalResult))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Copy", color = PikaaTextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                // Unit & Currency Converter
                UnitConverterView(onSendToChat = onSendToChat)
            }
        }
    }
}

@Composable
private fun UnitConverterView(onSendToChat: (String) -> Unit) {
    var amountText by remember { mutableStateOf("100") }
    var selectedCategory by remember { mutableIntStateOf(0) } // 0=Currency, 1=Length, 2=Weight, 3=Temp

    val categories = listOf("Currency 💵", "Length 📏", "Weight ⚖️", "Temp 🌡️")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        categories.forEachIndexed { idx, cat ->
            val sel = idx == selectedCategory
            Box(
                modifier = Modifier
                    .weight(1f)
                    .waterDropCapsule(accentColor = if (sel) PikaaCyan else Color.White.copy(0.2f))
                    .clickable { selectedCategory = idx }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = cat,
                    color = if (sel) PikaaCyan else PikaaTextDim,
                    fontSize = 10.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val amount = amountText.toDoubleOrNull() ?: 100.0

    val conversions = when (selectedCategory) {
        0 -> listOf( // Currency base: USD
            "USD (US Dollar)" to "$${"%.2f".format(amount)}",
            "BDT (Bangladeshi Taka)" to "৳${"%.2f".format(amount * 119.50)}",
            "EUR (Euro)" to "€${"%.2f".format(amount * 0.92)}",
            "GBP (British Pound)" to "£${"%.2f".format(amount * 0.78)}",
            "INR (Indian Rupee)" to "₹${"%.2f".format(amount * 84.10)}"
        )
        1 -> listOf( // Length base: Meters
            "Meters" to "${"%.2f".format(amount)} m",
            "Kilometers" to "${"%.4f".format(amount / 1000)} km",
            "Feet" to "${"%.2f".format(amount * 3.28084)} ft",
            "Inches" to "${"%.2f".format(amount * 39.3701)} in",
            "Miles" to "${"%.4f".format(amount * 0.000621371)} mi"
        )
        2 -> listOf( // Weight base: Kilograms
            "Kilograms" to "${"%.2f".format(amount)} kg",
            "Grams" to "${"%.0f".format(amount * 1000)} g",
            "Pounds" to "${"%.2f".format(amount * 2.20462)} lbs",
            "Ounces" to "${"%.2f".format(amount * 35.274)} oz"
        )
        else -> listOf( // Temperature base: Celsius
            "Celsius" to "${"%.1f".format(amount)} °C",
            "Fahrenheit" to "${"%.1f".format((amount * 9 / 5) + 32)} °F",
            "Kelvin" to "${"%.1f".format(amount + 273.15)} K"
        )
    }

    // Amount Adjustment Pills
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Input Amount: $amount", color = PikaaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(10, 50, 100, 500).forEach { value ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PikaaCyan.copy(alpha = 0.15f))
                        .clickable { amountText = value.toString() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("$value", color = PikaaCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        conversions.forEach { (label, value) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(12.dp), tintColor = PikaaCyan)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = PikaaTextSecondary, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(value, color = PikaaCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send to Chat",
                            tint = PikaaTextDim,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    onSendToChat("🔄 [Converter Plugin] $amount $label = $value")
                                }
                        )
                    }
                }
            }
        }
    }
}

private fun evaluateSimpleMath(expression: String): String {
    return try {
        val clean = expression.replace("×", "*").replace("÷", "/")
        // Simple token evaluation
        val tokens = clean.split(Regex("(?<=[-+*/])|(?=[-+*/])")).map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""

        var current = tokens[0].toDouble()
        var i = 1
        while (i < tokens.size - 1) {
            val op = tokens[i]
            val nextVal = tokens[i + 1].toDouble()
            when (op) {
                "+" -> current += nextVal
                "-" -> current -= nextVal
                "*" -> current *= nextVal
                "/" -> current = if (nextVal != 0.0) current / nextVal else Double.NaN
            }
            i += 2
        }
        if (current.isNaN()) "Error"
        else if (current % 1.0 == 0.0) current.toLong().toString()
        else "%.4f".format(current).trimEnd('0').trimEnd('.')
    } catch (_: Exception) {
        "Error"
    }
}
