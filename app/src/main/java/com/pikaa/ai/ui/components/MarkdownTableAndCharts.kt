package com.pikaa.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class MarkdownTableData(
    val headers: List<String>,
    val rows: List<List<String>>
)

enum class ChartKind(val badgeLabel: String) {
    BAR("BAR CHART"),
    LINE("LINE CHART"),
    PIE("PIE CHART")
}

data class ChartDataPoint(
    val label: String,
    val value: Float
)

data class ChartBlockData(
    val kind: ChartKind,
    val title: String,
    val unit: String?,
    val points: List<ChartDataPoint>
)

private val ChartNeonPalette = listOf(
    Color(0xFF7C83FF),
    Color(0xFF56C8FF),
    Color(0xFFA78BFA),
    Color(0xFF34D399),
    Color(0xFFF472B6),
    Color(0xFFFBBF24),
    Color(0xFF60A5FA),
    Color(0xFFFB7185)
)

// Color-blind-friendly high-contrast palette (Okabe-Ito inspired) for High Contrast Mode
private val ChartHighContrastPalette = listOf(
    Color(0xFF8BE2FF),
    Color(0xFFFFD166),
    Color(0xFFA8AEFF),
    Color(0xFF5CE1B8),
    Color(0xFFFF8FAB),
    Color(0xFFFFA94D),
    Color(0xFFD0BFFF),
    Color(0xFFFFFFFF)
)

/**
 * Generates a concise, human-readable spoken summary of any [ChartBlockData]
 * for TalkBack / screen readers and accessibility assertions.
 */
fun buildAccessibleChartSummary(chart: ChartBlockData): String {
    val kindLabel = when (chart.kind) {
        ChartKind.BAR -> "Bar chart"
        ChartKind.LINE -> "Line chart"
        ChartKind.PIE -> "Pie chart"
    }
    val unitPart = chart.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    if (chart.points.isEmpty()) return "$kindLabel: ${chart.title}$unitPart. No data points."

    val highest = chart.points.maxByOrNull { it.value }
    val lowest = chart.points.minByOrNull { it.value }
    val totalPositive = chart.points.sumOf { max(0f, it.value).toDouble() }.toFloat().takeIf { it > 0f } ?: 1f

    val valuesSummary = chart.points.joinToString(", ") { pt ->
        if (chart.kind == ChartKind.PIE) {
            val pct = ((max(0f, pt.value) / totalPositive) * 100f).toInt()
            "${pt.label}: ${formatCompactNumber(pt.value)} ($pct%)"
        } else {
            "${pt.label}: ${formatCompactNumber(pt.value)}"
        }
    }

    return buildString {
        append("$kindLabel: ${chart.title}$unitPart. ${chart.points.size} data points. ")
        if (highest != null && lowest != null) {
            append("Highest: ${highest.label} at ${formatCompactNumber(highest.value)}. ")
            append("Lowest: ${lowest.label} at ${formatCompactNumber(lowest.value)}. ")
        }
        append("Values: $valuesSummary.")
    }
}

/**
 * Attempts to parse a fenced code block (```chart, ```pikaa-chart, ```bar, ```line, ```pie, or ```json
 * containing chart structure) into [ChartBlockData]. Returns null safely for regular code blocks.
 */
fun tryParseChartBlock(language: String?, rawCode: String): ChartBlockData? {
    val lang = language.orEmpty().trim().lowercase(Locale.ROOT)
    val isExplicitChartLang = lang in setOf("chart", "pikaa-chart", "bar", "line", "pie", "chartjs")
    if (!isExplicitChartLang && lang != "json") return null

    val trimmed = rawCode.trim()
    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null

    return runCatching {
        val root = JSONObject(trimmed)
        val rawType = (
            root.optString("type", "")
                .ifBlank { root.optString("chartType", "") }
                .ifBlank { root.optString("chart", "") }
                .ifBlank { if (lang in setOf("bar", "line", "pie")) lang else "" }
            ).trim().lowercase(Locale.ROOT)

        val kind = when (rawType) {
            "bar", "column", "bars", "histogram" -> ChartKind.BAR
            "line", "area", "trend", "timeseries" -> ChartKind.LINE
            "pie", "donut", "doughnut" -> ChartKind.PIE
            else -> if (isExplicitChartLang) ChartKind.BAR else return null
        }

        val points = mutableListOf<ChartDataPoint>()

        // Format A: { "labels": [...], "values": [...] }
        val labelsArr = root.optJSONArray("labels")
        val valuesArr = root.optJSONArray("values")
            ?: root.optJSONArray("datasets")?.optJSONObject(0)?.optJSONArray("data")
        if (labelsArr != null && valuesArr != null) {
            val count = min(labelsArr.length(), valuesArr.length())
            for (i in 0 until count) {
                val label = labelsArr.optString(i, "").trim()
                val num = valuesArr.optDouble(i, Double.NaN)
                if (label.isNotEmpty() && !num.isNaN() && num.isFinite()) {
                    points.add(ChartDataPoint(label = label, value = num.toFloat()))
                }
            }
        }

        // Format B: { "data": [{"label":"A","value":10}, ...] } or "points" / "items"
        if (points.isEmpty()) {
            val arr: JSONArray? = root.optJSONArray("data")
                ?: root.optJSONArray("points")
                ?: root.optJSONArray("items")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label", "")
                        .ifBlank { obj.optString("name", "") }
                        .ifBlank { obj.optString("x", "") }
                        .trim()
                    val num = when {
                        obj.has("value") -> obj.optDouble("value", Double.NaN)
                        obj.has("y") -> obj.optDouble("y", Double.NaN)
                        obj.has("count") -> obj.optDouble("count", Double.NaN)
                        else -> Double.NaN
                    }
                    if (label.isNotEmpty() && !num.isNaN() && num.isFinite()) {
                        points.add(ChartDataPoint(label = label, value = num.toFloat()))
                    }
                }
            }
        }

        if (points.size < 2) return null

        val title = root.optString("title", "")
            .ifBlank { root.optString("name", "") }
            .ifBlank { "Data Visualization" }
            .trim()
        val unit = root.optString("unit", "")
            .ifBlank { root.optString("yLabel", "") }
            .trim()
            .takeIf { it.isNotEmpty() }

        ChartBlockData(
            kind = kind,
            title = title,
            unit = unit,
            points = points.take(12)
        )
    }.getOrNull()
}

/**
 * Horizontally scrollable Liquid Glass table for Markdown pipe tables.
 */
@Composable
fun LiquidGlassMarkdownTable(
    table: MarkdownTableData,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    val columnCount = table.headers.size.coerceAtLeast(1)

    val tableSummary = remember(table) {
        val headerList = table.headers.joinToString(", ") { stripBasicMarkdown(it) }
        "Data table with $columnCount columns and ${table.rows.size} rows. Columns: $headerList."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(glass.codeSurface)
            .border(BorderStroke(1.dp, glass.glassBorderTopLeft), shape)
            .semantics { contentDescription = tableSummary }
            .testTag("markdown_table_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                // Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    primary.copy(alpha = 0.24f),
                                    glass.accentCyan.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    table.headers.forEachIndexed { idx, header ->
                        Box(
                            modifier = Modifier
                                .widthIn(min = 104.dp, max = 210.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = stripBasicMarkdown(header),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = glass.accentCyan,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < columnCount - 1) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(glass.divider)
                            )
                        }
                    }
                }

                HorizontalDivider(color = glass.glassBorderTopLeft, thickness = 1.dp)

                // Data Rows
                table.rows.forEachIndexed { rowIdx, rowCells ->
                    val rowBg = if (rowIdx % 2 == 0) {
                        Color.Transparent
                    } else {
                        glass.glassFillTop.copy(alpha = 0.35f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 4.dp)
                    ) {
                        for (colIdx in 0 until columnCount) {
                            val cellText = rowCells.getOrNull(colIdx).orEmpty()
                            val columnTitle = table.headers.getOrNull(colIdx)?.let { stripBasicMarkdown(it) }.orEmpty()
                            val cleanCell = stripBasicMarkdown(cellText)
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 104.dp, max = 210.dp)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .semantics(mergeDescendants = true) {
                                        if (columnTitle.isNotBlank()) {
                                            contentDescription = "$columnTitle: $cleanCell"
                                        }
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = cleanCell,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        lineHeight = 18.sp
                                    ),
                                    color = textColor,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (colIdx < columnCount - 1) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(glass.divider.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }
                    if (rowIdx < table.rows.lastIndex) {
                        HorizontalDivider(color = glass.divider.copy(alpha = 0.55f), thickness = 0.75.dp)
                    }
                }
            }
        }
    }
}

/**
 * Liquid Glass Card rendering structured Bar, Line, and Pie charts with Jetpack Compose Canvas.
 */
@Composable
fun LiquidGlassChartCard(
    chart: ChartBlockData,
    modifier: Modifier = Modifier
) {
    val glass = LocalPikaaGlass.current
    val accessibility = LocalAccessibilityConfig.current
    val palette = if (accessibility.highContrast) ChartHighContrastPalette else ChartNeonPalette
    val shape = RoundedCornerShape(18.dp)
    val icon = when (chart.kind) {
        ChartKind.BAR -> Icons.Outlined.BarChart
        ChartKind.LINE -> Icons.Outlined.ShowChart
        ChartKind.PIE -> Icons.Outlined.PieChart
    }
    var showDataTable by remember(chart) { mutableStateOf(false) }
    val chartSummary = remember(chart) { buildAccessibleChartSummary(chart) }
    val borderWidth = if (accessibility.highContrast) 1.5.dp else 1.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(glass.glassStrongFillTop.copy(alpha = 0.85f), glass.codeSurface)
                )
            )
            .border(BorderStroke(borderWidth, glass.glassBorderTopLeft), shape)
            .padding(14.dp)
            .accessibleTraversalGroup()
            .testTag("markdown_chart_${chart.kind.name.lowercase(Locale.ROOT)}"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = chart.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (!chart.unit.isNullOrBlank()) {
                        Text(
                            text = "Unit: ${chart.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.subtleText
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(glass.badgePendingBg)
                    .border(BorderStroke(1.dp, glass.accentCyan.copy(alpha = 0.38f)), RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = chart.kind.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }
        }

        // Dynamic Canvas Chart Body with TalkBack full spoken summary
        when (chart.kind) {
            ChartKind.BAR -> LiquidGlassBarChart(chart = chart, palette = palette, chartSummary = chartSummary)
            ChartKind.LINE -> LiquidGlassLineChart(chart = chart, chartSummary = chartSummary)
            ChartKind.PIE -> LiquidGlassPieChart(chart = chart, palette = palette, chartSummary = chartSummary)
        }

        // Accessible Data Table Toggle for screen readers & low-vision inspection
        val toggleLabel = stringResource(
            if (showDataTable) R.string.chart_hide_data_table else R.string.chart_view_data_table
        )
        val toggleShape = RoundedCornerShape(12.dp)
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(toggleShape)
                .background(glass.glassFillTop.copy(alpha = 0.7f))
                .border(BorderStroke(1.dp, glass.glassBorderTopLeft), toggleShape)
                .accessibleFocusRing(shape = toggleShape)
                .accessibleExpandable(showDataTable)
                .clickable(role = Role.Button) { showDataTable = !showDataTable }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("chart_data_table_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.TableChart,
                contentDescription = null,
                tint = glass.accentCyan,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = toggleLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (showDataTable) {
            val totalPositive = remember(chart.points) {
                chart.points.sumOf { max(0f, it.value).toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
            }
            val valueHeader = chart.unit?.takeIf { it.isNotBlank() }?.let { "Value ($it)" }
                ?: stringResource(R.string.chart_table_col_value)
            val tableData = remember(chart, valueHeader) {
                if (chart.kind == ChartKind.PIE) {
                    MarkdownTableData(
                        headers = listOf("Category", valueHeader, "Share"),
                        rows = chart.points.map { pt ->
                            val pct = ((max(0f, pt.value) / totalPositive) * 100f).toInt()
                            listOf(pt.label, formatCompactNumber(pt.value), "$pct%")
                        }
                    )
                } else {
                    MarkdownTableData(
                        headers = listOf("Category", valueHeader),
                        rows = chart.points.map { pt ->
                            listOf(pt.label, formatCompactNumber(pt.value))
                        }
                    )
                }
            }
            LiquidGlassMarkdownTable(
                table = tableData,
                textColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LiquidGlassBarChart(
    chart: ChartBlockData,
    palette: List<Color>,
    chartSummary: String
) {
    val glass = LocalPikaaGlass.current
    val maxVal = remember(chart.points) {
        chart.points.maxOfOrNull { max(0f, it.value) }?.takeIf { it > 0f } ?: 1f
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Value labels row above bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            chart.points.forEach { pt ->
                Text(
                    text = formatCompactNumber(pt.value),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .semantics { contentDescription = chartSummary }
        ) {
            val w = size.width
            val h = size.height
            val gridColor = glass.divider.copy(alpha = 0.7f)

            // 4 horizontal gridlines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val count = chart.points.size
            val slotWidth = w / count.toFloat()
            val barWidth = (slotWidth * 0.56f).coerceIn(10.dp.toPx(), 42.dp.toPx())
            val cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())

            chart.points.forEachIndexed { idx, point ->
                val ratio = (max(0f, point.value) / maxVal).coerceIn(0f, 1f)
                val barHeight = max(4.dp.toPx(), (h - 6.dp.toPx()) * ratio)
                val left = slotWidth * idx + (slotWidth - barWidth) / 2f
                val top = h - barHeight
                val accent = palette[idx % palette.size]

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(accent, accent.copy(alpha = 0.45f)),
                        startY = top,
                        endY = h
                    ),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )
            }
        }

        // X-axis labels row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            chart.points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassLineChart(
    chart: ChartBlockData,
    chartSummary: String
) {
    val glass = LocalPikaaGlass.current
    val primary = MaterialTheme.colorScheme.primary
    val minVal = remember(chart.points) { chart.points.minOfOrNull { it.value } ?: 0f }
    val maxVal = remember(chart.points) { chart.points.maxOfOrNull { it.value } ?: 1f }
    val span = (maxVal - minVal).takeIf { abs(it) > 0.0001f } ?: max(1f, abs(maxVal))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Max: ${formatCompactNumber(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = glass.accentCyan
            )
            Text(
                text = "Min: ${formatCompactNumber(minVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = glass.subtleText
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .semantics { contentDescription = chartSummary }
        ) {
            val w = size.width
            val h = size.height
            val padH = 14.dp.toPx()
            val padV = 12.dp.toPx()
            val usableW = (w - padH * 2).coerceAtLeast(1f)
            val usableH = (h - padV * 2).coerceAtLeast(1f)

            val gridColor = glass.divider.copy(alpha = 0.65f)
            for (i in 0..3) {
                val y = padV + usableH * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(w - padH, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val count = chart.points.size
            val coords = chart.points.mapIndexed { idx, pt ->
                val x = if (count == 1) w / 2f else padH + usableW * (idx.toFloat() / (count - 1).toFloat())
                val normY = ((pt.value - minVal) / span).coerceIn(0f, 1f)
                val y = padV + usableH * (1f - normY)
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h - padV)
                    lineTo(coords.first().x, h - padV)
                    close()
                }

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            glass.accentCyan.copy(alpha = 0.34f),
                            primary.copy(alpha = 0.04f)
                        ),
                        startY = padV,
                        endY = h - padV
                    )
                )

                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(listOf(primary, glass.accentCyan)),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            coords.forEach { center ->
                drawCircle(
                    color = glass.accentCyan.copy(alpha = 0.32f),
                    radius = 7.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = glass.accentCyan,
                    radius = 4.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = Color.White,
                    radius = 1.8.dp.toPx(),
                    center = center
                )
            }
        }

        // X-axis labels + values
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            chart.points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCompactNumber(pt.value),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassPieChart(
    chart: ChartBlockData,
    palette: List<Color>,
    chartSummary: String
) {
    val glass = LocalPikaaGlass.current
    val positivePoints = remember(chart.points) {
        chart.points.map { it.copy(value = max(0f, it.value)) }
    }
    val total = remember(positivePoints) {
        positivePoints.sumOf { it.value.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(136.dp)
                .semantics(mergeDescendants = true) { contentDescription = chartSummary },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val diameter = min(size.width, size.height)
                val strokeWidth = diameter * 0.24f
                val inset = strokeWidth / 2f + 2.dp.toPx()
                val arcSize = Size(diameter - inset * 2, diameter - inset * 2)
                val topLeft = Offset(
                    (size.width - arcSize.width) / 2f,
                    (size.height - arcSize.height) / 2f
                )

                var startAngle = -90f
                positivePoints.forEachIndexed { idx, pt ->
                    val sweep = (pt.value / total) * 360f
                    if (sweep > 0.5f) {
                        val color = palette[idx % palette.size]
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                    startAngle += sweep
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatCompactNumber(total),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.subtleText
                )
            }
        }

        // Color-coded legend
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            positivePoints.forEachIndexed { idx, pt ->
                val pct = ((pt.value / total) * 100f).toInt()
                val sliceColor = palette[idx % palette.size]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${pt.label}: ${formatCompactNumber(pt.value)}, $pct percent"
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(sliceColor)
                    )
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatCompactNumber(pt.value)} ($pct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.subtleText
                    )
                }
            }
        }
    }
}

private fun stripBasicMarkdown(cell: String): String = cell
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")
    .trim()

private fun formatCompactNumber(value: Float): String {
    val absVal = abs(value)
    return when {
        absVal >= 1_000_000f -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
        absVal >= 1_000f -> String.format(Locale.US, "%.1fK", value / 1_000f)
        abs(value - value.toInt().toFloat()) < 0.01f -> value.toInt().toString()
        else -> String.format(Locale.US, "%.1f", value)
    }
}
