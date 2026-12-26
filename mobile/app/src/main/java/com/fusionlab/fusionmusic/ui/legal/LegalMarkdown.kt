package com.fusionlab.fusionmusic.ui.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ScrollState

/** 协议文本使用的极简 Markdown 子集，足以渲染标题、段落、列表、粗体、行内代码与链接。 */
sealed interface LegalBlock {
    data class Heading(val level: Int, val text: String) : LegalBlock
    data class Paragraph(val text: String, val caption: Boolean = false) : LegalBlock
    data class Bullet(val text: String) : LegalBlock
    data class Numbered(val marker: String, val text: String) : LegalBlock
    data object Divider : LegalBlock
}

private val HEADING_RE = Regex("^(#{1,6})\\s+(.*)$")
private val BULLET_RE = Regex("^[-*]\\s+(.*)$")
private val NUMBERED_RE = Regex("^(\\d+)\\.\\s+(.*)$")
private val DIVIDER_RE = Regex("^-{3,}$")

fun parseLegalMarkdown(markdown: String): List<LegalBlock> {
    val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<LegalBlock>()
    var index = 0
    while (index < lines.size) {
        val raw = lines[index].trim()
        if (raw.isEmpty()) {
            index += 1
            continue
        }
        if (DIVIDER_RE.matches(raw)) {
            blocks += LegalBlock.Divider
            index += 1
            continue
        }
        val heading = HEADING_RE.matchEntire(raw)
        if (heading != null) {
            blocks += LegalBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
            index += 1
            continue
        }
        val bullet = BULLET_RE.matchEntire(raw)
        if (bullet != null) {
            val collected = collectContinuation(lines, index + 1, bullet.groupValues[1])
            blocks += LegalBlock.Bullet(collected.first)
            index = collected.second
            continue
        }
        val numbered = NUMBERED_RE.matchEntire(raw)
        if (numbered != null) {
            val collected = collectContinuation(lines, index + 1, numbered.groupValues[2])
            blocks += LegalBlock.Numbered(numbered.groupValues[1] + ".", collected.first)
            index = collected.second
            continue
        }
        val builder = StringBuilder(raw)
        val caption = raw.startsWith("**版本：**") || raw.startsWith("**生效日期：**")
        index += 1
        if (!caption) {
            while (index < lines.size) {
                val next = lines[index].trim()
                if (next.isEmpty() || isBlockStart(next)) break
                appendWrapped(builder, next)
                index += 1
            }
        }
        blocks += LegalBlock.Paragraph(builder.toString(), caption)
    }
    return blocks
}

private fun collectContinuation(lines: List<String>, start: Int, first: String): Pair<String, Int> {
    val builder = StringBuilder(first)
    var index = start
    while (index < lines.size) {
        val next = lines[index].trim()
        if (next.isEmpty() || isBlockStart(next)) break
        appendWrapped(builder, next)
        index += 1
    }
    return builder.toString() to index
}

private fun isBlockStart(line: String): Boolean =
    HEADING_RE.matches(line) || BULLET_RE.matches(line) || NUMBERED_RE.matches(line) || DIVIDER_RE.matches(line)

private fun appendWrapped(builder: StringBuilder, next: String) {
    if (builder.isNotEmpty() && next.isNotEmpty()) {
        val left = builder.last()
        val right = next.first()
        if (left.code < 128 && right.code < 128 && !left.isWhitespace() && !right.isWhitespace()) {
            builder.append(' ')
        }
    }
    builder.append(next)
}

@Composable
fun LegalMarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    scrollState: ScrollState = rememberScrollState()
) {
    val blocks = remember(markdown) { parseLegalMarkdown(markdown) }
    val linkColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.verticalScroll(scrollState).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is LegalBlock.Heading -> {
                    val isTitle = block.level <= 1
                    val isSection = block.level == 2
                    Text(
                        text = inlineMarkdown(block.text, linkColor),
                        style = when {
                            isTitle -> MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 30.sp
                            )
                            isSection -> MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 24.sp
                            )
                            else -> MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 22.sp
                            )
                        },
                        color = if (isSection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (isTitle) 2.dp else 10.dp, bottom = 2.dp)
                            .semantics { heading() }
                    )
                }
                is LegalBlock.Paragraph -> {
                    if (block.caption) {
                        SelectionContainer {
                            Text(
                                text = inlineMarkdown(block.text, linkColor),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        SelectionContainer {
                            Text(
                                text = inlineMarkdown(block.text, linkColor),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                is LegalBlock.Bullet -> LegalListRow(
                    marker = "•",
                    text = block.text,
                    linkColor = linkColor
                )
                is LegalBlock.Numbered -> LegalListRow(
                    marker = block.marker,
                    text = block.text,
                    linkColor = linkColor
                )
                LegalBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun LegalListRow(marker: String, text: String, linkColor: Color) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = marker,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(24.dp)
        )
        SelectionContainer {
            Text(
                text = inlineMarkdown(text, linkColor),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun inlineMarkdown(text: String, linkColor: Color) = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", index)) {
            val end = text.indexOf("**", index + 2)
            if (end > index + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(text.substring(index + 2, end))
                }
                index = end + 2
                continue
            }
        }
        if (text[index] == '`') {
            val end = text.indexOf('`', index + 1)
            if (end > index + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(text.substring(index + 1, end))
                }
                index = end + 1
                continue
            }
        }
        if (text[index] == '[') {
            val labelEnd = text.indexOf("](", index + 1)
            if (labelEnd > index + 1) {
                val urlEnd = text.indexOf(')', labelEnd + 2)
                if (urlEnd > labelEnd + 2) {
                    val label = text.substring(index + 1, labelEnd)
                    val url = text.substring(labelEnd + 2, urlEnd).trim()
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        val link = LinkAnnotation.Url(
                            url = url,
                            styles = TextLinkStyles(
                                style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                            )
                        )
                        withLink(link) { append(label) }
                        index = urlEnd + 1
                        continue
                    }
                }
            }
        }
        append(text[index])
        index += 1
    }
}