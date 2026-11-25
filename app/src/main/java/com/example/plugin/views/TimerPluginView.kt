package com.example.plugin.views

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PikaaCyan
import com.example.ui.theme.PikaaTextDim
import com.example.ui.theme.PikaaTextPrimary
import com.example.ui.theme.PikaaTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.waterDropCapsule
import kotlinx.coroutines.delay

@Composable
fun TimerPluginView(
    onSendToChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Pomodoro, 1 = Stopwatch
    var pomodoroDurationSec by remember { mutableIntStateOf(25 * 60) }
    var remainingSec by remember { mutableIntStateOf(25 * 60) }
    var isTimerRunning by remember { mutableStateOf(false) }

    // Stopwatch states
    var stopwatchMillis by remember { mutableLongStateOf(0L) }
    var isStopwatchRunning by remember { mutableStateOf(false) }
    val laps = remember { mutableStateListOf<Long>() }

    // Timer Tick effect
    LaunchedEffect(isTimerRunning) {
        while (isTimerRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec--
            if (remainingSec <= 0) {
                isTimerRunning = false
            }
        }
    }

    // Stopwatch Tick effect
    LaunchedEffect(isStopwatchRunning) {
        while (isStopwatchRunning) {
            delay(100L)
            stopwatchMillis += 100L
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mode Selector: Pomodoro vs Stopwatch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .waterDropCapsule(accentColor = Color(0xFFFF5252))
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { mode = 0 }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🍅 Focus Pomodoro",
                    color = if (mode == 0) Color(0xFFFF5252) else PikaaTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (mode == 0) FontWeight.Bold else FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable { mode = 1 }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⏱️ Lap Stopwatch",
                    color = if (mode == 1) Color(0xFFFF5252) else PikaaTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (mode == 1) FontWeight.Bold else FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (mode == 0) {
            // Pomodoro presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "25m Focus" to (25 * 60),
                    "5m Break" to (5 * 60),
                    "15m Rest" to (15 * 60),
                    "50m Deep" to (50 * 60)
                ).forEach { (label, secs) ->
                    val isSel = pomodoroDurationSec == secs
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .waterDropCapsule(accentColor = if (isSel) Color(0xFFFF5252) else PikaaCyan)
                            .clickable {
                                pomodoroDurationSec = secs
                                remainingSec = secs
                                isTimerRunning = false
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSel) Color(0xFFFF5252) else PikaaTextDim,
                            fontSize = 10.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Circular Countdown Timer Ring
            val progress = remember(remainingSec, pomodoroDurationSec) {
                if (pomodoroDurationSec > 0) remainingSec.toFloat() / pomodoroDurationSec.toFloat() else 0f
            }
            val animatedProgress by animateFloatAsState(targetValue = progress, label = "timer_progress")

            Box(
                modifier = Modifier.size(200.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(190.dp)) {
                    // Track background
                    drawArc(
                        color = Color.White.copy(alpha = 0.08f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Active Arc
                    drawArc(
                        color = Color(0xFFFF5252),
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val mins = remainingSec / 60
                    val secs = remainingSec % 60
                    val timeStr = "%02d:%02d".format(mins, secs)
                    Text(
                        text = timeStr,
                        color = PikaaTextPrimary,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (isTimerRunning) "FOCUSING" else if (remainingSec == 0) "COMPLETED!" else "READY",
                        color = Color(0xFFFF5252),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Play / Pause / Reset Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reset
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .waterDropCapsule(accentColor = PikaaTextDim)
                        .clickable {
                            isTimerRunning = false
                            remainingSec = pomodoroDurationSec
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset", tint = PikaaTextDim)
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Play / Pause
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .waterDropCapsule(accentColor = Color(0xFFFF5252))
                        .clickable { isTimerRunning = !isTimerRunning },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isTimerRunning) "Pause" else "Start",
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Insert into Chat
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .waterDropCapsule(accentColor = PikaaCyan)
                        .clickable {
                            val mins = remainingSec / 60
                            val secs = remainingSec % 60
                            onSendToChat("⏱️ [Focus Timer Plugin] Timer Status: %02d:%02d remaining (${if (isTimerRunning) "Running" else "Paused"}).".format(mins, secs))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Chat", tint = PikaaCyan)
                }
            }
        } else {
            // Stopwatch Mode
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val totalSec = stopwatchMillis / 1000
                val mins = totalSec / 60
                val secs = totalSec % 60
                val hundredths = (stopwatchMillis % 1000) / 10

                Text(
                    text = "%02d:%02d.%02d".format(mins, secs, hundredths),
                    color = PikaaTextPrimary,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Reset
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .waterDropCapsule(accentColor = PikaaTextDim)
                            .clickable {
                                isStopwatchRunning = false
                                stopwatchMillis = 0L
                                laps.clear()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Reset", tint = PikaaTextDim)
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    // Play / Pause
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .waterDropCapsule(accentColor = Color(0xFFFF5252))
                            .clickable { isStopwatchRunning = !isStopwatchRunning },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isStopwatchRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    // Lap
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .waterDropCapsule(accentColor = Color(0xFFFFB300))
                            .clickable {
                                if (stopwatchMillis > 0) {
                                    laps.add(0, stopwatchMillis)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Flag, contentDescription = "Lap", tint = Color(0xFFFFB300))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Laps List
                if (laps.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(laps) { idx, lapTime ->
                            val lTotalSec = lapTime / 1000
                            val lMins = lTotalSec / 60
                            val lSecs = lTotalSec % 60
                            val lHund = (lapTime % 1000) / 10
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(shape = RoundedCornerShape(8.dp), tintColor = Color(0xFFFF5252))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Lap ${laps.size - idx}", color = PikaaTextSecondary, fontSize = 12.sp)
                                    Text(
                                        "%02d:%02d.%02d".format(lMins, lSecs, lHund),
                                        color = PikaaTextPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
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
}
