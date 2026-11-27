package com.pikaa.ai.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.pikaa.ai.ui.theme.JetBrainsMonoFontFamily
import com.pikaa.ai.ui.theme.LocalPikaaGlass
import kotlinx.coroutines.delay

private val NUMBERED_LIST_REGEX = Regex("^(\\d+\\.)\\s+(.*)$")
private val HORIZONTAL_RULE_REGEX = Regex("^([-*_])\\1{2,}$")

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class ListItem(val marker: String, val text: String, val indentLevel: Int = 0) : MarkdownBlock
    data class BlockQuote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class CodeBlock(
        val language: String,
        val code: String,
        val isOpenStream: Boolean = false
    ) : MarkdownBlock
    data class Table(val data: MarkdownTableData) : MarkdownBlock
    data class Chart(val chart: ChartBlockData) : MarkdownBlock
}

@Composable
fun MarkdownMessageContent(
    markdown: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    onCopyCode: ((String) -> Unit)? = null
) {
    val glass = LocalPikaaGlass.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    val styled = remember(block.text, glass.inlineCodeBackground, glass.accentCyan) {
                        parseInlineMarkdown(
                            text = block.text,
                            codeBackground = glass.inlineCodeBackground,
                            codeColor = glass.accentCyan
                        )
                    }
                    Text(
                        text = styled,
                        style = style,
                        color = textColor,
                        modifier = Modifier.padding(top = if (index > 0) 4.dp else 0.dp)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    val styled = remember(block.text, glass.inlineCodeBackground, glass.accentCyan) {
                        parseInlineMarkdown(
                            text = block.text,
                            codeBackground = glass.inlineCodeBackground,
                            codeColor = glass.accentCyan
                        )
                    }
                    Text(
                        text = styled,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }

                is MarkdownBlock.ListItem -> {
                    val styled = remember(block.text, glass.inlineCodeBackground, glass.accentCyan) {
                        parseInlineMarkdown(
                            text = block.text,
                            codeBackground = glass.inlineCodeBackground,
                            codeColor = glass.accentCyan
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 14).dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = glass.accentCyan,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.BlockQuote -> {
                    val styled = remember(block.text, glass.inlineCodeBackground, glass.accentCyan) {
                        parseInlineMarkdown(
                            text = block.text,
                            codeBackground = glass.inlineCodeBackground,
                            codeColor = glass.accentCyan
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.inlineCodeBackground.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(glass.accentCyan)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = textColor.copy(alpha = 0.9f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = glass.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                is MarkdownBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code,
                        isOpenStream = block.isOpenStream,
                        onCopyCode = onCopyCode,
                        blockIndex = index
                    )
                }

                is MarkdownBlock.Table -> {
                    LiquidGlassMarkdownTable(
                        table = block.data,
                        textColor = textColor
                    )
                }

                is MarkdownBlock.Chart -> {
                    LiquidGlassChartCard(chart = block.chart)
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    isOpenStream: Boolean,
    onCopyCode: ((String) -> Unit)?,
    blockIndex: Int
) {
    val glass = LocalPikaaGlass.current
    val haptics = LocalHapticFeedback.current
    val codeShape = RoundedCornerShape(16.dp)
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_800L)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(codeShape)
            .background(glass.codeSurface)
            .border(
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            glass.accentCyan.copy(alpha = if (isOpenStream) 0.5f else 0.28f),
                            glass.glassBorderTopLeft,
                            glass.glassBorderBottomRight
                        )
                    )
                ),
                codeShape
            )
            .testTag("markdown_code_block_$blockIndex")
    ) {
        // Dark Glass Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            glass.glassStrongFillTop.copy(alpha = 0.72f),
                            glass.glassFillBottom.copy(alpha = 0.55f)
                        )
                    )
                )
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = glass.accentCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentCyan
                )
            }

            if (onCopyCode != null) {
                val pillShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(pillShape)
                        .background(
                            if (copied) {
                                glass.accentCyan.copy(alpha = 0.16f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            copied = true
                            onCopyCode(code)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("markdown_copy_code_button_$blockIndex"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AnimatedContent(
                        targetState = copied,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "code_copy_feedback"
                    ) { isCopied ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.chat_action_copy_code),
                                tint = if (isCopied) glass.accentCyan else glass.subtleText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (isCopied) R.string.chat_action_copied else R.string.chat_action_copy
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCopied) glass.accentCyan else glass.subtleText
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = glass.divider, thickness = 1.dp)

        // Horizontally scrollable monospace body (softWrap = false keeps long lines intact)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = code.ifEmpty { " " },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                ),
                softWrap = false,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraphBuffer = StringBuilder()
    var inCodeBlock = false
    var codeLang = ""
    val codeBuffer = StringBuilder()

    fun flushParagraph() {
        val text = paragraphBuffer.toString().trim()
        if (text.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(text))
        }
        paragraphBuffer.clear()
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (!inCodeBlock) {
                flushParagraph()
                inCodeBlock = true
                codeLang = trimmed.removePrefix("```").trim().take(24)
                codeBuffer.clear()
            } else {
                val rawCode = codeBuffer.toString().trimEnd()
                val parsedChart = tryParseChartBlock(codeLang, rawCode)
                if (parsedChart != null) {
                    blocks.add(MarkdownBlock.Chart(parsedChart))
                } else {
                    blocks.add(
                        MarkdownBlock.CodeBlock(
                            language = codeLang,
                            code = rawCode,
                            isOpenStream = false
                        )
                    )
                }
                inCodeBlock = false
                codeLang = ""
                codeBuffer.clear()
            }
            i++
            continue
        }

        if (inCodeBlock) {
            if (codeBuffer.isNotEmpty()) codeBuffer.append('\n')
            codeBuffer.append(line)
            i++
            continue
        }

        // Detect Markdown Pipe Table: header row followed by |---|---| separator row
        if (trimmed.contains('|') && i + 1 < lines.size && isMarkdownTableSeparator(lines[i + 1])) {
            val headers = splitMarkdownTableRow(trimmed)
            if (headers.size >= 2) {
                flushParagraph()
                val tableRows = mutableListOf<List<String>>()
                var rowIdx = i + 2
                while (rowIdx < lines.size) {
                    val rowLine = lines[rowIdx].trim()
                    if (rowLine.isEmpty() || !rowLine.contains('|')) break
                    val cells = splitMarkdownTableRow(rowLine)
                    if (cells.isEmpty()) break
                    tableRows.add(cells)
                    rowIdx++
                }
                blocks.add(
                    MarkdownBlock.Table(
                        MarkdownTableData(headers = headers, rows = tableRows)
                    )
                )
                i = rowIdx
                continue
            }
        }

        val leadingSpaces = line.takeWhile { it == ' ' || it == '\t' }.length
        val indentLevel = (leadingSpaces / 2).coerceAtMost(3)
        val numberedMatch = NUMBERED_LIST_REGEX.matchEntire(trimmed)

        when {
            trimmed.isEmpty() -> flushParagraph()
            HORIZONTAL_RULE_REGEX.matches(trimmed) -> {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
            }
            trimmed.startsWith("#### ") -> {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(4, trimmed.removePrefix("#### ").trim()))
            }
            trimmed.startsWith("### ") -> {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            }
            trimmed.startsWith("## ") -> {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            }
            trimmed.startsWith("# ") -> {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
                flushParagraph()
                val bulletGlyph = if (indentLevel == 0) "•" else "◦"
                blocks.add(MarkdownBlock.ListItem(bulletGlyph, trimmed.drop(2).trim(), indentLevel))
            }
            numberedMatch != null -> {
                flushParagraph()
                blocks.add(
                    MarkdownBlock.ListItem(
                        marker = numberedMatch.groupValues[1],
                        text = numberedMatch.groupValues[2].trim(),
                        indentLevel = indentLevel
                    )
                )
            }
            trimmed.startsWith("> ") || trimmed == ">" -> {
                flushParagraph()
                blocks.add(MarkdownBlock.BlockQuote(trimmed.removePrefix(">").trim()))
            }
            else -> {
                if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append('\n')
                paragraphBuffer.append(trimmed)
            }
        }
        i++
    }

    // Render an in-progress fenced code block immediately during streaming to avoid layout jumps.
    if (inCodeBlock) {
        blocks.add(
            MarkdownBlock.CodeBlock(
                language = codeLang,
                code = codeBuffer.toString().trimEnd(),
                isOpenStream = true
            )
        )
    }
    flushParagraph()
    return blocks
}

private val TABLE_SEPARATOR_CELL_REGEX = Regex("^:?-{3,}:?$")

private fun isMarkdownTableSeparator(line: String): Boolean {
    val trimmed = line.trim()
    if (!trimmed.contains('-') || !trimmed.contains('|')) return false
    val cells = splitMarkdownTableRow(trimmed)
    return cells.size >= 2 && cells.all { TABLE_SEPARATOR_CELL_REGEX.matches(it) }
}

private fun splitMarkdownTableRow(line: String): List<String> {
    val stripped = line.trim().removePrefix("|").removeSuffix("|")
    return stripped.split('|').map { it.trim() }
}

private fun parseInlineMarkdown(
    text: String,
    codeBackground: Color,
    codeColor: Color
): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        when {
            // Bold + Italic: ***text***
            text.startsWith("***", index) -> {
                val end = text.indexOf("***", index + 3)
                if (end != -1 && end > index + 3) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 3, end))
                    }
                    index = end + 3
                } else {
                    append(text[index])
                    index++
                }
            }
            // Bold: **text** or __text__
            text.startsWith("**", index) || text.startsWith("__", index) -> {
                val delimiter = text.substring(index, index + 2)
                val end = text.indexOf(delimiter, index + 2)
                if (end != -1 && end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append(text[index])
                    index++
                }
            }
            // Strikethrough: ~~text~~
            text.startsWith("~~", index) -> {
                val end = text.indexOf("~~", index + 2)
                if (end != -1 && end > index + 2) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append(text[index])
                    index++
                }
            }
            // Inline code: `code`
            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end != -1 && end > index + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            background = codeBackground,
                            color = codeColor,
                            fontSize = 13.sp
                        )
                    ) {
                        append(" ${text.substring(index + 1, end)} ")
                    }
                    index = end + 1
                } else {
                    append(text[index])
                    index++
                }
            }
            // Markdown link: [label](url)
            text[index] == '[' -> {
                val closeBracket = text.indexOf(']', index + 1)
                val openParen = if (closeBracket != -1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                    closeBracket + 1
                } else {
                    -1
                }
                val closeParen = if (openParen != -1) text.indexOf(')', openParen + 1) else -1
                if (closeBracket > index + 1 && closeParen > openParen + 1) {
                    withStyle(
                        SpanStyle(
                            color = codeColor,
                            textDecoration = TextDecoration.Underline
                        )
                    ) {
                        append(text.substring(index + 1, closeBracket))
                    }
                    index = closeParen + 1
                } else {
                    append(text[index])
                    index++
                }
            }
            // Italic: *text* (single asterisk)
            text[index] == '*' && !text.startsWith("**", index) -> {
                val end = text.indexOf('*', index + 1)
                if (end != -1 && end > index + 1 && text[index + 1] != ' ') {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(text[index])
                    index++
                }
            }
            // Italic: _text_ (word-boundary safe so snake_case is preserved)
            text[index] == '_' && (index == 0 || !text[index - 1].isLetterOrDigit()) -> {
                val end = text.indexOf('_', index + 1)
                val validAfter = end != -1 && (end + 1 >= text.length || !text[end + 1].isLetterOrDigit())
                if (end != -1 && end > index + 1 && validAfter && text[index + 1] != ' ') {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(text[index])
                    index++
                }
            }
            else -> {
                append(text[index])
                index++
            }
        }
    }
}
